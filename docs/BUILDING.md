# Building & running

## Requirements

- Android Studio (Ladybug or newer), or JDK 17 + Android SDK 35 on the command line
- An Android device or emulator on API 26+; a supported Gemini Nano device
  (Pixel 9+, Galaxy S25+, …) to demo the on-device path

The Gradle wrapper is committed, so a fresh clone needs no local Gradle install.
On a Mac without a system JDK, point Gradle at Android Studio's bundled JDK:

```bash
export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
```

## First build

1. Copy the Firebase example config into place:

   ```bash
   cp app/google-services.example.json app/google-services.json
   ```

   Then paste your own Firebase console values into it (see `FIREBASE_SETUP.md`).
   The real file is git-ignored. With the placeholder values the app still
   builds and the offline path works; only cloud AI calls are refused.

2. Open the repo root in Android Studio (or run `./gradlew :app:assembleDebug`)
   and let it sync. The APK lands at `app/build/outputs/apk/debug/app-debug.apk`.

3. Run the `app` configuration on your device.

## Release signing (optional)

Release signing is only configured when the keystore is available, so a fresh
clone can always build debug without the author's key. Put the values in
`local.properties` (git-ignored) or export them as environment variables:

```properties
# local.properties
nomad.keystore=/absolute/path/to/release.keystore
nomad.keystorePassword=…
nomad.keyAlias=…
nomad.keyPassword=…
```

```bash
export NOMAD_KEYSTORE=/absolute/path/to/release.keystore
export NOMAD_KEYSTORE_PASSWORD=…
export NOMAD_KEY_ALIAS=…
export NOMAD_KEY_PASSWORD=…
```

Without them, `:app:assembleRelease` produces an unsigned APK and
`:app:assembleDebug` is signed with the standard debug key.

## Verify the backend without any UI work

- `./gradlew :app:testDebugUnitTest` runs the 86 unit tests.
- Logcat tags to watch: `DebugAppCheckProvider` (App Check token), AICore
  messages during the on-device model download.

## Speech / TTS troubleshooting

If the order text appears but the phone is silent, Google TTS may be disabled:

1. **Settings → Apps → ⋮ Show system apps**
2. Find **Speech services by Google**
3. Tap **Enable**

Also install the offline voice data for the target language:
Settings → System → Text-to-speech (Google) → gear icon → **Install voice data**.

## Known beta-SDK caveats

- Firebase AI Logic hybrid inference is **experimental**; the on-device SDK is
  a beta (`firebase-ai-ondevice:16.0.0-beta08`). If a beta update changes an
  API, Android Studio will flag it in `ai/HybridAi.kt` first — that file is the
  only place that touches the SDK surface.
- On-device inference works only while the app is foregrounded, and AICore
  enforces per-app quotas (back off on `BUSY` errors).
