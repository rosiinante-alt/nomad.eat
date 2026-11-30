#!/usr/bin/env python3
"""Render the launch-film VO (docs/SCRIPT_LAUNCH_2026.md) with ElevenLabs.

Same voice + settings as the hackathon demo (Eric, multilingual v2), but the
launch film speaks slower and lets each period breathe. Writes one mp3/wav per
beat plus the app's own Spanish/Japanese/French order lines, and a manifest
with measured durations so the picture can be timed to the voice.

  export ELEVENLABS_API_KEY=sk_...
  python3 vo/el_launch.py --voice Eric
"""
from __future__ import annotations

import argparse
import json
import re
import subprocess
import sys
from pathlib import Path

sys.path.insert(0, str(Path(__file__).resolve().parent))
from el_render import api, dur, speakable, tts  # noqa: E402

HERE = Path(__file__).resolve().parent
PROJECT = HERE.parents[2]
SCRIPT = PROJECT / "docs" / "SCRIPT_LAUNCH_2026.md"
OUT = HERE / "launch"
LINES = OUT / "lines"

MODEL = "eleven_multilingual_v2"
VOICE = "cjVigY5qzO86Huf0OWal"  # Eric — smooth, trustworthy

# The app's own order strings (docs/SCRIPT_LAUNCH_2026.md, "three phone lines").
ORDERS = {
    "ES": "Perdone, ¿podemos pedir? Dos paellas, por favor. Soy alérgico a: cacahuetes. Eso es todo, gracias.",
    "JA": "すみません、注文をお願いします。ラーメンを二つください。ピーナッツのアレルギーがあります。以上でお願いします。",
    "FR": "Pardon, nous aimerions commander. Deux croque-monsieur, s'il vous plaît. Je suis allergique à: arachides. C'est tout, merci.",
}


def beats() -> dict[str, str]:
    secs = re.split(r"\n### ", SCRIPT.read_text(encoding="utf-8"))
    out: dict[str, str] = {}
    for s in secs[1:]:
        head, rest = s.split("\n", 1)
        key = head.split("\u00b7")[0].strip()
        body = " ".join(
            l.lstrip(">").strip() for l in rest.splitlines() if l.strip().startswith(">")
        )
        body = re.sub(r"\s+", " ", body).strip()
        if body:
            out[key] = body
    return out


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--voice", default=VOICE)
    ap.add_argument("--stability", type=float, default=0.45)
    ap.add_argument("--similarity", type=float, default=0.80)
    ap.add_argument("--style", type=float, default=0.12)
    ap.add_argument("--speed", type=float, default=1.0)
    ap.add_argument("--only", default="", help="comma separated beat ids to (re)render")
    a = ap.parse_args()

    k = open("/Users/rosinante/.t3/userdata/secrets/files/b1ddbc76859700cd1a8ff0f743b6e311").read().strip().splitlines()[0]
    settings = {"stability": a.stability, "similarity_boost": a.similarity,
                "style": a.style, "use_speaker_boost": True, "speed": a.speed}
    LINES.mkdir(parents=True, exist_ok=True)

    only = {x.strip() for x in a.only.split(",") if x.strip()}
    rows = []
    for bid, text in beats().items():
        if only and bid not in only:
            continue
        say = speakable(text)
        mp3 = LINES / f"{bid}.mp3"
        tts(k, a.voice, say, mp3, settings, 42)
        wav = LINES / f"{bid}.wav"
        subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", str(mp3), "-ar", "48000",
                        "-ac", "1", str(wav)], check=True)
        rows.append({"id": bid, "chars": len(say), "seconds": round(dur(wav), 3), "text": say})
        print(f"{bid} {len(say):5d} ch  {dur(wav):7.2f} s  {say[:48]}...")

    for lang, text in ORDERS.items():
        if only and lang not in only:
            continue
        mp3 = LINES / f"order-{lang}.mp3"
        tts(k, a.voice, text, mp3, {**settings, "style": 0.0}, 42)
        wav = LINES / f"order-{lang}.wav"
        subprocess.run(["ffmpeg", "-y", "-v", "error", "-i", str(mp3), "-ar", "48000",
                        "-ac", "1", str(wav)], check=True)
        rows.append({"id": f"order-{lang}", "chars": len(text),
                     "seconds": round(dur(wav), 3), "text": text})
        print(f"order-{lang} {len(text):5d} ch  {dur(wav):7.2f} s")

    man = OUT / "manifest.json"
    old = json.loads(man.read_text()) if man.exists() else []
    keep = [r for r in old if r["id"] not in {x["id"] for x in rows}]
    man.write_text(json.dumps(keep + rows, ensure_ascii=False, indent=1))
    total = sum(r["chars"] for r in rows)
    print(f"rendered {len(rows)} clips, {total} chars")


if __name__ == "__main__":
    main()
