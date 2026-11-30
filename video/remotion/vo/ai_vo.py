#!/usr/bin/env python3
"""AI VO for the nomad.eat 2:55 cut — free neural voices, no API key.

Synthesises the narration in docs/SCRIPT_FRESH_2026.md with Edge TTS (the
Microsoft Edge read-aloud voices) and lays it out on a 175s / 2:55 timeline.

Subcommands
  voices    list every available voice
  audition  render a short sample per shortlisted voice + an HTML browser
  build     render the full VO track (per-line wavs + vo_track.wav + captions)

Why Edge TTS: the voices are Microsoft's production neural TTS, they are free
and unauthenticated, and edge-tts drives them straight from the CLI. Only the
text you already wrote leaves the machine.
"""
from __future__ import annotations

import argparse
import asyncio
import html
import json
import re
import shutil
import subprocess
import sys
from pathlib import Path

import edge_tts

HERE = Path(__file__).resolve().parent          # video/remotion/vo
REMOTION = HERE.parent                         # video/remotion
PROJECT = REMOTION.parents[1]                  # project root
SCRIPT = PROJECT / "docs" / "SCRIPT_FRESH_2026.md"
AI_DIR = HERE / "ai"                           # per-line wavs
AUD_DIR = HERE / "audition"                    # voice samples
AUD_HTML = HERE / "audition.html"
TRACK = PROJECT / "video" / "vo_track.wav"     # the deliverable track
TOTAL_S = 175.0                                # 2:55 hard cut
WPM = 150.0                                    # conversational pace
SR = 48000

SHORTLIST = [
    "en-US-AvaMultilingualNeural",
    "en-US-AriaNeural",
    "en-US-JennyNeural",
    "en-US-EmmaMultilingualNeural",
    "en-US-MichelleNeural",
    "en-US-SaraNeural",
    "en-US-AnaNeural",
    "en-US-AndrewMultilingualNeural",
    "en-US-GuyNeural",
    "en-US-BrianMultilingualNeural",
    "en-US-ChristopherNeural",
    "en-US-RogerNeural",
    "en-US-EricNeural",
    "en-GB-SoniaNeural",
    "en-GB-RyanNeural",
    "en-GB-ThomasNeural",
    "en-IE-EmilyNeural",
    "en-AU-WilliamNeural",
]

# Words that must not be spelled out letter-by-letter.
PRONOUNCE = {
    "PREFER_ON_DEVICE": "prefer on device",
    "nomad.eat": "nomad dot eat",
    "one-point-four": "one point four",
    "two-hundred-dollar": "two hundred dollar",
    "WiFi": "Wi-Fi",
    "ML Kit": "ML Kit",
    "Firebase AI Logic": "Firebase A I Logic",
    "App Check": "App Check",
    "Gemini Nano": "Gemini Nano",
}

# --------------------------------------------------------------------------- #
# script parsing
# --------------------------------------------------------------------------- #
FRAME_RE = re.compile(
    r"\*\*\[(\d+):(\d+)[\u2013\u2014-](\d+):(\d+)\]\s*FRAME\s*(\d+):\s*(.+?)\*\*"
)
PAUSE_RE = re.compile(r"^\*\[(.+)\]\*$")


def clean(text: str) -> str:
    """Strip markdown emphasis and normalise spacing."""
    t = text.replace("*", "")
    t = re.sub(r"\s+", " ", t).strip()
    return t


def speakable(text: str) -> str:
    """Text as it should be spoken (pronunciation overrides applied)."""
    t = clean(text)
    for k, v in PRONOUNCE.items():
        t = re.sub(re.escape(k), v, t, flags=re.IGNORECASE)
    return t


def parse_script(path: Path) -> list[dict]:
    """Parse SCRIPT_FRESH_2026.md into frames of blocks.

    Block kinds: {"kind": "line", "text": str} | {"kind": "pause", "dur": float}
    Paragraph breaks (a blank ">") become a short 0.35s gap.
    """
    frames: list[dict] = []
    cur: dict | None = None
    for raw in path.read_text(encoding="utf-8").splitlines():
        m = FRAME_RE.search(raw)
        if m:
            cur = {
                "no": int(m.group(5)),
                "title": m.group(6).strip(),
                "start": int(m.group(1)) * 60 + int(m.group(2)),
                "end": int(m.group(3)) * 60 + int(m.group(4)),
                "blocks": [],
            }
            frames.append(cur)
            continue
        if cur is None:
            continue
        line = raw.strip()
        if not line:
            continue
        if line.startswith(">"):
            body = line[1:].strip()
            if body:
                cur["blocks"].append({"kind": "line", "text": clean(body)})
            else:
                cur["blocks"].append({"kind": "pause", "dur": 0.35, "src": "para"})
            continue
        pm = PAUSE_RE.match(line)
        if pm:
            body = pm.group(1)
            dm = re.search(r"(\d+(?:\.\d+)?)\s*s", body)
            if dm:
                dur = float(dm.group(1))
                if "silence" in body.lower():
                    dur = max(dur, 0.5)
                cur["blocks"].append({"kind": "pause", "dur": dur, "src": body})
    return frames


