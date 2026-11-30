import { useConnection } from "./connection";
import { AnimatePresence, motion } from "framer-motion";
import {
  ArrowLeft,
  Camera,
  Cloud,
  ImageUp,
  Keyboard,
  Maximize2,
  Mic,
  Plane,
  RefreshCw,
  Send,
  Volume2,
  WifiOff,
  X,
} from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { haptic } from "./data";
import { VOICE, type Lang } from "./menus";
import { useOnline, useSettings } from "./settings";
import { feel } from "./sound";
import { DecodeRitual } from "./Decoding";

/** Remembers that a permission was granted, so its reason sheet shows once. */
const CAMERA_OK = "nomayd-consent-camera";
const MIC_OK = "nomayd-consent-mic";

function allowed(key: string): boolean {
  try {
    return localStorage.getItem(key) === "1";
  } catch {
    return false;
  }
}

function remember(key: string) {
  try {
    localStorage.setItem(key, "1");
  } catch {
    /* storage full — the sheet simply shows again */
  }
}

/** Persistent ✈ On-device / ☁ Cloud indicator. */
export function NetBadge({ className = "" }: { className?: string }) {
  const c = useConnection();
  const cloud = c.mode === "cloud";
  const Icon =
    c.mode === "cloud"
      ? Cloud
      : c.mode === "offline"
        ? WifiOff
        : c.mode === "syncing"
          ? RefreshCw
          : Plane;
  return (
    <span
      className={`inline-flex shrink-0 items-center gap-1 rounded-full px-2.5 py-1 text-[11px] font-semibold ${cloud ? "bg-secondary text-secondary-foreground" : "bg-jade/15 text-foreground"} ${className}`}
      aria-label={c.description}
    >
      <Icon
        className={`h-3 w-3 ${cloud ? "" : "text-jade"} ${c.mode === "syncing" ? "animate-spin" : ""}`}
      />
      {c.label}
    </span>
  );
}

/** Speak one line with the phone's voice in the given language. */
export function say(text: string, lang: Lang | string, rate = 0.9) {
  const synth = typeof window !== "undefined" ? window.speechSynthesis : undefined;
  if (!synth) return;
  synth.cancel();
  const u = new SpeechSynthesisUtterance(text);
  u.lang = (VOICE as Record<string, string>)[lang] ?? lang;
  u.rate = rate;
  synth.speak(u);
}

