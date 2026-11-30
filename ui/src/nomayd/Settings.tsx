import { AnimatePresence, motion } from "framer-motion";
import {
  ArrowLeft,
  BookOpen,
  Camera,
  ChevronRight,
  Cloud,
  Download,
  FileJson,
  Flame,
  Globe,
  HardDrive,
  Info,
  Mic,
  Moon,
  Plane,
  RotateCcw,
  ShieldAlert,
  Square,
  Trash2,
  Type,
  Volume2,
  Wifi,
} from "lucide-react";
import { useEffect, useState } from "react";
import { haptic } from "./data";
import { allergySegment } from "./order";
import type { Lang } from "./menus";
import {
  ALLERGENS,
  DIETS,
  DEFAULTS,
  LANGS,
  PACK_MB,
  TEXT_SIZES,
  downloadModel,
  openVoiceSettings,
  packsMb,
  resetSettings,
  setPack,
  setSettings,
  speakSample,
  storedBytes,
  useSettings,
  useSpeechStatus,
  voiceSearchHint,
  nativeBridge,
  type Settings as S,
} from "./settings";
import { feel } from "./sound";

const ALLERGY_LANGS: Lang[] = ["ja", "es", "zh", "ar", "ur"];

/** Sample order for the voice preview, in the language the trip is set to. */
const SAMPLES: Record<string, [string, string]> = {
  ja: ["ラーメンを二つください。", "ja-JP"],
  ko: ["라면 두 개 주세요.", "ko-KR"],
  zh: ["请给我两碗面。", "zh-CN"],
  th: ["ขอเส้นสองที่ครับ", "th-TH"],
  vi: ["Cho tôi hai bát phở.", "vi-VN"],
  id: ["Dua mangkuk mi, ya.", "id-ID"],
  ms: ["Dua mangkuk mi, ya.", "ms-MY"],
  hi: ["दो रामेन दीजिए।", "hi-IN"],
  ur: ["دو رامن دیں۔", "ur-PK"],
  ar: ["اثنين رامن لو سمحت.", "ar-SA"],
  tr: ["İki ramen, lütfen.", "tr-TR"],
  fr: ["Deux croque-monsieur, s'il vous plaît.", "fr-FR"],
  de: ["Zwei Ramen, bitte.", "de-DE"],
  es: ["Dos paellas, por favor.", "es-ES"],
  pt: ["Dois ramen, por favor.", "pt-PT"],
  it: ["Due ramen, per favore.", "it-IT"],
  nl: ["Twee ramen, alstublieft.", "nl-NL"],
  en: ["Two ramen, please.", "en-US"],
};

const sampleFor = (destLang: string): [string, string] => {
  if (destLang !== "auto")
    return SAMPLES[destLang] ?? SAMPLES[destLang.split("-")[0] ?? ""] ?? SAMPLES["en"]!;
  return SAMPLES["en"]!;
};

const sizeLabel = (bytes: number) =>
  bytes < 1024
    ? `${bytes} B`
    : bytes < 1024 * 1024
      ? `${Math.max(1, Math.round(bytes / 1024))} KB`
      : `${(bytes / 1024 / 1024).toFixed(1)} MB`;

