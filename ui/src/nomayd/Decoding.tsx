import { AnimatePresence, motion } from "framer-motion";
import { useEffect, useRef, useState } from "react";
import { SCAN_STAGES, advanceStage, elapsedClock, patienceNote, stagePercent } from "./progress";
import { feel } from "./sound";
import { NetBadge } from "./Extras";

/** Dining customs shown while the menu is being read. */
export const FACTS: { flag: string; place: string; text: string }[] = [
  {
    flag: "🇪🇬",
    place: "Egypt",
    text: "Feteer meshaltet is often eaten with raw honey, black molasses and tahini — sweet and savoury in one bite.",
  },
  {
    flag: "🇪🇸",
    place: "Spain",
    text: "Tipping isn't expected for quick tapas or coffee — a little small change on the saucer is plenty.",
  },
  {
    flag: "🇯🇵",
    place: "Japan",
    text: "Never stand chopsticks upright in rice; it mirrors funeral rites. Rest them on the hashioki instead.",
  },
  {
    flag: "🇮🇹",
    place: "Italy",
    text: "Asking for parmesan on seafood pasta is considered a faux pas.",
  },
  {
    flag: "🇫🇷",
    place: "France",
    text: "Bread sits on the tablecloth beside your plate, not on it.",
  },
  { flag: "🇵🇰", place: "Pakistan", text: "Naan and roti are torn with the right hand only." },
  {
    flag: "🇲🇽",
    place: "Mexico",
    text: "Tacos are eaten with your hands — a knife and fork looks a little strange.",
  },
  {
    flag: "🇹🇭",
    place: "Thailand",
    text: "The fork pushes food onto the spoon; only the spoon goes in your mouth.",
  },
  {
    flag: "🇬🇷",
    place: "Greece",
    text: "A table of friends orders small mezedes for the middle and shares everything.",
  },
  {
    flag: "🇰🇷",
    place: "Korea",
    text: "Don't pour your own drink — fill a companion's glass with two hands and they'll fill yours.",
  },
  {
    flag: "🇲🇦",
    place: "Morocco",
    text: "At a shared tagine, eat from the part in front of you, using bread as your scoop.",
  },
  {
    flag: "🇹🇷",
    place: "Turkey",
    text: "Tea comes in tulip glasses, without milk, often offered unasked after a meal.",
  },
  {
    flag: "🇻🇳",
    place: "Vietnam",
    text: "Lifting your pho bowl to sip the broth is perfectly polite — it may have simmered for 12 hours.",
  },
  {
    flag: "🇵🇹",
    place: "Portugal",
    text: "Asking for salt that isn't on the table can quietly offend the chef.",
  },
  {
    flag: "🇨🇳",
    place: "China",
    text: "Leaving a little food on the platter shows your host was generous.",
  },
  {
    flag: "🇮🇳",
    place: "India",
    text: "Meals often end with fennel seeds and rock sugar to refresh the palate.",
  },
  {
    flag: "🇱🇧",
    place: "Lebanon",
    text: "It's polite to decline a dish once or twice before accepting.",
  },
  {
    flag: "🇩🇪",
    place: "Germany",
    text: "Crush boiled potatoes with your fork so the gravy clings to them.",
  },
  {
    flag: "🇬🇪",
    place: "Georgia",
    text: "At a supra feast, wait for the tamada's toast before sipping your wine.",
  },
  {
    flag: "🇧🇷",
    place: "Brazil",
    text: "At a rodízio, green side of the coaster up means keep the meat coming; red means pause.",
  },
  {
    flag: "🇪🇹",
    place: "Ethiopia",
    text: "Gursha — feeding a friend a bite of injera — is a gesture of trust and affection.",
  },
  {
    flag: "🇮🇪",
    place: "Ireland",
    text: "Pub drinks go in rounds, and buying yours when it's your turn is sacred.",
  },
  {
    flag: "🇯🇵",
    place: "Japan",
    text: "Slurping soba or ramen cools the noodles and tells the kitchen you're enjoying it.",
  },
  {
    flag: "🇲🇽",
    place: "Mexico",
    text: "Saying “¡Buen provecho!” as you pass someone eating is everyday courtesy.",
  },
  {
    flag: "🇮🇹",
    place: "Italy",
    text: "Cappuccino is a morning drink; after a meal, order un caffè.",
  },
];

const STAGES = SCAN_STAGES.map((s) => s.label);

/**
 * The wait while the menu is decoded: stages, sections popping in, and a
 * rotating dining fact.
 *
 * In demo mode the stages are a rehearsal on a timer. On the phone they are
 * live: the scan reports each stage as it happens, so the screen can only ever
 * say "Arranging courses…" while the courses are actually being arranged — a
 * full bar and a still screen is what reads as a frozen app.
 */