type Phrase = { local: string; romanized: string; english: string };
const PHRASES: Record<Lang, Phrase[]> = {
  ja: [
    {
      local: "お会計をお願いします。",
      romanized: "Okaikei o onegai shimasu.",
      english: "The bill, please.",
    },
    { local: "お水をください。", romanized: "Omizu o kudasai.", english: "Water, please." },
    {
      local: "トイレはどこですか？",
      romanized: "Toire wa doko desu ka?",
      english: "Where is the restroom?",
    },
    {
      local: "辛くしないでください。",
      romanized: "Karaku shinaide kudasai.",
      english: "Not spicy, please.",
    },
    {
      local: "肉は食べられません。",
      romanized: "Niku wa taberaremasen.",
      english: "I can't eat meat.",
    },
    {
      local: "おいしかったです。ごちそうさまでした。",
      romanized: "Oishikatta desu. Gochisōsama deshita.",
      english: "It was delicious, thank you.",
    },
  ],
  es: [
    {
      local: "La cuenta, por favor.",
      romanized: "La cuenta, por favor.",
      english: "The bill, please.",
    },
    { local: "Agua, por favor.", romanized: "Agua, por favor.", english: "Water, please." },
    {
      local: "¿Dónde está el baño?",
      romanized: "¿Dónde está el baño?",
      english: "Where is the restroom?",
    },
    {
      local: "Sin picante, por favor.",
      romanized: "Sin picante, por favor.",
      english: "Not spicy, please.",
    },
    { local: "Soy vegetariano.", romanized: "Soy vegetariano.", english: "I'm vegetarian." },
    {
      local: "Estaba delicioso, gracias.",
      romanized: "Estaba delicioso, gracias.",
      english: "It was delicious, thank you.",
    },
  ],
  zh: [
    { local: "买单。", romanized: "Mǎidān.", english: "The bill, please." },
    {
      local: "请给我一杯水。",
      romanized: "Qǐng gěi wǒ yì bēi shuǐ.",
      english: "A glass of water, please.",
    },
    {
      local: "洗手间在哪里？",
      romanized: "Xǐshǒujiān zài nǎlǐ?",
      english: "Where is the restroom?",
    },
    { local: "不要辣。", romanized: "Bú yào là.", english: "Not spicy, please." },
    { local: "我不吃肉。", romanized: "Wǒ bù chī ròu.", english: "I don't eat meat." },
    { local: "很好吃，谢谢！", romanized: "Hěn hǎochī, xièxie!", english: "Delicious, thank you!" },
  ],
  ar: [
    { local: "الحساب لو سمحت.", romanized: "Il-ḥisāb law samaḥt.", english: "The bill, please." },
    { local: "مية لو سمحت.", romanized: "Mayya law samaḥt.", english: "Water, please." },
    { local: "فين الحمام؟", romanized: "Fēn il-ḥammām?", english: "Where is the restroom?" },
    { local: "من غير شطة.", romanized: "Min ghēr shaṭṭa.", english: "Not spicy, please." },
    { local: "أنا نباتي.", romanized: "Ana nabāti.", english: "I'm vegetarian." },
    {
      local: "الأكل حلو، شكراً.",
      romanized: "Il-akl ḥilw, shukran.",
      english: "The food was great, thanks.",
    },
  ],
  ur: [
    { local: "بل لے آئیں۔", romanized: "Bill le aaein.", english: "The bill, please." },
    { local: "پانی دے دیں۔", romanized: "Paani de dein.", english: "Water, please." },
    {
      local: "واش روم کہاں ہے؟",
      romanized: "Washroom kahan hai?",
      english: "Where is the restroom?",
    },
    { local: "مرچ کم رکھیں۔", romanized: "Mirch kam rakhein.", english: "Less spicy, please." },
    {
      local: "میں گوشت نہیں کھاتا۔",
      romanized: "Main gosht nahin khaata.",
      english: "I don't eat meat.",
    },
    {
      local: "بہت مزیدار تھا، شکریہ۔",
      romanized: "Bohat mazedaar tha, shukriya.",
      english: "It was delicious, thank you.",
    },
  ],
};
const LANG_NAME: Record<Lang, string> = {
  ja: "日本語",
  es: "Español",
  zh: "中文",
  ar: "العربية",
  ur: "اردو",
};

export function Phrasebook({
  lang: initial,
  onBack,
  onShow,
}: {
  lang: Lang;
  onBack: () => void;
  onShow: (text: string, sub: string) => void;
}) {
  const [lang, setLang] = useState<Lang>(initial);
  const s = useSettings();
  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <Head title="Phrasebook" kicker="Les mots" onBack={onBack} />
      <div className="flex gap-1.5 overflow-x-auto px-4 pb-3">
        {(Object.keys(PHRASES) as Lang[]).map((l) => (
          <button
            key={l}
            aria-pressed={lang === l}
            onClick={() => {
              feel.toggle();
              setLang(l);
            }}
            className={`shrink-0 rounded-full px-4 py-2 text-sm font-semibold transition ${lang === l ? "bg-primary text-primary-foreground" : "bg-card text-muted-foreground"}`}
          >
            {LANG_NAME[l]}
          </button>
        ))}
      </div>
      <ul className="min-h-0 flex-1 overflow-y-auto px-4 pb-10">
        {PHRASES[lang].map((p, i) => (
          <motion.li
            key={lang + i}
            initial={{ opacity: 0, y: 8 }}
            animate={{ opacity: 1, y: 0 }}
            transition={{ delay: i * 0.04 }}
            className="mb-2 grid grid-cols-[minmax(0,1fr)_auto] items-center gap-3 rounded-3xl border border-border bg-card p-4"
          >
            <div className="min-w-0">
              <p className="text-xs text-muted-foreground">{p.english}</p>
              <p dir="auto" className="mt-1 font-jp text-xl font-bold leading-snug">
                {p.local}
              </p>
              {s.romanization && p.romanized !== p.local && (
                <p className="mt-0.5 text-xs text-muted-foreground">{p.romanized}</p>
              )}
            </div>
            <div className="flex shrink-0 gap-1.5">
              <button
                aria-label={`Show ${p.english}`}
                onClick={() => {
                  feel.tap();
                  onShow(p.local, p.romanized);
                }}
                className="grid h-10 w-10 place-items-center rounded-full bg-muted"
              >
                <Maximize2 className="h-4 w-4" />
              </button>
              <button
                aria-label={`Say ${p.english}`}
                onClick={() => {
                  feel.select();
                  say(p.local, lang, s.rate);
                }}
                className="grid h-10 w-10 place-items-center rounded-full bg-primary text-primary-foreground"
              >
                <Volume2 className="h-4 w-4" />
              </button>
            </div>
          </motion.li>
        ))}
      </ul>
    </div>
  );
}

