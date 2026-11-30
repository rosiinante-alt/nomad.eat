# Brand Identity — from "Nomayd" to a name that sticks

Working doc. Domain availability checked via DNS (NS records) on 2026-11-27 —
treat as a signal, confirm at a registrar before committing.

## 0. The core insight

"Nomayd" fails because the phonetic respelling looks like a typo, not a brand.
The fix isn't another respelling — it's making the two halves of the word
**mean something**:

> **nom** + **ad** → "ad" is noise (advertisement). That's why Nom'ad feels
> 90% there: the apostrophe is doing work the word itself can't.
>
> **nom** + **eat** → both munching words appear, literally, inside
> `nomad.eat`: n-**nom**-ad-**eat**. The brand spells "eat" twice.
> That's the one.

**Recommendation: brand = `nomad.eat`** (always lowercase with the dot), with
`NOM'AD` as the fallback wordmark treatment if you hate the dot.

## 1. Name candidates + SEO verdict

### Final identity decision

The final mark is the **gold n/fork monogram on pine**. It is now the primary
app identity and the source of every icon surface in the repo.

One vector is the single source of truth: `assets/brand/nomad-eat-icon.svg`
(pine `#1E3B2A` ground, gold `#C9A15E` mark). Everything else is generated
from it:

| Surface | File |
|---|---|
| Master vector | `assets/brand/nomad-eat-icon.svg` |
| Mark only (no ground) | `assets/brand/nomad-eat-monogram.svg` |
| Textured artwork | `assets/brand/nomad-eat-monogram-final.png` |
| README badge | `assets/icon.svg` |
| Android adaptive foreground / round / monochrome | `app/src/main/res/drawable/ic_launcher_foreground*.xml`, `ic_launcher_monochrome.xml` |
| Android adaptive shells | `app/src/main/res/mipmap-anydpi-v26/ic_launcher*.xml`, `mipmap-anydpi-v33/ic_launcher*.xml` |
| Android legacy PNGs | `app/src/main/res/mipmap-*/ic_launcher*.png` |
| Web favicon + PWA | `lovable-ui/public/favicon.ico`, `lovable-ui/public/icon*.png`, `lovable-ui/public/icon.svg` |
| Play Store listing | `assets/brand/nomad-eat-play-icon-512.png` |

The crossed fork/knife compass remains an exploratory/secondary mark only and
should not replace the final monogram.

| Name | Word math | SEO / search-ownability | Domain check |
|---|---|---|---|
| **nomad.eat** | nom + ad + **eat**, on a real Google-run TLD | Unique token; you rank #1 day one; domain itself contains exact "nomad" | ✅ `nomad.eat` shows no NS records — likely registrable right now |
| **Nomadish** | nomad + **dish** (+ echo of "nourish") | Coined, ownable; `nomadish.com` is parked on Afternic (likely for sale); `.io` and `.eat` free | ✅ nomadish.io, nomadish.eat, getnomadish.com all unregistered |
| **Nom'ad** | apostrophe = the mark | Looks great, types badly. Nobody searches "nom'ad"; apostrophes die in URLs, package IDs, handles | — (use only as logo stylization of "nomad") |
| **Nomadd** | doubled d, same sound | One-token respelling that survives search; feels 2014-startup | nomadd.com taken; ✅ nomadd.app free |
| **MenuNomad / NomadEats** | descriptive compound | Good ASO juice ("menu" + "nomad"), but two common words = forever mixing in someone else's results | ✅ menunomad.com free; nomadeats.com parked |
| **Wanderbite** | wander + bite (same trick, no "nomad") | Fully ownable, but drops "nom" entirely | wanderbite.com taken |

Never try to rank for "nomad" alone: you'd fight Nomad (fintech, nomad.com),
Nomad Scanning, Nomad Maps, and a million "digital nomad" blogs. You win
**your brand token** + long-tail intent: "offline menu translator",
"scan a menu and order food", "menu translation app".

## 2. Logo system

Two assets, always:
- **Symbol** (app icon, favicon, 64px-safe): one glyph, one idea.
- **Wordmark** (site header, store listing): `nomad.eat` or `NOM'AD`.

