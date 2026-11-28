import { useSyncExternalStore } from "react";
import { haptic } from "./data";

// Delicate synthesized effects (Web Audio, no files). Mute silences sound only; haptics always fire.
const KEY = "nomayd-muted";
let muted = false;
let loaded = false;
const subs = new Set<() => void>();
let ctx: AudioContext | null = null;

function load() {
  if (loaded || typeof window === "undefined") return;
  loaded = true;
  muted = localStorage.getItem(KEY) === "1";
}
export function isMuted() { load(); return muted; }
export function setMuted(m: boolean) {
  load();
  muted = m;
  localStorage.setItem(KEY, m ? "1" : "0");
  subs.forEach((f) => f());
}
export function useMuted() {
  return useSyncExternalStore((f) => { subs.add(f); return () => subs.delete(f); }, isMuted, () => false);
}

function ac(): AudioContext | null {
  if (typeof window === "undefined" || isMuted()) return null;
  try {
    ctx ??= new AudioContext();
    if (ctx.state === "suspended") void ctx.resume();
    return ctx;
  } catch { return null; }
}

function noise(c: AudioContext, dur: number) {
  const buf = c.createBuffer(1, Math.ceil(c.sampleRate * dur), c.sampleRate);
  const data = buf.getChannelData(0);
  for (let i = 0; i < data.length; i++) data[i] = Math.random() * 2 - 1;
  const src = c.createBufferSource();
  src.buffer = buf;
  return src;
}

/** Parchment flutter: band-passed noise with a soft swell and fall. */
function paper() {
  const c = ac(); if (!c) return;
  const t = c.currentTime, dur = 0.42;
  const src = noise(c, dur);
  const bp = c.createBiquadFilter(); bp.type = "bandpass"; bp.Q.value = 0.8;
  bp.frequency.setValueAtTime(1800, t); bp.frequency.exponentialRampToValueAtTime(4200, t + 0.18); bp.frequency.exponentialRampToValueAtTime(1200, t + dur);
  const g = c.createGain();
  g.gain.setValueAtTime(0.0001, t); g.gain.exponentialRampToValueAtTime(0.09, t + 0.08); g.gain.exponentialRampToValueAtTime(0.03, t + 0.22);
  g.gain.exponentialRampToValueAtTime(0.06, t + 0.3); g.gain.exponentialRampToValueAtTime(0.0001, t + dur);
  src.connect(bp).connect(g).connect(c.destination);
  src.start(t); src.stop(t + dur);
}

/** Muted wooden stamp: low thump plus a soft click. */
function stamp(up = true) {
  const c = ac(); if (!c) return;
  const t = c.currentTime;
  const o = c.createOscillator(); o.type = "sine";
  o.frequency.setValueAtTime(up ? 220 : 160, t); o.frequency.exponentialRampToValueAtTime(up ? 110 : 80, t + 0.09);
  const g = c.createGain(); g.gain.setValueAtTime(0.18, t); g.gain.exponentialRampToValueAtTime(0.0001, t + 0.12);
  o.connect(g).connect(c.destination); o.start(t); o.stop(t + 0.13);
  const n = noise(c, 0.03); const hp = c.createBiquadFilter(); hp.type = "highpass"; hp.frequency.value = 2500;
  const ng = c.createGain(); ng.gain.setValueAtTime(0.05, t); ng.gain.exponentialRampToValueAtTime(0.0001, t + 0.03);
  n.connect(hp).connect(ng).connect(c.destination); n.start(t);
}

/** Brass toggle: short metallic ping. */
function brass() {
  const c = ac(); if (!c) return;
  const t = c.currentTime;
  [1320, 2640 * 1.01].forEach((f, i) => {
    const o = c.createOscillator(); o.type = i ? "sine" : "triangle"; o.frequency.value = f;
    const g = c.createGain(); g.gain.setValueAtTime(i ? 0.025 : 0.06, t); g.gain.exponentialRampToValueAtTime(0.0001, t + 0.18);
    o.connect(g).connect(c.destination); o.start(t); o.stop(t + 0.2);
  });
}

/** Gentle two-note chime for completions. */
function chime() {
  const c = ac(); if (!c) return;
  const t = c.currentTime;
  [880, 1318.5].forEach((f, i) => {
    const o = c.createOscillator(); o.type = "sine"; o.frequency.value = f;
    const g = c.createGain(); const s = t + i * 0.11;
    g.gain.setValueAtTime(0.0001, s); g.gain.exponentialRampToValueAtTime(0.07, s + 0.02); g.gain.exponentialRampToValueAtTime(0.0001, s + 0.6);
    o.connect(g).connect(c.destination); o.start(s); o.stop(s + 0.62);
  });
}

/** Paired sound + haptic feedback for physical interactions. */
export const feel = {
  page: () => { haptic([8, 60, 14]); paper(); },
  select: () => { haptic(12); stamp(true); },
  deselect: () => { haptic(8); stamp(false); },
  toggle: () => { haptic([6, 20, 10]); brass(); },
  tap: () => { haptic(6); },
  done: () => { haptic([15, 25, 15]); chime(); },
  remove: () => { haptic([20, 30, 20]); stamp(false); },
};