/** Full-screen giant text for the waiter to read. */
export function ShowToWaiter({
  text,
  sub,
  onClose,
}: {
  text: string | null;
  sub?: string;
  onClose: () => void;
}) {
  const size =
    (text?.length ?? 0) > 360
      ? "text-[1.35rem] leading-[1.55]"
      : (text?.length ?? 0) > 180
        ? "text-[1.8rem] leading-[1.45]"
        : "text-[2.6rem] leading-[1.35]";
  return (
    <AnimatePresence>
      {text && (
        <motion.div
          role="dialog"
          aria-label="Show to waiter"
          initial={{ opacity: 0 }}
          animate={{ opacity: 1 }}
          exit={{ opacity: 0 }}
          onClick={onClose}
          className="fixed inset-0 z-[90] mx-auto max-w-[440px] overflow-y-auto bg-primary text-primary-foreground"
        >
          <button
            aria-label="Close"
            onClick={onClose}
            className="absolute right-4 top-[max(env(safe-area-inset-top),1rem)] z-10 grid h-11 w-11 place-items-center rounded-full bg-primary-foreground/15"
          >
            <X className="h-5 w-5" />
          </button>
          <div className="flex min-h-full flex-col justify-center px-6 py-20">
            <motion.p
              dir="auto"
              initial={{ scale: 0.97 }}
              animate={{ scale: 1 }}
              className={`font-jp font-bold ${size}`}
            >
              {text}
            </motion.p>
            {sub && <p className="mt-6 text-sm leading-relaxed opacity-75">{sub}</p>}
            <p className="mt-10 text-center text-xs opacity-60">Tap anywhere to close</p>
          </div>
        </motion.div>
      )}
    </AnimatePresence>
  );
}

/** Android-style permission rationale before the browser prompt. */
export function Rationale({
  open,
  kind,
  onAllow,
  onCancel,
}: {
  open: boolean;
  kind: "camera" | "mic";
  onAllow: () => void;
  onCancel: () => void;
}) {
  const cam = kind === "camera";
  return (
    <AnimatePresence>
      {open && (
        <>
          <motion.div
            className="fixed inset-0 z-[80] bg-foreground/40"
            initial={{ opacity: 0 }}
            animate={{ opacity: 1 }}
            exit={{ opacity: 0 }}
            onClick={onCancel}
          />
          <motion.div
            role="alertdialog"
            aria-label={cam ? "Camera access" : "Microphone access"}
            initial={{ y: "100%" }}
            animate={{ y: 0 }}
            exit={{ y: "100%" }}
            transition={{ type: "spring", stiffness: 420, damping: 34 }}
            className="fixed inset-x-0 bottom-0 z-[81] mx-auto max-w-[440px] rounded-t-[1.75rem] bg-card px-6 pb-[max(env(safe-area-inset-bottom),1.5rem)] pt-6"
          >
            <span className="grid h-14 w-14 place-items-center rounded-full bg-secondary">
              {cam ? <Camera className="h-6 w-6" /> : <Mic className="h-6 w-6" />}
            </span>
            <h2 className="mt-4 font-display text-2xl">
              {cam ? "Let nomad.eat see the menu" : "Let nomad.eat hear the waiter"}
            </h2>
            <p className="mt-2 text-sm text-muted-foreground">
              {cam
                ? "The camera reads the menu text right on your phone. Photos are never uploaded."
                : "The mic listens only after your order, and speech is transcribed on-device."}
            </p>
            <div className="mt-6 grid grid-cols-2 gap-3">
              <button onClick={onCancel} className="rounded-2xl bg-muted py-4 font-semibold">
                Not now
              </button>
              <button
                onClick={onAllow}
                className="rounded-2xl bg-primary py-4 font-semibold text-primary-foreground shadow-soft"
              >
                Continue
              </button>
            </div>
          </motion.div>
        </>
      )}
    </AnimatePresence>
  );
}

