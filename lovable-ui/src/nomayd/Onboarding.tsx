import { Wordmark } from "./Wordmark";
import { AnimatePresence, animate, motion, useMotionValue } from "framer-motion";
import { ArrowRight, BookOpen, Camera, Check, Cloud, Download, List, Maximize2, ShieldCheck, Square, Volume2, WifiOff, X } from "lucide-react";
import { useEffect, useRef, useState } from "react";
import { PACK_MB, getSettings, setSettings, useSettings } from "./settings";
import { feel } from "./sound";

type Seg = { local: string; english: string; kind: "greet" | "dish" | "allergy" | "close" };
const DEMOS = [
  { id: "es", flag: "🇪🇸", name: "Spanish", voice: "es-ES",
    greet: ["Perdone, ¿podemos pedir?", "Excuse me, may we order?"], dishes: ["Dos paellas, por favor.", "Two paellas, please."], close: ["Eso es todo, gracias.", "That's all, thank you."],
    allergy: (xs: string[]) => `Soy alérgico a: ${xs.join(", ")}.` },
  { id: "ja", flag: "🇯🇵", name: "Japanese", voice: "ja-JP",
    greet: ["すみません、注文をお願いします。", "Excuse me, we'd like to order."], dishes: ["ラーメンを二つください。", "Two ramen, please."], close: ["以上です、ありがとうございます。", "That's all, thank you."],
    allergy: (xs: string[]) => `${xs.join("、")}のアレルギーがあります。` },
  { id: "fr", flag: "🇫🇷", name: "French", voice: "fr-FR",
    greet: ["Pardon, nous aimerions commander.", "Excuse me, we'd like to order."], dishes: ["Deux croque-monsieur, s'il vous plaît.", "Two croque-monsieurs, please."], close: ["C'est tout, merci.", "That's all, thank you."],
    allergy: (xs: string[]) => `Je suis allergique : ${xs.join(", ")}.` },
] as const;
type Demo = (typeof DEMOS)[number];
const ALLERGY_CHOICES: { id: string; es: string; ja: string; fr: string }[] = [
  { id: "peanuts", es: "cacahuetes", ja: "ピーナッツ", fr: "arachides" },
  { id: "tree nuts", es: "frutos secos", ja: "ナッツ類", fr: "fruits à coque" },
  { id: "shellfish", es: "mariscos", ja: "甲殻類", fr: "fruits de mer" },
  { id: "dairy", es: "lácteos", ja: "乳製品", fr: "produits laitiers" },
  { id: "gluten", es: "gluten", ja: "小麦", fr: "gluten" },
  { id: "egg", es: "huevo", ja: "卵", fr: "œufs" },
];

/** The demo order as spoken segments; the allergy line joins only when allergies are chosen and spoken. */
function demoSegments(d: Demo, allergens: string[], speakAllergy: boolean): Seg[] {
  const chosen = ALLERGY_CHOICES.filter((a) => allergens.includes(a.id));
  const segs: Seg[] = [{ local: d.greet[0], english: d.greet[1], kind: "greet" }, { local: d.dishes[0], english: d.dishes[1], kind: "dish" }];
  if (chosen.length && speakAllergy) segs.push({ local: d.allergy(chosen.map((a) => a[d.id])), english: `I'm allergic to ${chosen.map((a) => a.id).join(", ")}.`, kind: "allergy" });
  segs.push({ local: d.close[0], english: d.close[1], kind: "close" });
  return segs;
}