### Concept A — "The Bitten Pin" (lead app-icon candidate)
A map location pin whose round head has one bite taken out of it; the pin's
center dot is a plate (concentric ring). Travel + munching in one silhouette.
Scales to 16px. → taster: `docs/brand/bite-pin.svg`

### Concept B — "The plate dot" (lead wordmark idea, for nomad.eat)
The `.` between nomad and eat is drawn as a plate seen from above: solid disc
+ thin well ring. `nomad` in ink navy, `eat` in chili red — the color change
is what gives both halves equal weight without an apostrophe.
→ taster: `docs/brand/nomadeat-wordmark.svg`

### Concept C — "Compass Cutlery"
A compass rose where the north needle is a fork and the south needle is a
knife. Reads instantly at small sizes, works as an embossed badge / sticker.

### Concept D — "Nom'ad apostrophe" (if you go the Nom'ad route)
The apostrophe replaced by a tiny map pin pointing down into the baseline
(or two fork tines). `NOM` bold red, `AD` lighter navy — hidden-word reveal.

### Palette — LOCKED 2026-11-27 (editorial billbook, see docs/ONBOARDING.md)

| Token | Hex | Job |
|---|---|---|
| Espresso | `#2A1B17` | App chrome, dark surfaces, the table wood |
| Cream Paper | `#FBF5E9` | Every "page" — menus, cards, journal |
| Gold | `#C9A15E` | Foil: hairlines, kickers, seal, the plate-dot. **Decorative + large type only** |
| Pine Green | `#1E3B2A` | The order moment, primary CTA pills, wordmark ink. Also = "on-device ✓" |
| Washed Ink | `#9A948A` | Muted metadata ("Opened 5 min ago") |

Semantic rule: **Pine = the brand's field color** — wordmark ink, app-icon
ground, the order screen, primary CTAs. **Gold = the linework/foil on top of
it.** **Espresso = the table** (app chrome, frames), never the brand's
ground. Chili/terracotta direction and the geometric-grotesk type direction
from v1 are retired — the identity is a serif print menu, not tech.

Contrast audit: Gold `#C9A15E` on Cream `#FBF5E9` ≈ **2.3:1 → fails WCAG AA
even at large text**. Never set body or button copy in gold on cream. Safe
pairs: Pine/E ✔, Espresso/E ✔, Cream-on-Pine ✔, Cream-on-Espresso ✔.
Gold on Cream is legal only as hairlines, ornaments, stats ≥24px decorative.

Type system (matches current screens):
- **Wordmark / display**: Playfair Display Italic (the editorial `nomad.eat` lockup)
- **Kickers** (`LE CARNET`, `LE JOURNAL`): tracked caps, ~+140 letter-spacing, sans or small-caps serif
- **UI body**: Inter/Geist (the "Skip to Menus", chips, metadata)
- **Journal numerals**: old-style / text figures (the "01:17", 9/179/5) — keep, it's a signature

## 3. Gemini image prompts (Nano Banana / Imagen)

Rules of thumb: generate **symbols only** (image models mangle lettering —
draw the wordmark in a vector tool or Figma); 2 colors max; say "no gradients,
no shadows, no text"; run each prompt 4× and mix parts.

**P1 — Bitten pin (app icon)**
> Minimalist flat vector app icon: a map location pin, and the round head of
> the pin has one bite taken out of it like a cookie. The pin's center hole is
> a simple dinner plate ring seen from above. Exactly two colors: terracotta
> red #E4572E and cream #FAF3E6, on a plain background. Geometric, thick
> shapes, generous negative space, no gradients, no shadows, no text.

**P2 — Compass cutlery (symbol)**
> Flat vector logo symbol: a compass rose inside a thin circle, where the
> north-pointing needle is a fork and the opposite needle is a knife, crossed
> at the center. Two colors only: deep navy and chili red. Clean geometric
> line logo, uniform stroke weight, no gradients, no text, white background.

**P3 — Plate contours (symbol, my favorite for subtlety)**
> Flat vector logo mark: a dinner plate seen straight from above, but the rim
> rings are drawn as topographic contour lines of a hiking map, and a fork
> lies across the plate like a compass needle. Minimal, two colors, cream
> background, cartographic feel, no gradients, no text.

