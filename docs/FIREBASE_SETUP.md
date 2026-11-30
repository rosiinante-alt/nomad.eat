# Firebase setup — what only you can do (Day 1)

The project ships with **`app/google-services.example.json`** so a fresh clone
compiles before this is done. Copy it to `app/google-services.json` (git-ignored)
and paste your console values. On-device features work without a real config;
cloud fallback needs it. Follow these steps in order, then drop the real file in.

## 1. Create the Firebase project

1. Go to https://console.firebase.google.com/ and sign in with your Google account.
2. Click **Create a project** (or "Add project").
3. Project name: `Nomad-eat` (the current Firebase project is `nomad-eat`).
4. Google Analytics: **disable** it (not needed) → **Create project**.

## 2. Register the Android app

1. In the project overview, click the **Android icon** to add an app.
2. **Android package name**: `eat.nomad`  ← must match `applicationId` exactly
   (the code *namespace* stays `eat.nomad.app` — Firebase matches the
   applicationId, not the package folder; when you download the real
   google-services.json it will contain `eat.nomad` automatically)
3. App nickname: `nomad.eat`. Debug signing certificate: leave empty.
4. Click **Register app**.
5. On the "Download config file" step, click **Download google-services.json**.
6. Copy it to `app/google-services.json` in this repo (overwrite the example
   copy). Do **not** commit the real one — `app/google-services.json` is
   git-ignored, and the example file stays in the repo.

## 3. Enable Firebase AI Logic (hybrid AI)

1. In the Firebase console sidebar: **AI Services → AI Logic**.
2. Click **Get started** — a guided workflow launches.
3. When asked for a **Gemini API provider**, choose **Gemini Developer API**
   (free tier, no billing needed — fine for a hackathon).
4. Let the workflow enable the required APIs.
5. When it offers to **enforce App Check**, accept (it's automatic for AI Logic).

## 4. App Check debug token (so cloud fallback works in dev builds)

A debug build talks to the cloud with a **debug token**: the App Check SDK
mints one, and the Firebase console has to know it. Without that, every cloud
call is refused and the app falls back to the on-device decoder.

1. Build & run the app once on your device/emulator (see BUILDING.md).
2. Find the token it minted. Either in **Logcat** — filter for
   `DebugAppCheckProvider`, you will see
   `Enter this debug secret into the allow list in the Firebase Console: …` —
   or straight from the device:

   ```bash
   adb shell "run-as eat.nomad cat shared_prefs/com.google.firebase.appcheck.debug.store.*.xml"
   ```

3. Register an attestation provider first, so the app leaves *Unregistered*:
   Firebase console → **App Check → Apps →** your Android app → the ⊕ next to
   **Play Integrity** → paste the **SHA-256** of the signing certificate of
   the build (for a debug build: `keytool -list -v -keystore ~/.android/debug.keystore`)
   → **Register**.
4. **App Check → Apps →** your app → overflow menu (⋮) → **Manage debug
   tokens** → **Add debug token** → paste the token → **Register**.
5. Leave **enforcement off** for the demo: the emulator has no Play Integrity,
   and a registered debug token is accepted either way.
6. Check **App Check → APIs** tab: the "Firebase AI Logic" row must say
   **Enforced**. If it says Unenforced, enforce it there.

> The token belongs to one install. It is minted once and kept in the app's
> private storage, so it survives restarts and reinstalls — but **clearing the
> app's data mints a new one**, and the old entry then no longer helps.
> Re-read the token after any `pm clear`.
>
> The token the cloud remembers has a life of about an hour. When it is gone
> the cloud refuses the next scan, and the app asks App Check for a fresh one
> and tries again — so a stale token is not a lost cloud decode. Only a
> *debug* token that is no longer registered in the console (its entry has a
> time to live of days) sends the scan to the on-device decoder.

### Fast path: the CLI

The token printed in logcat can be registered straight from the terminal:

```bash
firebase appcheck:debugtokens:create <TOKEN> --project nomad-eat
```

The debug token is derived from the app id + the SHA of the **debug keystore**
of the machine that built the app, so it is stable for every debug build made
with the same `~/.android/debug.keystore`. A different machine (or a release
build) produces a different token and needs its own entry.

> Without a registered token the cloud fallback fails with
> `Firebase App Check token is invalid`. The app shows a friendly message and the
> offline path (deterministic order templates + on-device Nano) keeps working,
> so this only affects the cloud leg.

### When the cloud answers but refuses

Two failures happen after the token is registered, and they look alike:

- `This model models/<name> is no longer available to new users` — Google
  retired the model. `HybridAi.CLOUD_MODELS` lists the models in the order
  they are tried, so the next name answers; add the new name to that list.
- `Firebase AI Logic API has not been used in project … or it is disabled` —
  the API is not enabled: console → **AI Logic → Get started** and let the
  workflow enable it.
- `Content generation stopped. Reason: MAX_TOKENS` — the menu was longer than
  the window the model was given. The cloud is asked for
  `HybridAi.CLOUD_MAX_TOKENS` (8k) and for twice that when even that is not
  enough, so this only shows up on a very long menu; a shorter answer for the
  same photo comes from the on-device decoder.
- `RequestTimeoutException: The request failed to complete in the allotted
  time` — the model was still writing when the request gave up. The app asks
  the cloud for `HybridAi.REQUEST_TIMEOUT` (12 seconds) so an unreachable
  backend cannot hold the scan screen for several minutes.

## 5. Your test device (for the offline/on-device story)

The on-device model (Gemini Nano via AICore) only exists on specific hardware.
Pick one you can get access to — e.g. Pixel 9/10/11, Galaxy S25/S26, OnePlus
13/15, Xiaomi 15/17 series. On that device:

1. Settings → check the device is on the latest OS update.
2. First app launch: the app triggers an on-device model download via AICore
   (needs Wi-Fi once, ~2 GB, then fully offline).
3. Install **offline voices** for your target languages:
   Settings → System → Text-to-speech (Google) → gear icon →
   **Install voice data** → e.g. Japanese, Korean.
4. For speech recognition offline: Settings → Google → Search, Assistant &
   Voice → offline speech recognition → install your languages.

## 6. Hand back to me

When done, tell me:
- ✅ real `google-services.json` is in place,
- ✅ App Check debug token registered,
- which device you'll demo on,
- and I'll continue with the cloud-fallback verification pass and wiring the
  remaining flows.
