# Devpost submission — nomad.eat

**Status:** copy-paste ready, updated for the list-based flow (no photo overlay, no before/after view).
Replace `<VIDEO-URL>` after the YouTube upload.

> **Note on math:** Devpost's description box is plain text and does not render LaTeX, so the
> submission copy below contains no `$...$`. The LaTeX versions of the three engineering ideas
> live in the appendix — use those for the blog/README version.

---

**Project name:** nomad.eat — order any menu, in any language, out loud, even offline

**Tagline:** Snap a menu you can't read, get a clean list of dishes, tick what you want, and your phone politely orders it out loud in the local language — in airplane mode.

## Inspiration

I'm an avid traveller, and I've had more awkward moments than I can count standing in front of a menu I couldn't read. I'd point at something random and hope, or try to explain a dietary need in a language I didn't speak and watch the waiter's expression go blank. I always wanted to build something around that moment — to make ordering food in a foreign country feel easy instead of embarrassing. When this hackathon's theme turned out to be hybrid AI, it gave me the reason and the tools to finally build it.

The more I thought about it, the more I realised translation was never the hard part. *Ordering* is. You have to say the dish out loud, politely, in the right quantity, with the right counter word, and be understood by a person who is already busy. A translator that only shows you text still leaves you pointing at the page. And if you're deaf, or you can't speak, it leaves you out entirely.

So the goal became simple to say and hard to build: what if the phone did the talking — politely, accurately, and with the radio off? Airplane mode isn't a gimmick here. The best meals are usually where the signal isn't: a mountain village, a subway, a rural night market, a country where you didn't buy a data plan.

The name came from the same place: **nom** and **eat** are both hiding inside `nomad.eat`. Travel and food in one word.

## What it does

Take a photo of a menu in any language, and the app turns it into a clean, structured list of dishes you can actually order — not a translated wall of text, and not a photo covered in labels.

- **A real menu, not a blob of OCR.** Each dish appears with its name in the original script, a romanized pronunciation, an English name, the printed price, and options or variants where the menu offers them. Dishes are grouped under the menu's own section titles — Starters, Grill, Drinks — with jump chips so a long menu is easy to browse.
- **Allergens and spice, called out.** The decoder flags allergens and heat level per dish, and your saved allergy preferences become part of the order itself.
- **Tap to order.** Tap dishes to add them, adjust quantities, pick a variant, and build a cart. The total is calculated from the printed prices, and the order screen shows exactly what you're about to say.
- **Press "Speak my order."** The phone voices a polite, natural order in the restaurant's language — with every spoken word highlighted on screen as it is spoken. Tap "Show to waiter" for full-screen text, or "Listen" to transcribe the reply, translate it, and get a suggested answer.
- **It works in airplane mode.** OCR, the offline decoder, the Japanese order templates and the phrase fallback all run on the phone. Scans stay in a local journal, so the app reopens where you left off.

## How we built it

We started with the constraint, not the screen: if the network disappears, the product still has to work. That decision shaped the architecture before we wrote a single composable.

**One AI gateway, two policies.** Every AI call in the app goes through one factory in `HybridAi.kt`, built around Firebase AI Logic:

```kotlin
/** Builds a model that never sends inference to the cloud. */
fun offlineModel(maxOutputTokens: Int = 1024): GenerativeModel =
    Firebase.ai(backend = GenerativeBackend.googleAI())
        .generativeModel(
            modelName = CLOUD_MODEL,
            generationConfig = generationConfig { /* … */ },
            onDeviceConfig = OnDeviceConfig(
                mode = InferenceMode.ONLY_ON_DEVICE,      // HybridAi.kt:119
                maxOutputTokens = maxOutputTokens,
                modelOption = OnDeviceModelOption.STABLE,
            )
        )
```

