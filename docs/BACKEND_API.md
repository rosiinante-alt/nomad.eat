# Backend API — everything your UI can call

All backend singletons live in `eat.nomad.app.Graph` (initialized in
`NomadEatApp.onCreate`). Every pipeline is a `suspend fun` — call from
`rememberCoroutineScope()` / `viewModelScope`.

---

## 1. Scan & decode a menu

```kotlin
// 1) OCR the photo — fully offline
val ocrText: String = Graph.ocr.recognize(bitmap, "ja")   // BCP-47 hint: ja, ko, zh, or latin

// 2) Decode into structured dishes — hybrid AI (on-device, cloud fallback)
val answer: AiAnswer<DecodedMenu> = Graph.menuDecoder.decode(ocrText, "ja")
answer.value            // DecodedMenu { menuLanguage, restaurantContext, dishes: List<DecodedDish> }
answer.source           // AiSource.ON_DEVICE (show ✈️ offline badge) or IN_CLOUD
```

`DecodedDish` fields: `localName, englishName, romanized, description,
ingredients, allergens, spiceLevel, dietaryTags, priceText, priceValue,
variants (List<DishVariant>: localLabel, englishLabel, priceText, priceValue —
multi-price menus: sizes/proteins/portions; empty = single price), confidence`.

## 2. Persist / list decoded menus

```kotlin
Graph.menuDao.insert(MenuRecord(menuLanguage = ..., restaurantContext = ...,
                                 menuJson = Json.encodeToString(menu), decodedBy = "ON_DEVICE"))
Graph.menuDao.observeAll()   // Flow<List<MenuRecord>> — drive a history screen
Graph.menuDao.byId(id); Graph.menuDao.delete(id)
```

## 3. Tick dishes → compose the spoken order

```kotlin
val answer = Graph.orderComposer.compose(
    dishes = listOf(OrderComposer.SelectedDish("串カツ", "Kushi-katsu", quantity = 2, priceText = "¥180")),
    localLanguage = "Japanese"
)
val order = answer.value   // PoliteOrder
```

`PoliteOrder` gives you everything the order screen needs:

| Field | Use in UI |
|---|---|
| `spokenLocal` | **Show this on screen while speaking** (your requirement) |
| `spokenRomanized` | Subtitle for users who can't read the script |
| `spokenEnglish` | Back-translation so the user verifies meaning |
| `shortLocal` / `shortRomanized` / `shortEnglish` | Quick "just say the dish names" mode |
| `likelyReplies` | Chips the UI can pre-show: "waiter might say…" |

## 4. Speak it (TTS) + show what's being said

```kotlin
val speaker = Graph.orderSpeaker(context)
speaker.isReady.collect { /* enable the button */ }
val ok = speaker.speak(order.spokenLocal, "ja-JP")   // suspends until done
```

## 5. Hear the waiter's reply (optional conversation loop)

```kotlin
val listener = Graph.waiterListener(context)
listener.listen("ja-JP").collect { heard ->
    when (heard) {
        is Heard.Partial -> showGreyedTranscript(heard.text)
        is Heard.Final   -> {
            val reply = Graph.replyInterpreter.interpret(
                heardText = heard.text,
                localLanguage = "Japanese",
                orderedDishes = order.spokenLocal
            )
            // reply.value: HeardReply { heardLocal, romanized, englishTranslation,
            //   needsFromUser, suggestedResponseLocal, ... }
            // speak reply.value.suggestedResponseLocal via speaker if user taps "say it"
        }
        is Heard.Failed  -> showRetry(heard.message)
    }
}
```

## 6. On-device model status (settings / first-run screen)

```kotlin
val state = OnDeviceModel.status()   // Available / Downloadable / Downloading / Unavailable
OnDeviceModel.download().collect { } // one-time download, then AICore keeps it fresh
OnDeviceModel.warmUp()               // already called at app start
```

## 7. Quick offline phrase translation (non-AI fallback)

```kotlin
Graph.phraseTranslator.translate("ありがとうございます", "ja", "en")
```

## 8. Overlay / "layers" mode — translated pills on the photo

The AI never invents coordinates. ML Kit gives real line boxes; `MenuAnchorer`
matches each dish's printed name to those lines and samples the photo's own
colors behind it (Compose port of the "eye-dropper" idea from the Lovable spec):

```kotlin
// 1) OCR with geometry
val ocr = Graph.ocr.recognizeDetailed(bitmap, "ja")     // OcrResult(text, lines: List<OcrLine(text, Rect)>)
val menu = Graph.menuDecoder.decode(ocr.text, "ja")

// 2) Anchor every dish to the photo — normalized 0..1 boxes + sampled colors
val anchored: List<AnchoredDish> = MenuAnchorer().anchor(bitmap, ocr, menu.value.dishes)
anchored.forEach { a ->
    a.box   // DishBox(left, top, right, bottom) normalized — null = not located (fall back to list mode)
    a.style // StyleProfile(background: ARGB Int, ink: ARGB Int) — Color(a.style.background) in Compose
}
```

UI pattern (Compose):
- **Pill toggle** (Material3 `SingleChoiceSegmentedButtonRow`): Layers | List — one shared
  `SelectionState` in the ViewModel so ticking a pill or a list row is the same selection.
- **Layers**: `Box { Image(bitmap); ForEach(anchored) { pill positioned via box × Canvas size,
  containerColor = style.background, contentColor = style.ink } }`; tap pill = same toggle as its row.
- **Before/After**: overlay alpha crossfade or per-pill long-press reveals original OCR text.
- Dishes with `variants` open a small variant sheet (bottom sheet listing `DishVariant`s);
  the chosen label is spoken in the order:

```kotlin
OrderComposer.SelectedDish(
    localName = "炒飯", englishName = "Fried rice", quantity = 1,
    priceText = "¥850", variant = "チキン"      // → spoken as "fried rice — chicken"
)
```

Style fields we deliberately do NOT ship from the backend: fontFamily/weight/textTransform/
borderRadius/shadow. Typeface matching can't render on Android without bundling fonts, and shape/
radius are local design tokens — see docs/LOVABLE_DECISIONS.md.

---

### Behavior notes for UI work

- **Airplane mode**: OCR, TTS, STT, and on-device AI all work offline. Cloud
  fallback silently kicks in only when on-device can't run (unsupported
  device, oversized input).
- **Mic & camera permissions** are declared in the manifest; request them at
  the point of use (`RECORD_AUDIO` before listening, `CAMERA` before scanning).
- **Long menus**: on-device input caps at ~4000 tokens. If OCR text is huge,
  decode in chunks (split OCR lines, call `decode` per chunk, merge dishes).
- **Inference source**: always read `answer.source` and badge it — judges will
  look for the hybrid story.
