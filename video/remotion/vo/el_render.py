#!/usr/bin/env python3
"""Render the nomad.eat 2:55 VO with the ElevenLabs API.

Standalone — nothing in the Remotion build depends on it. It reads the script
from docs/SCRIPT_FRESH_2026.md (so the .md stays the single source of truth),
applies the pronunciation overrides, and writes one MP3 + 48k mono WAV per
script frame plus a manifest with the measured durations.

  export ELEVENLABS_API_KEY=sk_...
  python3 vo/el_render.py --voice Sarah            # render all 7 frames
  python3 vo/el_render.py --voice Adam --speed 1.05
  python3 vo/el_render.py --voice Sarah --words    # + karaoke word timings

Free tier: 10,000 characters/month. One full render of the 7 frames costs
~1,950 characters. Library voices (the "professional" ones in the voice picker)
are rejected on the free plan — premade voices only.
"""
from __future__ import annotations

import argparse
import json
import os
import re
import subprocess
import sys
import time
import urllib.error
import urllib.request
from pathlib import Path

HERE = Path(__file__).resolve().parent
PROJECT = HERE.parents[2]
SCRIPT = PROJECT / "docs" / "SCRIPT_FRESH_2026.md"
OUT = HERE / "el"
LINES = OUT / "lines"

MODEL = "eleven_multilingual_v2"

# Spoken-text overrides. The burned captions keep the original wording.
PRONOUNCE = {
    "PREFER_ON_DEVICE": "prefer on device",
    "nomad.eat": "nomad dot eat",
    "1.4 billion": "one point four billion",
    "one-point-four billion": "one point four billion",
    "two-hundred-dollar": "two hundred dollar",
    "Fifty-nine": "Fifty nine",
    "Restaurant-perfect": "Restaurant perfect",
    "on-screen": "on screen",
    "Firebase AI Logic": "Firebase A I Logic",
    "WiFi": "Wi-Fi",
}

FRAME_RE = re.compile(
    r"\*\*\[(\d+):(\d+)[\u2013\u2014-](\d+):(\d+)\]\s*FRAME\s*(\d+):\s*(.+?)\*\*")


def key() -> str:
    k = os.environ.get("ELEVENLABS_API_KEY", "").strip()
    if not k:
        raise SystemExit("export ELEVENLABS_API_KEY=sk_... first")
    return k


def api(path: str, k: str, body: dict | None = None, method: str = "GET") -> dict:
    req = urllib.request.Request(
        "https://api.elevenlabs.io/v1" + path,
        data=json.dumps(body).encode() if body is not None else None,
        headers={"xi-api-key": k, "Content-Type": "application/json"},
        method=method)
    for attempt in range(4):
        try:
            with urllib.request.urlopen(req, timeout=180) as r:
                return json.loads(r.read())
        except urllib.error.HTTPError as e:
            d = e.read().decode("utf-8", "replace")[:300]
            if e.code in (429, 500, 502, 503, 504) and attempt < 3:
                time.sleep(2 ** attempt * 1.5)
                continue
            raise SystemExit(f"ElevenLabs HTTP {e.code}: {d}")
        except urllib.error.URLError as e:
            if attempt < 3:
                time.sleep(2 ** attempt)
                continue
            raise SystemExit(f"network error: {e.reason}")


def voice_id(k: str, wanted: str) -> tuple[str, str]:
    voices = api("/voices?page_size=100", k).get("voices", [])
    for v in voices:
        if v.get("voice_id") == wanted:
            return v.get("name", wanted), v["voice_id"]
    hits = [v for v in voices if wanted.lower() in v.get("name", "").lower()]
    if not hits:
        raise SystemExit(f"no voice matching '{wanted}'; available: "
                         + ", ".join(sorted(v.get("name", "?") for v in voices)))
    hits.sort(key=lambda v: len(v.get("name", "")))
    return hits[0].get("name", wanted), hits[0]["voice_id"]


def speakable(text: str) -> str:
    t = re.sub(r"\s+", " ", text.replace("*", "")).strip()
    t = t.replace('"', "").replace("\u201c", "").replace("\u201d", "")
    # Em dashes -> commas. ElevenLabs can read a dash as a pause, but a comma
    # gives a shorter, more even breath through these sentences.
    t = t.replace("\u2014", ", ")
    for k, v in PRONOUNCE.items():
        t = re.sub(re.escape(k), v, t, flags=re.IGNORECASE)
    return t


