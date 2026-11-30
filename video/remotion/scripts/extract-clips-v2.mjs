#!/usr/bin/env node
/**
 * extract-clips-v2.mjs
 * Bulletproof clip extraction from master.mp4 using time-based slicing.
 * Clip map derived from manual screen recording timeline.
 */

import { execSync } from 'child_process';
import { statSync, unlinkSync } from 'fs';
import { resolve } from 'path';

const MASTER = resolve('clips/master.mp4');
const OUT_DIR = resolve('clips');

// Clip map: [name, startTime (s), duration (s), description]
const CLIPS = [
  ['B-ROLL-01', 0, 3, 'hook: hands + printed menu'],
  ['B-ROLL-02', 3, 11, 'phone in hand'],
  ['APP-01', 14, 6, 'airplane toggle'],
  ['APP-02', 20, 10, 'viewfinder + decode'],
  ['APP-03', 30, 10, 'decoded menu + pan'],
  ['APP-04', 40, 8, 'offline badge'],
  ['APP-05', 48, 12, 'dish detail'],
  ['APP-06', 60, 6, 'tick 3 dishes'],
  ['APP-07', 66, 14, 'TTS order speak'],
  ['APP-08', 80, 10, 'STT listen'],
  ['APP-09', 90, 8, 'Wi-Fi cloud badge'],
  ['APP-10', 98, 12, 'menu gallery'],
];

console.log('Extracting clips from', MASTER);
console.log('Total clips:', CLIPS.length);
console.log('');

for (const [name, start, dur, desc] of CLIPS) {
  const outFile = resolve(OUT_DIR, `${name}.mp4`);
  const cmd = [
    'ffmpeg',
    '-i', MASTER,
    '-ss', String(start),
    '-t', String(dur),
    '-c:v', 'h264',
    '-c:a', 'aac',
    '-movflags', 'faststart',
    '-y',
    outFile,
  ].join(' ');

  process.stdout.write(`${name.padEnd(12)} (${start}s + ${dur}s)... `);

  try {
    execSync(cmd, { stdio: 'pipe', timeout: 30000 });
    
    const size = statSync(outFile).size;
    if (size < 500) {
      console.log(`FAIL (${size} bytes — empty)`);
      unlinkSync(outFile);
    } else {
      console.log(`OK (${(size / 1024).toFixed(1)} KB)`);
    }
  } catch (err) {
    console.log(`ERROR: ${err.message}`);
    try { unlinkSync(outFile); } catch {}
  }
}

console.log('');
console.log('Extraction complete. Check clips/ for results.');
