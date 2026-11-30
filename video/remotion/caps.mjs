#!/usr/bin/env node
// Renders one transparent caption PNG per VO sentence via Remotion `still`.
// These are composited onto the video track by scripts/build.mjs with the
// plain ffmpeg overlay filter (this ffmpeg build has no drawtext/subtitles).
import {spawnSync} from 'node:child_process';
import {existsSync, mkdirSync, readFileSync, writeFileSync} from 'node:fs';
import {join, dirname, resolve} from 'node:path';
import {fileURLToPath} from 'node:url';

const ROOT = dirname(fileURLToPath(import.meta.url));
const STILLS = join(ROOT, 'stills');
mkdirSync(STILLS, {recursive: true});
const vo = JSON.parse(readFileSync(join(ROOT, 'vo/manifest.json'), 'utf8'));

const wrap = (s, at = 30) => {
  const words = s.split(' ');
  const lines = [];
  let line = '';
  for (const w of words) {
    if ((line + ' ' + w).trim().length > at) {
      lines.push(line.trim());
      line = w;
    } else line = (line + ' ' + w).trim();
  }
  if (line.trim()) lines.push(line.trim());
  return lines.join('\n');
};

const manifest = [];
for (const s of vo.sentences) {
  const out = join(STILLS, `cap-${s.id}.png`);
  if (!existsSync(out)) {
    const props = JSON.stringify({text: wrap(s.text)});
    const r = spawnSync('npx', ['remotion', 'still', 'src/index.ts', 'Cap', out, '--props', props], {cwd: ROOT, stdio: 'pipe'});
    if (r.status !== 0) {
      console.error(`still ${s.id} failed: ${r.stderr?.toString().slice(-300)}`);
      process.exit(1);
    }
  }
  manifest.push({...s, cap: `stills/cap-${s.id}.png`, lines: wrap(s.text).split('\n').length});
}
writeFileSync(join(ROOT, 'vo/caps.json'), JSON.stringify(manifest, null, 2));
console.log(`captions: ${manifest.length} PNGs in stills/ (max ${Math.max(...manifest.map((m) => m.lines))} lines)`);