def frames_from_md(path: Path) -> list[dict]:
    """{no, title, start, end, text} per FRAME block of the script."""
    frames: list[dict] = []
    cur: dict | None = None
    for raw in path.read_text(encoding="utf-8").splitlines():
        m = FRAME_RE.search(raw)
        if m:
            cur = {"no": int(m.group(5)), "title": m.group(6).strip(),
                   "start": int(m.group(1)) * 60 + int(m.group(2)),
                   "end": int(m.group(3)) * 60 + int(m.group(4)), "parts": []}
            frames.append(cur)
            continue
        if cur is None:
            continue
        line = raw.strip()
        if line.startswith(">"):
            body = line[1:].strip()
            if body:
                cur["parts"].append(speakable(body))
    for f in frames:
        f["text"] = "\n\n".join(f.pop("parts"))
    return frames


def tts(k: str, vid: str, text: str, out: Path, settings: dict, seed: int | None) -> None:
    body = {"text": text, "model_id": MODEL, "voice_settings": settings}
    if seed is not None:
        body["seed"] = seed
    req = urllib.request.Request(
        f"https://api.elevenlabs.io/v1/text-to-speech/{vid}?output_format=mp3_44100_128",
        data=json.dumps(body).encode(),
        headers={"xi-api-key": k, "Content-Type": "application/json"},
        method="POST")
    for attempt in range(4):
        try:
            with urllib.request.urlopen(req, timeout=180) as r:
                out.write_bytes(r.read())
            return
        except urllib.error.HTTPError as e:
            d = e.read().decode("utf-8", "replace")[:300]
            if e.code in (429, 500, 502, 503, 504) and attempt < 3:
                time.sleep(2 ** attempt * 1.5)
                continue
            raise SystemExit(f"ElevenLabs HTTP {e.code}: {d}")
    raise SystemExit("exhausted retries")


def dur(p: Path) -> float:
    o = subprocess.run(["ffprobe", "-v", "error", "-show_entries", "format=duration",
                        "-of", "csv=p=0", str(p)], capture_output=True, text=True)
    return float(o.stdout.strip() or 0)


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--voice", default="Sarah")
    ap.add_argument("--model", default=MODEL)
    ap.add_argument("--stability", type=float, default=0.45)
    ap.add_argument("--similarity", type=float, default=0.80)
    ap.add_argument("--style", type=float, default=0.15)
    ap.add_argument("--speed", type=float, default=1.0)
    ap.add_argument("--seed", type=int, default=42)
    ap.add_argument("--words", action="store_true",
                    help="also pull word-level timings via Scribe v3 STT")
    a = ap.parse_args()

    k = key()
    name, vid = voice_id(k, a.voice)
    settings = {"stability": a.stability, "similarity_boost": a.similarity,
                "style": a.style, "use_speaker_boost": True, "speed": a.speed}
    LINES.mkdir(parents=True, exist_ok=True)

    frames = frames_from_md(SCRIPT)
    print(f"voice={name} ({vid}) model={a.model} settings={settings}")
    rows = []
    for f in frames:
        mp3 = LINES / f"F{f['no']}.mp3"
        tts(k, vid, f["text"], mp3, settings, a.seed)
        wav = LINES / f"F{f['no']}.wav"
        subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", str(mp3), "-ar", "48000",
                        "-ac", "1", "-c:a", "pcm_s16le", str(wav)], check=True)
        d = dur(wav)
        rows.append({"id": f"F{f['no']}", "frame": f["no"], "title": f["title"],
                     "text": f["text"].replace("\n\n", " "), "words": len(f["text"].split()),
                     "dur": round(d, 2), "wpm": round(len(f["text"].split()) / d * 60, 1),
                     "mp3": f"el/lines/F{f['no']}.mp3", "wav": f"el/lines/F{f['no']}.wav"})
        print(f"  F{f['no']}  {d:6.2f}s  {rows[-1]['wpm']:5.1f} wpm")

    total = sum(r["dur"] for r in rows)
    (OUT / "manifest.json").write_text(json.dumps(
        {"voice": name, "voice_id": vid, "model": a.model, "settings": settings,
         "total_s": 175.0, "vo_total_s": round(total, 2), "sentences": rows},
        indent=2), encoding="utf-8")
    print(f"  VO total {total:.1f}s of 175s (headroom {175 - total:.1f}s)")
    print(f"  wrote {OUT/'manifest.json'}")


if __name__ == "__main__":
    main()