export function SettingsScreen({
  onBack,
  onReplay,
  onClearHistory,
}: {
  onBack: () => void;
  onReplay: () => void;
  onClearHistory: () => void;
}) {
  const s = useSettings();
  const [confirm, setConfirm] = useState<null | "history" | "all" | "reset">(null);
  const [showVoiceHint, setShowVoiceHint] = useState(false);
  const [voices, setVoices] = useState<SpeechSynthesisVoice[]>([]);
  const [trying, setTrying] = useState(false);
  useEffect(() => {
    const synth = window.speechSynthesis;
    if (!synth) return;
    const f = () => setVoices(synth.getVoices());
    f();
    synth.addEventListener("voiceschanged", f);
    return () => synth.removeEventListener("voiceschanged", f);
  }, []);
  const set = (p: Partial<S>) => {
    feel.toggle();
    setSettings(p);
  };

  // Every section can go back to the shipped defaults, and says when it differs.
  const differs = (k: keyof S) => JSON.stringify(s[k]) !== JSON.stringify(DEFAULTS[k]);
  const resetKeys = (keys: (keyof S)[]) => {
    feel.remove();
    const patch = {} as Record<string, unknown>;
    keys.forEach((k) => {
      patch[k] = DEFAULTS[k];
    });
    setSettings(patch as Partial<S>);
  };
  const section = (keys: (keyof S)[]) => ({
    dirty: keys.some(differs),
    onReset: () => resetKeys(keys),
  });

  const langCode = s.destLang === "auto" ? "" : (s.destLang.split("-")[0] ?? "");
  const status = useSpeechStatus(langCode || "en");
  const [sample, sampleLang] = sampleFor(s.destLang);
  const renamed =
    s.destLang === "auto"
      ? "the menu's language"
      : (LANGS.find(([c]) => c === s.destLang)?.[2] ?? s.destLang);
  const matching = langCode
    ? voices.filter((v) => v.lang.toLowerCase().startsWith(langCode))
    : voices;
  const others = langCode ? voices.filter((v) => !v.lang.toLowerCase().startsWith(langCode)) : [];

  const tryVoice = () => {
    if (trying) {
      window.speechSynthesis?.cancel();
      setTrying(false);
      return;
    }
    feel.select();
    setTrying(true);
    speakSample(sample, sampleLang, s.rate, s.voice, () => setTrying(false));
    window.setTimeout(() => setTrying(false), 6000); // a voice that never reports back
  };

  const allergenPreview = ALLERGY_LANGS.includes(s.destLang as Lang)
    ? allergySegment(s.destLang as Lang, s.allergens)
    : null;
  const voiceProblem = status ? status.engine && !status.ready : false;
  const noVoices = voices.length === 0;

  const exportData = () => {
    const dump: Record<string, unknown> = {};
    for (let i = 0; i < localStorage.length; i++) {
      const k = localStorage.key(i);
      if (k?.startsWith("nomayd")) dump[k] = localStorage.getItem(k);
    }
    const url = URL.createObjectURL(
      new Blob([JSON.stringify(dump, null, 2)], { type: "application/json" }),
    );
    const a = document.createElement("a");
    a.href = url;
    a.download = "nomayd-data.json";
    a.click();
    URL.revokeObjectURL(url);
    feel.done();
  };

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <header className="flex items-center gap-3 px-4 pb-2 pr-14 pt-[max(env(safe-area-inset-top),0.75rem)]">
        <button
          aria-label="Back"
          onClick={() => {
            haptic(6);
            onBack();
          }}
          className="grid h-11 w-11 place-items-center rounded-full bg-card shadow-sm"
        >
          <ArrowLeft className="h-5 w-5" />
        </button>
        <div className="min-w-0">
          <p className="text-[11px] font-semibold uppercase tracking-[0.28em] text-accent-foreground/80">
            Réglages
          </p>
          <h1 className="font-display text-3xl leading-none">Settings</h1>
        </div>
      </header>
      <div className="min-h-0 flex-1 overflow-y-auto px-4 pb-10">
        <p className="flex items-start gap-2 rounded-2xl bg-secondary px-3 py-2 text-[11px] leading-relaxed text-secondary-foreground">
          <Info className="mt-px h-3.5 w-3.5 shrink-0" />
          <span>
            Everything saves the moment you tap it — no Save button, no account. Each row says what
            it does offline, and what stays on this phone.
          </span>
        </p>

        <ModelCard s={s} />

        <Section
          icon={Globe}
          title="Languages"
          summary={`Menu ${s.destLang === "auto" ? "auto-detect" : renamed} · App ${s.appLang === "system" ? "system" : s.appLang}`}
          {...section(["destLang", "appLang", "romanization", "english"])}
        >
          <Row
            icon={Globe}
            title="Menu language"
            sub="Auto-detect reads the script; a hint helps with look-alikes"
            hint={
              s.destLang === "auto"
                ? "Choose a language when two scripts are close — Japanese menus often carry Chinese characters."
                : `Hint set to ${renamed}: used for the voice and for allergy wording.`
            }
          >
            <select
              aria-label="Menu language"
              value={s.destLang}
              onChange={(e) => set({ destLang: e.target.value })}
              className="max-w-36 rounded-full bg-muted px-3 py-1.5 text-sm"
            >
              <option value="auto">Auto-detect</option>
              {LANGS.map(([c, f, n]) => (
                <option key={c} value={c}>
                  {f} {n}
                </option>
              ))}
            </select>
          </Row>
          <Row
            icon={Type}
            title="App language"
            sub="Interface only — a menu keeps its own language"
            hint="Translations arrive with the localized builds; this one is English."
          >
            <select
              aria-label="App language"
              value={s.appLang}
              onChange={(e) => set({ appLang: e.target.value })}
              className="max-w-36 rounded-full bg-muted px-3 py-1.5 text-sm"
            >
              <option value="system">System default</option>
              <option value="en">English</option>
              <option value="ja">日本語</option>
              <option value="ko">한국어</option>
              <option value="zh">中文</option>
              <option value="ar">العربية</option>
              <option value="hi">हिन्दी</option>
            </select>
          </Row>
          <Toggle
            title="Show pronunciation"
            sub="Romaji, pinyin and transliteration under local names"
            on={s.romanization}
            set={(v) => set({ romanization: v })}
          />
          <Toggle
            title="Show English"
            sub="English line under the spoken order and the dishes"
            on={s.english}
            set={(v) => set({ english: v })}
          />
        </Section>

        <Section
          icon={Volume2}
          title="Ordering & voice"
          summary={`${s.orderStyle === "polite" ? "Polite" : "Short"} · ${s.speakAloud ? "spoken aloud" : "shown only"} · ${s.rate.toFixed(2)}×`}
          {...section([
            "orderStyle",
            "speakAloud",
            "rate",
            "voice",
            "listenReply",
            "micTimeout",
            "cues",
          ])}
        >
          <Row
            icon={Volume2}
            title="Order style"
            sub={
              s.orderStyle === "polite"
                ? "Full polite sentence, greeting to thanks"
                : "Just the dish names, nothing around them"
            }
            hint={
              s.orderStyle === "polite"
                ? '"Perdone, ¿podemos pedir? … Eso es todo, gracias."'
                : '"Dos paellas." — faster, but reads as abrupt to some staff.'
            }
          >
            <div className="flex items-center gap-1.5">
              <Seg
                value={s.orderStyle}
                opts={[
                  ["polite", "Polite"],
                  ["short", "Short"],
                ]}
                set={(v) => set({ orderStyle: v })}
              />
              {s.orderStyle !== DEFAULTS.orderStyle && (
                <Pill
                  onClick={() => {
                    feel.toggle();
                    setSettings({ orderStyle: DEFAULTS.orderStyle });
                  }}
                  label="Default"
                />
              )}
            </div>
          </Row>
          <Toggle
            title="Speak order aloud"
            sub={
              s.speakAloud
                ? "The phone reads the order in the local language"
                : "Off: show the screen to the waiter instead"
            }
            on={s.speakAloud}
            set={(v) => set({ speakAloud: v })}
          />

          <div className="py-3">
            <div className="flex items-center justify-between gap-2">
              <p className="flex items-center gap-2 text-sm font-semibold">
                <Volume2 className="h-4 w-4 text-accent-foreground" />
                Speech speed
              </p>
              <div className="flex items-center gap-1.5">
                <span className="rounded-full bg-muted px-2 py-0.5 text-xs font-semibold tabular-nums">
                  {s.rate.toFixed(2)}×
                </span>
                {s.rate !== DEFAULTS.rate && (
                  <Pill
                    onClick={() => {
                      feel.toggle();
                      setSettings({ rate: DEFAULTS.rate });
                    }}
                    label="Default"
                  />
                )}
              </div>
            </div>
            <p className="text-xs text-muted-foreground">
              How fast the phone reads your order. Default {DEFAULTS.rate.toFixed(2)}× — a touch
              slow, easier for a waiter to follow.
            </p>
            <input
              aria-label="Speech speed"
              type="range"
              min={0.75}
              max={1.5}
              step={0.05}
              value={s.rate}
              onChange={(e) => setSettings({ rate: Number(e.target.value) })}
              onPointerUp={tryVoice}
              onKeyUp={tryVoice}
              className="mt-2 w-full accent-primary"
            />
            <div className="flex justify-between text-[10px] tabular-nums text-muted-foreground">
              <span>0.75× slower</span>
              <span>1.00× normal</span>
              <span>1.50× faster</span>
            </div>
            <div className="mt-2 flex items-center gap-2">
              <button
                onClick={tryVoice}
                aria-label={trying ? "Stop the voice test" : "Hear the speed"}
                className="flex items-center gap-1.5 rounded-full bg-primary px-3 py-1.5 text-xs font-semibold text-primary-foreground active:scale-95 transition"
              >
                {trying ? (
                  <Square className="h-3 w-3" fill="currentColor" />
                ) : (
                  <Volume2 className="h-3.5 w-3.5" />
                )}
                {trying ? "Stop" : "Try it"}
              </button>
              <span className="min-w-0 text-[11px] text-muted-foreground">
                “{sample}” ·{" "}
                {s.destLang === "auto" ? "English until a menu sets the language" : `in ${renamed}`}
                {s.speakAloud ? "" : " · speaking is off, so this test is the only sound"}
              </span>
            </div>
          </div>

          <Row
            icon={Volume2}
            title="Voice"
            sub={
              noVoices
                ? "No voices reported by this phone yet"
                : langCode
                  ? `${matching.length} of ${voices.length} voices fit ${renamed}`
                  : `${voices.length} voices on this phone`
            }
            hint={
              voiceProblem
                ? "No voice pack for this language yet — the phone stays silent until one is installed."
                : status?.voice
                  ? `Using ${status.voice} when speaking ${renamed}.`
                  : undefined
            }
          >
            <div className="flex items-center gap-1.5">
              {voiceProblem && (
                <Pill
                  onClick={() => {
                    feel.tap();
                    setShowVoiceHint(true);
                  }}
                  label="Install voice"
                  icon={Download}
                />
              )}
              <select
                aria-label="Voice"
                value={s.voice}
                onChange={(e) => set({ voice: e.target.value })}
                className="max-w-32 rounded-full bg-muted px-3 py-1.5 text-sm"
              >
                <option value="">Best for {renamed}</option>
                {matching.map((v) => (
                  <option key={v.voiceURI} value={v.voiceURI}>
                    {v.name} · {v.lang}
                  </option>
                ))}
                {others.length > 0 && (
                  <optgroup label="Other languages">
                    {others.map((v) => (
                      <option key={v.voiceURI} value={v.voiceURI}>
                        {v.name} · {v.lang}
                      </option>
                    ))}
                  </optgroup>
                )}
              </select>
              {s.speakAloud && (
                <button
                  onClick={tryVoice}
                  aria-label={trying ? "Stop the voice test" : "Hear the voice"}
                  className="flex items-center gap-1 rounded-full bg-primary px-2.5 py-1.5 text-xs font-semibold text-primary-foreground active:scale-95 transition"
                >
                  {trying ? (
                    <Square className="h-3 w-3" fill="currentColor" />
                  ) : (
                    <Volume2 className="h-3 w-3" />
                  )}
                </button>
              )}
            </div>
          </Row>
          <p className="py-2 text-[11px] leading-relaxed text-muted-foreground">
            {voiceProblem || noVoices
              ? "Voice packs live in the phone's text-to-speech settings, not in nomad.eat. Install one there and it appears here."
              : "Voices are the phone's own engines. nomad.eat never uploads speech; the text is spoken locally."}
          </p>

          <Toggle
            icon={Mic}
            title="Listen for waiter's reply"
            sub={
              s.listenReply
                ? "Mic opens after your order, transcribed on-device"
                : "Off: replies and questions stay your job to catch"
            }
            on={s.listenReply}
            set={(v) => set({ listenReply: v })}
          />
          <Row
            icon={Mic}
            title="Mic timeout"
            sub={
              s.listenReply
                ? "Stops listening after this much silence"
                : "Turn listening on to use the mic"
            }
            hint={
              s.listenReply ? "Adds a couple of seconds of grace after the last word." : undefined
            }
          >
            <div className="flex items-center gap-1.5">
              <Seg
                value={String(s.micTimeout)}
                opts={[
                  ["4", "4s"],
                  ["8", "8s"],
                  ["15", "15s"],
                ]}
                set={(v) => set({ micTimeout: Number(v) as 4 | 8 | 15 })}
                disabled={!s.listenReply}
              />
              {s.micTimeout !== DEFAULTS.micTimeout && (
                <Pill
                  onClick={() => {
                    feel.toggle();
                    setSettings({ micTimeout: DEFAULTS.micTimeout });
                  }}
                  label="Default"
                />
              )}
            </div>
          </Row>
          <Toggle
            title="Sound & haptic cues"
            sub="A tap or chime when speaking starts and ends"
            hint={
              s.cues
                ? undefined
                : "Haptics and the spoken order keep working; only the extra cues stop."
            }
            on={s.cues}
            set={(v) => set({ cues: v })}
          />
        </Section>

        <Section
          icon={Plane}
          title="Offline & AI"
          summary={`${s.cloud ? "Cloud fallback on" : "Strict offline"} · ${s.packs.length} ${s.packs.length === 1 ? "pack" : "packs"}${s.packs.length ? ` · ${packsMb(s.packs)} MB` : ""}`}
          {...section(["cloud", "showSource", "autoMatch"])}
        >
          <Toggle
            icon={Cloud}
            title="Use cloud AI when needed"
            sub={
              s.cloud
                ? "Hard menus go to cloud Gemini as text only"
                : "Strict offline — nothing about the menu leaves the phone"
            }
            hint={
              s.cloud
                ? "Used only when the on-device model can't read a page. Turn it off to refuse cloud entirely."
                : undefined
            }
            on={s.cloud}
            set={(v) => set({ cloud: v })}
          />
          <Toggle
            icon={Plane}
            title="Show which model answered"
            sub="A small ✈ on-device or ☁ cloud badge on results"
            on={s.showSource}
            set={(v) => set({ showSource: v })}
          />
          <Toggle
            icon={Wifi}
            title="Download on Wi-Fi only"
            sub="Model and language packs wait for Wi-Fi"
            hint="Roaming mobile data is expensive; packs keep waiting until Wi-Fi is back."
            on={s.wifiOnly}
            set={(v) => set({ wifiOnly: v })}
          />

          <div className="py-3">
            <div className="flex items-start justify-between gap-2">
              <div className="min-w-0">
                <p className="text-sm font-semibold">Language packs for your trip</p>
                <p className="text-xs text-muted-foreground">
                  Translation model for each language, ~{PACK_MB} MB each. Reading text from the
                  photo is built in; voices come from the phone.
                </p>
              </div>
              {s.packs.length > 0 && (
                <Pill
                  onClick={() => {
                    feel.remove();
                    setSettings({ packs: [], packsQueued: [] });
                  }}
                  label="Remove all"
                  danger
                />
              )}
            </div>
            <p className="mt-1 flex items-start gap-1.5 text-[11px] leading-relaxed text-muted-foreground">
              <Info className="mt-px h-3.5 w-3.5 shrink-0" />
              <span>
                Gemini Nano (the base model shown above) reads menu text from the photo — no
                download needed. Each language's translation pack is separate, ~{PACK_MB} MB. Voices
                are the phone's own TTS engines, chosen in Ordering &amp; voice. All three live in
                the phone's storage; clearing the journal does not free them.
              </span>
            </p>
            <div className="mt-2 divide-y divide-border rounded-2xl border border-border">
              {LANGS.slice(0, 12).map(([c, f, n]) => {
                const installed = s.packs.includes(c);
                const queued = s.packsQueued.includes(c);
                const mine =
                  c === s.destLang ||
                  (s.destLang !== "auto" && c.split("-")[0] === s.destLang.split("-")[0]);
                return (
                  <div
                    key={c}
                    className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-3 px-3 py-2"
                  >
                    <div className="min-w-0">
                      <p className="truncate text-sm font-semibold">
                        {f} {n}
                        {mine && (
                          <span className="ml-1.5 rounded-full bg-secondary px-1.5 py-0.5 align-middle text-[10px] font-semibold uppercase tracking-wide text-secondary-foreground">
                            your menu
                          </span>
                        )}
                      </p>
                      <p className="text-xs text-muted-foreground">
                        {installed
                          ? `On this phone · ${PACK_MB} MB`
                          : queued
                            ? "Downloading… keep the app open"
                            : `Not downloaded · ${PACK_MB} MB`}
                      </p>
                    </div>
                    <button
                      aria-pressed={installed}
                      onClick={() => {
                        (installed || queued ? feel.remove : feel.select)();
                        setPack(c, !(installed || queued));
                      }}
                      className={`rounded-full border px-3 py-1 text-xs font-semibold transition ${installed ? "border-primary bg-primary text-primary-foreground" : queued ? "border-border bg-muted text-muted-foreground" : "border-border bg-background"}`}
                    >
                      {installed ? "Downloaded" : queued ? "Cancel" : "Download"}
                    </button>
                  </div>
                );
              })}
            </div>
            <p className="mt-2 flex items-start gap-1.5 text-[11px] leading-relaxed text-muted-foreground">
              <HardDrive className="mt-px h-3.5 w-3.5 shrink-0" />
              <span>
                {s.packs.length || s.packsQueued.length
                  ? `${s.packs.length} ${s.packs.length === 1 ? "pack" : "packs"} marked · about ${packsMb(s.packs)} MB${s.packsQueued.length ? ` (+${packsMb(s.packsQueued)} MB downloading)` : ""} of phone storage.`
                  : "Nothing marked yet — download a pack before you fly, then translate once on Wi-Fi."}{" "}
                The phone fetches the model the first time it needs the language, so a pack may
                already be there.
              </span>
            </p>
          </div>

          <Toggle
            icon={Camera}
            title="Match menu colours automatically"
            sub="Read paper and ink colours from the photo"
            hint="Off: every menu uses the default bistro paper, which stays legible but loses the menu's own look."
            on={s.autoMatch}
            set={(v) => set({ autoMatch: v })}
          />
        </Section>

        <Section
          icon={ShieldAlert}
          title="Dietary & safety"
          summary={
            s.allergens.length
              ? `${s.allergens.length} ${s.allergens.length === 1 ? "allergen" : "allergens"}${s.allergyPrompt ? " · told to waiter" : ""}`
              : "No allergens set"
          }
          {...section(["diet", "spice", "allergyPrompt"])}
        >
          <div className="py-3">
            <p className="text-sm font-semibold">My allergens</p>
            <p className="text-xs text-muted-foreground">
              Dishes that contain them get a warning; they can also be spoken with every order
            </p>
            <div className="mt-2 flex flex-wrap gap-1.5">
              {ALLERGENS.map((a) => (
                <Chip
                  key={a}
                  on={s.allergens.includes(a)}
                  onClick={() =>
                    set({
                      allergens: s.allergens.includes(a)
                        ? s.allergens.filter((x) => x !== a)
                        : [...s.allergens, a],
                    })
                  }
                >
                  {a}
                </Chip>
              ))}
            </div>
            {allergenPreview && (
              <div className="mt-2 rounded-2xl border border-accent bg-card p-3 text-left">
                <p className="text-[10px] font-semibold uppercase tracking-[0.2em] text-muted-foreground">
                  What the waiter hears
                </p>
                <p dir="auto" className="mt-1 font-display text-lg leading-snug">
                  {allergenPreview.local}
                </p>
                <p className="mt-1 text-xs text-muted-foreground">{allergenPreview.english}</p>
              </div>
            )}
          </div>
          <Toggle
            icon={ShieldAlert}
            title="Tell the waiter my allergies"
            sub={
              s.allergens.length
                ? "Added to every order in the local language, spoken and shown"
                : "Pick your allergens above first"
            }
            hint={
              !s.allergens.length && s.allergyPrompt
                ? "With no allergen picked, nothing is added to the order — this toggle has nothing to say yet."
                : undefined
            }
            on={s.allergyPrompt}
            set={(v) => set({ allergyPrompt: v })}
          />
          <div className="py-3">
            <p className="text-sm font-semibold">Dietary preference</p>
            <p className="text-xs text-muted-foreground">Flags dishes that are unlikely to fit</p>
            <div className="mt-2 flex flex-wrap gap-1.5">
              {DIETS.map((a) => (
                <Chip
                  key={a}
                  on={s.diet.includes(a)}
                  onClick={() =>
                    set({
                      diet: s.diet.includes(a) ? s.diet.filter((x) => x !== a) : [...s.diet, a],
                    })
                  }
                >
                  {a}
                </Chip>
              ))}
            </div>
          </div>
          <Row
            icon={Flame}
            title="Spice tolerance"
            sub="Flags dishes hotter than this"
            hint={
              s.spice === 1
                ? "Mild: even a one-chilli dish gets a note."
                : s.spice === 3
                  ? "Hot: only the very hottest dishes get a note."
                  : undefined
            }
          >
            <div className="flex items-center gap-1.5">
              <Seg
                value={String(s.spice)}
                opts={[
                  ["1", "Mild"],
                  ["2", "Medium"],
                  ["3", "Hot"],
                ]}
                set={(v) => set({ spice: Number(v) as 1 | 2 | 3 })}
              />
              {s.spice !== DEFAULTS.spice && (
                <Pill
                  onClick={() => {
                    feel.toggle();
                    setSettings({ spice: DEFAULTS.spice });
                  }}
                  label="Default"
                />
              )}
            </div>
          </Row>
          <p className="my-2 flex gap-2 rounded-2xl bg-secondary p-3 text-xs text-secondary-foreground">
            <ShieldAlert className="h-4 w-4 shrink-0" />
            AI translations can be wrong; verify allergens with staff.
          </p>
        </Section>

        <Section
          icon={HardDrive}
          title="History & data"
          summary={s.saveMenus ? "Saving menus to journal" : "Not saving menus"}
          {...section(["saveMenus"])}
        >
          <Toggle
            icon={HardDrive}
            title="Save decoded menus"
            sub={
              s.saveMenus
                ? "Menus stay in your journal after a restart"
                : "Only the current session is kept"
            }
            hint={
              s.saveMenus ? undefined : "Photos already in the journal stay until you clear them."
            }
            on={s.saveMenus}
            set={(v) => set({ saveMenus: v })}
          />
          <p className="py-2 text-[11px] leading-relaxed text-muted-foreground">
            Journal, settings and tour progress take {sizeLabel(storedBytes())} on this phone. Menu
            photos are stored here, never uploaded.
          </p>
          <Action
            icon={Trash2}
            title="Clear history"
            sub="Remove saved menus from the journal"
            onClick={() => setConfirm("history")}
          />
          <Action
            icon={FileJson}
            title="Export my data"
            sub="Everything as a JSON file — settings and journal"
            onClick={exportData}
          />
          <Action
            icon={Trash2}
            title="Delete all app data"
            sub="Settings, journal and tour progress"
            danger
            onClick={() => setConfirm("all")}
          />
          <p className="py-3 text-xs leading-relaxed text-muted-foreground">
            Where your data goes: menu photos never leave the phone — text is read on-device. Cloud
            fallback sends only the menu text. Your voice is transcribed on-device. No accounts, no
            ads, no analytics.
          </p>
        </Section>

        <Section icon={Camera} title="Privacy & permissions" summary="Camera, microphone, policy">
          <Perm name="camera" icon={Camera} title="Camera" sub="To read menus" />
          <Perm name="microphone" icon={Mic} title="Microphone" sub="To hear the waiter's reply" />
          <p className="py-2 text-[11px] leading-relaxed text-muted-foreground">
            Granted once and kept by the phone. Blocked? Both live in the phone's own app settings.
          </p>
          <Action
            icon={BookOpen}
            title="Privacy policy"
            sub="nomayd.dev/privacy"
            onClick={() => window.open("https://nomayd.dev/privacy", "_blank")}
          />
          <Action
            icon={BookOpen}
            title="Open-source licences"
            sub="React, framer-motion, lucide and more"
            onClick={() => feel.tap()}
          />
        </Section>

        <Section
          icon={Moon}
          title="Appearance & accessibility"
          summary={`${s.theme === "system" ? "Auto" : s.theme === "light" ? "Light" : "Dark"} · ${TEXT_SIZES.find(([v]) => v === s.fontScale)?.[1] ?? "Standard"} text${s.contrast ? " · high contrast" : ""}`}
          {...section(["theme", "fontScale", "contrast"])}
        >
          <Row
            icon={Moon}
            title="Theme"
            sub="Parisian Bistro"
            hint={
              s.theme === "system"
                ? "Follows the phone's light or dark setting, switching at dusk."
                : undefined
            }
          >
            <div className="flex items-center gap-1.5">
              <Seg
                value={s.theme}
                opts={[
                  ["system", "Auto"],
                  ["light", "Light"],
                  ["dark", "Dark"],
                ]}
                set={(v) => set({ theme: v })}
              />
              {s.theme !== DEFAULTS.theme && (
                <Pill
                  onClick={() => {
                    feel.toggle();
                    setSettings({ theme: DEFAULTS.theme });
                  }}
                  label="Default"
                />
              )}
            </div>
          </Row>
          <div className="py-3">
            <div className="flex items-center justify-between gap-2">
              <p className="flex items-center gap-2 text-sm font-semibold">
                <Type className="h-4 w-4 text-accent-foreground" />
                Text size
              </p>
              {s.fontScale !== DEFAULTS.fontScale && (
                <Pill
                  onClick={() => {
                    feel.toggle();
                    setSettings({ fontScale: DEFAULTS.fontScale });
                  }}
                  label="Default"
                />
              )}
            </div>
            <div
              role="group"
              aria-label="Text size"
              className="mt-2 grid grid-cols-4 gap-1 rounded-2xl bg-secondary p-1"
            >
              {TEXT_SIZES.map(([v, n]) => (
                <button
                  key={n}
                  aria-pressed={s.fontScale === v}
                  onClick={() => set({ fontScale: v })}
                  className={`rounded-xl px-1 py-2 text-xs font-semibold transition ${s.fontScale === v ? "bg-card shadow-sm" : "text-muted-foreground"}`}
                >
                  {n}
                </button>
              ))}
            </div>
            <p className="mt-2 rounded-2xl bg-muted px-3 py-2 font-display text-lg">
              Café de Flore · Croissant &amp; Espresso
            </p>
            <p className="mt-1 text-[11px] text-muted-foreground">
              Large text grows labels and menu names; the order screen keeps its own big type either
              way.
            </p>
          </div>
          <Toggle
            title="High contrast"
            sub="Stronger ink and borders"
            on={s.contrast}
            set={(v) => set({ contrast: v })}
          />
          <Action
            icon={BookOpen}
            title="Replay the tour"
            sub="See the folio onboarding again"
            onClick={onReplay}
          />
        </Section>

        <Section icon={Info} title="About & reset" summary="How it works, fresh start">
          <p className="py-3 text-xs leading-relaxed text-muted-foreground">
            Read any menu → choose dishes → order out loud. Reading happens on the phone; speaking
            uses the phone's voices; cloud is only a fallback for hard pages and only sends text.
          </p>
          <Action
            icon={RotateCcw}
            title="Reset all settings"
            sub="Back to the shipped defaults, journal untouched"
            onClick={() => setConfirm("reset")}
          />
        </Section>
      </div>

      <AnimatePresence>
        {showVoiceHint && (
          <>
            <motion.div
              className="fixed inset-0 z-[80] bg-foreground/40"
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              onClick={() => setShowVoiceHint(false)}
            />
            <motion.div
              role="alertdialog"
              aria-label="Install voice"
              initial={{ opacity: 0, scale: 0.92 }}
              animate={{ opacity: 1, scale: 1 }}
              exit={{ opacity: 0, scale: 0.95 }}
              className="fixed left-1/2 top-1/2 z-[81] w-[min(22rem,88vw)] -translate-x-1/2 -translate-y-1/2 rounded-[1.75rem] bg-card p-6 shadow-soft"
            >
              <h2 className="font-display text-2xl">Install a voice pack</h2>
              <p className="mt-3 text-sm text-muted-foreground">
                {voiceSearchHint(s.destLang === "auto" ? "en" : s.destLang)}
              </p>
              <div className="mt-6 flex justify-end gap-2">
                <button
                  onClick={() => setShowVoiceHint(false)}
                  className="rounded-full px-4 py-2 font-semibold"
                >
                  Not now
                </button>
                <button
                  onClick={() => {
                    feel.select();
                    setShowVoiceHint(false);
                    if (!openVoiceSettings()) feel.remove();
                  }}
                  className="rounded-full px-4 py-2 font-semibold bg-primary text-primary-foreground"
                >
                  Open settings
                </button>
              </div>
            </motion.div>
          </>
        )}
        {confirm && (
          <>
            <motion.div
              className="fixed inset-0 z-[80] bg-foreground/40"
              initial={{ opacity: 0 }}
              animate={{ opacity: 1 }}
              exit={{ opacity: 0 }}
              onClick={() => setConfirm(null)}
            />
            <motion.div
              role="alertdialog"
              aria-label="Confirm"
              initial={{ opacity: 0, scale: 0.92 }}
              animate={{ opacity: 1, scale: 1 }}
              exit={{ opacity: 0, scale: 0.95 }}
              className="fixed left-1/2 top-1/2 z-[81] w-[min(22rem,88vw)] -translate-x-1/2 -translate-y-1/2 rounded-[1.75rem] bg-card p-6 shadow-soft"
            >
              <h2 className="font-display text-2xl">
                {confirm === "all"
                  ? "Delete all app data?"
                  : confirm === "reset"
                    ? "Reset every setting?"
                    : "Clear history?"}
              </h2>
              <p className="mt-2 text-sm text-muted-foreground">
                {confirm === "all"
                  ? "Your settings, journal and tour progress will be erased from this phone. Downloaded models stay in the phone's own storage."
                  : confirm === "reset"
                    ? "Theme, languages, voice, allergies and pack marks go back to defaults. Your journal, tour progress and the models already on the phone stay."
                    : "Saved menus disappear from your journal. Sample menus can be restored."}
              </p>
              <div className="mt-6 flex justify-end gap-2">
                <button
                  onClick={() => setConfirm(null)}
                  className="rounded-full px-4 py-2 font-semibold"
                >
                  Cancel
                </button>
                <button
                  onClick={() => {
                    if (confirm === "all") {
                      feel.remove();
                      const bridge = nativeBridge();
                      if (bridge?.deleteAllMenus) bridge.deleteAllMenus();
                      Object.keys(localStorage)
                        .filter((k) => k.startsWith("nomayd"))
                        .forEach((k) => localStorage.removeItem(k));
                      location.reload();
                    } else if (confirm === "reset") {
                      resetSettings();
                      feel.done();
                    } else {
                      feel.remove();
                      onClearHistory();
                    }
                    setConfirm(null);
                  }}
                  className={`rounded-full px-4 py-2 font-semibold ${confirm === "reset" ? "bg-primary text-primary-foreground" : "bg-destructive text-destructive-foreground"}`}
                >
                  {confirm === "all" ? "Delete" : confirm === "reset" ? "Reset" : "Clear"}
                </button>
              </div>
            </motion.div>
          </>
        )}
      </AnimatePresence>
    </div>
  );
}