/** "Le Carnet" — a leather folio whose parchment pages turn to explain the app. */
export function Onboarding({ onFinish }: { onFinish: () => void }) {
  const [page, setPage] = useState(0);
  const [dir, setDir] = useState(1);
  const [translated, setTranslated] = useState(false);
  const [picked, setPicked] = useState<string[]>([]);
  const { allergens: allergies, allergyPrompt } = useSettings();
  const setAllergies = (f: (a: string[]) => string[]) => setSettings({ allergens: f(getSettings().allergens) });
  const [cur, setCur] = useState(-1);
  const [speaking, setSpeaking] = useState(false);
  const [waiter, setWaiter] = useState(false);
  const [lang, setLang] = useState(0);
  const DEMO: Demo = DEMOS[lang]!;
  // Until the user picks their own, the demo shows peanuts as an example allergy.
  const segs = demoSegments(DEMO, allergies.length ? allergies : ["peanuts"], allergyPrompt);
  const chosenAllergies = ALLERGY_CHOICES.filter((a) => allergies.includes(a.id));
  const switchLang = (i: number) => { const n = (i + DEMOS.length) % DEMOS.length; if (n === lang) return; stopSpeech(); feel.page(); setLang(n); };
  const speechTimer = useRef<number | null>(null);
  const last = PAGES_N - 1;

  const stopSpeech = () => {
    if (speechTimer.current) window.clearTimeout(speechTimer.current);
    speechTimer.current = null;
    window.speechSynthesis?.cancel();
    (window as any).nomadBridge?.stopOnboardingDemo?.();
    setSpeaking(false);
    setCur(-1);
  };

  useEffect(() => {
    const handleDemoSegment = (e: Event) => {
      const idx = (e as CustomEvent).detail?.index ?? -1;
      setCur(idx);
      if (idx >= 0) feel.tap();
    };
    const handleDemoEnd = () => {
      setSpeaking(false);
      setCur(-1);
    };
    const handleDemoError = () => {
      setSpeaking(false);
      setCur(-1);
    };
    document.addEventListener("demo-segment", handleDemoSegment);
    document.addEventListener("demo-end", handleDemoEnd);
    document.addEventListener("demo-error", handleDemoError);
    return () => {
      document.removeEventListener("demo-segment", handleDemoSegment);
      document.removeEventListener("demo-end", handleDemoEnd);
      document.removeEventListener("demo-error", handleDemoError);
      if (speechTimer.current) window.clearTimeout(speechTimer.current);
      window.speechSynthesis?.cancel();
    };
  }, []);

  const finish = () => { stopSpeech(); feel.done(); onFinish(); };
  const go = (n: number) => {
    if (n > last) { finish(); return; }
    if (n < 0 || n > last || n === page) return;
    stopSpeech();
    setWaiter(false);
    setDir(n > page ? 1 : -1);
    setPage(n);
    feel.page();
  };

  // Page turns are tracked here instead of with framer's drag: the paper keeps
  // its inner scrolling, and the gesture is read on the folio itself so a page
  // that is still animating out can never swallow the next swipe.
  const slide = useMotionValue(0);
  const swipe = useRef<{ id: number; x: number; y: number; locked: boolean } | null>(null);
  const swallowed = useRef(false);
  const swipeStart = (e: React.PointerEvent) => {
    if (e.pointerType === "mouse" && e.button !== 0) return;
    // The demo card and the language chips own their own horizontal gestures.
    if ((e.target as HTMLElement).closest("[data-no-swipe]")) { swipe.current = null; return; }
    swipe.current = { id: e.pointerId, x: e.clientX, y: e.clientY, locked: false };
    (e.currentTarget as HTMLElement).setPointerCapture?.(e.pointerId);
  };
  const swipeMove = (e: React.PointerEvent) => {
    const s = swipe.current;
    if (!s || s.id !== e.pointerId) return;
    const dx = e.clientX - s.x, dy = e.clientY - s.y;
    const dist = Math.sqrt(dx * dx + dy * dy);
    if (!s.locked) {
      if (dist < 3) return;
      // Check gesture angle: if too vertical (> 65°), leave to page scrolling
      const angle = Math.atan2(Math.abs(dy), Math.abs(dx)) * (180 / Math.PI);
      if (angle > 65) { swipe.current = null; return; }
      s.locked = true;
    }
    slide.set(Math.max(-120, Math.min(120, dx * 0.5)));
  };
  const swipeEnd = (e: React.PointerEvent) => {
    const s = swipe.current;
    swipe.current = null;
    if (!s || s.id !== e.pointerId) return;
    const dx = e.clientX - s.x;
     animate(slide, 0, { type: "spring", stiffness: 300, damping: 30, mass: 0.8 });
    if (!s.locked) return;
    // A swipe that ends on a chip or switch must not also press it.
    swallowed.current = true;
    window.setTimeout(() => { swallowed.current = false; }, 350);
    // A short flick is enough to turn the page, and the distance counts from
    // wherever the finger started — not from the middle of the paper.
    if (dx < -SWIPE_THRESHOLD) go(page + 1);
    else if (dx > SWIPE_THRESHOLD) go(page - 1);
  };

  const playDemo = () => {
    if (speaking) { feel.tap(); stopSpeech(); return; }
    feel.select();
    setSpeaking(true);
    setCur(-1);
    const bridge = (window as any).nomadBridge;
    if (!bridge || !bridge.playOnboardingDemo) {
      // Fallback if bridge is not available
      setSpeaking(false);
      return;
    }
    // Convert segments to DemoSegment format: { local, lang }
    const demoSegs = segs.map((seg) => ({
      local: seg.local,
      lang: DEMO.id,
    }));
    bridge.playOnboardingDemo(JSON.stringify(demoSegs));
  };

  const allergyPreview = chosenAllergies.length
    ? DEMO.allergy(chosenAllergies.map((a) => a[DEMO.id]))
    : "No allergies — nothing will be added.";

  const body = [
    <Cover key="c" />,
    <Leaf key="t" kicker="I · Avant / Après" title="See the original, then the translation">
      <button onClick={() => { feel.toggle(); setTranslated((t) => !t); }} aria-label="Try the before and after switch" className="mx-auto mt-2 flex rounded-full border border-accent bg-card p-1 text-xs font-semibold">
        {["Original", "Translated"].map((l, i) => (
          <span key={l} className={`rounded-full px-3 py-1.5 transition ${translated === (i === 1) ? "bg-primary text-primary-foreground" : "text-muted-foreground"}`}>{l}</span>
        ))}
      </button>
      <div className="mt-4 rounded-xl border border-border bg-card p-4 text-left">
        {[["Sopa de marisco", "Seafood Soup"], ["Paella marinera", "Seafood Paella"], ["Pollo con almendras", "Chicken with Almonds"]].map(([es, en]) => (
          <p key={es} className="py-1 font-display text-lg">
            <AnimatePresence mode="wait" initial={false}>
              <motion.span key={translated ? en : es} initial={{ opacity: 0, y: 4 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -4 }} className="inline-block">{translated ? en : es}</motion.span>
            </AnimatePresence>
          </p>
        ))}
      </div>
      <Hint>Tap the switch</Hint>
    </Leaf>,
    <Leaf key="d" kicker="II · La sélection" title="Every dish is its own button">
      <div className="mt-2 flex flex-wrap justify-center gap-2">
        {["Burger", "Pizza", "Noodles", "Paella", "Ramen"].map((x) => {
          const on = picked.includes(x);
          return (
            <motion.button key={x} whileTap={{ scale: 0.92 }} aria-pressed={on}
              onClick={() => { (on ? feel.deselect : feel.select)(); setPicked((p) => (on ? p.filter((y) => y !== x) : [...p, x])); }}
              className={`flex items-center gap-1.5 rounded-full border px-4 py-2 font-display text-lg transition ${on ? "border-primary bg-primary text-primary-foreground" : "border-accent bg-card"}`}>
              {on && <Check className="h-4 w-4" />}{x}
            </motion.button>
          );
        })}
      </div>
      <Hint>{picked.length ? `${picked.length} chosen — just like on a real menu` : "Tap a few dishes"}</Hint>
    </Leaf>,
    <Leaf key="p" kicker="III · Les pages" title="Turn menu pages like paper">
      <div className="relative mx-auto mt-2 h-32 w-44">
        {[2, 1, 0].map((i) => (
          <motion.div key={i} className="absolute inset-0 rounded-lg border border-border bg-card shadow-sm" style={{ rotate: i * -4, x: i * -6 }}
            animate={i === 0 ? { rotateY: [0, -35, 0] } : {}} transition={{ duration: 2.4, repeat: Infinity, ease: "easeInOut" }}>
            <div className="m-3 space-y-2">{[70, 50, 80, 40].map((w, k) => <div key={k} className="h-1.5 rounded bg-muted" style={{ width: `${w}%` }} />)}</div>
          </motion.div>
        ))}
      </div>
      <p className="mt-4 text-sm text-muted-foreground">Swipe or tap the dots to move between pages of a long menu. Your picks stay put.</p>
      <Hint>Swipe this page to try it</Hint>
    </Leaf>,
    <Leaf key="s" kicker="IV · Au serveur" title="Your phone orders out loud">
      <div role="radiogroup" aria-label="Demo language" className="mx-auto flex w-fit rounded-full border border-accent bg-card p-1 text-xs font-semibold">
        {DEMOS.map((d, i) => (
          <button key={d.id} role="radio" aria-checked={lang === i} onClick={() => switchLang(i)}
            className={`rounded-full px-3 py-1.5 transition ${lang === i ? "bg-primary text-primary-foreground" : "text-muted-foreground"}`}>{d.flag} {d.name}</button>
        ))}
      </div>
      <motion.div data-no-swipe onPointerDown={(e) => e.stopPropagation()} onPanEnd={(_, i) => { if (i.offset.x < -50) switchLang(lang + 1); else if (i.offset.x > 50) switchLang(lang - 1); }}
        aria-label="Spoken demo — swipe to change language" className="mt-3 touch-pan-y rounded-[1.4rem] bg-primary p-4 text-primary-foreground shadow-soft">
        <div className="flex h-7 items-center justify-center gap-1" aria-hidden="true">
          {[10, 20, 14, 26, 17, 23, 12, 19, 9].map((h, i) => (
            <motion.span key={i} className="w-1 rounded-full bg-primary-foreground/80" style={{ height: h }}
              animate={speaking ? { scaleY: [0.45, 1, 0.55], opacity: [0.5, 1, 0.65] } : { scaleY: 0.45, opacity: 0.45 }}
              transition={{ duration: 0.75, repeat: speaking ? Infinity : 0, delay: i * 0.06 }} />
          ))}
        </div>
        <AnimatePresence mode="wait" initial={false}>
          <motion.div key={DEMO.id} initial={{ opacity: 0, x: 24 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: -24 }} transition={{ duration: 0.22 }}>
            <p dir="auto" lang={DEMO.id} className="mt-2 font-display text-xl leading-snug">
              {segs.map((g, i) => (
                <span key={i}><span data-testid="demo-seg" className={`box-decoration-clone rounded-md px-1 transition-colors duration-300 ${cur === i ? "bg-accent text-primary-deep" : cur > i ? "text-primary-foreground/70" : ""}`}>{g.local}</span>{" "}</span>
              ))}
            </p>
            <p className="mt-1 min-h-8 text-xs text-primary-foreground/75" aria-live="polite">{cur >= 0 ? segs[cur]?.english : segs.map((g) => g.english).join(" ")}</p>
          </motion.div>
        </AnimatePresence>
        <div className="mt-4 grid grid-cols-2 gap-2">
          <button onClick={playDemo} aria-label={speaking ? "Stop spoken demo" : "Play spoken demo"} className="flex items-center justify-center gap-1.5 rounded-full bg-primary-foreground px-3 py-2.5 text-xs font-semibold text-primary active:scale-95 transition">
            {speaking ? <Square className="h-3.5 w-3.5" fill="currentColor" /> : <Volume2 className="h-4 w-4" />}{speaking ? "Stop" : "Hear it"}
          </button>
          <button onClick={() => { feel.toggle(); setWaiter(true); }} className="flex items-center justify-center gap-1.5 rounded-full border border-primary-foreground/35 px-3 py-2.5 text-xs font-semibold active:scale-95 transition">
            <Maximize2 className="h-3.5 w-3.5" />Waiter view
          </button>
        </div>
        <p className="mt-2 text-center text-[11px] text-primary-foreground/70" aria-live="polite">{speaking ? `Speaking in ${DEMO.name}…` : "Tap Hear it · swipe to change language"}</p>
      </motion.div>
      {!allergyPrompt && chosenAllergies.length > 0 && <p className="mt-2 text-[11px] text-muted-foreground">Allergy note is shown in Waiter view, not spoken.</p>}
    </Leaf>,
    <Leaf key="a" kicker="V · En toute sécurité" title="Your allergies travel with you">
      <div className="mx-auto flex w-fit items-center gap-1.5 rounded-full bg-secondary px-3 py-1.5 text-[11px] font-semibold text-secondary-foreground"><ShieldCheck className="h-3.5 w-3.5" />Settings · Allergies & diet</div>
      <p className="mx-auto mt-3 max-w-[18rem] text-sm text-muted-foreground">Choose yours now — it's saved straight away. You can change it any time in Settings.</p>
      <div className="mt-4 flex flex-wrap justify-center gap-2">
        {ALLERGY_CHOICES.map((a) => {
          const on = allergies.includes(a.id);
          return (
            <button key={a.id} aria-pressed={on} onClick={() => { (on ? feel.deselect : feel.select)(); setAllergies((all) => on ? all.filter((x) => x !== a.id) : [...all, a.id]); }}
              className={`rounded-full border px-3 py-1.5 text-xs font-semibold capitalize transition ${on ? "border-primary bg-primary text-primary-foreground" : "border-accent bg-card"}`}>{a.id}</button>
          );
        })}
      </div>
      <div className="mt-4 rounded-2xl border border-accent bg-card p-4 text-left">
        <p className="text-[10px] font-semibold uppercase tracking-[0.2em] text-muted-foreground">Live {DEMO.name} preview</p>
        <p dir="auto" className="mt-1 font-display text-xl leading-snug">{allergyPreview}</p>
      </div>
      <button role="switch" aria-checked={allergyPrompt} aria-label="Speak my allergies out loud" onClick={() => { feel.toggle(); setSettings({ allergyPrompt: !allergyPrompt }); }}
        className="mt-3 grid w-full grid-cols-[minmax(0,1fr)_auto] items-center gap-3 rounded-2xl border border-border bg-card px-4 py-3 text-left">
        <span className="min-w-0"><span className="block text-sm font-semibold">Speak my allergies out loud</span><span className="block text-[11px] text-muted-foreground">{allergyPrompt ? "Said with every order and shown to the waiter" : "Shown to the waiter only"}</span></span>
        <span className={`relative h-6 w-11 shrink-0 rounded-full transition ${allergyPrompt ? "bg-primary" : "bg-border"}`}><motion.span layout transition={{ type: "spring", stiffness: 500, damping: 32 }} className={`absolute top-0.5 h-5 w-5 rounded-full bg-card shadow-sm ${allergyPrompt ? "right-0.5" : "left-0.5"}`} /></span>
      </button>
    </Leaf>,
    <Leaf key="o" kicker="VI · Voyage hors-ligne" title="Ready before you fly">
      <div className="mt-2 rounded-2xl border border-border bg-card p-4 text-left">
        <div className="flex items-center gap-3">
          <span className="grid h-11 w-11 shrink-0 place-items-center rounded-full bg-secondary"><Download className="h-5 w-5" /></span>
          <div className="min-w-0"><p className="font-display text-xl">Spain travel pack</p><p className="text-xs text-muted-foreground">Menu text + Spanish voice · {PACK_MB} MB</p></div>
        </div>
        <div className="mt-3 flex flex-wrap gap-1.5 text-[11px] font-semibold">
          <span className="inline-flex items-center gap-1 rounded-full bg-secondary px-2.5 py-1"><Cloud className="h-3 w-3" />Cloud when online</span>
          <span className="inline-flex items-center gap-1 rounded-full bg-secondary px-2.5 py-1"><WifiOff className="h-3 w-3" />On-device offline</span>
        </div>
      </div>
      <p className="mx-auto mt-3 max-w-[18rem] text-sm text-muted-foreground">Download a whole country pack, or choose only text or voice — about {PACK_MB} MB per language. Online translation stays preferred when available.</p>
      <div className="mt-4 flex items-center justify-center gap-3 rounded-2xl border border-dashed border-accent bg-card px-4 py-3 text-xs font-semibold">
        <BookOpen className="h-4 w-4" /><span>Journal</span><motion.span animate={{ x: [0, 5, 0] }} transition={{ duration: 1.6, repeat: Infinity }}><ArrowRight className="h-4 w-4 text-accent-foreground" /></motion.span><Camera className="h-4 w-4" /><span>Scan</span>
      </div>
      <Hint>Swipe left from your journal to scan; swipe right to return</Hint>
    </Leaf>,
    <Leaf key="e" kicker="Bon appétit" title="Your dining journal awaits">
      <p className="text-sm text-muted-foreground">Every menu you open is saved with its original photo, ready to translate again.</p>
      <div className="mx-auto mt-4 flex max-w-[18rem] flex-wrap justify-center gap-1.5 text-[11px] font-semibold">
        {["List view", "Sizes & prices", "Order totals", "Phrasebook", "Waiter replies"].map((feature) => <span key={feature} className="rounded-full border border-accent bg-card px-2.5 py-1">{feature}</span>)}
      </div>
      <div className="mx-auto mt-3 flex items-center gap-1.5 text-xs text-muted-foreground"><List className="h-3.5 w-3.5" />Everything stays in one simple flow.</div>
      <button onPointerDown={(e) => e.stopPropagation()} onClick={finish} className="mx-auto mt-5 flex items-center gap-2 rounded-full bg-primary px-6 py-3.5 font-semibold text-primary-foreground shadow-soft active:scale-95 transition">
        Open my Dining Journal <ArrowRight className="h-4 w-4" />
      </button>
    </Leaf>,
  ];

  return (
    <div className="folio-leather relative flex min-h-0 flex-1 flex-col px-5 pb-[max(env(safe-area-inset-bottom),1.25rem)] pt-[max(env(safe-area-inset-top),0.75rem)]">
      <div className="flex h-9 items-center justify-end pr-11">
        <button onClick={() => { stopSpeech(); feel.tap(); onFinish(); }} className="rounded-full border border-accent/80 px-4 py-1.5 text-xs font-semibold tracking-wide text-accent">Skip to Menus</button>
      </div>
      <div
        onPointerDown={swipeStart}
        onPointerMove={swipeMove}
        onPointerUp={swipeEnd}
        onPointerCancel={() => { swipe.current = null; animate(slide, 0, { type: "spring", stiffness: 300, damping: 30, mass: 0.8 }); }}
        onClickCapture={(e) => { if (!swallowed.current) return; swallowed.current = false; e.preventDefault(); e.stopPropagation(); }}
        className="relative mt-4 min-h-0 flex-1 [touch-action:pan-y] [perspective:1600px]"
        data-folio
      >
        <AnimatePresence initial={false} custom={dir} mode="popLayout">
          <motion.div
            key={page}
            custom={dir}
            variants={{
              enter: (d: number) => ({ rotateY: d > 0 ? 25 : -95, opacity: d > 0 ? 0.4 : 0 }),
              center: { rotateY: 0, opacity: 1, pointerEvents: "auto" },
              exit: (d: number) => ({ rotateY: d > 0 ? -100 : 25, opacity: 0, zIndex: d > 0 ? 2 : 0, pointerEvents: "none" }),
            }}
            initial="enter" animate="center" exit="exit"
            transition={{ duration: 0.6, ease: [0.4, 0, 0.2, 1] }}
            style={{ transformOrigin: "left center", x: slide }}
            className="folio-paper absolute inset-0 flex flex-col overflow-hidden rounded-r-2xl rounded-l-md p-7 text-center shadow-2xl"
          >
            {body[page]}
            {page < last && (
              <button aria-label="Turn page" onClick={() => go(page + 1)} className="absolute bottom-0 right-0 h-16 w-16">
                <motion.span className="absolute bottom-0 right-0 h-10 w-10 bg-linear-to-tl from-accent/70 to-secondary [clip-path:polygon(100%_0,0_100%,100%_100%)]"
                  animate={{ scale: [1, 1.18, 1] }} transition={{ duration: 1.8, repeat: Infinity }} />
              </button>
            )}
          </motion.div>
        </AnimatePresence>
      </div>
      <div className="mt-5 flex items-center justify-center gap-2">
        {Array.from({ length: PAGES_N }, (_, i) => (
          <button key={i} aria-label={`Page ${i + 1}`} onClick={() => go(i)} className={`h-1.5 rounded-full transition-all ${i === page ? "w-6 bg-accent" : "w-1.5 bg-accent/40"}`} />
        ))}
      </div>
      <AnimatePresence>{waiter && <WaiterPreview segs={segs} cur={cur} allergyNote={chosenAllergies.length && !allergyPrompt ? allergyPreview : null} onClose={() => { feel.tap(); setWaiter(false); }} />}</AnimatePresence>
    </div>
  );
}

