import { useEffect, useState, useSyncExternalStore } from "react";

export type OrderStyle = "polite" | "short";
export interface Settings {
  destLang: string;
  appLang: string;
  romanization: boolean;
  english: boolean;
  orderStyle: OrderStyle;
  speakAloud: boolean;
  rate: number;
  voice: string;
  listenReply: boolean;
  micTimeout: 4 | 8 | 15;
  cues: boolean;
  cloud: boolean;
  showSource: boolean;
  wifiOnly: boolean;
  model: "Available" | "Downloadable" | "Downloading" | "Unavailable";
  packs: string[];
  /** Languages whose model is being fetched right now. */
  packsQueued: string[];
  /** Languages held back because Wi-Fi only is on and the phone is on mobile data. */
  packsWaiting: string[];
  allergens: string[];
  diet: string[];
  spice: 1 | 2 | 3;
  saveMenus: boolean;
  theme: "system" | "light" | "dark";
  fontScale: number;
  contrast: boolean;
  autoMatch: boolean;
  /** Add "I'm allergic to …" to every order, spoken and shown. */
  allergyPrompt: boolean;
  /** Last chosen menu view and Before/After, kept across screens and menus. */
  menuView: "overlay" | "list";
  menuAfter: boolean;
}

export const DEFAULTS: Settings = {
  destLang: "auto", appLang: "system", romanization: true, english: true,
  orderStyle: "polite", speakAloud: true, rate: 0.9, voice: "", listenReply: true, micTimeout: 8, cues: true,
  cloud: true, showSource: true, wifiOnly: true, model: "Downloadable", packs: [], packsQueued: [], packsWaiting: [],
  allergens: [], diet: [], spice: 2, saveMenus: true,
  theme: "light", fontScale: 1, contrast: false, autoMatch: true, allergyPrompt: true,
  menuView: "overlay", menuAfter: true,
};

const KEY = "nomayd-settings";
let cache: Settings = DEFAULTS;
let loaded = false;
const subs = new Set<() => void>();

function load() {
  if (loaded || typeof window === "undefined") return;
  loaded = true;
  try { cache = { ...DEFAULTS, ...(JSON.parse(localStorage.getItem(KEY) ?? "{}") as Partial<Settings>) }; } catch { cache = DEFAULTS; }
}

export function setSettings(patch: Partial<Settings>) {
  load();
  cache = { ...cache, ...patch };
  try { localStorage.setItem(KEY, JSON.stringify(cache)); } catch { /* storage full */ }
  subs.forEach((f) => f());
}

// Native backend seam: the Android shell reports real model/pack status here.
if (typeof window !== "undefined") (window as unknown as { __nomadSetSettings: typeof setSettings }).__nomadSetSettings = setSettings;

export function getSettings(): Settings { load(); return cache; }

/** Back to shipped defaults, used by the "Reset all settings" action. */
export function resetSettings() { setSettings({ ...DEFAULTS }); }

/** The Android shell's bridge, when this page runs inside the app. */
export type NativeBridge = {
  speak?: (text: string, lang: string, rate: number, pitch: number, voice?: string) => string;
  downloadPack?: (lang: string, wifiOnly?: boolean) => string;
  downloadModel?: () => string;
  speechStatus?: (lang: string) => string;
  openTtsSettings?: () => void;
  voices?: () => string;
  /** Erases every saved scan from the phone's own storage. */
  deleteAllMenus?: () => string;
};

export function nativeBridge(): NativeBridge | null {
  if (typeof window === "undefined") return null;
  return (window as unknown as { Nomad?: NativeBridge }).Nomad ?? null;
}

/**
 * Mark a language for the trip. On the phone this fetches that language's
 * translation model (~30 MB) and reports back through `__nomadSetPack`; in a
 * plain browser there is no model to fetch, so the mark is all there is.
 */
export function setPack(lang: string, on: boolean) {
  const s = getSettings();
  const drop = (xs: string[]) => xs.filter((x) => x !== lang);
  if (!on) {
    setSettings({ packs: drop(s.packs), packsQueued: drop(s.packsQueued), packsWaiting: drop(s.packsWaiting) });
    return;
  }
  if (s.packs.includes(lang)) return;
  const bridge = nativeBridge();
  if (!bridge?.downloadPack) {
    setSettings({ packs: [...s.packs, lang], packsQueued: drop(s.packsQueued), packsWaiting: drop(s.packsWaiting) });
    return;
  }
  setSettings({
    packsQueued: [...new Set([...s.packsQueued, lang])],
    packsWaiting: drop(s.packsWaiting),
  });
  // The phone checks the network before fetching: with "Wi-Fi only" on and
  // mobile data showing, it reports back "waiting" instead of spending data.
  try { bridge.downloadPack(lang, s.wifiOnly); } catch { finishPack(lang, false); }
}