/**
 * On-device model status. Nano is the base model that *reads* a menu photo into
 * dishes. It is not the voice, and it is not per language: the phone's voice
 * packs speak, and each language's translation model is its own pack.
 */
export function ModelCard({ s }: { s: S }) {
  const ready = s.model === "Available";
  const downloading = s.model === "Downloading";
  const unavailable = s.model === "Unavailable";
  const [note, setNote] = useState<string | null>(null);

  const get = () => {
    feel.select();
    if (!downloadModel()) {
      feel.remove();
      setNote(
        "This preview page cannot fetch it. In the installed app the phone's own AICore runs the download, and this card follows its progress.",
      );
      return;
    }
    setNote(null);
    setSettings({ model: "Downloading" });
  };

  const sub = ready
    ? "Ready — a menu photo decodes with no connection"
    : unavailable
      ? "This phone cannot run it — cloud reads the hard pages"
      : downloading
        ? "The phone is fetching it now · Wi-Fi recommended · keep using the app"
        : "Base model · the phone's AICore owns the download and the size";

  return (
    <div
      className={`mt-2 rounded-3xl p-5 ${ready ? "bg-primary text-primary-foreground" : "border border-border bg-card"}`}
    >
      <div className="flex items-center gap-3">
        <span
          className={`grid h-11 w-11 shrink-0 place-items-center rounded-full ${ready ? "bg-primary-foreground/15" : "bg-secondary"}`}
        >
          <Plane className="h-5 w-5" />
        </span>
        <div className="min-w-0 flex-1">
          <p className="font-display text-xl leading-tight">Gemini Nano · base model</p>
          <p className={`text-xs ${ready ? "opacity-80" : "text-muted-foreground"}`}>{sub}</p>
        </div>
        {s.model === "Downloadable" && (
          <button
            onClick={get}
            className="flex items-center gap-1.5 rounded-full bg-primary px-4 py-2 text-sm font-semibold text-primary-foreground active:scale-95 transition"
          >
            <Download className="h-4 w-4" />
            Get
          </button>
        )}
      </div>

      {downloading && (
        <div className="mt-4 h-1.5 overflow-hidden rounded-full bg-secondary">
          <motion.div
            className="h-full w-1/3 rounded-full bg-primary"
            animate={{ x: ["-110%", "330%"] }}
            transition={{ duration: 1.5, repeat: Infinity, ease: "linear" }}
          />
        </div>
      )}

      <div
        className={`mt-3 space-y-1.5 text-[11px] leading-relaxed ${ready ? "text-primary-foreground/85" : "text-muted-foreground"}`}
      >
        <p>
          <span className="font-semibold">What it does:</span> turns the text on a menu photo into
          dishes, prices and notes. Reading the letters off the photo is built in and needs neither
          this model nor a download.
        </p>
        <p>
          <span className="font-semibold">What it is not:</span> the voice. Speaking uses the
          phone's own voice packs — see Ordering &amp; voice, where a missing language says so
          instead of staying silent.
        </p>
        <p>
          <span className="font-semibold">Downloading it is one step, not the whole trip:</span> the
          base model covers any menu, but each language you want translated still needs its own ~
          {PACK_MB} MB translation pack in Offline &amp; AI.
        </p>
        {unavailable && (
          <p>
            Without it, a hard page goes to cloud Gemini as text only. Turn cloud fallback off in
            Offline &amp; AI to refuse that too.
          </p>
        )}
        {note && <p className="text-accent-foreground/90">{note}</p>}
      </div>
    </div>
  );
}

