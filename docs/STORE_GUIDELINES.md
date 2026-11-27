# Store Guidelines — Google Play & App Store readiness

We're shipping Android for the hackathon; this doubles as the Play checklist now and the App Store
checklist if we ever build iOS (the hackathon has a $3k Best iOS prize using Apple Foundation Models).

## Google Play (policy as of 2026)

| Area | Requirement | nomad.eat status / action |
|---|---|---|
| Target API | New apps must target **API 35** (Aug 2026 rule) | ✅ `targetSdk = 35`, compileSdk 35 |
| Privacy policy | URL required in Play Console + in-app link | ❌ **Must host one** (GitHub Pages is fine). Link it from Settings → Privacy. |
| Data Safety form | Declare what's collected. Ours: **nothing leaves the device** except menu *text* sent to Google Gemini API when cloud fallback runs. No ads, no analytics (unless Crashlytics added → then declare). Photos/voice stay local. | Draft the answers from this row; matches Settings → “Where your data goes”. |
| Permissions | **Camera**: request at point of use + prominent disclosure. **Microphone**: same; STT is transient (not recorded). | ✅ manifest declares both with `uses-feature required=false`; frontend must add rationale dialogs before the system prompt (see FRONTEND_SPEC §2). |
| Account system | If sign-in exists, account + data deletion required | ✅ no accounts (keep it that way for v1 — fewer obligations). If Firebase Auth is added later, add account deletion too. |
| Health-related claims | Allergen info is *advisory*, not medical. Avoid “safe for” wording. | ✅ disclaimer row in Settings; UI copy: “may contain”, “verify with staff”. |
| AI content disclosure | Play asks for AI-generated content labels where apps generate synthetic content shown to users. Order text/translations qualify → tick the label in Console. | ⚠️ fill Console declaration at upload. |
| App Check / abuse | Firebase AI Logic requires App Check enforced; Play builds need **Play Integrity** (debug tokens are hackathon-only). | ✅ wired: debug→Debug provider, release→`PlayIntegrityAppCheckProviderFactory` (add the SHA-1/SHA-256 of the upload key in Firebase console when publishing). |
| Backup | `allowBackup` + `dataExtractionRules`: exclude `google-services.json`-derived prefs? (none on disk) keep default, but Room DB should be excluded from device-to-device transfer? Optional. | 🔧 set `fullBackupContent`/`dataExtractionRules` XML when app ships. |
| Content rating | IARC questionnaire — no UGC/ads/violence → Everyone | ⚠️ fill at upload. |
| UI/UX policy | No deceptive flows; functional back button; readable text; no broken states | covered by FRONTEND_SPEC states list. |
| Metadata | Don't use “Gemini”/“Google” in app name or icon (Firebase brand guidelines allow “Built with Firebase AI Logic” text) | ✅ name is “nomad.eat”. |

## Apple App Store (if we ever submit)

- Same privacy-policy + `NSCameraUsageDescription` / `NSMicrophoneUsageDescription` purpose strings.
- Mic/camera indicators are OS-shown; don't store audio → matches our design.
- No ATT needed (no tracking/IDFA).
- Accessibility (VoiceOver) is increasingly reviewed at submission — design for it from day 1.
- Health claims get extra scrutiny — same disclaimer copy.
- Offline-first story is actually an App Store *marketing* plus (“Privacy: nothing leaves your phone”).

## Privacy policy skeleton (host at nomad-eat.github.io/nomad.eat/privacy.html)

1. What we collect: **nothing** from you directly; no accounts, no ads, no analytics *(until proven otherwise)*.
2. What leaves the device: only text extracted from menus you scan, sent to Google (Firebase AI Logic / Gemini API) **when cloud fallback is used**; you can disable cloud in Settings. Photos are processed on-device and not uploaded.
3. Voice: speech recognition runs on-device (Android SpeechRecognizer); audio is not stored or uploaded.
4. Local storage: decoded menus in on-device database; clear/export/delete in Settings.
5. Children: app is general audience, not directed at children.
6. Contact: repo issues / email.
7. Changes: date-stamped.

The MVP intentionally has no account. The rationale and post-hackathon Google
backup plan are in `docs/ACCOUNT_AND_BACKUP_DECISION.md`.
