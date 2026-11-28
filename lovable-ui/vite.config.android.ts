// Android shell build: the exact same app, emitted as a static client-only
// site the on-device WebView loads (no server). UI code untouched.
import { defineConfig } from "@lovable.dev/vite-tanstack-config";

export default defineConfig({
  tanstackStart: {
    spa: { enabled: true },
  },
  nitro: false,
});