`cloudModel()` is the same factory on the Firebase AI Logic cloud path — App Check on every call, a token budget sized to the job and one retry with a wider window before a scan gives up — and `offlineModel()` sets `onDeviceConfig` to `InferenceMode.ONLY_ON_DEVICE` with the stable Gemini Nano profile, so inference never leaves the phone. A scan takes the cloud path when there is validated internet and falls through to the on-device decoder on any failure — no connection, un-attested App Check, quota gone, model missing, or an answer that lost most of the menu — so a scan never hard-fails; a refused cloud is paused for five minutes rather than retried on every scan. The `inferenceSource` returned with every response is surfaced in the UI, so the badge reads **On-device**, **Offline · on-device**, or **Cloud** — the routing is visible, not hidden. Structured output is generated through KSP (`DecodedMenu.firebaseAISchema()`, `OrderSchema`), so the UI receives typed dish/order/reply objects instead of parsing JSON.

**The scan pipeline.** A camera or gallery photo goes to the native side: EXIF-corrected, downscaled, then read by ML Kit OCR across four script recognizers (Latin, Japanese, Korean, Chinese) with best-of-four selection, fully offline. The hybrid decoder turns those lines into typed dishes and finds the menu's headings. A classifier then separates orderable dishes from section titles, and every dish is checked against the OCR text — if the printed name isn't actually on the page, it doesn't reach the list. That check is what keeps a confident model from inventing a dish. If a dense page gets merged into a few text blobs and the decoder finds nothing orderable, the pipeline falls back to the page's own OCR words rather than returning an empty menu. The finished menu lands in a Room journal.

**The order flow.** Tapping dishes builds a selection; a bottom sheet confirms what was added, and the order screen handles quantities, variants, the running total and the allergy line. For Japanese, the order is composed locally by `OrderTemplates`: native counters (ひとつ, ふたつ…), correct politeness and price totals, with no model call at all — instant, free, private, and reliable on a $200 phone. Other languages go through `OrderComposer`, which composes the structured order through the same Firebase AI Logic gateway under App Check. `OrderSpeaker` speaks segment by segment and highlights the line being spoken — karaoke for the order — while `WaiterListener` runs on-device speech-to-text and `ReplyInterpreter` turns the reply into English plus a suggested answer. ML Kit Translate is the offline phrase fallback.

**The interface.** Native Android in Kotlin: a Jetpack Compose shell hosting a WebView UI built with the editorial "printed menu" identity — cream paper, pine green, gold foil, Playfair Display — with a native bridge for camera, OCR, AI and speech. We chose this split deliberately: the design layer iterates fast in web tech, while the pipeline (permissions, camera, models, TTS, Room) stays native and testable. The flow is intentionally short: scan → tick → speak, no account, no setup.

**Details that make it feel finished.** The wait while a menu is decoded is its own moment: staged progress ("Reading menu… Translating dishes… Arranging courses…"), section chips popping in as they're found, and a rotating note about local dining customs. The scan screen works from the camera or the gallery. Section chips jump between courses. Taps and selections have haptics and soft sounds. Every screen can be swiped, but never by accident.

**How we tested it.** 42 unit tests cover order templates, totals, sentence splitting, badge routing, demo-menu integrity, AI error messages, prompts, and the offline decoder's generality across eight menus. We back-tested the full flow on an API 37 emulator — scan, tick, quantity stepper, correct total (¥498 + ¥188 = ¥686), speech synthesis per segment, the "show to waiter" screen not restarting the order, the badge flipping Cloud → On-device — and on real hardware. The app was built during the contest window; the first commit is Nov 25, 2026.

## Challenges we ran into

**We had to delete our favourite feature to make a usable app.** The first version was built around the menu photo: the AI's dish boxes were drawn on top of the page in the menu's own colors, with a Before/After toggle to reveal the translation in place. It looked great in a screenshot and failed in a restaurant. The text was small, the boxes never quite lined up with a real printed menu, and you had to squint at a photo to choose dinner. We rebuilt the screen as a list — dishes grouped by the menu's own sections, with jump chips — and moved the photo back to being a journal cover. Deleting the overlay was the best design decision in the project. It also moved the hard problem to the right place: the list had to be clean, short, and obviously tappable, or the whole idea falls apart.

