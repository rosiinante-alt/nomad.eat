# Firebase setup — what only you can do (Day 1)

The project ships with a **dummy `app/google-services.json`** so it compiles
before this is done. On-device features work without a real config; cloud
fallback needs it. Follow these steps in order, then drop the real file in.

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
6. Replace the dummy file: copy it to `app/google-services.json` in this repo
   (overwrite). Do **not** commit the real one — it's git-ignored territory;
   decide per your repo policy.

## 3. Enable Firebase AI Logic (hybrid AI)

1. In the Firebase console sidebar: **AI Services → AI Logic**.
2. Click **Get started** — a guided workflow launches.
3. When asked for a **Gemini API provider**, choose **Gemini Developer API**
   (free tier, no billing needed — fine for a hackathon).
4. Let the workflow enable the required APIs.
5. When it offers to **enforce App Check**, accept (it's automatic for AI Logic).

## 4. App Check debug token (so cloud fallback works in dev builds)

1. Build & run the app once on your device/emulator (see BUILDING.md).
2. In **Logcat**, filter for `DebugAppCheckProvider`. You'll see a line like:
   `Enter this debug secret into the allow list in the Firebase Console: 1234abcd-...`
3. Copy that token.
4. Firebase console → **App Check → Apps →** your Android app → overflow menu
   (⋮) → **Manage debug tokens** → **Add debug token** → paste → save.
5. Check **App Check → APIs** tab: the "Firebase AI Logic" row must say
   **Enforced**. If it says Unenforced, enforce it there.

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
> `403 App attestation failed`. The app shows a friendly message and the
> offline path (deterministic order templates + on-device Nano) keeps working,
> so this only affects the cloud leg.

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
