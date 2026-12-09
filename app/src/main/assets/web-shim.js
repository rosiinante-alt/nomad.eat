/**
 * nomad.eat native shim — injected into the WebView before any page script.
 *
 * Backs the frontend's browser API expectations with the phone's real
 * capabilities:
 *   - speechSynthesis / SpeechSynthesisUtterance  -> platform TTS (OrderSpeaker)
 *   - SpeechRecognition                           -> on-device STT (WaiterListener)
 *   - window.__nomadDecode(...)                   -> OCR + AI scan pipeline
 *   - nomadEvent(...)                             -> native -> JS event router
 *
 * The frontend code is untouched: it keeps calling the standard Web APIs and
 * the `__nomad*` hooks it was designed for (connection.ts, menus.ts).
 */
(() => {
  const B = window.Nomad || {};
  // Expose the bridge under the name the frontend expects.
  if (B && !window.nomadBridge) window.nomadBridge = B;
  console.log("[nomad] shim running, bridge=" + typeof B.scan);
  const call = (fn, ...args) => { try { return B[fn] ? B[fn](...args) : undefined; } catch (e) { return undefined; } };

  /* ---------------- native -> JS event router ---------------- */

  let currentUtterance = null;
  let activeRecognition = null;
  let pendingMicRetry = null;
  const voiceListeners = [];
  /** Scans running on the phone, waiting for their "scan-result" event. */
  const pendingScans = new Map();

  window.nomadEvent = (e) => {
    if (!e || typeof e !== "object") return;
    switch (e.t) {
      case "tts-end":
      case "tts-error": {
        const u = currentUtterance;
        currentUtterance = null;
        if (!u) break;
        if (e.t === "tts-end") u.onend && u.onend();
        else u.onerror && u.onerror({
          error: e.reason === "no-voice" ? "voice-unavailable" : e.reason === "engine" ? "engine-unavailable" : "synthesis-failed",
          reason: e.reason,
          utterance: u,
        });
        break;
      }
      case "pack": {
        if (window.__nomadSetPack && e.lang) window.__nomadSetPack(e.lang, e.status === "ready");
        break;
      }
      case "stt-partial":
      case "stt-final": {
        const sr = activeRecognition;
        if (!sr) break;
        const res = [{ 0: { transcript: e.text ?? "" }, length: 1, isFinal: e.t === "stt-final" }];
        sr.onresult && sr.onresult({ resultIndex: 0, results: res });
        break;
      }
      case "stt-error": {
        const sr = activeRecognition;
        if (!sr) break;
        sr.onerror && sr.onerror({ error: e.code === 7 ? "no-speech" : e.code === 8 ? "network" : "not-allowed", message: e.message });
        break;
      }
      case "stt-end": {
        const sr = activeRecognition;
        activeRecognition = null;
        sr && sr.onend && sr.onend();
        break;
      }
      case "perm": {
        if (e.which === "mic") {
          if (e.granted && pendingMicRetry) { const sr = pendingMicRetry; pendingMicRetry = null; sr.__start(); }
          else if (!e.granted) {
            const sr = pendingMicRetry || activeRecognition;
            pendingMicRetry = null;
            if (sr) { activeRecognition = null; sr.onerror && sr.onerror({ error: "not-allowed" }); sr.onend && sr.onend(); }
          }
        }
        break;
      }
      case "model": {
        if (window.__nomadSetSettings && e.model) window.__nomadSetSettings({ model: e.model });
        break;
      }
      case "scan-result": {
        const pending = pendingScans.get(e.id);
        if (!pending) break;
        pendingScans.delete(e.id);
        pending.resolve(e.result);
        break;
      }
      case "scan-progress": {
        if (window.__nomadScanProgress) window.__nomadScanProgress(e.stage || "reading");
        break;
      }
      case "demo-start":
      case "demo-segment":
      case "demo-end":
      case "demo-error": {
        const evt = new CustomEvent(e.t, { detail: e });
        document.dispatchEvent(evt);
        break;
      }
    }
  };

  /* ---------------- speech synthesis ---------------- */

  class SpeechSynthesisUtterance {
    constructor(text) {
      this.text = String(text ?? "");
      this.lang = "";
      this.rate = 1;
      this.pitch = 1;
      this.volume = 1;
      this.voice = null;
      this.onstart = null;
      this.onend = null;
      this.onerror = null;
      this.onmark = null;
      this.onpause = null;
      this.onresume = null;
      this.onboundary = null;
    }
  }

  let voicesFetched = false;

  const synth = {
    get speaking() { return currentUtterance !== null; },
    get pending() { return false; },
    get paused() { return false; },
    onvoiceschanged: null,
    addEventListener(kind, fn) { if (kind === "voiceschanged" && typeof fn === "function") voiceListeners.push(fn); },
    removeEventListener(kind, fn) { const i = voiceListeners.indexOf(fn); if (i >= 0) voiceListeners.splice(i, 1); },
    dispatchEvent() { return true; },
    pause() {},
    resume() {},
    cancel() {
      currentUtterance = null;
      call("stopSpeak");
    },
    getVoices() {
      let list = [];
      try { list = JSON.parse(call("voices") ?? "[]"); } catch (e) { list = []; }
      voicesFetched = true;
      const fire = () => {
        synth.onvoiceschanged && synth.onvoiceschanged();
        voiceListeners.forEach((f) => { try { f(); } catch (e) {} });
      };
      setTimeout(fire, 30);
      return list.map((v) => ({
        voiceURI: v.name,
        name: v.name,
        lang: v.lang,
        default: false,
        localService: !!v.localService,
      }));
    },
    speak(u) {
      if (!u || typeof u.text !== "string" || !u.text.trim()) return;
      if (u.volume === 0) { setTimeout(() => u.onend && u.onend(), 30); return; } // gesture-unlock utterance
      synth.cancel();
      currentUtterance = u;
      call("speak", u.text, u.lang || "", u.rate || 1, u.pitch || 1, (u.voice && u.voice.name) || "");
    },
  };

  window.SpeechSynthesisUtterance = SpeechSynthesisUtterance;
  try { Object.defineProperty(window, "speechSynthesis", { value: synth, configurable: true, writable: false }); }
  catch (e) { window.speechSynthesis = synth; }

  /* ---------------- speech recognition ---------------- */

  class SpeechRecognition {
    constructor() {
      this.lang = "en-US";
      this.interimResults = false;
      this.continuous = false;
      this.maxAlternatives = 1;
      this.onaudiostart = null;
      this.onspeechstart = null;
      this.onspeechend = null;
      this.onstart = null;
      this.onresult = null;
      this.onerror = null;
      this.onend = null;
    }
    start() {
      if (activeRecognition) { this.onerror && this.onerror({ error: "busy" }); return; }
      activeRecognition = this;
      const status = call("startListen", this.lang || "en-US");
      if (status === "ok") { this.onstart && this.onstart(); }
      else if (status === "pending") { pendingMicRetry = this; } // wait for the perm event
      else {
        activeRecognition = null;
        const sr = this;
        setTimeout(() => { sr.onerror && sr.onerror({ error: "service-not-allowed" }); sr.onend && sr.onend(); }, 40);
      }
    }
    __start() { // permission granted — actually begin
      const status = call("startListen", this.lang || "en-US");
      if (status === "ok") { activeRecognition = this; this.onstart && this.onstart(); }
      else {
        activeRecognition = null;
        this.onerror && this.onerror({ error: "service-not-allowed" });
        this.onend && this.onend();
      }
    }
    stop() { call("stopListen"); }
    abort() { call("stopListen"); }
  }

  window.SpeechRecognition = SpeechRecognition;
  window.webkitSpeechRecognition = SpeechRecognition;

  /* ---------------- scan: capture -> OCR -> decoded menu ---------------- */

  const registered = new Set();

  function blobToBase64(blob) {
    return new Promise((resolve, reject) => {
      const r = new FileReader();
      r.onload = () => resolve(String(r.result).split(",")[1] || "");
      r.onerror = () => reject(r.error || new Error("read failed"));
      r.readAsDataURL(blob);
    });
  }

  function pushConnection(source) {
    if (!window.__nomadSetConnection) return;
    window.__nomadSetConnection(source === "IN_CLOUD" ? { mode: "cloud" } : { mode: "on-device" });
  }

  window.__nomadDecode = async ({ kind, dataUrl }) => {
    console.log("[nomad] __nomadDecode called, kind:", kind, "dataUrl length:", dataUrl ? dataUrl.length : 0);
    let base64 = "";
    if (dataUrl) {
      console.log("[nomad] extracting base64 from dataUrl...");
      base64 = dataUrl.includes(",") ? dataUrl.split(",")[1] : dataUrl;
      console.log("[nomad] base64 length:", base64.length);
    } else {
      console.error("[nomad] no dataUrl provided!");
    }
    // The scan runs on the phone; this promise settles when the result lands.
    // The phone ends a lost scan itself, so this wait is only longer than
    // the phone's own patience.
    console.log("[nomad] calling native scan bridge...");
    const ack = JSON.parse(call("scan", base64, kind || "camera") || "{}");
    console.log("[nomad] scan ack:", ack);
    if (!ack.id) throw new Error("Could not read that menu — try better light and a straighter shot.");
    const maxWaitMs = 90000;
    const res = await new Promise((resolve, reject) => {
      const timer = setTimeout(() => {
        if (pendingScans.delete(ack.id)) {
          call("cancelScan", ack.id);
          reject(new Error("Menu reading timed out. Check your connection and try again."));
        }
      }, maxWaitMs);
      pendingScans.set(ack.id, {
        resolve: (r) => { clearTimeout(timer); resolve(r); },
        reject: (m) => { clearTimeout(timer); reject(m); },
      });
    });
    if (!res || !res.ok) {
      const message = (res && res.error) || "Could not read that menu — try better light and a straighter shot.";
      console.warn("[nomad] scan failed:", message);
      throw new Error(message);
    }
    pushConnection(res.source);
    if (!window.__nomadRegisterMenu || registered.has(res.menu.id)) return res.menu.id;
    registered.add(res.menu.id);
    window.__nomadRegisterMenu(res.menu);
    return res.menu.id;
  };

  /* ---------------- restore the dining journal after reloads ---------------- */

  function restoreScanned() {
    let list = [];
    try { list = JSON.parse(call("savedMenus") || "[]"); } catch (e) { list = []; }
    for (const def of list) {
      if (!def || !def.id || registered.has(def.id) || !window.__nomadRegisterMenu) continue;
      registered.add(def.id);
      try { window.__nomadRegisterMenu(def); } catch (e) {}
    }
  }

  window.addEventListener("nomad:menus-ready", restoreScanned);

  /* ---------------- hardware back button ---------------- */

  window.__nomadBack = () => {
    const buttons = Array.from(document.querySelectorAll('button[aria-label^="Back"]'));
    const visible = buttons.find((b) => b.offsetParent !== null);
    if (visible) { visible.click(); return "clicked"; }
    call("exit");
    return "exit";
  };

  /* ---------------- dev aid: surface JS errors in logcat ---------------- */

  window.addEventListener("error", (e) => { try { B.log && B.log(`error: ${e.message} @ ${e.filename}:${e.lineno}`); } catch (x) {} });
})();
