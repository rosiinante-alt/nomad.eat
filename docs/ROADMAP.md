# Roadmap — Day 1 → demo

## Day 1 — Firebase project ✅ instructions ready
- [x] Project scaffold, Gradle, deps pinned to documented versions
- [ ] **You:** docs/FIREBASE_SETUP.md (console steps + real google-services.json + App Check debug token)

## Day 2 — Hybrid spike ✅ code done
- [x] `ai/HybridAi.kt` — PREFER_ON_DEVICE model factory, cloud model pinned
- [x] `ai/OnDeviceModel.kt` — status check, one-time download, warm-up at app start
- [ ] **You:** run on a supported device, confirm `AiSource.ON_DEVICE` in a first decode

## Day 3–4 — Menu Decoder ✅ code done
- [x] `ocr/MenuTextRecognizer.kt` — offline ML Kit OCR (Latin + Japanese + Korean + Chinese)
- [x] `ai/DishSchema.kt` + `ai/MenuDecoder.kt` — OCR → structured translated menu
- [x] `data/NomadEatDatabase.kt` — decoded-menu history in Room
- [ ] **You:** camera capture screen → `Graph.ocr.recognize(...)` → `Graph.menuDecoder.decode(...)`

## Day 5 — Voice Order Mode ✅ code done
- [x] `ai/OrderSchema.kt` + `ai/OrderComposer.kt` — ticked dishes → polite order
      (`spokenLocal` to show on screen, `shortLocal` for quick mode, `likelyReplies` chips)
- [x] `speech/OrderSpeaker.kt` — TTS that suspends until playback finishes
- [x] `speech/WaiterListener.kt` — on-device STT of the waiter's reply
- [x] `ai/ReplyInterpreter.kt` — reply → English + suggested response
- [ ] **You:** order screen — dish checkboxes, big "Order" button, on-screen
      `spokenLocal` while TTS speaks (exactly the flow you described)

## Next (post-MVP)
- Chunked decoding for very long menus
- ML Kit GenAI speech APIs (Gemini Nano STT/TTS) on supported devices
- Saved phrasebook, allergen alerts, Live API voice agent when online
- Demo script: airplane-mode menu scan → tick → order → waiter reply, all offline