function Head({ title, kicker, onBack }: { title: string; kicker: string; onBack: () => void }) {
  return (
    <header className="flex items-center gap-3 px-4 pb-3 pr-14 pt-[max(env(safe-area-inset-top),0.75rem)]">
      <button
        aria-label="Back"
        onClick={() => {
          haptic(6);
          onBack();
        }}
        className="grid h-11 w-11 shrink-0 place-items-center rounded-full bg-card shadow-sm"
      >
        <ArrowLeft className="h-5 w-5" />
      </button>
      <div className="min-w-0">
        <p className="text-[11px] font-semibold uppercase tracking-[0.28em] text-accent-foreground/80">
          {kicker}
        </p>
        <h1 className="truncate font-display text-3xl leading-none">{title}</h1>
      </div>
      <NetBadge className="ml-auto" />
    </header>
  );
}

/** Live viewfinder with reticle + laser sweep; gallery upload; demo fallback. */
export function ScanScreen({
  onBack,
  onDemo,
  chips,
  onScanned,
}: {
  onBack: () => void;
  onDemo: () => void;
  chips: string[];
  onScanned?: (id: string) => void;
}) {
  const video = useRef<HTMLVideoElement>(null);
  const native = useRef(false);
  // Once the camera has been allowed it keeps working for the life of the
  // install: the reason sheet is a first-run step, not a gate on every scan.
  const [ask, setAsk] = useState(() => !allowed(CAMERA_OK));
  const [state, setState] = useState<"idle" | "live" | "denied" | "decoding">("idle");
  const [stage, setStage] = useState<string | null>(null);
  const [photo, setPhoto] = useState<string | null>(null);
  const [problem, setProblem] = useState("");
  const stream = useRef<MediaStream | null>(null);
  useEffect(() => () => stream.current?.getTracks().forEach((t) => t.stop()), []);
  // What the phone is doing right now — shown instead of a guessed stage list.
  useEffect(() => {
    if (state !== "decoding" || !native.current) return;
    const sub = (
      window as unknown as { __nomadScanStage?: (fn: (e: { stage: string }) => void) => () => void }
    ).__nomadScanStage;
    if (!sub) return;
    return sub((e) => setStage(e.stage));
  }, [state]);
  const start = async () => {
    setAsk(false);
    try {
      const s = await navigator.mediaDevices.getUserMedia({
        video: { facingMode: "environment", width: { ideal: 3840 }, height: { ideal: 2160 } },
      });
      remember(CAMERA_OK);
      stream.current = s;
      if (video.current) {
        video.current.srcObject = s;
        await video.current.play();
      }
      setState("live");
    } catch {
      // Still blocked: the sheet comes back next time so the traveller can retry.
      setAsk(true);
      setState("denied");
      haptic([30, 40, 30]);
    }
  };
  // Allowed before: open straight onto the live viewfinder.
  useEffect(() => {
    if (allowed(CAMERA_OK)) void start();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);
  /** Hands the photo to the phone's on-device pipeline, or falls back to the demo. */
  const decode = () => {
    feel.done();
    stream.current?.getTracks().forEach((t) => t.stop());
    setProblem("");
    setStage(null);
    setState("decoding");
    native.current = false;
    const hook = (
      window as unknown as {
        __nomadDecode?: (src: {
          kind: "camera" | "gallery";
          dataUrl: string | null;
        }) => Promise<string | null>;
      }
    ).__nomadDecode;
    if (!hook || !onScanned) return;
    let dataUrl: string | null = null;
    if (photo) dataUrl = photo;
    else if (video.current && video.current.videoWidth > 0) {
      const c = document.createElement("canvas");
      c.width = video.current.videoWidth;
      c.height = video.current.videoHeight;
      c.getContext("2d")!.drawImage(video.current, 0, 0);
      dataUrl = c.toDataURL("image/jpeg", 0.92);
    }
    if (!dataUrl) {
      setState("idle");
      setProblem("Point the camera at the menu, then take the shot.");
      haptic([30, 40, 30]);
      return;
    }
    native.current = true;
    hook({ kind: photo ? "gallery" : "camera", dataUrl })
      .then((id) => {
        if (id) {
          onScanned(id);
          return;
        }
        setState("idle");
        haptic([30, 40, 30]);
      })
      .catch((e) => {
        setState("idle");
        // Giving up on purpose is not an error to explain.
        const message = e?.message || "Could not read that menu — try a straighter, closer shot.";
        setProblem(/cancel/i.test(message) ? "" : message);
        haptic([30, 40, 30]);
      });
  };
  /** The traveller gave up: stop the phone's work and go back to the viewfinder. */
  const cancel = () => {
    (window as unknown as { __nomadCancelScans?: () => void }).__nomadCancelScans?.();
    setStage(null);
    setState("idle");
  };
  const demo = () => {
    feel.done();
    stream.current?.getTracks().forEach((t) => t.stop());
    native.current = false;
    setProblem("");
    setState("decoding");
  };
  return (
    <div className="relative flex min-h-0 flex-1 flex-col">
      <Head title="Scan a menu" kicker="Le scanner" onBack={onBack} />
      <div className="relative mx-4 min-h-0 flex-1 overflow-hidden rounded-[2rem] bg-primary">
        <video
          ref={video}
          playsInline
          muted
          className={`absolute inset-0 h-full w-full object-cover ${state === "live" ? "" : "hidden"}`}
        />
        {photo && (
          <img
            src={photo}
            alt="Your menu photo"
            className="absolute inset-0 h-full w-full object-cover"
          />
        )}
        <div className="absolute inset-8 rounded-3xl">
          {[
            "left-0 top-0 border-l-4 border-t-4 rounded-tl-3xl",
            "right-0 top-0 border-r-4 border-t-4 rounded-tr-3xl",
            "bottom-0 left-0 border-b-4 border-l-4 rounded-bl-3xl",
            "bottom-0 right-0 border-b-4 border-r-4 rounded-br-3xl",
          ].map((c) => (
            <motion.span
              key={c}
              className={`absolute h-10 w-10 border-primary-foreground ${c}`}
              animate={{ opacity: [0.5, 1, 0.5] }}
              transition={{ duration: 1.6, repeat: Infinity }}
            />
          ))}
          <motion.span
            className="absolute inset-x-2 h-0.5 rounded-full bg-accent shadow-[0_0_18px_4px] shadow-accent/60"
            animate={{ top: ["4%", "96%", "4%"] }}
            transition={{
              duration: state === "decoding" ? 1 : 2.6,
              repeat: Infinity,
              ease: "easeInOut",
            }}
          />
        </div>
        {state !== "live" && !photo && (
          <div className="absolute inset-0 grid place-items-center px-10 text-center text-primary-foreground">
            <p className="text-sm opacity-80">
              {state === "denied"
                ? "Camera is blocked. Pick a photo from your gallery or try the demo menu."
                : "Point at the menu and hold steady."}
            </p>
          </div>
        )}
        <AnimatePresence>
          {problem && state === "idle" && (
            <motion.div
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0 }}
              className="absolute inset-x-4 bottom-4 rounded-2xl bg-card p-4 text-foreground"
            >
              <p className="text-sm font-semibold">{problem}</p>
            </motion.div>
          )}
        </AnimatePresence>
      </div>
      <div className="grid grid-cols-[1fr_auto_1fr] items-center px-8 pb-[max(env(safe-area-inset-bottom),1.5rem)] pt-5">
        <label
          className="grid h-12 w-12 cursor-pointer place-items-center rounded-full bg-card shadow-sm"
          aria-label="Pick from gallery"
        >
          <ImageUp className="h-5 w-5" />
          <input
            type="file"
            accept="image/*"
            className="hidden"
            onChange={(e) => {
              const f = e.target.files?.[0];
              if (!f) return;
              const reader = new FileReader();
              reader.onload = (evt) => {
                setPhoto(String(evt.target?.result ?? ""));
                setProblem("");
                feel.select();
              };
              reader.readAsDataURL(f);
            }}
          />
        </label>
        <button
          aria-label="Capture menu"
          onClick={
            state === "live" || photo
              ? decode
              : () => (allowed(CAMERA_OK) ? void start() : setAsk(true))
          }
          className="grid h-20 w-20 place-items-center rounded-full bg-primary text-primary-foreground shadow-soft ring-[8px] ring-card active:scale-95 transition"
        >
          <Camera className="h-7 w-7" />
        </button>
        <button onClick={demo} className="justify-self-end text-sm font-semibold">
          Try demo
        </button>
      </div>
      <Rationale open={ask} kind="camera" onAllow={start} onCancel={() => setAsk(false)} />
      {state === "decoding" && (
        <DecodeRitual
          chips={chips}
          live={native.current ? { stage } : undefined}
          onCancel={native.current ? cancel : undefined}
          onDone={() => {
            if (!native.current) onDemo();
          }}
        />
      )}
    </div>
  );
}