**OCR doesn't see dishes — it sees lines.** Configuring OCR to pick up *food items* and then filter and structure them was the second hard problem. ML Kit returns text lines with boxes, not a menu. Prices, section headings, descriptions, footnotes, opening hours and a restaurant's Instagram handle all arrive in the same stream. We had to teach the pipeline which tokens are names, which are prices, which are sizes or variants, and how a name grows across adjacent lines in mixed-script menus. On some layouts a token filter emptied a list and the union of boxes crashed with `NoSuchElementException`; the fix was to make every grouping step defensive and skip empty groups. Spanish taught us that layout rules differ by language, so decoding became language-aware. Dense two-column pages taught us that one OCR line can hold several dishes, so matching moved to word-level boxes. And headings needed their own pass: they arrive looking exactly like dishes, but they must never be orderable.

**The on-device model has a small window.** A 15-dish menu easily exceeds 3k tokens. We split token budgets per backend (3072 on-device, 8192 cloud, one retry at 16384), widened the timeout to 300 seconds, and added a retired-model catalogue so a model being deprecated upstream can never lose a menu.

**The phone has to actually speak.** Samsung TTS went silent until we handled audio focus and `STREAM_MUSIC` and held a wakelock to stop the app freezing mid-order. Then "Show to waiter" kept restarting the order on return; we had to make the karaoke state survive screen changes instead of re-synthesizing.

**Money is just text until you parse it.** Menu prices arrive as `¥1,500`, `12,50 €`, `2 for $10`, or with no price at all. The cart total has to read the same way the menu prints it, handle decimals and integer currencies, skip "for" prices, and quietly show no total when the menu doesn't give one.

**"On-device" is not a guarantee.** AICore availability varies by device and by install. We stopped assuming and started reading `OnDeviceModel.status()`, offering download and warm-up in Settings instead of failing silently. Likewise, the cloud path is only honest if attestation is fresh: an App Check debug token rotates whenever the app is reinstalled with cleared data — exactly the kind of thing that breaks a demo five minutes before judging. We learned to test the failure path as seriously as the happy path.

## Accomplishments that we're proud of

- **The full offline loop.** Scan → tick → the phone speaks a polite order in Japanese with the exact text highlighted on screen → the waiter replies → the app translates it and suggests an answer, all with the radio off. Very few menu translators close that loop, and none of the ones we tried make the spoken text readable while it is being spoken.
- **Two backends, one menu.** A real photo of a Spanish menu ("La Bodega de Pepe", Sevilla) decoded to the same 15 dishes, the same 3 sections and the same prices both in the cloud and on-device — while the cloud repaired what the camera got wrong ("La-Bedaga de TPepe" → **La Bodega de Pepe**). The badge told the truth in both runs.
- **A list that reads like a menu.** Section headings, jump chips, variants, allergen flags and printing-style prices — the order screen feels like reading the menu, not filling in a form. The decode wait, with its cultural notes, is the one place where the AI's latency became part of the experience instead of a spinner.
- **Accessibility by construction.** The order is spoken *and* displayed in full-screen type, and replies are transcribed *and* translated. A deaf traveler, a traveler with a speech impairment, or a parent ordering for a child can use the same flow.
- **A product, not a prototype.** 86 green unit tests, a back-tested end-to-end flow on emulator and hardware, a real brand identity, a signed release build — and it is already in review on Google Play, with the App Store submission next.

## What we learned

**The demo trick and the product are different things.** An overlay proves the AI understood the page; a list lets a human order. We only learned that by building both. The impressive screenshot was the thing we had to remove — and the product got simpler, faster and more trustworthy once we did.

