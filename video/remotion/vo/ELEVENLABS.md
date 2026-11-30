# nomad.eat — VO via ElevenLabs

The 2:55 demo VO, rendered through the ElevenLabs API. Nothing in the Remotion
build depends on this — it is a standalone renderer plus rendered assets.

## What was rendered

| | |
|---|---|
| Voice | **Eric** — "Smooth, Trustworthy" (`cjVigY5qzO86Huf0OWal`) |
| Model | `eleven_multilingual_v2` |
| Stability | 0.45 |
| Similarity boost | 0.80 |
| Style | 0.15 |
| Speaker boost | on |
| Speed | 1.0 |
| Seed | 42 (reproducible-ish; ±1% run-to-run variance) |
| Output | `mp3_44100_128`, plus a 48k mono wav |

**Why Eric**: your pick from the audition set — male, American, "smooth,
trustworthy". Eric's full-script read measures **131.2s**, which leaves
**43.8s** of headroom in the 2:55 cut. Eric is a premade voice, so it works on
the free tier; library voices like Hope/Siren/Mark return `402
paid_plan_required`.

The previous render used **Sarah** — "Mature, Reassuring, Confident"
(`EXAVITQu4vr4xnSDxMaL`, 136.6s total). It is kept intact in `vo/el-sarah/`;
copy its contents back over `vo/el/` to switch back without spending quota.

## Files

```
vo/el/lines/F1.mp3 … F7.mp3     rendered VO, one file per script frame
vo/el/lines/F1.wav … F7.wav     48k mono, for the NLE
vo/el/mix.wav                   full 175s VO track, -16 LUFS, -1.5 dBTP
vo/el/manifest.json             measured durations + in-point plan
vo/el/words.json                word-level timings (karaoke captions)
vo/el/words/F1.json … F7.json   per-frame word timings
vo/el/audition.html             voice comparison page (open it, click play)
vo/el-sarah/                    previous Sarah render, kept intact
```

## Re-render with a different voice

```bash
export ELEVENLABS_API_KEY=sk_...
cd video/remotion
python3 vo/el_render.py --voice Adam      # or Eric, Daniel, Bella, Sarah…
python3 vo/el_render.py --voice Sarah --speed 1.05   # brisker
```

The script reads `docs/SCRIPT_FRESH_2026.md` (single source of truth) and
applies the pronunciation overrides in `PRONOUNCE`: `PREFER_ON_DEVICE` →
"prefer on device", `nomad.eat` → "nomad dot eat", hyphenated compounds
unhyphenated, em dashes → commas, `Firebase AI Logic` → "Firebase A I Logic".
The burned captions keep the original wording.

## Voice candidates, measured on the same Frame 4 excerpt

| Voice | Profile | Length | wpm |
|---|---|---|---|
| **Eric** (rendered) | Smooth, Trustworthy | 24.2s | 139 |
| Sarah | Mature, Reassuring, Confident | 23.3s | 144 |
| Adam | Dominant, Firm | 25.1s | 134 |
| Bella | Professional, Bright, Warm | 25.4s | 132 |
| Daniel | Steady Broadcaster | 27.0s | 124 |

The library voices (Hope, Siren, Mark, Nichalia Schwartz) return
`402 paid_plan_required` on the free tier — premade voices only until you
upgrade. `can_use_instant_voice_cloning` is also false on free, so cloning
your own voice needs Starter or above.

## Measured timeline (Eric, speed 1.0)

| Frame | VO in | Length | wpm | Frame ends | Silent gap after |
|---|---|---|---|---|---|
| F1 the problem | 0.0s | 13.89s | 156 | 0:14 | 2.6s |
| F2 the revolution | 16.5s | 15.33s | 168 | 0:32 | 2.7s |
| F3 any language | 34.5s | 13.37s | 148 | 0:48 | 2.6s |
| F4 the AI layer | 50.5s | 24.20s | 139 | 1:15 | 2.8s |
| F5 your voice is your visa | 77.5s | 18.53s | 159 | 1:36 | 3.0s |
| F6 the secret is one line | 99.0s | 22.34s | 153 | 2:01 | 2.7s |
| F7 the impact | 124.0s | 23.59s | 145 | 2:28 | 27.4s to the end card |

Total VO **131.2s** of the 175s cut → **43.8s** of VO-free screen time for the
app footage and transitions.

**Frame 1 still does not fit an 8-second slot.** Its 36 words need ~14s at a
natural pace — the script's `0:00–0:08` window was optimistic. The table above
is the layout that actually fits.

## Cutting over to the Remotion build

`scripts/build.mjs` reads `vo/manifest.json` (`{sentences:[{id,at,dur,text,file}]}`)
and caches `vo/mix.wav`; `caps.mjs` renders one caption PNG per sentence from
the same manifest. To switch the build from the old `say` voice to this one:

```bash
cd video/remotion
cp vo/manifest.json vo/manifest.say.json && cp vo/mix.wav vo/mix.say.wav   # keep the old one
cp vo/el/manifest.json vo/manifest.json
cp vo/el/mix.wav vo/mix.wav
node caps.mjs                 # re-render caption stills for the new sentence ids
node scripts/build.mjs        # rebuild out/nomad-eat-demo.mp4
```

`scripts/edl.json` is still timed to the *old* script's in-points, so the
visuals need re-timing to the table above before the cut reads correctly.

## Quota

Free tier is 10,000 characters/month; a full 7-frame render costs ~1,950.
After the two Sarah renders, the audition set, the Eric render and the STT
pronunciation passes, the counter sits at ~7,900 of 10,000 — enough for one
more full re-render before the monthly reset
(`next_character_count_reset_unix` in `GET /v1/user/subscription`).
