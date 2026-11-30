#!/usr/bin/env node
// Assembles the final video from the EDL (scripts/edl.json) + VO (vo/manifest.json).
//   node scripts/build.mjs            # normal run
//   node scripts/build.mjs --check    # duration + inventory check only
// Missing clips are substituted with pine-colour placeholders so the whole
// pipeline is testable before record day.
import {execFileSync} from 'node:child_process';
import {existsSync, mkdirSync, readFileSync, writeFileSync} from 'node:fs';
import {join, dirname, resolve} from 'node:path';
import {fileURLToPath} from 'node:url';

const ROOT = resolve(dirname(fileURLToPath(import.meta.url)), '..');
const W = join(ROOT, 'build');           // intermediates
const OUT = join(ROOT, 'out', 'nomad-eat-demo.mp4');
const TOTAL = 175;                       // hard 2:55

const edl = JSON.parse(readFileSync(join(ROOT, 'scripts/edl.json'), 'utf8'));
const vo = JSON.parse(readFileSync(join(ROOT, 'vo/manifest.json'), 'utf8'));
const sh = (cmd, args, what) => {
  try {
    return execFileSync(cmd, args, {stdio: ['ignore', 'pipe', 'pipe']});
  } catch (e) {
    throw new Error(`${what} failed: ${e.stderr?.toString().slice(-400) || e.message}`);
  }
};
const dur = (f) => Number.parseFloat(sh('ffprobe', ['-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', f], `probe ${f}`));

// --- inventory -------------------------------------------------------------
console.log('== inventory ==');
const missing = [];
for (const s of edl.segments) {
  const p = join(ROOT, s.file);
  if (s.src === 'gfx' && !existsSync(p)) missing.push(`${s.file} (run render:all first)`);
  if (s.src === 'clip' && !existsSync(p)) missing.push(`${s.file} (record day)`);
  if (s.src === 'still' && !existsSync(p)) missing.push(`${s.file} (grab a frame from APP-07)`);
}
missing.forEach((m) => console.log('  MISSING', m));
if (process.argv.includes('--check')) process.exit(0);

// --- 1. per-segment intermediates ------------------------------------------
console.log('== segments ==');
mkdirSync(W, {recursive: true});
const parts = [];
edl.segments.forEach((s, i) => {
  const p = join(ROOT, s.file);
  const out = join(W, `seg${String(i).padStart(2, '0')}.mp4`);
  if (s.src === 'clip' && !existsSync(p)) {
    sh('ffmpeg', ['-y', '-f', 'lavfi', '-i', `color=c=0x1E3B2A:s=1080x1920:d=${s.dur}:r=30`, '-an', out.replace(/\.mp4$/, '.mp4')], `placeholder ${s.file}`);
  } else if (s.src === 'still') {
    let jpg = p;
    if (!existsSync(p)) {
      sh('ffmpeg', ['-y', '-f', 'lavfi', '-i', `color=c=0x142A1E:s=1080x1920:d=1:r=30`, '-frames:v', '1', p], `placeholder jpg ${s.file}`);
      console.log('  (placeholder image)', s.file);
    }
    const args = ['-y', '-loop', '1', '-framerate', '30', '-i', jpg];
    if (s.overlay) args.push('-i', join(ROOT, s.overlay));
    args.push('-t', String(s.dur));
    if (s.overlay) {
      const [from, to] = [1.0, 4.0]; // segment-local window: stamp pops 1s in, lives 3s (mov is 4s)
      args.push(
        '-filter_complex',
        `[0:v]scale=1080:1920,fps=30,format=yuv420p[bg];[1:v]format=rgba,fps=30[st];[bg][st]overlay=0:0:enable='between(t,${from},${to})':eval=frame,format=yuv420p[v]`,
        '-map', '[v]',
      );
    } else {
      args.push('-vf', 'scale=1080:1920,fps=30,format=yuv420p');
    }
    args.push('-an', out);
    sh('ffmpeg', args, `still ${s.file}`);
  } else {
    sh('ffmpeg', ['-y', '-i', p, '-vf', 'scale=1080:1920,fps=30,format=yuv420p', '-t', String(s.dur), '-an', out], `conform ${s.file}`);
  }
  parts.push(out);
  console.log(`  ${String(s.in).padStart(3)}s +${s.dur}s  ${s.src.padEnd(5)} ${s.file}`);
});
const sum = edl.segments.reduce((a, s) => a + s.dur, 0);
if (Math.abs(sum - TOTAL) > 0.001) throw new Error(`EDL sums to ${sum}s, budget is ${TOTAL}s`);

// --- 2. video track --------------------------------------------------------
console.log('== concat ==');
const list = join(W, 'concat.txt');
writeFileSync(list, parts.map((p) => `file '${p}'`).join('\n'));
const track = join(W, 'track.mp4');
sh('ffmpeg', ['-y', '-f', 'concat', '-safe', '0', '-i', list, '-c', 'copy', track], 'concat');

// --- 3. VO mix (cached) -----------------------------------------------------
console.log('== vo ==');
const mix = join(ROOT, 'vo/mix.wav');
if (!existsSync(mix)) {
  const inputs = vo.sentences.flatMap((s) => ['-i', join(ROOT, s.file)]);
  const filters = vo.sentences
    .map((s, i) => `[${i}:a]adelay=${Math.round(s.at * 1000)}|${Math.round(s.at * 1000)}[d${i}]`)
    .concat([vo.sentences.map((_, i) => `[d${i}]`).join('') + `amix=inputs=${vo.sentences.length}:duration=longest:normalize=0,apad,atrim=0:${TOTAL},loudnorm=I=-16:TP=-1.5:LRA=11[vout]`])
    .join(';');
  sh('ffmpeg', ['-y', ...inputs, '-filter_complex', filters, '-map', '[vout]', mix], 'vo mix');
}
console.log('  vo/mix.wav', dur(mix).toFixed(1) + 's');

// --- 4. final mux: video + VO + burned captions (PNG overlays) --------------
console.log('== final ==');
const caps = JSON.parse(readFileSync(join(ROOT, 'vo/caps.json'), 'utf8'));
const inputs = ['-y', '-i', track, '-i', mix];
caps.forEach((c) => inputs.push('-loop', '1', '-framerate', '30', '-t', String(TOTAL), '-i', join(ROOT, c.cap)));
const chain = caps
  .map((c, i) => {
    const from = Math.max(0, c.at - 0.15).toFixed(2);
    const to = (c.at + c.dur + 0.15).toFixed(2);
    return `[${i === 0 ? '0:v' : `v${i - 1}`}][${i + 2}:v]overlay=0:0:enable='between(t,${from},${to})':eof_action=repeat[v${i}]`;
  })
  .join(';');
const style = 'n/a (captions are Remotion PNG stills, see caps.mjs)';
sh(
  'ffmpeg',
  [
    ...inputs,
    '-filter_complex', `${chain};[v${caps.length - 1}]format=yuv420p[vout]`,
    '-map', '[vout]', '-map', '1:a',
    '-c:v', 'libx264', '-preset', 'veryfast', '-crf', '18', '-pix_fmt', 'yuv420p', '-r', '30',
    '-c:a', 'aac', '-b:a', '160k', '-ar', '48000',
    '-t', String(TOTAL), '-movflags', '+faststart', OUT,
  ],
  'final mux',
);
const final = dur(OUT);
console.log(`== ${OUT} =="`);
console.log(`   ${final.toFixed(2)}s (${(final / 60).toFixed(2)} min) — limit 180s / target ${TOTAL}s`);
if (final > 180) throw new Error('VIDEO OVER 3:00 — not submittable');