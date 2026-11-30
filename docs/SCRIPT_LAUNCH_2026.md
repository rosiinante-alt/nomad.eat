# nomad.eat — the launch film

**Format:** 1080×1920, 30 fps, 2:22 (142 s), English VO + the app's own Spanish/Japanese/French orders.
**Vibe:** a premium product unveiling — the app is the hero, the typography is quiet, the gold is
spent sparingly, and Firebase is named with confidence rather than explained twice.

**The rule for this cut:** the screen is the film. No talking head, no stock b-roll, no "let me
show you". The camera only ever moves when the product moves. Type appears, holds, and leaves.

---

## Logline

> The best travel technology disappears. No menus to squint at. No phrases to rehearse.
> No connection required. nomad.eat — read any menu, order out loud, anywhere.

---

## The eight frames

Slots are fixed and deliberately longer than the read. Silence is part of the design:
the film has ~142 s of picture and ~125 s of voice, so every line lands in air.

### F1 · THE TABLE — 0:00–0:20

> There are one point four billion border crossings every year. Almost all of them end the same way.
> A table. A menu. And a language you can't read.

*Picture:* black, then a single gold hairline draws across. A printed Japanese menu rises out of
the dark, slightly cool and dimmed. Small-caps gold type over it, tracking wide.
No music sting. No whoosh. Just the page.

### F2 · THE PRODUCT — 0:20–0:42

> This is nomad.eat. Point your camera at the page. In about a second, every dish is read — name,
> price, portion, allergen, spice — and laid over the menu in your own language.
> Fifty nine languages. One camera.

*Picture:* the wordmark lands on pine, alone, with a hairline beneath it. Then the real app:
chapter I, **AVANT / APRÈS** — the same dishes, original Spanish, then English. Cut to chapter II,
**LA SÉLECTION** — every dish its own button. Overlay type stays at the edges; the middle of the
screen is never covered.

### F3 · THE ORDER — 0:42–1:04

> Then you choose. Your phone speaks the order out loud, in the language of the room.
> Spanish. Japanese. French. Restaurant polite. Every word on screen, so the waiter can read it —
> and a deaf traveler can follow.

*Picture:* chapter IV, **AU SERVEUR**. The Spanish order plays with its karaoke highlight, then
Japanese, then French — each cut lands on the highlighted word, never before the line finishes.
The phone's own voice is the soundtrack here; the VO steps back.

### F4 · THE REPLY — 1:04–1:16

> He answers. The app listens, translates, and tells you what to say back.
> A conversation, not a translation.

*Picture:* the **SHOW THIS TO YOUR WAITER** card, full-bleed pine, cream serif. This is the quietest
frame in the film — one card, one line of type, held.

### F5 · THE OFFLINE PROOF — 1:16–1:32

> Your allergies travel with you. Whole menus come with you. And with airplane mode on,
> nothing leaves the phone. Not one byte.

*Picture:* chapter V, **EN TOUTE SÉCURITÉ** — peanuts, then gluten, the live French preview writing
itself. Cut to chapter VI, **VOYAGE HORS-LIGNE** — the Spain pack. The `ON-DEVICE` and `OFFLINE`
badges sit in the corner, small and legible.

### F6 · THE FIREBASE LAYER — 1:27–1:52

> Underneath, it's one gateway. ML Kit reads the page. Gemini Nano structures it, on the device.
> Firebase AI Logic holds the system together — App Check on every call, one schema, one policy.
> Online, the cloud answers. Offline, Nano does. The badge always tells you which one answered.

*Picture:* pine ground. The code card rises with `InferenceMode.ONLY_ON_DEVICE` at `HybridAi.kt:119`
lit gold. The Firebase logo settles in above it. `ON-DEVICE` ↔ `CLOUD` badge cross-fades on the
left as the fallback is spoken. No arrows, no boxes — the code is the diagram.

### F7 · THE REACH — 1:56–2:12

> Nine real menus. Tokyo. Sevilla. Lahore. Cairo. Fifty nine languages.
> A two hundred dollar phone. Zero bars. This is intelligence that doesn't need a signal.

*Picture:* the dining journal — 9 menus, 183 dishes, 5 languages — held as a still. Three stat
cards cut in at 40 % width, one at a time, no bounce.

### F8 · THE SIGNATURE — 2:12–2:22

> nomad.eat. Open source. Built with Firebase AI Logic. Read any menu. Order anything. Anywhere.

*Picture:* cream ground. Wordmark. App icon, small. `Apache 2.0` and `github.com/rosiinante-alt/nomad.eat`
in mono. The Firebase logo in its official colour, bottom centre. Fade to pine, then black.

---

## Copy that appears on screen (never spoken twice)

| Where | Type |
|---|---|
| Cold open | `1.4 BILLION TRAVELERS` / `A MENU YOU CAN'T READ` |
| Title | `nomad.eat` · `READ ANY MENU · ORDER OUT LOUD · OFFLINE` |
| Ch I | `I — READ` / `Original. Then your language.` |
| Ch II | `II — CHOOSE` / `Every dish, its own button.` |
| Ch IV | `III — SPEAK` / `Restaurant polite. On screen, word for word.` |
| Waiter card | `IV — LISTEN` / `A conversation, not a translation.` |
| Ch V–VI | `V — OFFLINE` / `Nothing leaves the phone.` |
| Firebase | `FIREBASE AI LOGIC` / `Hybrid by design. Offline by default.` |
| Reach | `1.4B TRAVELERS` `59 LANGUAGES` `$200 PHONE` |
| End | `OPEN SOURCE · APACHE 2.0` · `BUILT WITH FIREBASE AI LOGIC` |

---

## The three phone lines (TTS, under the demos)

These are the app's own order text, spoken in each language and mixed under F3:

- **ES** — *Perdone, ¿podemos pedir? Dos paellas, por favor. Soy alérgico a: cacahuetes. Eso es todo, gracias.*
- **JA** — *すみません、注文をお願いします。ラーメンを二つください。ピーナッツのアレルギーがあります。以上でお願いします。*
- **FR** — *Pardon, nous aimerions commander. Deux croque-monsieur, s'il vous plaît. Je suis allergique à: arachides. C'est tout, merci.*

---

## Voice

**Eric** — "Smooth, Trustworthy" (`cjVigY5qzO86Huf0OWal`), `eleven_multilingual_v2`, stability 0.45,
similarity 0.80, style 0.12, speaker boost on, speed 1.0.

The read is deliberately *slower* than the last script: this is a launch film, not a demo. Every
period is a beat. The words that carry weight — **one camera**, **not one byte**, **which one
answered**, **anywhere** — are the last two words of their sentence, so they get the fall.

---

## What is real in this film

- The app footage is a single continuous take on a Galaxy S25 Ultra: `video/onboarding_all.mp4`
  (89.6 s, 1440×3120, 30 fps, silent). Every screen, transition and karaoke line in the film is that take.
- The order audio is rendered from the app's own order strings (above).
- The code card is the repo's real `HybridAi.kt`: `mode = InferenceMode.ONLY_ON_DEVICE` at line 119,
  inside `offlineModel()` (107–123). There is no `PREFER_ON_DEVICE` in this codebase.
- The badges are the app's real inference states: `InferenceSource.ON_DEVICE` vs `IN_CLOUD`.
- The Firebase logo is the official brand asset; usage follows Firebase brand guidelines.

## What is designed, not filmed

- The camera/scan screen in the cold open is the app's own demo menu, reconstructed from the shipped
  asset — not a live scan capture. If a real scan take exists, it drops into `video/assets/camera/`
  and the beat rebuilds from it.
