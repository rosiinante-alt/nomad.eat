import { useSyncExternalStore } from "react";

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
  cloud: true, showSource: true, wifiOnly: true, model: "Downloadable", packs: [],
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