# --------------------------------------------------------------------------- #
# tts + ffmpeg helpers
# --------------------------------------------------------------------------- #
def run(cmd: list[str]) -> str:
    p = subprocess.run(cmd, capture_output=True, text=True)
    if p.returncode != 0:
        raise RuntimeError(f"{cmd[0]} failed: {p.stderr.strip()[-500:]}")
    return p.stdout


def probe(path: Path) -> float:
    return float(run([
        "ffprobe", "-v", "error", "-show_entries", "format=duration",
        "-of", "csv=p=0", str(path),
    ]).strip())


def to_wav(mp3: Path, wav: Path) -> None:
    run([
        "ffmpeg", "-y", "-v", "error", "-i", str(mp3),
        "-ar", str(SR), "-ac", "1", "-c:a", "pcm_s16le", str(wav),
    ])


async def synth(text: str, voice: str, rate: str, pitch: str, out_mp3: Path) -> None:
    comm = edge_tts.Communicate(
        text, voice, rate=rate, volume="+0%", pitch=pitch
    )
    await comm.save(str(out_mp3))


async def synth_line(
    text: str, voice: str, rate: str, pitch: str, out_wav: Path, workdir: Path
) -> float:
    """Synth one line to 48k mono wav; auto-nudge the rate if it runs long.

    Short punchy lines are left alone (slowing them reads as a robot); long
    lines get sped up so the 175s budget holds.
    """
    out_wav.parent.mkdir(parents=True, exist_ok=True)
    mp3 = workdir / (out_wav.stem + ".mp3")
    target = len(re.findall(r"[A-Za-z0-9']+", speakable(text))) / WPM * 60.0
    cur_rate = rate
    for _ in range(5):
        await synth(speakable(text), voice, cur_rate, pitch, mp3)
        to_wav(mp3, out_wav)
        dur = probe(out_wav)
        if dur <= target * 1.06 or target < 3.0:
            return dur
        pct = int(cur_rate.strip("%+") or 0) + 6
        cur_rate = f"+{pct}%"
    return dur


# --------------------------------------------------------------------------- #
# audition
# --------------------------------------------------------------------------- #
AUDITION_TEXT = (
    "Point your camera at any menu. The app reads it. Understands it. "
    "And speaks your order aloud, in the local language, without touching the internet. "
    "See that badge? On-device. That's not a promise. That's a proof."
)


async def cmd_audition(args) -> None:
    AUD_DIR.mkdir(parents=True, exist_ok=True)
    voices = await edge_tts.list_voices()
    by_name = {v["ShortName"]: v for v in voices}
    picks = [v for v in SHORTLIST if v in by_name]
    if args.voice:
        picks = [v for v in picks if v in args.voice]
    if not picks:
        print("no matching voices", file=sys.stderr)
        sys.exit(1)

    work = AUD_DIR / "_tmp"
    work.mkdir(exist_ok=True)
    rows = []
    for name in picks:
        mp3 = AUD_DIR / f"{name}.mp3"
        await synth(AUDITION_TEXT, name, args.rate, args.pitch, mp3)
        meta = by_name[name]
        rows.append({
            "name": name,
            "gender": meta.get("Gender", ""),
            "styles": meta.get("VoiceTag", {}).get("VoiceStyleTags", ""),
            "file": f"audition/{name}.mp3",
            "dur": round(probe(mp3), 2),
        })
        print(f"  {name:36s} {rows[-1]['dur']:5.2f}s  {rows[-1]['styles']}")
    shutil.rmtree(work, ignore_errors=True)

    AUD_HTML.write_text(audition_html(rows), encoding="utf-8")
    print(f"\n  wrote {AUD_HTML}")
    print(f"  open:  open {AUD_HTML}")
    print(f"  pick a voice, then:  .venv-tts/bin/python vo/ai_vo.py build --voice <name>")