const PAGES_N = 8;

/** How far a finger has to travel to turn the page, in CSS pixels. */
const SWIPE_THRESHOLD = 40;

function WaiterPreview({ segs, cur, allergyNote, onClose }: { segs: Seg[]; cur: number; allergyNote: string | null; onClose: () => void }) {
  return (
    <motion.div role="dialog" aria-modal="true" aria-label="Waiter view demo" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}
      className="fixed inset-0 z-[70] mx-auto flex max-w-[440px] flex-col justify-center bg-primary px-8 text-primary-foreground">
      <button aria-label="Close waiter preview" onClick={onClose} className="absolute right-4 top-[max(env(safe-area-inset-top),1rem)] grid h-11 w-11 place-items-center rounded-full bg-primary-foreground/15"><X className="h-5 w-5" /></button>
      <p className="mb-8 text-[11px] font-semibold uppercase tracking-[0.28em] text-primary-foreground/65">Show this to your waiter</p>
      <motion.p dir="auto" initial={{ scale: 0.94, y: 8 }} animate={{ scale: 1, y: 0 }} className="font-display text-[1.75rem] font-semibold leading-[1.2]">
        {segs.map((g, i) => <span key={i} className={`box-decoration-clone rounded-md px-1 transition-colors ${cur === i ? "bg-accent text-primary-deep" : ""}`}>{g.local} </span>)}
      </motion.p>
      <p className="mt-5 text-base text-primary-foreground/70">{segs.map((g) => g.english).join(" ")}</p>
      {allergyNote && <div className="mt-8 rounded-2xl border border-primary-foreground/25 p-4"><p dir="auto" className="font-display text-xl">{allergyNote}</p></div>}
      <button onClick={onClose} className="absolute inset-x-8 bottom-[max(env(safe-area-inset-bottom),1.5rem)] rounded-full border border-primary-foreground/30 py-3 text-sm font-semibold">Back to the tour</button>
    </motion.div>
  );
}