function Section({
  icon: I,
  title,
  summary,
  dirty,
  onReset,
  children,
}: {
  icon: Icon;
  title: string;
  summary: string;
  dirty?: boolean;
  onReset?: () => void;
  children: React.ReactNode;
}) {
  const [open, setOpen] = useState(false);
  return (
    <section className="mt-3 overflow-hidden rounded-3xl border border-border bg-card shadow-sm">
      <button
        aria-expanded={open}
        onClick={() => {
          feel.tap();
          setOpen((o) => !o);
        }}
        className="grid w-full grid-cols-[auto_minmax(0,1fr)_auto] items-center gap-3 p-4 text-left"
      >
        <span className="grid h-10 w-10 place-items-center rounded-full bg-secondary">
          <I className="h-4 w-4 text-accent-foreground" />
        </span>
        <span className="min-w-0">
          <span className="flex items-center gap-1.5">
            <span className="font-display text-lg leading-tight">{title}</span>
            {dirty && (
              <span
                aria-label="Differs from defaults"
                className="h-1.5 w-1.5 rounded-full bg-accent-foreground/70"
              />
            )}
          </span>
          <span className="block truncate text-xs text-muted-foreground">{summary}</span>
        </span>
        <motion.span
          animate={{ rotate: open ? 90 : 0 }}
          transition={{ type: "spring", stiffness: 400, damping: 30 }}
        >
          <ChevronRight className="h-4 w-4 text-muted-foreground" />
        </motion.span>
      </button>
      <AnimatePresence initial={false}>
        {open && (
          <motion.div
            initial={{ height: 0, opacity: 0 }}
            animate={{ height: "auto", opacity: 1 }}
            exit={{ height: 0, opacity: 0 }}
            transition={{ duration: 0.28, ease: [0.2, 0.8, 0.2, 1] }}
          >
            <div className="mx-4 border-t border-border">
              {dirty && onReset && (
                <div className="flex justify-end pt-2">
                  <button
                    onClick={onReset}
                    className="flex items-center gap-1 rounded-full px-2 py-1 text-[11px] font-semibold text-accent-foreground hover:bg-secondary"
                  >
                    <RotateCcw className="h-3 w-3" />
                    Reset this section
                  </button>
                </div>
              )}
              <div className="divide-y divide-border pb-1">{children}</div>
            </div>
          </motion.div>
        )}
      </AnimatePresence>
    </section>
  );
}
type Icon = typeof Globe;
function Row({
  icon: I,
  title,
  sub,
  hint,
  children,
}: {
  icon?: Icon;
  title: string;
  sub: string;
  hint?: string | undefined;
  children: React.ReactNode;
}) {
  return (
    <div className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-3 py-3">
      <div className="flex min-w-0 items-start gap-3">
        {I && <I className="mt-0.5 h-4 w-4 shrink-0 text-accent-foreground" />}
        <div className="min-w-0">
          <p className="text-sm font-semibold">{title}</p>
          <p className="text-xs text-muted-foreground">{sub}</p>
          {hint && (
            <p className="mt-0.5 text-[11px] leading-snug text-accent-foreground/80">{hint}</p>
          )}
        </div>
      </div>
      <div className="shrink-0">{children}</div>
    </div>
  );
}
function Toggle({
  icon,
  title,
  sub,
  hint,
  on,
  set,
}: {
  icon?: Icon;
  title: string;
  sub: string;
  hint?: string | undefined;
  on: boolean;
  set: (v: boolean) => void;
}) {
  return (
    <Row {...(icon ? { icon } : {})} title={title} sub={sub} {...(hint ? { hint } : {})}>
      <button
        role="switch"
        aria-checked={on}
        aria-label={title}
        onClick={() => set(!on)}
        className={`relative h-7 w-12 rounded-full transition-colors ${on ? "bg-primary" : "bg-muted"}`}
      >
        <motion.span
          layout
          transition={{ type: "spring", stiffness: 500, damping: 32 }}
          className={`absolute top-1 h-5 w-5 rounded-full bg-card shadow ${on ? "right-1" : "left-1"}`}
        />
      </button>
    </Row>
  );
}
function Seg<T extends string>({
  value,
  opts,
  set,
  disabled,
}: {
  value: T;
  opts: [T, string][];
  set: (v: T) => void;
  disabled?: boolean;
}) {
  return (
    <div
      className={`flex rounded-full p-0.5 text-xs font-semibold ${disabled ? "bg-muted/60" : "bg-muted"}`}
      aria-disabled={disabled}
    >
      {opts.map(([v, l]) => (
        <button
          key={v}
          aria-pressed={value === v}
          disabled={disabled}
          onClick={() => !disabled && value !== v && set(v)}
          className={`rounded-full px-2.5 py-1.5 transition ${value === v && !disabled ? "bg-card shadow-sm" : "text-muted-foreground"} disabled:opacity-40`}
        >
          {l}
        </button>
      ))}
    </div>
  );
}
function Chip({
  on,
  onClick,
  children,
}: {
  on: boolean;
  onClick: () => void;
  children: React.ReactNode;
}) {
  return (
    <button
      aria-pressed={on}
      onClick={onClick}
      className={`rounded-full border px-3 py-1 text-xs font-medium capitalize transition ${on ? "border-primary bg-primary text-primary-foreground" : "border-border bg-background"}`}
    >
      {children}
    </button>
  );
}
function Pill({
  onClick,
  label,
  danger,
  icon: I = RotateCcw,
}: {
  onClick: () => void;
  label: string;
  danger?: boolean;
  icon?: Icon;
}) {
  const Mark = danger ? Trash2 : I;
  return (
    <button
      onClick={onClick}
      aria-label={label}
      className={`flex items-center gap-1 rounded-full border px-2.5 py-1 text-[11px] font-semibold transition ${danger ? "border-destructive/40 text-destructive" : "border-border text-accent-foreground"}`}
    >
      <Mark className="h-3 w-3" />
      {label}
    </button>
  );
}
function Action({
  icon: I,
  title,
  sub,
  onClick,
  danger,
}: {
  icon: Icon;
  title: string;
  sub: string;
  onClick: () => void;
  danger?: boolean;
}) {
  return (
    <button
      onClick={() => {
        haptic(6);
        onClick();
      }}
      className="grid w-full grid-cols-[minmax(0,1fr)_auto] items-center gap-3 py-3 text-left"
    >
      <div className="flex min-w-0 items-center gap-3">
        <I
          className={`h-4 w-4 shrink-0 ${danger ? "text-destructive" : "text-accent-foreground"}`}
        />
        <div className="min-w-0">
          <p className={`text-sm font-semibold ${danger ? "text-destructive" : ""}`}>{title}</p>
          <p className="truncate text-xs text-muted-foreground">{sub}</p>
        </div>
      </div>
      <ChevronRight className="h-4 w-4 text-muted-foreground" />
    </button>
  );
}
function Perm({
  name,
  icon,
  title,
  sub,
}: {
  name: "camera" | "microphone";
  icon: Icon;
  title: string;
  sub: string;
}) {
  const [state, setState] = useState("checking");
  useEffect(() => {
    navigator.permissions
      ?.query({ name: name as PermissionName })
      .then((p) => {
        setState(p.state);
        p.onchange = () => setState(p.state);
      })
      .catch(() => setState("ask"));
  }, [name]);
  const label =
    state === "granted"
      ? "Allowed"
      : state === "denied"
        ? "Blocked — change in phone settings"
        : "Asks when needed";
  return (
    <Row icon={icon} title={title} sub={`${sub} · ${label}`}>
      <span
        className={`h-2.5 w-2.5 rounded-full ${state === "granted" ? "bg-jade" : state === "denied" ? "bg-destructive" : "bg-border"}`}
      />
    </Row>
  );
}