def audition_html(rows: list[dict]) -> str:
    cards = []
    for r in rows:
        cards.append(f"""
    <tr>
      <td class="v"><b>{html.escape(r['name'])}</b><br><span class="g">{html.escape(r['gender'])}</span></td>
      <td class="t">{html.escape(r['styles'])}</td>
      <td><audio controls preload="none" src="{html.escape(r['file'])}"></audio></td>
    </tr>""")
    return f"""<!doctype html>
<html lang="en"><head><meta charset="utf-8">
<title>nomad.eat — free AI VO audition</title>
<style>
  :root {{ color-scheme: dark; }}
  body {{ background:#0E1A14; color:#E8F0EA; font:15px/1.5 -apple-system,BlinkMacSystemFont,"Segoe UI",sans-serif; margin:0; padding:32px 40px; }}
  h1 {{ font-size:22px; margin:0 0 4px; letter-spacing:-.02em; }}
  p.sub {{ color:#8FA79A; margin:0 0 24px; font-size:14px; }}
  table {{ border-collapse:collapse; width:100%; max-width:1000px; }}
  td, th {{ border-bottom:1px solid #1E3B2A; padding:10px 12px; text-align:left; vertical-align:middle; }}
  th {{ color:#8FA79A; font-weight:600; font-size:12px; text-transform:uppercase; letter-spacing:.08em; }}
  td.v {{ width:280px; }}
  td.t {{ color:#9DB3A6; font-size:13px; width:320px; }}
  .g {{ color:#6E8A7C; font-size:12px; }}
  audio {{ height:34px; }}
  code {{ background:#16281E; padding:2px 6px; border-radius:4px; color:#7FE0A8; }}
  .cmd {{ background:#16281E; border:1px solid #24463A; border-radius:8px; padding:14px 18px; max-width:1000px; margin:20px 0 0; font-size:13px; }}
</style></head><body>
<h1>nomad.eat — free AI VO audition</h1>
<p class="sub">Microsoft Edge neural voices via <code>edge-tts</code> — free, no API key, no signup.
Same excerpt for every voice so you can compare fairly. Click ▶ on each row.</p>
<table>
  <tr><th>Voice</th><th>Style</th><th>Sample</th></tr>
{''.join(cards)}
</table>
<div class="cmd">Once you pick one:<br>
<code>cd video/remotion &amp;&amp; .venv-tts/bin/python vo/ai_vo.py build --voice en-US-AvaMultilingualNeural</code><br>
(add <code>--rate +10%</code> to speed the read up, <code>--pitch -2Hz</code> to warm it down)</div>
</body></html>"""