type SR = {
  lang: string;
  interimResults: boolean;
  continuous: boolean;
  start: () => void;
  stop: () => void;
  onresult:
    | ((e: {
        results: ArrayLike<ArrayLike<{ transcript: string }> & { isFinal: boolean }>;
      }) => void)
    | null;
  onerror: (() => void) | null;
  onend: (() => void) | null;
};

const REPLIES: Record<
  Lang,
  { heard: string; romanized: string; english: string; suggestions: Phrase[] }
> = {
  ja: {
    heard: "お飲み物はいかがですか？",
    romanized: "Onomimono wa ikaga desu ka?",
    english: "Would you like something to drink?",
    suggestions: [
      {
        local: "お水で大丈夫です。",
        romanized: "Omizu de daijōbu desu.",
        english: "Water is fine.",
      },
      { local: "いいえ、結構です。", romanized: "Iie, kekkō desu.", english: "No, thank you." },
      { local: "お茶をください。", romanized: "Ocha o kudasai.", english: "Tea, please." },
    ],
  },
  es: {
    heard: "¿Algo para beber?",
    romanized: "¿Algo para beber?",
    english: "Anything to drink?",
    suggestions: [
      { local: "Agua, por favor.", romanized: "Agua, por favor.", english: "Water, please." },
      { local: "No, gracias.", romanized: "No, gracias.", english: "No, thank you." },
      {
        local: "Una copa de vino tinto.",
        romanized: "Una copa de vino tinto.",
        english: "A glass of red wine.",
      },
    ],
  },
  zh: {
    heard: "要辣的吗？",
    romanized: "Yào là de ma?",
    english: "Do you want it spicy?",
    suggestions: [
      { local: "微辣。", romanized: "Wēi là.", english: "Mildly spicy." },
      { local: "不要辣。", romanized: "Bú yào là.", english: "Not spicy." },
      { local: "特辣！", romanized: "Tè là!", english: "Extra spicy!" },
    ],
  },
  ar: {
    heard: "تحب تشرب حاجة؟",
    romanized: "Tḥebb tishrab ḥāga?",
    english: "Would you like a drink?",
    suggestions: [
      { local: "مية بس.", romanized: "Mayya bass.", english: "Just water." },
      { local: "لا، شكراً.", romanized: "La, shukran.", english: "No, thanks." },
      { local: "شاي لو سمحت.", romanized: "Shāy law samaḥt.", english: "Tea, please." },
    ],
  },
  ur: {
    heard: "کچھ پینے کے لیے؟",
    romanized: "Kuch peene ke liye?",
    english: "Something to drink?",
    suggestions: [
      { local: "پانی ٹھیک ہے۔", romanized: "Paani theek hai.", english: "Water is fine." },
      { local: "نہیں، شکریہ۔", romanized: "Nahin, shukriya.", english: "No, thank you." },
      { local: "ایک چائے۔", romanized: "Aik chai.", english: "One tea." },
    ],
  },
};