**Hybrid inference is a product decision, not an API flag.** Which backend answered changes latency, cost and privacy, and users deserve to see it. Turning `inferenceSource` into a small badge converted a technical property into a feature — and made us design the fallback as a first-class path instead of an error state.

**Constrain the model; don't trust it with things you can measure.** Output shape comes from a schema, and every dish is verified against the text that is actually printed on the page. The model is at its best doing language, not geometry. Where the language is regular enough to encode — Japanese counters and politeness — a deterministic template beats a model on speed, cost, privacy and repeatability.

**The last 10% is language, not code.** Counters, politeness levels, variants ("regular / large"), units, spice levels, allergens, and scripts that mix Latin with CJK. Each one is a small product decision disguised as an edge case. This is the work that never appears in a demo but decides whether the app is trusted in a real restaurant.

**Offline-first forces honesty.** With no network there is no "loading forever." Every path has to end in a real answer or a clear, actionable message — which made the whole app simpler and more predictable than the online version would have been.

## What's next for nomad.eat

nomad.eat is already under review on Google Play and will launch on the App Store shortly after. On the product side we are refining the UI further, adding more languages, and working through the edge cases of the languages already configured — counters, politeness, portion sizes, and mixed-script menus.

The bigger next step is **the map**. We want travelers to scan and upload menus from the restaurants they visit, turning those scans into a shared, structured database: menus pulled from public sources like Google and restaurant sites, plus community contributions for the places nobody has digitized. A leaderboard for the people who contribute the most unusual menus — a tiny night-market stall, a family-run izakaya — gives the database a reason to grow. The point is that the next traveler standing in that warm little restaurant doesn't have to scan at all: the menu is already there, translated, priced and readable.

After that: a saved offline phrasebook, allergen alerts injected into the spoken order, a real conversation mode, and an iOS build using Apple's on-device Foundation Models so the same hybrid promise holds on both platforms.

**Built with:** Firebase AI Logic (hybrid inference, on-device Gemini Nano + cloud) · ML Kit OCR & Translate · Kotlin · Jetpack Compose · WebView UI · Room · KSP

**Links:**
- Repo: https://github.com/rosiinante-alt/nomad.eat (Apache-2.0)
- Demo video: `<VIDEO-URL>`
- Tested on: Samsung Galaxy S24 Ultra (Android 16), Galaxy S25 Ultra (Gemini Nano via AICore) and an API 37 emulator

---

## Appendix — the same engineering ideas with LaTeX (blog / README version)

> Keep these out of the Devpost description box; it renders as plain text.

**1. Why the fallback is the feature.** With Nano available on a share $p_n$ of devices/installs and
the cloud reachable with probability $p_c$, the probability that a scan still gets decoded is

$$
P(\text{answer}) = 1 - (1 - p_n)(1 - p_c).
$$

With $p_n = 0.6$ and $p_c = 0.95$, that is $0.98$ — the fallback is what turns a good demo into a
product. It is also a cost curve: every scan served on-device costs nothing and uploads nothing.

**2. Why token budgets are per backend.** A decode must fit the model's context window:

$$
T_{\text{prompt}} + T_{\text{dishes}} \le B_{\text{model}},
\qquad B \in \{3072,\ 8192,\ 16384\}.
$$

A 15-dish menu with descriptions, prices and variants overruns $B = 3072$, which is why the on-device
path falls back to structured/chunked decoding and the cloud path gets the larger budget and a retry.

**3. Why every dish is verified against the page.** For each decoded dish $d$ and OCR line $\ell$:

$$
\hat{\ell}(d) = \arg\max_{\ell \in L} \operatorname{sim}(d, \ell),
\qquad
\text{keep } d \iff \operatorname{sim}\!\left(d, \hat{\ell}(d)\right) \ge \tau.
$$

The decoded dish is kept only when its printed name can be located in the recognised text; otherwise
it is dropped. This is the mechanism that suppresses hallucinated dishes — it is used as a filter,
not as a label drawn over the photo.