# --------------------------------------------------------------------------- #
# build
# --------------------------------------------------------------------------- #
async def cmd_build(args) -> None:
    frames = parse_script(SCRIPT)
    if not frames:
        raise SystemExit(f"no frames parsed from {SCRIPT}")
    AI_DIR.mkdir(parents=True, exist_ok=True)
    work = AI_DIR / "_tmp"
    work.mkdir(exist_ok=True)

    print(f"script : {SCRIPT}")
    print(f"voice  : {args.voice}   rate={args.rate} pitch={args.pitch}")
    print("synthesising lines...")

    # 1. synthesise every line -------------------------------------------------
    lines: list[dict] = []
    for fr in frames:
        for bi, blk in enumerate(fr["blocks"]):
            if blk["kind"] != "line":
                continue
            lid = f"F{fr['no']}_{len([l for l in lines if l['frame'] == fr['no']]):02d}"
            wav = AI_DIR / f"{lid}.wav"
            dur = await synth_line(blk["text"], args.voice, args.rate, args.pitch, wav, work)
            lines.append({"id": lid, "frame": fr["no"], "text": blk["text"], "wav": wav, "dur": dur})
            blk["line"] = lines[-1]
            print(f"  {lid:8s} {dur:6.2f}s  {blk['text'][:64]}")

    # 2. required time per frame ----------------------------------------------
    req = []
    for fr in frames:
        t = 0.0
        for blk in fr["blocks"]:
            if blk["kind"] == "line":
                t += blk["line"]["dur"]
            else:
                t += blk["dur"]
        req.append(t)

    n = len(frames)
    rem = [0.0] * (n + 1)
    for i in range(n - 1, -1, -1):
        rem[i] = rem[i + 1] + req[i]

    # 3. frame boundaries: honour the script's cuts, borrow slack where needed
    b = [0.0] * n + [TOTAL_S]
    for i in range(n - 1):
        lo = b[i] + req[i]
        hi = TOTAL_S - rem[i + 1]
        nom = float(frames[i + 1]["start"])
        b[i + 1] = max(lo, min(nom, hi))

    # 4. place lines ------------------------------------------------------------
    for fr in frames:
        i = fr["no"] - 1
        t = b[i]
        for blk in fr["blocks"]:
            if blk["kind"] == "line":
                ln = next(l for l in lines if l["frame"] == fr["no"] and l["text"] == blk["text"])
                ln["at"] = t
                t += ln["dur"]
            else:
                t += blk["dur"]
        fr["vo_end"] = t

    last_end = max(l["at"] + l["dur"] for l in lines)
    if last_end > TOTAL_S + 0.01:
        raise SystemExit(f"VO overflows the 175s cut ({last_end:.1f}s) — raise --rate")

    print("\nframe layout")
    for i, fr in enumerate(frames):
        flag = "" if abs(fr["end"] - b[i + 1]) < 0.05 else f"  (script said {fr['end']}s)"
        print(f"  F{fr['no']} {fr['title'][:28]:30s} {b[i]:6.2f} -> {b[i+1]:6.2f}  vo={req[i]:5.2f}s{flag}")

    # 5. build the full track --------------------------------------------------
    print("\nmixing vo_track.wav ...")
    inputs: list[str] = []
    filters: list[str] = []
    for idx, ln in enumerate(lines):
        inputs += ["-i", str(ln["wav"])]
        ms = int(round(ln["at"] * 1000))
        filters.append(f"[{idx}:a]adelay={ms}|{ms}[d{idx}]")
    mix_in = "".join(f"[d{i}]" for i in range(len(lines)))
    filters.append(
        f"{mix_in}amix=inputs={len(lines)}:duration=longest:normalize=0,"
        f"apad,atrim=0:{TOTAL_S},loudnorm=I=-16:TP=-1.5:LRA=11[vout]"
    )
    TRACK.parent.mkdir(parents=True, exist_ok=True)
    run([
        "ffmpeg", "-y", "-v", "error", *inputs,
        "-filter_complex", ";".join(filters),
        "-map", "[vout]", "-ar", str(SR), "-ac", "1", "-c:a", "pcm_s16le", str(TRACK),
    ])
    print(f"  {TRACK}  {probe(TRACK):.2f}s  {TRACK.stat().st_size / 1e6:.1f} MB")

    # 6. per-frame clips (one wav per VO frame, matching the 7-frame GFX) ------
    fdir = AI_DIR / "frames"
    fdir.mkdir(exist_ok=True)
    for fr in frames:
        fl = [l for l in lines if l["frame"] == fr["no"]]
        if not fl:
            continue
        parts = []
        for ln in fl:
            parts += ["-i", str(ln["wav"])]
        fc = "".join(f"[{i}:a]" for i in range(len(fl))) + f"concat=n={len(fl)}:v=0:a=1[c]"
        out = fdir / f"frame{fr['no']}.wav"
        run(["ffmpeg", "-y", "-v", "error", *parts, "-filter_complex", fc, "-map", "[c]",
             "-ar", str(SR), "-ac", "1", "-c:a", "pcm_s16le", str(out)])
    print(f"  {fdir}/  ({len(frames)} frame clips)")

    # 7. manifest + captions ----------------------------------------------------
    man = {
        "voice": args.voice,
        "rate": args.rate,
        "pitch": args.pitch,
        "wpm": WPM,
        "total_s": TOTAL_S,
        "source": str(SCRIPT.relative_to(PROJECT)),
        "frames": [
            {"no": fr["no"], "title": fr["title"], "start": round(b[i], 3),
             "end": round(b[i + 1], 3), "vo_end": round(fr["vo_end"], 3)}
            for i, fr in enumerate(frames)
        ],
        "lines": [
            {"id": l["id"], "frame": l["frame"], "at": round(l["at"], 3),
             "dur": round(l["dur"], 3), "text": l["text"],
             "file": f"vo/ai/{l['wav'].name}"}
            for l in sorted(lines, key=lambda x: x["at"])
        ],
    }
    (AI_DIR / "manifest.json").write_text(json.dumps(man, indent=2), encoding="utf-8")

    def ts(s: float) -> str:
        return f"{int(s // 3600):02d}:{int(s % 3600 // 60):02d}:{int(s % 60):02d},{int(round((s % 1) * 1000)):03d}"

    srt = "\n\n".join(
        f"{i + 1}\n{ts(l['at'])} --> {ts(l['at'] + l['dur'])}\n{l['text']}"
        for i, l in enumerate(sorted(lines, key=lambda x: x["at"]))
    ) + "\n"
    (AI_DIR / "captions.srt").write_text(srt, encoding="utf-8")

    shutil.rmtree(work, ignore_errors=True)
    print(f"  {AI_DIR / 'manifest.json'}")
    print(f"  {AI_DIR / 'captions.srt'}")
    print(f"\nlast VO ends at {last_end:.2f}s of the 175s cut — {TOTAL_S - last_end:.2f}s of tail silence")


# __PART6__