/** Phone reports a pack download finished (or failed). */
export function finishPack(lang: string, ok: boolean) {
  const s = getSettings();
  // The user may have cancelled while it was still fetching; a late success
  // must not re-add a pack they removed.
  if (!s.packsQueued.includes(lang)) return;
  setSettings({
    packs: ok ? [...new Set([...s.packs, lang])] : s.packs,
    packsQueued: s.packsQueued.filter((x) => x !== lang),
    packsWaiting: s.packsWaiting.filter((x) => x !== lang),
  });
}

/** Phone held the download back because the network is not Wi-Fi. */
export function holdPack(lang: string) {
  const s = getSettings();
  if (!s.packsQueued.includes(lang)) return;
  setSettings({
    packsQueued: s.packsQueued.filter((x) => x !== lang),
    packsWaiting: [...new Set([...s.packsWaiting, lang])],
  });
}

if (typeof window !== "undefined") {
  (window as unknown as { __nomadSetPack?: typeof finishPack }).__nomadSetPack = finishPack;
  (window as unknown as { __nomadHoldPack?: typeof holdPack }).__nomadHoldPack = holdPack;
}

/**
 * Asks the phone to fetch the on-device model. False in a browser: there is
 * nothing here that can download it, and the card says so.
 */
export function downloadModel(): boolean {
  const bridge = nativeBridge();
  if (!bridge?.downloadModel) return false;
  try { bridge.downloadModel(); return true; } catch { return false; }
}

if (typeof window !== "undefined") (window as unknown as { __nomadSetPack?: typeof finishPack }).__nomadSetPack = finishPack;

export function useSettings(): Settings {
  return useSyncExternalStore(
    (f) => { subs.add(f); return () => subs.delete(f); },
    () => { load(); return cache; },
    () => DEFAULTS,
  );
}

export function useOnline(): boolean {
  return useSyncExternalStore(
    (f) => { window.addEventListener("online", f); window.addEventListener("offline", f); return () => { window.removeEventListener("online", f); window.removeEventListener("offline", f); }; },
    () => navigator.onLine,
    () => true,
  );
}

export const TEXT_SIZES: [number, string][] = [[0.9, "Compact"], [1, "Standard"], [1.15, "Large"], [1.3, "Extra large"]];

/**
 * Storage one language pack takes once downloaded. The phone's translation
 * engine keeps the model on disk, so a pack is paid for once.
 */
export const PACK_MB = 30;
export const packsMb = (langs: string[]): number => langs.length * PACK_MB;

export type SpeechStatus = { engine: boolean; ready: boolean; voice?: string | null };

/**
 * Whether the phone can actually speak this language. The TTS engine boots as a
 * service, so the first answer can arrive late; Settings re-asks for a moment.
 */
export function useSpeechStatus(lang: string): SpeechStatus | null {
  const [status, setStatus] = useState<SpeechStatus | null>(null);
  useEffect(() => {
    const bridge = nativeBridge();
    setStatus(null);
    if (!bridge?.speechStatus) return;
    const read = () => {
      try { setStatus(JSON.parse(bridge.speechStatus?.(lang) ?? "null") as SpeechStatus | null); } catch { setStatus(null); }
    };
    read();
    const timers = [600, 1800, 4000].map((ms) => window.setTimeout(read, ms));
    return () => timers.forEach((t) => window.clearTimeout(t));
  }, [lang]);
  return status;
}

/** Speaks a sample with the chosen rate and voice, for the Settings previews. */
export function speakSample(text: string, lang: string, rate: number, voice = "", onDone?: () => void) {
  const bridge = nativeBridge();
  if (bridge?.speak) {
    // On Android, use the native bridge to reach the real TTS engine.
    // The bridge returns a unique ID; we listen for tts-end or tts-error events with that ID.
    const id = bridge.speak(text, lang, rate, 1, voice);
    
    // Set up event listener for this specific utterance.
    let settled = false;
    const settle = () => {
      if (!settled) {
        settled = true;
        window.removeEventListener("nomad-tts-event", listener);
        window.clearTimeout(timeoutId);
        onDone?.();
      }
    };
    
    const listener = (evt: Event) => {
      const e = evt as CustomEvent;
      if (e.detail?.id === id) {
        settle();
      }
    };
    
    window.addEventListener("nomad-tts-event", listener);
    
    // Fallback timeout in case the native side never reports back.
    // TTS estimate: 2500ms base + ~260ms per character.
    const timeoutId = window.setTimeout(() => settle(), 2500 + text.length * 260);
    
    return;
  }
  
  // Fallback to Web Speech API for browsers.
  const synth = typeof window !== "undefined" ? window.speechSynthesis : undefined;
  if (!synth) { onDone?.(); return; }
  synth.cancel();
  const u = new SpeechSynthesisUtterance(text);
  u.lang = lang;
  u.rate = rate;
  if (voice) {
    const v = synth.getVoices().find((x) => x.voiceURI === voice);
    if (v) u.voice = v;
  }
  u.onend = () => onDone?.();
  u.onerror = () => onDone?.();
  synth.speak(u);
}

