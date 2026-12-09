import { Wordmark } from "./Wordmark";
import { AnimatePresence, motion, useMotionValue, useTransform } from "framer-motion";
import { BookOpen, Camera, Settings as Gear, ChevronRight, Languages, RotateCcw, Trash2, UtensilsCrossed } from "lucide-react";

import { priceRange, type MenuDef } from "./menus";
import { feel } from "./sound";
import { NetBadge } from "./Extras";

export interface MenuMeta { opened?: number; lastOrder?: number }

function ago(t?: number) {
  if (!t) return "Not opened yet";
  const m = Math.round((Date.now() - t) / 60000);
  if (m < 1) return "Opened just now";
  if (m < 60) return `Opened ${m} min ago`;
  const h = Math.round(m / 60);
  return h < 24 ? `Opened ${h} h ago` : `Opened ${Math.round(h / 24)} d ago`;
}

export function Journal(p: { menus: MenuDef[]; meta: Record<string, MenuMeta>; hidden: number; onOpen: (m: MenuDef) => void; onDelete: (id: string) => void; onRestore: () => void; onReplay: () => void; onSettings: () => void; onScan: () => void; onPhrases: () => void }) {
  const dishes = p.menus.reduce((a, m) => a + m.dishes.length, 0);
  return (
    <div className="relative min-h-0 flex-1 overflow-y-auto pb-10">
      <header className="px-6 pt-[max(env(safe-area-inset-top),1rem)]">
        <div className="flex h-9 items-center pr-11">
          <Wordmark className="text-2xl" />
          <NetBadge className="ml-3" />
          <button aria-label="Settings" onClick={p.onSettings} className="ml-auto grid h-9 w-9 place-items-center rounded-full border border-border bg-card shadow-sm active:scale-90 transition"><Gear className="h-4 w-4" /></button>
        </div>
        <p className="mt-8 text-[11px] font-semibold uppercase tracking-[0.3em] text-accent-foreground/80">Le journal</p>
        <h1 className="mt-1 font-display text-[2.6rem] leading-[1.02]">Your dining<br />journal</h1>
        <div className="mt-5 grid grid-cols-3 divide-x divide-border rounded-2xl border border-border bg-card py-3 text-center">
          <Stat n={p.menus.length} l="menus" /><Stat n={dishes} l="dishes" /><Stat n={new Set(p.menus.map((m) => m.lang)).size} l="languages" />
        </div>
      </header>

      <div className="mt-6 flex items-center justify-between px-6">
        <p className="text-sm font-semibold">Saved menus</p>
        <p className="text-xs text-muted-foreground">Swipe left to remove</p>
      </div>
      <ul className="mt-3 flex flex-col gap-3 px-4">
        <AnimatePresence initial={false}>
          {p.menus.map((m) => <Card key={m.id} m={m} meta={p.meta[m.id] ?? {}} onOpen={() => p.onOpen(m)} onDelete={() => p.onDelete(m.id)} />)}
        </AnimatePresence>
      </ul>
      {p.hidden > 0 && (
        <button onClick={() => { feel.tap(); p.onRestore(); }} className="mx-auto mt-4 flex items-center gap-1.5 text-sm font-medium text-muted-foreground"><RotateCcw className="h-4 w-4" />Restore {p.hidden} removed menu{p.hidden > 1 ? "s" : ""}</button>
      )}

      <div className="mt-6 px-4">
        <div className="grid grid-cols-[minmax(0,1fr)_auto] gap-2">
          <button onClick={p.onScan} className="flex items-center justify-center gap-2 rounded-2xl bg-primary py-4 font-semibold text-primary-foreground shadow-soft active:scale-[0.98] transition">
            <Camera className="h-5 w-5" />Scan a new menu
          </button>
          <button onClick={p.onPhrases} aria-label="Phrasebook" className="flex items-center gap-2 rounded-2xl border border-dashed border-accent px-4 font-semibold active:scale-[0.98] transition"><BookOpen className="h-5 w-5" />Phrases</button>
        </div>
        <button onClick={() => { feel.tap(); p.onReplay(); }} className="mx-auto mt-4 flex items-center gap-1 text-xs font-medium text-muted-foreground">Replay tour</button>
      </div>
    </div>
  );
}

function Stat({ n, l }: { n: number; l: string }) {
  return <div><p className="font-display text-2xl leading-none">{n}</p><p className="mt-1 text-[11px] uppercase tracking-wider text-muted-foreground">{l}</p></div>;
}

function Card({ m, meta, onOpen, onDelete }: { m: MenuDef; meta: MenuMeta; onOpen: () => void; onDelete: () => void }) {
  const x = useMotionValue(0);
  const binOpacity = useTransform(x, [-120, -30, 0], [1, 0.4, 0]);
  return (
    <motion.li layout initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, x: -300, height: 0, marginBottom: -12 }} className="relative">
      <motion.div style={{ opacity: binOpacity }} className="absolute inset-0 flex items-center justify-end rounded-3xl bg-destructive pr-6 text-destructive-foreground"><Trash2 className="h-5 w-5" /></motion.div>
      <motion.button
        style={{ x }} drag="x" dragConstraints={{ left: 0, right: 0 }} dragElastic={{ left: 0.7, right: 0.05 }}
        onDragEnd={(_, i) => { if (i.offset.x < -110) { feel.remove(); onDelete(); } }}
        onClick={() => { if (Math.abs(x.get()) < 4) onOpen(); }}
        className="relative grid w-full grid-cols-[auto_minmax(0,1fr)_auto] items-center gap-4 rounded-3xl border border-border bg-card p-3 text-left shadow-soft"
      >
        <img src={m.image} alt={`${m.name} original menu`} draggable={false} className="h-24 w-20 shrink-0 rounded-2xl object-cover object-top" />
        <div className="min-w-0">
          <p className="truncate font-display text-xl leading-tight">{m.name}</p>
          <p className="truncate text-xs text-muted-foreground">{[m.place, m.cuisine].filter(Boolean).join(" · ") || "Scanned menu"}</p>
          <div className="mt-2 flex flex-wrap gap-1.5 text-[11px] font-medium">
            <span className="inline-flex items-center gap-1 rounded-full bg-secondary px-2 py-0.5"><Languages className="h-3 w-3" />{m.langPair}</span>
            <span className="inline-flex items-center gap-1 rounded-full bg-secondary px-2 py-0.5"><UtensilsCrossed className="h-3 w-3" />{m.dishes.length} dishes</span>
            <span className="rounded-full bg-secondary px-2 py-0.5">{priceRange(m)}</span>
          </div>
          <p className="mt-1.5 truncate text-[11px] text-muted-foreground">{ago(meta.opened)}{meta.lastOrder ? ` · last order ${meta.lastOrder} item${meta.lastOrder > 1 ? "s" : ""}` : ""}</p>
        </div>
        <ChevronRight className="h-5 w-5 shrink-0 text-muted-foreground" />
      </motion.button>
    </motion.li>
  );
}
