# nomad.eat — web UI

The React/TanStack frontend that ships inside the Android app (and runs in a
browser on its own). The Android shell loads a static, client-only build of this
app from `app/src/main/assets/web` and talks to native code through
`app/src/main/assets/web-shim.js` plus the bridge in `app/src/main/java/eat/nomad/app/web/`.

## Commands

```bash
npm install          # or bun install
npm run dev          # dev server on http://localhost:8080
npm run build        # static client build
npm test             # Vitest suite
./scripts/build-android.sh   # build + install the static SPA into app/src/main/assets/web
```

`scripts/build-android.sh` builds with `vite.config.android.ts` (SPA mode, no
server, self-hosted fonts so the WebView works offline), renames the emitted
`_shell.html` to `index.html`, and copies the result into the Android assets.
AAPT drops asset directories whose names start with `__`, so the menu photos
are installed as `l5e-assets/` and remapped by the native asset handler; the
paths the frontend sees never change.

## Layout

```
src/routes/      TanStack routes (the shell, /, and error/404 pages)
src/nomayd/      feature screens, data, speech, settings and their tests
src/components/  shared UI primitives
src/lib/         helpers (error reporting, utilities)
public/          fonts, icons, manifest, menu photos
```