function Cover() {
  return (
    <div className="flex min-h-0 flex-1 flex-col items-center justify-center overflow-y-auto">
      <div className="rounded-full border border-accent px-3 py-1 text-[10px] font-semibold uppercase tracking-[0.3em] text-accent-foreground">Le Carnet</div>
      <h1 className="mt-6"><Wordmark className="text-[clamp(48px,14vw,64px)]" /></h1>
      <div className="my-5 h-px w-24 bg-accent" />
      <p className="max-w-[16rem] font-display text-xl leading-snug">Read any menu. Choose your dishes. Order out loud.</p>
      <p className="mt-10 text-xs uppercase tracking-[0.25em] text-muted-foreground">Turn the corner to begin →</p>
    </div>
  );
}

function Leaf({ kicker, title, children }: { kicker: string; title: string; children: React.ReactNode }) {
  return (
    <div className="flex min-h-0 flex-1 flex-col justify-center overflow-y-auto py-1">
      <p className="text-[11px] font-semibold uppercase tracking-[0.28em] text-accent-foreground/80">{kicker}</p>
      <h2 className="mx-auto mt-3 max-w-[17rem] font-display text-[2rem] leading-tight">{title}</h2>
      <div className="mx-auto my-4 h-px w-16 shrink-0 bg-accent" />
      {children}
    </div>
  );
}

function Hint({ children }: { children: React.ReactNode }) {
  return <p className="mt-4 text-xs italic text-muted-foreground">{children}</p>;
}