/** A scanned menu can be in any language; the reply loop still has to work. */
const REPLY_FALLBACK = {
  heard: "Anything else?",
  romanized: "Anything else?",
  english: "Anything else?",
  suggestions: [
    { local: "Water, please.", romanized: "Water, please.", english: "Water, please." },
    { local: "No, thank you.", romanized: "No, thank you.", english: "No, thank you." },
    { local: "The bill, please.", romanized: "The bill, please.", english: "The bill, please." },
  ],
};

/** Waiter reply loop: mic orb → transcript → suggested answers; typed fallback when STT fails. */
export function ListenScreen({
  lang,
  onBack,
  onShow,
}: {
  lang: Lang;
  onBack: () => void;
  onShow: (t: string, s: string) => void;
}) {
  const s = useSettings();
  const [ask, setAsk] = useState(() => !allowed(MIC_OK));
  const [phase, setPhase] = useState<"idle" | "listening" | "heard" | "failed">("idle");
  const [partial, setPartial] = useState("");
  const [typed, setTyped] = useState("");
  const rec = useRef<SR | null>(null);
  const r = (REPLIES as Record<string, typeof REPLY_FALLBACK>)[lang] ?? REPLY_FALLBACK;
  useEffect(() => () => rec.current?.stop(), []);

  const listen = () => {
    setAsk(false);
    remember(MIC_OK);
    setPartial("");
    setPhase("listening");
    haptic([10, 30, 10]);
    const W = window as unknown as {
      SpeechRecognition?: new () => SR;
      webkitSpeechRecognition?: new () => SR;
    };
    const Ctor = W.SpeechRecognition ?? W.webkitSpeechRecognition;
    if (!Ctor) {
      window.setTimeout(() => setPhase("failed"), 2200);
      return;
    }
    const sr = new Ctor();
    rec.current = sr;
    sr.lang = (VOICE as Record<string, string>)[lang] ?? lang;
    sr.interimResults = true;
    sr.continuous = false;
    let got = false;
    const t = window.setTimeout(() => sr.stop(), s.micTimeout * 1000);
    sr.onresult = (e) => {
      const res = e.results[e.results.length - 1];
      const txt = res?.[0]?.transcript ?? "";
      setPartial(txt);
      if (res?.isFinal) {
        got = true;
        haptic(20);
        setPhase("heard");
      }
    };
    sr.onerror = () => {
      window.clearTimeout(t);
      setPhase("failed");
      haptic([30, 40, 30]);
    };
    sr.onend = () => {
      window.clearTimeout(t);
      if (!got) setPhase((p) => (p === "listening" ? "failed" : p));
    };
    try {
      sr.start();
    } catch {
      setPhase("failed");
    }
  };

  // The mic was allowed before: this screen exists to listen, so it starts.
  useEffect(() => {
    if (allowed(MIC_OK)) listen();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <Head title="Waiter's reply" kicker="La réponse" onBack={onBack} />
      <div className="min-h-0 flex-1 overflow-y-auto px-4 pb-6">
        <div className="relative grid h-64 place-items-center overflow-hidden rounded-[2rem] bg-primary text-primary-foreground">
          {[0, 1, 2].map((i) => (
            <motion.span
              key={i}
              className="absolute h-28 w-28 rounded-full bg-primary-foreground/10"
              animate={
                phase === "listening"
                  ? { scale: [1, 2.2], opacity: [0.6, 0] }
                  : { scale: 1, opacity: 0.3 }
              }
              transition={{
                duration: 2,
                repeat: phase === "listening" ? Infinity : 0,
                delay: i * 0.6,
              }}
            />
          ))}
          <motion.button
            aria-label={phase === "listening" ? "Listening" : "Listen to the waiter"}
            onClick={listen}
            animate={phase === "listening" ? { scale: [1, 1.06, 1] } : { scale: 1 }}
            transition={{ duration: 1.2, repeat: phase === "listening" ? Infinity : 0 }}
            className="relative grid h-24 w-24 place-items-center rounded-full bg-primary-foreground text-primary shadow-soft"
          >
            <Mic className="h-9 w-9" />
          </motion.button>
          <p className="absolute bottom-5 text-sm opacity-80">
            {phase === "listening"
              ? partial || "Listening…"
              : phase === "idle"
                ? "Tap the mic, then let the waiter speak"
                : phase === "failed"
                  ? "Didn't catch that"
                  : "Got it"}
          </p>
        </div>

        <AnimatePresence mode="wait">
          {(phase === "heard" || phase === "failed") && (
            <motion.div
              key={phase}
              initial={{ opacity: 0, y: 10 }}
              animate={{ opacity: 1, y: 0 }}
              exit={{ opacity: 0 }}
            >
              {phase === "failed" && (
                <div className="mt-4 rounded-3xl border border-border bg-card p-4">
                  <p className="flex items-center gap-2 text-sm font-semibold">
                    <Keyboard className="h-4 w-4" />
                    Type or pick what they asked
                  </p>
                  <div className="mt-3 flex gap-2">
                    <input
                      aria-label="What the waiter said"
                      value={typed}
                      onChange={(e) => setTyped(e.target.value)}
                      placeholder="e.g. drinks?"
                      className="min-w-0 flex-1 rounded-full bg-muted px-4 py-2.5 text-sm outline-hidden"
                    />
                    <button
                      aria-label="Interpret"
                      onClick={() => {
                        feel.select();
                        setPartial(typed || r.heard);
                        setPhase("heard");
                      }}
                      className="grid h-10 w-10 place-items-center rounded-full bg-primary text-primary-foreground"
                    >
                      <Send className="h-4 w-4" />
                    </button>
                  </div>
                  <button
                    onClick={() => {
                      feel.select();
                      setPartial(r.heard);
                      setPhase("heard");
                    }}
                    className="mt-2 text-xs font-semibold text-accent-foreground"
                  >
                    They asked about drinks
                  </button>
                </div>
              )}
              {phase === "heard" && (
                <>
                  <div className="mt-4 rounded-3xl border border-border bg-card p-5">
                    <div className="flex items-center justify-between">
                      <p className="text-xs text-muted-foreground">They said</p>
                      <NetBadge />
                    </div>
                    <p dir="auto" className="mt-1 font-jp text-2xl font-bold">
                      {partial && phase === "heard" && partial !== typed ? partial : r.heard}
                    </p>
                    {s.romanization && (
                      <p className="text-xs text-muted-foreground">{r.romanized}</p>
                    )}
                    <p className="mt-2 font-display text-lg">“{r.english}”</p>
                  </div>
                  <p className="mb-2 mt-5 px-2 text-[11px] font-semibold uppercase tracking-[0.2em] text-muted-foreground">
                    Answer with
                  </p>
                  {r.suggestions.map((x) => (
                    <div
                      key={x.local}
                      className="mb-2 grid grid-cols-[minmax(0,1fr)_auto] items-center gap-3 rounded-3xl bg-card p-4 shadow-sm"
                    >
                      <div className="min-w-0">
                        <p dir="auto" className="font-jp text-lg font-bold">
                          {x.local}
                        </p>
                        <p className="truncate text-xs text-muted-foreground">{x.english}</p>
                      </div>
                      <div className="flex gap-1.5">
                        <button
                          aria-label={`Show ${x.english}`}
                          onClick={() => onShow(x.local, x.romanized)}
                          className="grid h-10 w-10 place-items-center rounded-full bg-muted"
                        >
                          <Maximize2 className="h-4 w-4" />
                        </button>
                        <button
                          aria-label={`Say ${x.english}`}
                          onClick={() => {
                            feel.select();
                            say(x.local, lang, s.rate);
                          }}
                          className="grid h-10 w-10 place-items-center rounded-full bg-primary text-primary-foreground"
                        >
                          <Volume2 className="h-4 w-4" />
                        </button>
                      </div>
                    </div>
                  ))}
                </>
              )}
            </motion.div>
          )}
        </AnimatePresence>
      </div>
      <Rationale open={ask} kind="mic" onAllow={listen} onCancel={() => setAsk(false)} />
    </div>
  );
}
