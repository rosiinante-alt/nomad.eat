#!/usr/bin/env node
// Generates the narration (macOS `say`) — one wav per VO sentence, exactly as
// written in docs/VIDEO_SCRIPT.md §5, then measures each duration and emits:
//   vo/manifest.json   intended in-point + text + measured duration
//   vo/captions.srt    burned-caption file for the final mux
import {spawnSync} from 'node:child_process';
import {mkdirSync, writeFileSync, readFileSync} from 'node:fs';
import {join, dirname, resolve} from 'node:path';
import {fileURLToPath} from 'node:url';

const here = dirname(fileURLToPath(import.meta.url));
const outDir = join(here, 'sentences');
mkdirSync(outDir, {recursive: true});

const VO = [
  // [id, in (s), text]  — in-points from the script's shot table.
  ['A1', 0.0, 'Tokyo. A tiny diner. A menu I can not read a single line of.'],
  ['A2', 5.0, 'Tourists point and hope. I built the app that ends that: nomad.eat.'],
  ['A3', 9.7, 'It reads any menu, in any language, then it orders for you, out loud, in the local language. Even with the phone in airplane mode.'],

  ['B1', 18.7, 'Airplane mode. Nothing in, nothing out.'],
  ['B2', 22.4, 'I photograph the menu. ML Kit OCR runs on the phone, then Gemini Nano, also on the phone, turns those raw lines into structured data: names, prices, sizes, allergens, spice.'],
  ['B3', 38.0, 'Every dish lands on the photo, exactly where it is printed, in the menu\'s own colors. The app sampled them.'],
  ['B4', 47.5, 'And the badge proves it: this decode ran on this phone. No cloud. No account. No internet.'],
  ['B5', 56.0, 'Spice levels, allergens, sizes, pulled straight out of the photo.'],

  ['C1', 66.0, 'I tick three dishes. The total builds itself.'],
  ['C2', 71.0, 'I press Speak my order, and the phone says it out loud. In Japanese. Restaurant polite.'],
  ['C3', 85.0, 'Every word it says is on screen, so the waiter can read it, and a deaf traveler can too.'],
  ['C4', 94.0, 'Then Listen. He answers. Speech to text on device, and the app tells me what he said, and what to say back.'],
  ['C5', 101.6, 'That entire conversation just happened offline.'],

  ['D1', 107.0, 'The hackathon asks for hybrid inference. The whole policy is one line.'],
  ['D2', 112.0, 'Turn Wi-Fi on: the same scan now answers from Firebase\'s cloud model. Cloud on a real network, Gemini Nano when there isn\'t. The badge shows which.'],
  ['D3', 122.5, 'One gateway for every AI call: stable Nano profile, structured output, App Check, and a fallback that widens the window instead of losing your menu.'],

  ['E1', 133.5, 'It already reads nine real menus: Tokyo, Sevilla, Chengdu, Lahore, Cairo, Sana\'a.'],
  ['E2', 142.5, 'One point four billion people travel every year. Menus stay stubbornly local. This works on a two hundred dollar phone, on a plane, in a subway.'],
  ['E3', 152.5, 'And for travelers who are deaf, or can not speak, the text on screen is the whole point.'],

  ['F1', 161.0, 'Open source, Apache two. nomad.eat. Read it, fork it, order anything.'],
  ['F2', 168.0, 'Built with Firebase AI Logic.'],
];

// Voice pick: prefer Samantha, else Daniel, else first English voice.
const voice = (() => {
  const list = spawnSync('say', ['-v', '?']).stdout.toString();
  return /Samantha/.test(list) ? 'Samantha' : /Daniel/.test(list) ? 'Daniel' : 'Alex';
})();

const manifest = [];
for (const [id, at, text] of VO) {
  const file = `vo/sentences/${id}.wav`;
  const r = spawnSync('say', ['-v', voice, '-r', '150', '-o', join(outDir, `${id}.aiff`), text]);
  if (r.status !== 0) {
    console.error(`say failed for ${id}: ${r.stderr?.toString()}`);
    process.exit(1);
  }
  // Normalize to 48k mono wav (AIFF is the only container this `say` writes).
  const c = spawnSync('ffmpeg', ['-y', '-v', 'error', '-i', join(outDir, `${id}.aiff`), '-ar', '48000', '-ac', '1', join(outDir, `${id}.wav`)]);
  if (c.status !== 0) {
    console.error(`ffmpeg failed for ${id}: ${c.stderr?.toString()}`);
    process.exit(1);
  }
  const probe = spawnSync('ffprobe', ['-v', 'error', '-show_entries', 'format=duration', '-of', 'csv=p=0', join(resolve(here, '..'), file)]);
  const dur = Number.parseFloat(probe.stdout.toString().trim());
  manifest.push({id, at, dur: Math.round(dur * 1000) / 1000, text, file});
}

writeFileSync(join(here, 'manifest.json'), JSON.stringify({voice, rate: 150, sentences: manifest}, null, 2));

const fmt = (s) => `${String(Math.floor(s / 3600)).padStart(2, '0')}:${String(Math.floor((s % 3600) / 60)).padStart(2, '0')}:${String(Math.floor(s % 60)).padStart(2, '0')},${String(Math.round((s % 1) * 1000)).padStart(3, '0')}`;
const srt = manifest
  .map((s, i) => `${i + 1}\n${fmt(s.at)} --> ${fmt(s.at + s.dur)}\n${s.text}\n`)
  .join('\n');
writeFileSync(join(here, 'captions.srt'), srt);

const total = manifest.reduce((a, s) => Math.max(a, s.at + s.dur), 0);
console.log(`voice=${voice} sentences=${manifest.length} lastVoiceOut=${total.toFixed(1)}s (budget 175s)`);