/** Voice search recommendations for each language. */
const VOICE_SEARCH_HINTS: Record<string, string> = {
  ja: 'Search for "Japanese" or engine names like "Google Text-to-Speech"',
  ko: 'Search for "Korean" or "한국어"',
  zh: 'Search for "Chinese", "普通话", or "Mandarin"',
  "zh-CN": 'Search for "Chinese", "普通话", or "Mandarin"',
  "zh-TW": 'Search for "Traditional Chinese" or "繁體中文"',
  th: 'Search for "Thai" or "ไทย"',
  vi: 'Search for "Vietnamese" or "Tiếng Việt"',
  id: 'Search for "Indonesian" or "Bahasa Indonesia"',
  ms: 'Search for "Malay" or "Bahasa Melayu"',
  hi: 'Search for "Hindi" or "हिंदी"',
  ur: 'Search for "Urdu" or "اردو"',
  ar: 'Search for "Arabic" or "العربية"',
  tr: 'Search for "Turkish" or "Türkçe"',
  fr: 'Search for "French" or "Français"',
  de: 'Search for "German" or "Deutsch"',
  es: 'Search for "Spanish" or "Español"',
  pt: 'Search for "Portuguese" or "Português"',
  it: 'Search for "Italian" or "Italiano"',
  nl: 'Search for "Dutch" or "Nederlands"',
  sv: 'Search for "Swedish" or "Svenska"',
  no: 'Search for "Norwegian" or "Norsk"',
  da: 'Search for "Danish" or "Dansk"',
  fi: 'Search for "Finnish" or "Suomi"',
  pl: 'Search for "Polish" or "Polski"',
  cs: 'Search for "Czech" or "Čeština"',
  hu: 'Search for "Hungarian" or "Magyar"',
  ro: 'Search for "Romanian" or "Română"',
  el: 'Search for "Greek" or "Ελληνικά"',
  ru: 'Search for "Russian" or "Русский"',
  uk: 'Search for "Ukrainian" or "Українська"',
};

/** Gets the voice search hint for a language. */
export function voiceSearchHint(langCode: string): string {
  const code = langCode.split("-")[0] ?? "en";
  return VOICE_SEARCH_HINTS[langCode] ?? VOICE_SEARCH_HINTS[code] ?? 'Search for your language in the voice pack installer';
}

/** Opens the phone's voice-pack installer; false in a plain browser. */
export function openVoiceSettings(): boolean {
  const bridge = nativeBridge();
  if (!bridge?.openTtsSettings) return false;
  try { bridge.openTtsSettings(); return true; } catch { return false; }
}

/** Rough size of what this app keeps on the device: settings, journal, tour. */
export function storedBytes(): number {
  let bytes = 0;
  try {
    for (let i = 0; i < localStorage.length; i++) {
      const key = localStorage.key(i);
      if (!key?.startsWith("nomayd")) continue;
      bytes += 2 * ((localStorage.getItem(key) ?? "").length + key.length);
    }
  } catch { /* storage blocked */ }
  return bytes;
}
export const ALLERGENS = ["peanuts", "tree nuts", "shellfish", "fish", "dairy", "egg", "gluten", "soy", "sesame"];
export const DIETS = ["vegetarian", "vegan", "halal", "kosher", "pescatarian"];
export const LANGS: [string, string, string][] = [
  ["ja", "🇯🇵", "Japanese"], ["ko", "🇰🇷", "Korean"], ["zh-CN", "🇨🇳", "Chinese (Simplified)"], ["zh-TW", "🇹🇼", "Chinese (Traditional)"],
  ["th", "🇹🇭", "Thai"], ["vi", "🇻🇳", "Vietnamese"], ["id", "🇮🇩", "Indonesian"], ["ms", "🇲🇾", "Malay"], ["hi", "🇮🇳", "Hindi"],
  ["ur", "🇵🇰", "Urdu"], ["ar", "🇸🇦", "Arabic"], ["tr", "🇹🇷", "Turkish"], ["fr", "🇫🇷", "French"],
  ["de", "🇩🇪", "German"], ["es", "🇪🇸", "Spanish"], ["pt", "🇵🇹", "Portuguese"], ["it", "🇮🇹", "Italian"], ["nl", "🇳🇱", "Dutch"],
  ["sv", "🇸🇪", "Swedish"], ["no", "🇳🇴", "Norwegian"], ["da", "🇩🇰", "Danish"], ["fi", "🇫🇮", "Finnish"], ["pl", "🇵🇱", "Polish"],
  ["cs", "🇨🇿", "Czech"], ["hu", "🇭🇺", "Hungarian"], ["ro", "🇷🇴", "Romanian"], ["el", "🇬🇷", "Greek"], ["ru", "🇷🇺", "Russian"], ["uk", "🇺🇦", "Ukrainian"],
];