export function DecodeRitual({
  chips,
  live,
  onDone,
  onCancel,
}: {
  chips: string[];
  /** Present when the scan runs on the phone: the stage it last reported. */
  live?: { stage: string | null } | undefined;
  onDone?: () => void;
  onCancel?: (() => void) | undefined;
}) {
  const liveMode = live !== undefined;
  const [stage, setStage] = useState(0);
  const [shown, setShown] = useState(0);
  const [elapsed, setElapsed] = useState(0);
  const [fact, setFact] = useState(() => Math.floor(Math.random() * FACTS.length));
  useEffect(() => {
    const ts: number[] = [];
    if (!liveMode) {
      STAGES.forEach((_, i) => {
        if (i)
          ts.push(
            window.setTimeout(() => {
              feel.tap();
              setStage(i);
            }, i * 1900),
          );
      });
      chips.forEach((_, i) =>
        ts.push(
          window.setTimeout(
            () => {
              feel.select();
              setShown(i + 1);
            },
            1300 + i * 650,
          ),
        ),
      );
      ts.push(
        window.setTimeout(
          () => {
            feel.done();
            onDone?.();
          },
          Math.max(5600, 1900 + chips.length * 650),
        ),
      );
    }
    const f = window.setInterval(() => setFact((n) => (n + 1) % FACTS.length), 3200);
    return () => {
      ts.forEach(clearTimeout);
      clearInterval(f);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, []);

  // Live mode: follow the phone, count the wait, and never move backwards.
  const reported = live?.stage ?? null;
  useEffect(() => {
    if (!liveMode || !reported) return;
    setStage((cur) => {
      const next = advanceStage(cur, reported);
      if (next !== cur) feel.tap();
      return next;
    });
  }, [reported, liveMode]);

  const started = useRef<number>(0);
  useEffect(() => {
    if (!liveMode) return;
    started.current = Date.now();
    const t = window.setInterval(() => setElapsed(Date.now() - started.current), 500);
    return () => clearInterval(t);
  }, [liveMode]);

  const F = FACTS[fact] ?? FACTS[0]!;
  const note = liveMode ? patienceNote(elapsed) : null;
  return (
    <motion.div
      initial={{ opacity: 0 }}
      animate={{ opacity: 1 }}
      className="absolute inset-0 z-20 flex flex-col bg-background px-6 pb-[max(env(safe-area-inset-bottom),1.5rem)] pt-[max(env(safe-area-inset-top),1.5rem)]"
      role="status"
      aria-live="polite"
    >
      <p className="text-[11px] font-semibold uppercase tracking-[0.3em] text-accent-foreground/80">
        Un instant
      </p>
      <AnimatePresence mode="wait">
        <motion.h2
          key={stage}
          initial={{ opacity: 0, y: 8 }}
          animate={{ opacity: 1, y: 0 }}
          exit={{ opacity: 0, y: -8 }}
          className="mt-1 font-display text-[2.2rem] leading-tight"
        >
          {STAGES[stage]}
        </motion.h2>
      </AnimatePresence>
      <div className="mt-3 flex items-center gap-3 text-sm text-muted-foreground">
        <span className="tabular-nums">{elapsedClock(elapsed)}</span>
        {note && <span className="truncate">{note}</span>}
      </div>
      <div className="mt-4 h-1 overflow-hidden rounded-full bg-secondary">
        <motion.div
          className="h-full rounded-full bg-primary"
          initial={{ width: "4%" }}
          animate={{ width: `${stagePercent(stage)}%` }}
          transition={{ duration: liveMode ? 0.6 : 1.6, ease: "easeOut" }}
        />
      </div>
      <div className="mt-6 flex min-h-24 flex-wrap content-start gap-2">
        {liveMode
          ? SCAN_STAGES.slice(0, stage).map((s) => (
              <motion.span
                key={s.id}
                initial={{ scale: 0.6, opacity: 0 }}
                animate={{ scale: 1, opacity: 1 }}
                transition={{ type: "spring", stiffness: 500, damping: 18 }}
                className="rounded-full border border-border bg-card px-3.5 py-1.5 text-sm font-semibold shadow-sm"
              >
                {s.done}
              </motion.span>
            ))
          : chips.slice(0, shown).map((c) => (
              <motion.span
                key={c}
                initial={{ scale: 0.6, opacity: 0 }}
                animate={{ scale: 1, opacity: 1 }}
                transition={{ type: "spring", stiffness: 500, damping: 18 }}
                className="rounded-full border border-border bg-card px-3.5 py-1.5 text-sm font-semibold shadow-sm"
              >
                {c} found
              </motion.span>
            ))}
      </div>
      <div className="mt-auto">
        <AnimatePresence mode="wait">
          <motion.figure
            key={fact}
            initial={{ opacity: 0, y: 10 }}
            animate={{ opacity: 1, y: 0 }}
            exit={{ opacity: 0, y: -6 }}
            className="rounded-3xl border border-border bg-card p-5 shadow-soft"
          >
            <p className="text-[11px] font-semibold uppercase tracking-[0.2em] text-muted-foreground">
              {F.flag} À table in {F.place}
            </p>
            <p className="mt-2 font-display text-lg leading-snug">{F.text}</p>
          </motion.figure>
        </AnimatePresence>
        <div className="mt-4 flex items-center justify-between gap-3">
          <NetBadge />
          {liveMode && onCancel && (
            <button
              type="button"
              onClick={() => {
                feel.tap();
                onCancel();
              }}
              className="rounded-full border border-border bg-card px-4 py-1.5 text-sm font-semibold shadow-sm active:scale-95"
            >
              Cancel
            </button>
          )}
        </div>
      </div>
    </motion.div>
  );
}