**P4 — Mountain fork (symbol)**
> Flat vector logo: a map location pin whose interior silhouette is a mountain
> range, and the mountain's peaks are actually the tines of a fork. Single
> color chili red on cream. Bold geometric shapes, app-icon friendly, no text.

**P5 — Steam route (symbol)**
> Flat vector logo: a bowl seen from the side with three wisps of steam
> rising, and the steam wisps curve into the shape of a dashed travel route
> ending in a tiny pin. Two colors, minimal line style, no gradients, no text.

**P6 — Wordmark (reference only, expect mangled letters)**
> Logo wordmark of the six characters "nomad.eat" all lowercase, bold
> geometric sans-serif. The first five letters in deep navy, a small round
> plate-like dot, then the last three letters in chili red. Flat, white
> background, no other elements. — *Use as mood reference; rebuild the text
> as real vector type.*

**P7 — Nom'ad wordmark (reference)**
> Logo wordmark "NOM'AD": the letters NOM in bold terracotta, then an
> apostrophe shaped like a small upside-down map pin, then AD in lighter
> navy. Geometric sans, flat vector, white background.

**P8 — Mascot (optional, social sticker)**
> Minimal flat logo mascot: a smiling fork wearing a tiny travel backpack
> and a passport holder, two colors, chunky geometric shapes, sticker style,
> thick outline, white background, no text.

Variation harness for Gemini: *"Same concept, but simpler / rounder / one
color / optimized to read at 64px / swap which half is red."*

## 3b. Gemini prompts v2 — matched to the LOCKED palette (use these now)

The v1 prompts above were geometric/flat-vector; the identity is now a **serif
print menu with gold foil**. Re-prompt with this house style:

Shared suffix for all: *"Style: elegant letterpress restaurant-menu design,
thin gold foil line work, flat colors only, no gradients, no 3D, no drop
shadows, generous margins, print-craft feel."*

**L1 — The seal (app icon / emboss)**
> Minimal logo emblem: a fine gold (#C9A15E) line-art circle like a wax seal
> on dark espresso brown (#2A1B17) textured paper. Inside the seal, a dinner
> plate seen from above drawn as two concentric rings, with a slim fork
> standing across the plate like a compass needle. Tiny gold stars or wheat
> sprigs around the inner border. + [suffix]

**L2 — Bitten plate pin (symbol, letterpress)**
> Line-art logo mark in gold (#C9A15E) on cream paper (#FBF5E9): a map
> location pin whose circular head is a dinner plate, with one bite taken out
> of the plate's edge. Thin elegant strokes, engraved texture, + [suffix]

**L3 — Plate contours = topographic map**
> Logo mark: a top-down dinner plate where the rim rings double as
> topographic contour lines of a hiking map, a fork laid diagonally across
> the plate like a map legend symbol. Gold (#C9A15E) hairlines on cream
> (#FBF5E9), + [suffix]

**L4 — Wordmark mood ref (rebuild text in vector)**
> Wordmark logo reading "nomad.eat" in an elegant high-contrast serif italic
> (Playfair Display style), deep pine green (#1E3B2A), the period replaced by
> a tiny gold plate ring, a thin gold rule beneath the word. On cream paper
> (#FBF5E9). Letterpress feel, + [suffix]

**L5 — Order-screen spot illustration**
> Small spot illustration for a travel app screen: a vintage passport stamp
> rectangle with the words OFFLINE INSIDE, gold ink on cream, slightly
> tilted, distressed letterpress texture, + [suffix]

**L6 — Journal doodles**
> A set of six tiny line-art icons in gold on transparent: fork and knife
> crossed, a folded paper menu, an airplane, a speech bubble with sound
> waves, a passport stamp, a plate with a bite taken out. Engraved
> letterpress style, uniform thin strokes, + [suffix]

Tasters I drew (real vectors, not AI): `docs/brand/icon-plate-fork.svg`,
`docs/brand/wordmark-serif.svg`. Use them as the reference image *input* to
Gemini (Nano Banana accepts image + prompt) so it keeps your exact geometry.

## 3c. v2.1 — Pine-ground edition (the icon rule, post-review)

Correction to L1: espresso was my error — **the brand's ground is pine, not
espresso**. Espresso is the table (app chrome). All logo generations should
use these instead:

**P1 — Launcher icon / seal (primary)**
> Minimal luxury app icon: a solid deep pine green background (#1E3B2A) with
> subtle handmade paper texture. Centered, thin gold foil (#C9A15E) line
> art: a dinner plate seen from above drawn as three concentric rings, the
> middle rings doubling as topographic contour lines, and a slender cream
> (#FBF5E9) fork standing vertically across the plate like a compass needle.
> Perfectly centered, generous margins, flat letterpress style, no gradients,
> no text.
*Iteration commands:* "thinner strokes", "remove one ring", "fork fully gold
instead of cream", "optimize for 64px".

**P2 — Inverted (for espresso chrome / Play Store)**
> Same mark, inverted: pine-green line art on cream paper (#FBF5E9), fork in
> pine, rings in thin gold. + same suffix.

**P3 — One-color emboss (monochrome fallback, for merch/stamps)**
> Single-color version of the plate-and-fork seal: cream (#FBF5E9) line art
> on pine green (#1E3B2A), no gold, engraved stamp style. + same suffix.

**P4 — Wordmark ground check**
> "nomad.eat" wordmark, deep pine green high-contrast serif italic on cream
> paper, the period a small gold double-ring plate. + same suffix. *(Mood ref
> only; rebuild type in vector.)*

Color-pair matrix for any future asset: Pine+Gold ✔ primary · Pine+Cream ✔
one-color · Espresso+Gold ✔ secondary (chrome, store frames) · Cream+Pine ✔
paper mode · Cream+Gold ✘ contrast fail · Espresso+Pine ✘ two darks, mud.

## 3d. Foil render verdict (2026-11-27)

The pine-ground render (fork across plate-rings turned topographic) is the
**hero art**: cover, Play Store feature graphic, marketing. Keep it.
It is **not the launcher icon** — foil grain + ~20 hairline contours turn to
mush at 48–192px, and the outer ring breaches the adaptive-icon safe zone.
Generate a flat simplification for the icon with:

> Same mark, simplified for a tiny app icon: solid flat pine green (#1E3B2A)
> background, no texture. Two thin gold (#C9A15E) rim rings, and between them
> only 5 short wavy contour arcs — uniform 2px strokes, no crossing lines.
> The fork is a solid cream silhouette, centered, handle ending clear of the
> inner ring. The whole mark fits inside the central 60% of the square, with
> wide pine margins. Flat vector, no metallic texture, no gradients, no text.

Check against `docs/brand/icon-plate-fork-pine.svg`: if the AI result reads
cleanly at 64px, promote it; otherwise hand-vector the flat version and keep
foil for large sizes only.




## 4. SEO / ASO playbook (the anti-"nomad" strategy)

1. **One canonical token everywhere**: `nomad.eat` — domain, Play & App Store
   title, socials, package ID. Never mix Nomayd/Nom'ad/nomad on the same asset.
2. **Store listings**: title `nomad.eat — Menu Translator`, subtitle carries
   the winnable head terms: "Offline AI · order food abroad". You can't own
   "nomad"; you *can* own "offline menu translator".
3. **Website**: single page, `<title>nomad.eat — order any menu, anywhere,
   offline</title>`, JSON-LD `SoftwareApplication` with the exact brand name,
   an FAQ block targeting "how to order food in a language I don't speak".
4. **Reverse-domain identity**: applicationId becomes `eat.nomad` (valid and
   cute) or `dev.nomadeat`. Code rename is cheap now, painful post-release.
5. **Handle grab**: @nomadeat / @nomad_dot_eat on the usual platforms, today.
6. **Trademark sanity check**: "Nomad" is crowded in classes 9/42 (fintech,
   maps). A composite mark (`nomad.eat`, Nomadish) is far safer — but do a
   USPTO/EUIPO search before printing stickers.

## 5. Rename mechanics (when you pick)

- `applicationId` in `app/build.gradle.kts` is now `eat.nomad`; the Kotlin
  namespace remains `eat.nomad.app` so source packages do not need to move.
  Register `eat.nomad` as the Android app in Firebase and download a matching
  `google-services.json` before using cloud AI.
- `docs/`, README title + `assets/icon.svg` swap
- Firebase project display name (the project ID can stay if you prefer)
