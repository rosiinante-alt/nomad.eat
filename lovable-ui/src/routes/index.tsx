import { createFileRoute } from "@tanstack/react-router";
import { AnimatePresence, motion, type MotionStyle } from "framer-motion";
import { AlertTriangle, ArrowLeft, BookOpen, Check, Flame, Layers, LayoutList, Maximize2, Mic, Minus, Plus, RotateCcw, Square, Volume2, X } from "lucide-react";
import { useEffect, useMemo, useRef, useState } from "react";
import { cartKey, haptic, resolveKey, type DecodedDish, type Segment } from "@/nomayd/data";
import { profileVars, sampleProfile, type VisualProfile } from "@/nomayd/visual";
import { getSettings, setSettings, useSettings, type Settings } from "@/nomayd/settings";
import { ListenScreen, NetBadge, Phrasebook, ScanScreen, ShowToWaiter } from "@/nomayd/Extras";
import { SettingsScreen } from "@/nomayd/Settings.tsx";
import { orderTotal, allergySegment } from "@/nomayd/order";
import { MENUS, VOICE, composeFor, type Lang, type MenuDef, type MenuHeading } from "@/nomayd/menus";
import { feel } from "@/nomayd/sound";
import { MuteToggle } from "@/nomayd/MuteToggle";
import { Onboarding } from "@/nomayd/Onboarding";
import { Journal, type MenuMeta } from "@/nomayd/Journal";
import { Button } from "@/components/ui/button";

export const Route = createFileRoute("/")({
  head: () => ({
    meta: [
      { title: "nomad.eat — your dining journal for foreign menus" },
      { name: "description", content: "Translate any menu in place, tap the dishes you want, and let your phone order politely in the local language." },
      { property: "og:title", content: "nomad.eat — your dining journal for foreign menus" },
      { property: "og:description", content: "Before and after menu translation, tap-to-pick dishes, and spoken ordering." },
      { property: "og:type", content: "website" },
      { name: "twitter:card", content: "summary" },
    ],
  }),
  component: App,
});

type Screen = "boot" | "onboarding" | "home" | "menu" | "order" | "speak" | "settings" | "phrases" | "scan" | "listen";
type Item = { dish: DecodedDish; qty: number };
type Cart = Record<string, number>;
const spring = { type: "spring", stiffness: 420, damping: 32 } as const;
const K_ONB = "nomayd-onboarded", K_META = "nomayd-journal", K_HIDE = "nomayd-hidden";

function readJSON<T>(k: string, fallback: T): T {
  try { const v = localStorage.getItem(k); return v ? (JSON.parse(v) as T) : fallback; } catch { return fallback; }
}

function App() {
  const [screen, setScreen] = useState<Screen>("boot");
  const [menuId, setMenuId] = useState("tokyo");
  const [page, setPage] = useState(0);
  const [selected, setSelected] = useState<string[]>([]);
  const [carts, setCarts] = useState<Record<string, Cart>>({});
  const [sheet, setSheet] = useState<DecodedDish[] | null>(null);
  const [picker, setPicker] = useState(false);
  const [meta, setMeta] = useState<Record<string, MenuMeta>>({});
  const [hidden, setHidden] = useState<string[]>([]);
  const [speakItems, setSpeakItems] = useState<Item[]>([]);
  const [variantFor, setVariantFor] = useState<DecodedDish | null>(null);
  const [show, setShow] = useState<{ text: string; sub: string } | null>(null);
  const [back, setBack] = useState<Screen>("home");
  const settings = useSettings();

  useEffect(() => {
    const h = document.documentElement;
    const dark = settings.theme === "dark" || (settings.theme === "system" && window.matchMedia("(prefers-color-scheme: dark)").matches);
    h.classList.toggle("dark", dark);
    h.classList.toggle("hc", settings.contrast);
    h.style.fontSize = `${settings.fontScale * 100}%`;
  }, [settings.theme, settings.contrast, settings.fontScale]);

  useEffect(() => {
    setMeta(readJSON(K_META, {}));
    setHidden(readJSON(K_HIDE, []));
    setScreen(localStorage.getItem(K_ONB) ? "home" : "onboarding");
  }, []);
  const saveMeta = (id: string, patch: MenuMeta) => setMeta((m) => { const n = { ...m, [id]: { ...m[id], ...patch } }; localStorage.setItem(K_META, JSON.stringify(n)); return n; });
  const saveHidden = (h: string[]) => { setHidden(h); localStorage.setItem(K_HIDE, JSON.stringify(h)); };

  const menu = MENUS.find((m) => m.id === menuId) ?? MENUS[0]!;
  const cart = carts[menu.id] ?? {};
  const byId = useMemo(() => Object.fromEntries(menu.dishes.map((d) => [d.id, d])), [menu]);
  const cartItems: Item[] = Object.entries(cart).flatMap(([k, qty]) => { const dish = qty > 0 ? resolveKey(byId, k) : undefined; return dish ? [{ dish, qty }] : []; });
  const cartCount = cartItems.reduce((a, b) => a + b.qty, 0);
  const cartTotal = orderTotal(cartItems);
  const selItems: Item[] = selected.flatMap((k) => { const dish = resolveKey(byId, k); return dish ? [{ dish, qty: 1 }] : []; });
  const liveCount = cartCount + selItems.length;
  const liveTotal = orderTotal([...cartItems, ...selItems]);
  const setCart = (f: (c: Cart) => Cart) => setCarts((all) => ({ ...all, [menu.id]: f(all[menu.id] ?? {}) }));
  const setQty = (id: string, q: number) => { setCart((c) => ({ ...c, [id]: Math.max(0, q) })); };

  const addSelection = () => {
    const picked = selected.map((k) => resolveKey(byId, k)).filter((d): d is DecodedDish => !!d);
    setCart((c) => { const n = { ...c }; picked.forEach((d) => { n[d.id] = (n[d.id] ?? 0) + 1; }); return n; });
    setSelected([]);
    return picked;
  };
  const toggleDish = (d: DecodedDish) => {
    const keys = selected.filter((k) => k === d.id || k.startsWith(`${d.id}|`));
    if (keys.length) { feel.deselect(); setSelected((s) => s.filter((k) => !keys.includes(k))); return; }
    if (d.variants?.length) { feel.tap(); setVariantFor(d); return; }
    feel.select(); setSelected((s) => [...s, d.id]);
  };
  const onFabTap = () => {
    if (selected.length === 0 && cartItems.length === 0) { haptic([20, 40, 20]); return; }
    feel.select();
    setSheet(addSelection());
  };
  /** Items are passed straight to the speak screen so a hold never waits on the cart update. */
  const speakNow = (items: Item[]) => { saveMeta(menu.id, { lastOrder: items.reduce((a, b) => a + b.qty, 0) }); setSpeakItems(items); setScreen("speak"); };
  const onFabHold = () => {
    feel.done();
    const merged = new Map(cartItems.map((i) => [i.dish.id, { ...i }]));
    addSelection().forEach((d) => { const m = merged.get(d.id); if (m) m.qty += 1; else merged.set(d.id, { dish: d, qty: 1 }); });
    setSheet(null);
    speakNow([...merged.values()]);
  };
  const go = (to: Screen) => { setBack(screen); setScreen(to); };
  const finishOnboarding = () => { localStorage.setItem(K_ONB, "1"); setScreen("home"); };

  return (
    <div className="mx-auto flex h-dvh max-w-[440px] flex-col overflow-hidden bg-background">
      <MuteToggle />
      <AnimatePresence mode="wait" initial={false}>
        {screen === "onboarding" && <Slide key="onb"><Onboarding onFinish={finishOnboarding} /></Slide>}
        {screen === "home" && (
          <Slide key="home">
            <motion.div
              className="flex min-h-0 flex-1 flex-col"
              drag="x" dragDirectionLock dragConstraints={{ left: 0, right: 0 }} dragElastic={{ left: 0.65, right: 0.04 }}
              onDragEnd={(_, i) => { if (i.offset.x < -95 || (i.offset.x < -55 && i.velocity.x < -650)) { feel.page(); go("scan"); } }}
            >
              <Journal
                menus={MENUS.filter((m) => !hidden.includes(m.id))}
                meta={meta}
                hidden={hidden.length}
                onOpen={(m) => { feel.page(); setMenuId(m.id); setPage(0); setSelected([]); saveMeta(m.id, { opened: Date.now() }); setScreen("menu"); }}
                onDelete={(id) => saveHidden([...hidden, id])}
                onRestore={() => saveHidden([])}
                onReplay={() => setScreen("onboarding")}
                onSettings={() => { feel.tap(); go("settings"); }}
                onScan={() => { feel.tap(); go("scan"); }}
                onPhrases={() => { feel.tap(); go("phrases"); }}
              />
            </motion.div>
          </Slide>
        )}
        {screen === "menu" && (
          <Slide key={`menu-${menu.id}`}>
            <MenuScreen
              menu={menu}
              page={page}
              setPage={(n) => { feel.page(); setPage(n); }}
              selected={selected}
              cartCount={cartCount}
              liveCount={liveCount}
              liveTotal={liveTotal}
              cartTotal={cartTotal}
              toggle={toggleDish}
              onBack={() => setScreen("home")}
              onTap={onFabTap}
              onHold={onFabHold}
            />
          </Slide>
        )}
        {screen === "order" && (
          <Slide key="order">
            <OrderScreen items={cartItems} lang={menu.lang} setQty={setQty} onBack={() => setScreen("menu")} onMore={() => { feel.tap(); setPicker(true); }} onSpeak={() => { feel.done(); speakNow(cartItems); }} onPhrases={() => { feel.tap(); go("phrases"); }} />
          </Slide>
        )}
        {screen === "speak" && (
          <Slide key="speak">
            <SpeakScreen items={speakItems} lang={menu.lang} onClose={() => setScreen(cartItems.length ? "order" : "menu")} onListen={() => go("listen")} onShow={(text, sub) => setShow({ text, sub })} />
          </Slide>
        )}
        {screen === "settings" && <Slide key="settings"><SettingsScreen onBack={() => setScreen(back === "settings" ? "home" : back)} onReplay={() => setScreen("onboarding")} onClearHistory={() => saveHidden(MENUS.map((m) => m.id))} /></Slide>}
        {screen === "phrases" && <Slide key="phrases"><Phrasebook lang={menu.lang} onBack={() => setScreen(back)} onShow={(text, sub) => setShow({ text, sub })} /></Slide>}
        {screen === "scan" && (
          <Slide key="scan">
            <motion.div
              className="flex min-h-0 flex-1 flex-col"
              drag="x" dragDirectionLock dragConstraints={{ left: 0, right: 0 }} dragElastic={{ left: 0.04, right: 0.65 }}
              onDragEnd={(_, i) => { if (i.offset.x > 95 || (i.offset.x > 55 && i.velocity.x > 650)) { feel.page(); setScreen("home"); } }}
            >
              <ScanScreen onBack={() => setScreen("home")} onDemo={() => { setMenuId("tokyo"); setPage(0); setSelected([]); setScreen("menu"); }} onScanned={(id) => { setMenuId(id); setPage(0); setSelected([]); saveMeta(id, { opened: Date.now() }); setScreen("menu"); }} />
            </motion.div>
          </Slide>
        )}
        {screen === "listen" && <Slide key="listen"><ListenScreen lang={menu.lang} onBack={() => setScreen("speak")} onShow={(text, sub) => setShow({ text, sub })} /></Slide>}
      </AnimatePresence>

      <AddedSheet
        dishes={sheet}
        total={cartCount}
        price={cartTotal}
        onClose={() => setSheet(null)}
        onMore={() => { setSheet(null); feel.tap(); setPicker(true); }}
        onDone={() => { setSheet(null); feel.done(); setScreen("order"); }}
      />
      <PickerSheet open={picker} menu={menu} cart={cart} setQty={setQty} onClose={() => setPicker(false)}
        onDone={() => { setPicker(false); feel.done(); setScreen("order"); }} />
      <VariantSheet dish={variantFor} onClose={() => setVariantFor(null)} onPick={(vid) => { if (variantFor) { feel.select(); setSelected((s) => [...s, cartKey(variantFor.id, vid)]); } setVariantFor(null); }} />
      <ShowToWaiter text={show?.text ?? null} sub={show?.sub ?? ""} onClose={() => setShow(null)} />
    </div>
  );
}

function Slide({ children }: { children: React.ReactNode }) {
  return (
    <motion.div className="flex min-h-0 flex-1 flex-col" initial={{ opacity: 0, x: 24 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: -24 }} transition={{ duration: 0.22, ease: "easeOut" }}>
      {children}
    </motion.div>
  );
}

/* ---------------- Menu ---------------- */
const isOn = (selected: string[], id: string) => selected.some((k) => k === id || k.startsWith(`${id}|`));

function MenuScreen(p: { menu: MenuDef; page: number; setPage: (n: number) => void; selected: string[]; cartCount: number; cartTotal: string | null; liveCount: number; liveTotal: string | null; toggle: (d: DecodedDish) => void; onBack: () => void; onTap: () => void; onHold: () => void }) {
  const { menuAfter: after, menuView: view } = useSettings();
  const setAfter = (v: boolean) => setSettings({ menuAfter: v });
  const setView = (v: "overlay" | "list") => setSettings({ menuView: v });
  const settings = useSettings();
  const { menu } = p;
  const pg = menu.pages[p.page] ?? menu.pages[0]!;
  const dishes = menu.dishes.filter((d) => d.page === p.page);
  const cropH = pg.y1 - pg.y0;
  const multi = menu.pages.length > 1;
  const img = useRef<HTMLImageElement>(null);
  const [sampled, setSampled] = useState<Record<string, VisualProfile>>({});
  const sample = () => {
    const el = img.current;
    if (!el || !settings.autoMatch || menu.visual) return;
    const out: Record<string, VisualProfile> = {};
    for (const d of dishes) { if (d.visual) continue; const v = sampleProfile(el, d.box); if (!v) return; out[d.id] = v; }
    setSampled(out);
  };

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <header className="grid grid-cols-[auto_minmax(0,1fr)_auto] items-center gap-3 px-4 pb-2 pr-14 pt-[max(env(safe-area-inset-top),0.75rem)]">
        <IconBtn onClick={p.onBack} label="Back to journal"><ArrowLeft className="h-5 w-5" /></IconBtn>
        <div className="min-w-0">
          <p className="truncate font-display text-xl leading-tight">{menu.name}</p>
          <p className="truncate text-xs text-muted-foreground">{view === "list" ? `All ${menu.dishes.length} dishes` : `${pg.label}${multi ? ` · page ${p.page + 1} of ${menu.pages.length}` : ""}`}</p>
        </div>
        <NetBadge />
      </header>
      <div className="grid grid-cols-[auto_minmax(0,1fr)] items-center gap-2 px-4 pb-3">
        <div role="group" aria-label="View" className="relative flex rounded-full bg-secondary p-1">
          {(["overlay", "list"] as const).map((v) => (
            <button key={v} aria-label={v === "overlay" ? "Menu photo view" : "List view"} aria-pressed={view === v} onClick={() => { if (view !== v) { feel.toggle(); setView(v); } }} className="relative grid h-9 w-12 place-items-center rounded-full">
              {view === v && <motion.span layoutId="view" className="absolute inset-0 rounded-full bg-card shadow-sm" transition={spring} />}
              <span className="relative">{v === "overlay" ? <Layers className="h-[18px] w-[18px]" /> : <LayoutList className="h-[18px] w-[18px]" />}</span>
            </button>
          ))}
        </div>
        <AnimatePresence initial={false}>
          {view === "overlay" && (
            <motion.div key="ba" initial={{ opacity: 0, x: 8 }} animate={{ opacity: 1, x: 0 }} exit={{ opacity: 0, x: 8 }} role="group" aria-label="Before and after" className="relative grid grid-cols-2 rounded-full border border-border bg-secondary p-1 text-[13px] font-semibold">
              {([false, true] as const).map((v) => (
                <button key={String(v)} aria-pressed={after === v} onClick={() => { if (after !== v) { feel.toggle(); setAfter(v); } }} className="relative rounded-full py-1.5">
                  {after === v && <motion.span layoutId="ba" className="absolute inset-0 rounded-full bg-primary shadow-sm" transition={spring} />}
                  <span className={`relative ${after === v ? "text-primary-foreground" : "text-muted-foreground"}`}>{v ? "After" : "Before"}</span>
                </button>
              ))}
            </motion.div>
          )}
        </AnimatePresence>
      </div>

      <div className="min-h-0 flex-1 overflow-y-auto px-4 pb-36">
        {view === "list" ? (
          <motion.div drag="x" dragDirectionLock dragConstraints={{ left: 0, right: 0 }} dragElastic={{ left: 0.04, right: 0.3 }}
            onDragEnd={(_, i) => { if (i.offset.x > 70) { feel.page(); setView("overlay"); } }}>
            <DishList menu={menu} selected={p.selected} toggle={p.toggle} settings={settings} />
          </motion.div>
        ) : (
          <>
            <motion.div
              key={`p${p.page}`}
              initial={{ opacity: 0, rotateY: 8 }} animate={{ opacity: 1, rotateY: 0 }} transition={{ duration: 0.4 }}
              drag="x" dragDirectionLock dragConstraints={{ left: 0, right: 0 }} dragElastic={0.2}
              onDragEnd={(_, i) => { if (i.offset.x < -70) { if (p.page < menu.pages.length - 1) p.setPage(p.page + 1); else { feel.page(); setView("list"); } } else if (i.offset.x > 70 && p.page > 0) p.setPage(p.page - 1); }}
              className={`ident-${menu.identity} relative overflow-hidden rounded-3xl border border-border shadow-soft`}
              style={{ aspectRatio: `${menu.w} / ${cropH}`, containerType: "inline-size", ...profileVars(menu.visual) } as MotionStyle}
            >
              <img ref={img} src={menu.image} crossOrigin="anonymous" onLoad={sample} alt={`${menu.name} menu, ${pg.label}`} className="pointer-events-none absolute left-0 w-full max-w-none select-none" style={{ top: `${(-pg.y0 / cropH) * 100}%` }} draggable={false} />
              <AnimatePresence>
                {after && (menu.headings ?? []).filter((h) => h.page === p.page).map((h) => (
                  <motion.span key={h.english} aria-label={`Section: ${h.english}`} initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }}
                    className="overlay-pill pointer-events-none absolute flex items-center whitespace-nowrap px-[0.2em] leading-none tracking-wide"
                    style={{ ...profileVars(dishes[0]?.visual ?? menu.visual), left: `${(h.box.x / menu.w) * 100}%`, top: `${((h.box.y - pg.y0) / cropH) * 100}%`, width: `${(h.box.w / menu.w) * 100}%`, whiteSpace: "nowrap", overflow: "hidden", height: `${(h.box.h / cropH) * 100}%`, fontSize: `${(Math.min(h.box.h * 0.7, (h.box.w * 0.92) / (h.english.length * 0.5)) / menu.w) * 100}cqw`, fontStyle: "italic" } as MotionStyle}>
                    {menu.overlay === "local" ? h.local : h.english}
                  </motion.span>
                ))}
                {after && dishes.map((d, i) => <OverlayPill key={d.id} menu={menu} dish={d} visual={d.visual ?? sampled[d.id]} y0={pg.y0} cropH={cropH} index={i} on={isOn(p.selected, d.id)} onClick={() => p.toggle(d)} />)}
              </AnimatePresence>
            </motion.div>
            {multi && (
              <div className="mt-3 flex items-center justify-center gap-2">
                {menu.pages.map((_, i) => (
                  <button key={i} aria-label={`Page ${i + 1}`} onClick={() => { if (i !== p.page) p.setPage(i); }} className={`h-1.5 rounded-full transition-all ${i === p.page ? "w-6 bg-primary" : "w-1.5 bg-border"}`} />
                ))}
              </div>
            )}
          </>
        )}
        <Picks dishes={p.selected.map((k) => resolveKey(Object.fromEntries(menu.dishes.map((d) => [d.id, d])), k)).filter((d): d is DecodedDish => !!d)} />
        <p className="mt-4 text-center text-sm text-muted-foreground">
          {view === "overlay" && !after ? "Switch to After to tap dishes." : p.selected.length ? `${p.selected.length} selected · tap the button to add, hold to order now` : multi && view === "overlay" ? "Tap each dish you want. Swipe the menu to turn the page." : "Tap each dish you want. Hold the button to order instantly."}
        </p>
      </div>

      <BottomBar count={p.selected.length} cartCount={p.cartCount} cartTotal={p.cartTotal} liveCount={p.liveCount} liveTotal={p.liveTotal} onTap={p.onTap} onHold={p.onHold} />
    </div>
  );
}

/** Puts each dish under the nearest section title above it (same column first), keeping menu order. */
function groupByHeading(list: DecodedDish[], heads: MenuHeading[]): { heading: MenuHeading | null; dishes: DecodedDish[] }[] {
  if (!heads.length) return [{ heading: null, dishes: list }];
  const owner = (d: DecodedDish) => {
    const cx = d.box.x + d.box.w / 2;
    const above = heads.filter((h) => h.box.y <= d.box.y + d.box.h / 2);
    const pool = above.length ? above : heads;
    return pool.reduce((best, h) => {
      const score = (h2: MenuHeading) => Math.abs(h2.box.x + h2.box.w / 2 - cx) * 2 + Math.max(0, d.box.y - h2.box.y);
      return score(h) < score(best) ? h : best;
    });
  };
  const groups = heads.map((h) => ({ heading: h as MenuHeading | null, dishes: [] as DecodedDish[] }));
  for (const d of list) groups[heads.indexOf(owner(d))]!.dishes.push(d);
  const first = (g: { dishes: DecodedDish[] }) => list.indexOf(g.dishes[0]!);
  return groups.filter((g) => g.dishes.length).sort((a, b) => first(a) - first(b));
}

/** Dish warnings from the user's allergens, diet and spice tolerance. */
function warnings(d: DecodedDish, s: Settings): string[] {
  const w = (d.allergens ?? []).filter((a) => s.allergens.includes(a)).map((a) => `Contains ${a}`);
  if ((d.spiceLevel ?? 0) > s.spice) w.push("Hotter than you like");
  return w;
}

/** Every dish on every page, with original script, English, price and options. */
function DishList({ menu, selected, toggle, settings }: { menu: MenuDef; selected: string[]; toggle: (d: DecodedDish) => void; settings: Settings }) {
  const diet = settings.diet;
  return (
    <div>
      {menu.pages.map((pg, pi) => {
        const list = menu.dishes.filter((d) => d.page === pi && (!diet.length || diet.some((t) => d.dietaryTags?.includes(t)) || !d.dietaryTags));
        if (!list.length) return null;
        return (
          <section key={pi} className="mb-4">
            <p className="mb-2 px-2 text-[11px] font-semibold uppercase tracking-[0.2em] text-muted-foreground">{pg.label}</p>
            {groupByHeading(list, (menu.headings ?? []).filter((h) => h.page === pi)).map((g, gi) => (
              <div key={gi} className="mb-3">
                {g.heading && (
                  <div className="mb-2 mt-1 flex items-center gap-2 px-2" aria-label={`Section: ${g.heading.english}`}>
                    <span className="min-w-0 truncate font-display text-base italic"><span dir="auto" className="font-jp not-italic">{g.heading.local}</span> · {g.heading.english}</span>
                    <span className="h-px min-w-4 flex-1 bg-border" />
                    <span className="shrink-0 text-[11px] text-muted-foreground">{g.dishes.length}</span>
                  </div>
                )}
            <ul className="flex flex-col gap-2">
              {g.dishes.map((d, i) => {
                const on = isOn(selected, d.id);
                const w = warnings(d, settings);
                const low = (d.confidence ?? 1) < 0.7;
                const vkeys = selected.filter((k) => k.startsWith(`${d.id}|`)).map((k) => k.split("|")[1]);
                return (
                  <motion.li key={d.id} initial={{ opacity: 0, y: 6 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: Math.min(i, 12) * 0.02 }}>
                    <motion.button layout onClick={() => toggle(d)} aria-pressed={on} animate={{ y: on ? -2 : 0 }}
                      className={`grid w-full grid-cols-[auto_minmax(0,1fr)_auto] items-center gap-3 rounded-3xl border p-4 text-left transition-colors ${on ? "border-primary bg-card shadow-soft" : "border-border bg-card"}`}>
                      <span className={`grid h-6 w-6 shrink-0 place-items-center rounded-full border-2 transition ${on ? "border-primary bg-primary text-primary-foreground" : "border-border"}`}>{on && <Check className="h-3.5 w-3.5" strokeWidth={3.5} />}</span>
                      <span className="min-w-0">
                        <span dir="auto" className="block truncate font-jp text-lg font-bold leading-tight">{menu.overlay === "local" ? d.englishName : d.localName}</span>
                        {settings.romanization && d.romanized !== d.localName && <span className="block truncate text-xs text-muted-foreground">{d.romanized}</span>}
                        <span className="mt-0.5 block truncate font-display text-[15px]">{menu.overlay === "local" ? `Say: ${d.localName}` : d.englishName}</span>
                        {d.variants && <span className="mt-1.5 flex flex-wrap gap-1">{d.variants.map((v) => <span key={v.id} className={`rounded-full px-2 py-0.5 text-[11px] font-semibold ${vkeys.includes(v.id) ? "bg-primary text-primary-foreground" : "bg-secondary"}`}>{v.label} {v.priceText}</span>)}</span>}
                        {(w.length > 0 || low) && (
                          <span className="mt-1.5 flex flex-wrap gap-1">
                            {w.map((x) => <span key={x} className="inline-flex items-center gap-1 rounded-full bg-destructive/12 px-2 py-0.5 text-[11px] font-semibold text-destructive"><AlertTriangle className="h-3 w-3" />{x}</span>)}
                            {low && <span className="rounded-full border border-dashed border-accent-foreground/50 px-2 py-0.5 text-[11px] font-semibold text-accent-foreground">Unsure — check with staff</span>}
                          </span>
                        )}
                      </span>
                      <span className="shrink-0 text-right">
                        <span className="block text-sm font-semibold tabular-nums">{d.variants ? `${d.variants.length} options` : d.priceText}</span>
                        {(d.spiceLevel ?? 0) > 0 && <span className="mt-1 flex justify-end text-destructive">{Array.from({ length: d.spiceLevel ?? 0 }, (_, k) => <Flame key={k} className="h-3 w-3" />)}</span>}
                      </span>
                    </motion.button>
                  </motion.li>
                );
              })}
            </ul>
              </div>
            ))}
          </section>
        );
      })}
    </div>
  );
}

function OverlayPill({ menu, dish, visual, y0, cropH, on, onClick, index }: { menu: MenuDef; dish: DecodedDish; visual?: VisualProfile | undefined; y0: number; cropH: number; on: boolean; onClick: () => void; index: number }) {
  const { x, y, w, h } = dish.box;
  const name = menu.overlay === "local" ? dish.localName : dish.englishName;
  const low = (dish.confidence ?? 1) < 0.7;
  // Tokyo boxes are irregular, so text wraps to fit; the others read as one even line like the print.
  const wrap = true;
  const lines = name.length > 20 && w / h < 5.5 ? 2 : 1;
  const perLine = Math.ceil(name.length / lines);
  const cw = menu.identity === "tapas" ? 0.62 : 0.52;
  // Tiny OCR boxes produce a mathematically valid but effectively invisible
  // font size. Floor at 2.5% of image width so pills are legible at any resolution.
  const fs = Math.max(menu.w * 0.025, Math.min((h / lines) * 0.9, w / (perLine * cw)));
  return (
    <motion.button
      onClick={(e) => { e.stopPropagation(); onClick(); }}
      aria-pressed={on}
      aria-label={`${dish.englishName}, ${dish.variants ? `${dish.variants.length} options` : dish.priceText}${low ? ", unsure" : ""}`}
      initial={{ opacity: 0, scale: 0.9 }}
      animate={{ opacity: 1, scale: on ? 1.05 : 1, y: on ? -2 : 0 }}
      exit={{ opacity: 0, scale: 0.95, transition: { duration: 0.15 } }}
      transition={{ ...spring, delay: index * 0.02 }}
      className={`overlay-pill absolute flex min-h-[2.8%] items-center justify-center whitespace-normal break-words rounded px-[0.25em] py-[0.1em] text-center leading-[1.05] tracking-tight transition-colors ${on ? "ring-2 ring-card" : ""} ${low ? "underline decoration-dotted underline-offset-2" : ""}`}
      style={{ ...profileVars(visual), left: `${(x / menu.w) * 100}%`, top: `${((y - y0) / cropH) * 100}%`, width: `${Math.min(64, Math.max(14, (w / menu.w) * 100))}%`, minHeight: `${Math.max(2.8, (h / cropH) * 100)}%`, height: "auto", maxHeight: "12%", overflow: "hidden", fontSize: `max(2.2cqw, ${(fs / menu.w) * 100}cqw)` } as MotionStyle}
    >
      {name}{dish.variants && <span className="ml-[0.3em] opacity-70">▾</span>}
      <AnimatePresence>
        {on && (
          <motion.span initial={{ scale: 0 }} animate={{ scale: 1 }} exit={{ scale: 0 }} transition={spring} className="absolute -right-2 -top-2 grid h-5 w-5 place-items-center rounded-full bg-card text-primary shadow">
            <Check className="h-3 w-3" strokeWidth={3.5} />
          </motion.span>
        )}
      </AnimatePresence>
    </motion.button>
  );
}

function BottomBar({ count, cartCount, liveCount, liveTotal, onTap, onHold }: { count: number; cartCount: number; cartTotal: string | null; liveCount: number; liveTotal: string | null; onTap: () => void; onHold: () => void }) {
  const [holding, setHolding] = useState(false);
  const timer = useRef<number | null>(null);
  const held = useRef(false);
  const HOLD = 1500;
  const canHold = count + cartCount > 0;

  const down = () => {
    held.current = false;
    if (!canHold) return;
    setHolding(true);
    haptic(6);
    // Unlock speech inside the gesture so the spoken order can start when the hold completes (iOS/Android need this).
    try { const synth = window.speechSynthesis; if (synth) { const u = new SpeechSynthesisUtterance(" "); u.volume = 0; synth.speak(u); } } catch { /* no speech */ }
    timer.current = window.setTimeout(() => { held.current = true; setHolding(false); onHold(); }, HOLD);
  };
  const up = () => {
    if (timer.current) window.clearTimeout(timer.current);
    setHolding(false);
    if (!held.current) onTap();
    held.current = true;
  };
  const cancel = () => { if (timer.current) window.clearTimeout(timer.current); setHolding(false); held.current = true; };

  return (
    <div className="pointer-events-none absolute inset-x-0 bottom-0 mx-auto max-w-[440px] px-5 pb-[max(env(safe-area-inset-bottom),1.25rem)]">
      <div className="pointer-events-auto relative flex h-[72px] items-center justify-between rounded-full bg-card/85 px-5 shadow-soft backdrop-blur-xl">
        <div className="w-20 text-xs font-semibold text-muted-foreground">
          {liveCount > 0 ? <span className="text-foreground">{liveCount} {liveCount === 1 ? "item" : "items"}{liveTotal ? ` · ${liveTotal}` : ""}</span> : "Nothing yet"}
        </div>
        <div className="absolute left-1/2 top-1/2 -translate-x-1/2 -translate-y-[62%]">
          <motion.button
            aria-label="Add selected dishes, hold to order now"
            onPointerDown={down}
            onPointerUp={up}
            onPointerLeave={cancel}
            onPointerCancel={cancel}
            style={{ touchAction: "none" }}
            onContextMenu={(e) => e.preventDefault()}
            whileTap={{ scale: 0.92 }}
            className={`relative grid h-[76px] w-[76px] select-none place-items-center rounded-full ring-[6px] ring-background transition-colors ${canHold ? "bg-primary text-primary-foreground shadow-soft" : "bg-secondary text-muted-foreground"}`}
          >
            <svg className="absolute inset-0 -rotate-90" viewBox="0 0 76 76">
              <motion.circle cx="38" cy="38" r="34" fill="none" stroke="currentColor" strokeWidth="3" strokeLinecap="round" pathLength={1}
                initial={false} animate={{ pathLength: holding ? 1 : 0, opacity: holding ? 1 : 0 }} transition={{ duration: holding ? HOLD / 1000 : 0.15, ease: "linear" }} />
            </svg>
            <AnimatePresence mode="popLayout">
              {count > 0 ? (
                <motion.span key={count} initial={{ y: 10, opacity: 0 }} animate={{ y: 0, opacity: 1 }} exit={{ y: -10, opacity: 0 }} className="text-2xl font-extrabold">{count}</motion.span>
              ) : (
                <motion.span key="ic" initial={{ scale: 0.6 }} animate={{ scale: 1 }}>{cartCount > 0 ? <Check className="h-7 w-7" /> : <Plus className="h-7 w-7" />}</motion.span>
              )}
            </AnimatePresence>
          </motion.button>
        </div>
        <div className="w-20 text-right text-xs font-semibold text-muted-foreground">{holding ? <span className="text-primary">Keep holding…</span> : "Hold to speak"}</div>
      </div>
    </div>
  );
}

/* ---------------- Sheets ---------------- */
function Sheet({ open, onClose, children }: { open: boolean; onClose: () => void; children: React.ReactNode }) {
  return (
    <AnimatePresence>
      {open && (
        <>
          <motion.div className="fixed inset-0 z-40 bg-foreground/30" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} onClick={onClose} />
          <motion.div className="fixed inset-x-0 bottom-0 z-50 mx-auto flex max-h-[85dvh] max-w-[440px] flex-col rounded-t-[1.75rem] bg-card px-6 pb-[max(env(safe-area-inset-bottom),1.5rem)] pt-3" initial={{ y: "100%" }} animate={{ y: 0 }} exit={{ y: "100%" }} transition={spring}
            drag="y" dragConstraints={{ top: 0, bottom: 0 }} dragElastic={{ top: 0, bottom: 0.5 }} onDragEnd={(_, i) => { if (i.offset.y > 90) onClose(); }}>
            <div className="mx-auto mb-5 h-1.5 w-10 shrink-0 rounded-full bg-border" />
            {children}
          </motion.div>
        </>
      )}
    </AnimatePresence>
  );
}

function AddedSheet({ dishes, total, price, onClose, onMore, onDone }: { dishes: DecodedDish[] | null; total: number; price: string | null; onClose: () => void; onMore: () => void; onDone: () => void }) {
  return (
    <Sheet open={!!dishes} onClose={onClose}>
      <p className="text-sm font-semibold text-accent-foreground">{dishes?.length ? `Added ${dishes.length}` : "Your order"} · {total} item{total === 1 ? "" : "s"}{price ? ` · ${price}` : ""}</p>
      <h2 className="mt-1 font-display text-3xl">Anything else?</h2>
      {!!dishes?.length && (
        <ul className="mt-4 flex flex-col gap-2 overflow-y-auto">
          {dishes.map((d, i) => (
            <motion.li key={d.id} initial={{ opacity: 0, x: -10 }} animate={{ opacity: 1, x: 0 }} transition={{ delay: 0.08 + i * 0.05 }} className="flex items-center gap-3 rounded-2xl bg-muted px-4 py-3">
              <div className="min-w-0 flex-1">
                <p dir="auto" className="font-jp text-lg font-bold">{d.localName}</p>
                <p className="truncate text-xs text-muted-foreground">{d.englishName}</p>
              </div>
              {orderTotal([{ dish: d, qty: 1 }]) && <span className="shrink-0 text-sm font-semibold tabular-nums">{d.priceText}</span>}
              <Check className="h-4 w-4 shrink-0 text-accent-foreground" />
            </motion.li>
          ))}
        </ul>
      )}
      <div className="mt-6 grid grid-cols-2 gap-3">
        <button onClick={onMore} className="rounded-2xl border border-accent bg-secondary py-4 font-semibold text-secondary-foreground active:scale-[0.97] transition">Add more items</button>
        <button onClick={onDone} disabled={total === 0} className="rounded-2xl bg-primary py-4 font-semibold text-primary-foreground shadow-soft active:scale-[0.97] transition disabled:opacity-40">That's all</button>
      </div>
    </Sheet>
  );
}

/** Every dish on the current menu with + / − steppers. */
function PickerSheet({ open, menu, cart, setQty, onClose, onDone }: { open: boolean; menu: MenuDef; cart: Cart; setQty: (id: string, q: number) => void; onClose: () => void; onDone: () => void }) {
  const total = Object.values(cart).reduce((a, b) => a + b, 0);
  const byId = Object.fromEntries(menu.dishes.map((d) => [d.id, d]));
  const price = orderTotal(Object.entries(cart).flatMap(([k, qty]) => { const dish = qty > 0 ? resolveKey(byId, k) : undefined; return dish ? [{ dish, qty }] : []; }));
  return (
    <Sheet open={open} onClose={onClose}>
      <p className="text-sm font-semibold text-accent-foreground">{menu.name} · {total} item{total === 1 ? "" : "s"}{price ? ` · ${price}` : ""}</p>
      <h2 className="mt-1 font-display text-3xl">Add or remove dishes</h2>
      <ul className="-mx-2 mt-4 min-h-0 flex-1 overflow-y-auto px-2" onPointerDownCapture={(e) => e.stopPropagation()}>
        {menu.pages.map((pg, pi) => (
          <li key={pi}>
            <p className="mb-1 mt-3 text-[11px] font-semibold uppercase tracking-[0.2em] text-muted-foreground">{pg.label}</p>
            <ul>
              {menu.dishes.filter((d) => d.page === pi).flatMap((d) => (d.variants ?? [null]).map((v) => {
                const k = v ? cartKey(d.id, v.id) : d.id;
                const en = v ? v.englishName : d.englishName;
                return (
                  <li key={k} className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-3 border-b border-border py-2.5">
                    <div className="min-w-0">
                      <p className="truncate font-display text-lg leading-tight">{en}</p>
                      <p className="truncate text-xs text-muted-foreground">{v ? v.localName : d.localName} · {v ? v.priceText : d.priceText}</p>
                    </div>
                    <Stepper qty={cart[k] ?? 0} onChange={(q) => setQty(k, q)} label={en} />
                  </li>
                );
              }))}
            </ul>
          </li>
        ))}
      </ul>
      <button onClick={onDone} disabled={total === 0} className="mt-4 shrink-0 rounded-2xl bg-primary py-4 font-semibold text-primary-foreground shadow-soft active:scale-[0.98] transition disabled:opacity-40">Review order{price ? ` · ${price}` : ""}</button>
    </Sheet>
  );
}

/** One printed dish, several options with their own price (protein, size). */
function VariantSheet({ dish, onClose, onPick }: { dish: DecodedDish | null; onClose: () => void; onPick: (variantId: string) => void }) {
  return (
    <Sheet open={!!dish} onClose={onClose}>
      <p className="text-sm font-semibold text-accent-foreground">{dish?.variants?.length} options on the menu</p>
      <h2 className="mt-1 font-display text-3xl">{dish?.englishName}</h2>
      <p dir="auto" className="font-jp text-base text-muted-foreground">{dish?.localName}</p>
      <ul className="mt-4 flex flex-col gap-2">
        {dish?.variants?.map((v, i) => (
          <motion.li key={v.id} initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} transition={{ delay: 0.05 + i * 0.05 }}>
            <button onClick={() => onPick(v.id)} className="grid w-full grid-cols-[minmax(0,1fr)_auto] items-center gap-3 rounded-2xl bg-muted px-4 py-3.5 text-left active:scale-[0.98] transition">
              <span className="min-w-0"><span className="block font-semibold">{v.label}</span><span dir="auto" className="block truncate font-jp text-sm text-muted-foreground">{v.localLabel} · {v.localName}</span></span>
              <span className="shrink-0 rounded-full bg-card px-3 py-1 text-sm font-bold tabular-nums">{v.priceText}</span>
            </button>
          </motion.li>
        ))}
      </ul>
    </Sheet>
  );
}

function Stepper({ qty, onChange, label }: { qty: number; onChange: (q: number) => void; label: string }) {
  return (
    <div className="flex shrink-0 items-center gap-1 rounded-full bg-muted p-1">
      <button aria-label={`Less ${label}`} disabled={qty === 0} onClick={() => { feel.deselect(); onChange(qty - 1); }} className="grid h-8 w-8 place-items-center rounded-full bg-card disabled:opacity-40">{qty === 1 ? <X className="h-4 w-4" /> : <Minus className="h-4 w-4" />}</button>
      <span className="w-6 text-center font-semibold tabular-nums">{qty}</span>
      <button aria-label={`More ${label}`} onClick={() => { feel.select(); onChange(qty + 1); }} className="grid h-8 w-8 place-items-center rounded-full bg-card"><Plus className="h-4 w-4" /></button>
    </div>
  );
}

/* ---------------- Order list ---------------- */
function OrderScreen({ items, lang, setQty, onBack, onMore, onSpeak, onPhrases }: { items: Item[]; lang: Lang; setQty: (id: string, q: number) => void; onBack: () => void; onMore: () => void; onSpeak: () => void; onPhrases: () => void }) {
  const s = useSettings();
  const total = orderTotal(items);
  const allergy = s.allergyPrompt ? allergySegment(lang, s.allergens) : null;
  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <header className="flex items-center gap-3 px-4 pb-2 pr-14 pt-[max(env(safe-area-inset-top),0.75rem)]">
        <IconBtn onClick={onBack} label="Back to menu"><ArrowLeft className="h-5 w-5" /></IconBtn>
        <button onClick={onPhrases} className="ml-auto flex items-center gap-1.5 rounded-full bg-card px-3 py-2 text-xs font-semibold shadow-sm"><BookOpen className="h-3.5 w-3.5" />Phrasebook</button>
      </header>
      <div className="px-6 pt-2">
        <p className="text-[11px] font-semibold uppercase tracking-[0.28em] text-accent-foreground/80">L'addition</p>
        <h1 className="font-display text-[2.4rem] leading-tight">Your order</h1>
      </div>
      <ul className="mt-4 min-h-0 flex-1 overflow-y-auto px-4 pb-4">
        <AnimatePresence initial={false}>
          {items.map(({ dish, qty }) => (
            <motion.li key={dish.id} layout initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, height: 0, marginBottom: 0 }} className="mb-2 grid grid-cols-[minmax(0,1fr)_auto] items-center gap-3 rounded-3xl border border-border bg-card p-4">
              <div className="min-w-0">
                <p dir="auto" className="font-jp text-2xl font-bold leading-tight">{dish.localName}</p>
                <p className="mt-1 truncate text-xs text-muted-foreground">{dish.romanized === dish.localName ? dish.englishName : `${dish.romanized} · ${dish.englishName}`}</p>
                {orderTotal([{ dish, qty }]) && <p className="mt-1 text-sm font-semibold tabular-nums">{qty > 1 ? `${qty} × ${dish.priceText} = ${orderTotal([{ dish, qty }])}` : dish.priceText}</p>}
              </div>
              <Stepper qty={qty} onChange={(q) => setQty(dish.id, q)} label={dish.englishName} />
            </motion.li>
          ))}
        </AnimatePresence>
        {items.length === 0 && <p className="py-16 text-center text-muted-foreground">No dishes yet — add a few.</p>}
        {allergy && items.length > 0 && (
          <div className="mt-2 flex gap-3 rounded-3xl border border-destructive/30 bg-destructive/5 p-4">
            <AlertTriangle className="mt-1 h-4 w-4 shrink-0 text-destructive" />
            <div className="min-w-0"><p dir="auto" className="font-jp text-base font-bold leading-snug">{allergy.local}</p><p className="mt-1 text-xs text-muted-foreground">{allergy.english} · said with your order</p></div>
          </div>
        )}
        <button onClick={onMore} className="mt-2 flex w-full items-center justify-center gap-2 rounded-3xl border border-dashed border-accent py-4 font-semibold"><Plus className="h-4 w-4" />Add more items</button>
      </ul>
      <div className="px-5 pb-[max(env(safe-area-inset-bottom),1.25rem)] pt-2">
        {total && <div className="mb-3 flex items-baseline justify-between border-t border-dashed border-border px-1 pt-3"><span className="font-display text-xl">Total</span><span className="font-display text-2xl font-semibold tabular-nums">{total}</span></div>}
        <div role="group" aria-label="Order style" className="mb-3 grid grid-cols-2 rounded-full bg-secondary p-1 text-sm font-semibold">
          {(["polite", "short"] as const).map((v) => (
            <button key={v} aria-pressed={s.orderStyle === v} onClick={() => { if (s.orderStyle !== v) { feel.toggle(); setSettings({ orderStyle: v }); } }} className="relative rounded-full py-2">
              {s.orderStyle === v && <motion.span layoutId="style" className="absolute inset-0 rounded-full bg-card shadow-sm" transition={spring} />}
              <span className="relative">{v === "polite" ? "Polite sentence" : "Just the dishes"}</span>
            </button>
          ))}
        </div>
        <button onClick={onSpeak} disabled={!items.length} className="flex h-16 w-full items-center justify-center gap-3 rounded-full bg-primary text-lg font-semibold text-primary-foreground shadow-soft transition active:scale-[0.98] disabled:opacity-40">
          <Volume2 className="h-6 w-6" /> {s.speakAloud ? "Speak my order" : "Show my order"}
        </button>
      </div>
    </div>
  );
}

/* ---------------- Speak ---------------- */
/** Polite or short spoken order for these items. */
function orderSegments(lang: Lang, items: Item[], style: Settings["orderStyle"], allergy: Segment | null): Segment[] {
  const segs = composeFor(lang, items);
  const out = style === "short" && segs.length > 2 ? segs.slice(1, -1) : segs;
  if (!allergy) return out;
  return style === "short" ? [...out, allergy] : [...out.slice(0, -1), allergy, ...out.slice(-1)];
}

function SpeakScreen({ items, lang, onClose, onListen, onShow }: { items: Item[]; lang: Lang; onClose: () => void; onListen: () => void; onShow: (text: string, sub: string) => void }) {
  const st = useSettings();
  // Memoised: a new array each render would restart the speech every timer tick.
  const allergyKey = st.allergyPrompt ? st.allergens.join(",") : "";
  const segments = useMemo(() => orderSegments(lang, items, st.orderStyle, allergyKey ? allergySegment(lang, allergyKey.split(",")) : null), [lang, items, st.orderStyle, allergyKey]);
  const [active, setActive] = useState(-1);
  const [stopped, setStopped] = useState(false);
  const [run, setRun] = useState(0);
  const [elapsed, setElapsed] = useState(0);
  const playing = active >= 0 && active < segments.length;

  useEffect(() => {
    if (stopped) return;
    let cancelled = false;
    const { rate, voice: voiceId, speakAloud, cues } = getSettings();
    const synth = typeof window !== "undefined" ? window.speechSynthesis : undefined;
    const pickVoice = () => synth?.getVoices().find((v) => v.voiceURI === voiceId) ?? synth?.getVoices().find((v) => v.lang.toLowerCase().startsWith(lang));
    const say = (i: number) => {
      if (cancelled) return;
      if (i >= segments.length) { setActive(segments.length); if (cues) feel.done(); return; }
      const segment = segments[i];
      if (!segment) return;
      setActive(i);
      haptic(8);
      const next = () => window.setTimeout(() => say(i + 1), 180);
      if (synth && speakAloud) {
        const u = new SpeechSynthesisUtterance(segment.local);
        u.lang = VOICE[lang]; u.rate = rate;
        const v = pickVoice(); if (v) u.voice = v;
        let done = false;
        const fin = () => { if (!done) { done = true; next(); } };
        // No voice for this language: keep the line on screen long enough to read, then move on.
        u.onend = fin; u.onerror = () => window.setTimeout(fin, 900 + segment.local.length * 120);
        // Safety net if the phone has no voice for this language and never fires onend.
        window.setTimeout(fin, 2500 + segment.local.length * 260);
        synth.speak(u);
      } else {
        window.setTimeout(next, 900 + segment.local.length * 120);
      }
    };
    synth?.cancel();
    if (cues) haptic([20, 30, 20]);
    const t = window.setTimeout(() => say(0), 300);
    return () => { cancelled = true; window.clearTimeout(t); synth?.cancel(); };
  }, [segments, lang, stopped, run]);

  useEffect(() => {
    if (!playing || stopped) return;
    const timer = window.setInterval(() => setElapsed((n) => n + 1), 1000);
    return () => window.clearInterval(timer);
  }, [playing, stopped]);

  const togglePlayback = () => {
    feel.tap();
    if (!stopped && active < segments.length) {
      setStopped(true);
      setActive(segments.length);
      window.speechSynthesis?.cancel();
    } else {
      setElapsed(0);
      setActive(-1);
      setStopped(false);
      setRun((n) => n + 1);
    }
  };

  if (!segments.length) return null;
  const cur = segments[Math.min(Math.max(active, 0), segments.length - 1)];
  if (!cur) return null;
  const fullLocal = segments.map((x) => x.local).join(" ");
  const fullRoman = segments.map((x) => x.romanized).join(" ");

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <div className="rounded-b-[2.5rem] bg-primary px-6 pb-8 pt-[max(env(safe-area-inset-top),1rem)] text-primary-foreground">
        <div className="flex items-center justify-between">
          <button onClick={onClose} aria-label="Back" className="grid h-10 w-10 place-items-center rounded-full bg-primary-foreground/15"><ArrowLeft className="h-5 w-5" /></button>
          <div className="flex gap-1.5">
            {segments.map((_, i) => <span key={i} className={`h-1.5 rounded-full transition-all ${i === active ? "w-6 bg-primary-foreground" : i < active ? "w-1.5 bg-primary-foreground/80" : "w-1.5 bg-primary-foreground/35"}`} />)}
          </div>
<span className="w-10" />
        </div>
        <p className="mt-6 text-sm opacity-80">{stopped ? "Stopped — show this screen if needed" : playing ? (st.speakAloud ? "Speaking to your waiter" : "Show this to your waiter") : "Finished — show this screen if needed"}</p>
        {st.english && <p className="mt-1 text-[15px] font-semibold">{cur.english}</p>}
        <Wave className="mt-6 h-20" live={playing && st.speakAloud} />
      </div>

      <div className="min-h-0 flex-1 overflow-y-auto px-6 pb-6 pt-6">
        <p dir="auto" className={`font-jp font-bold ${fullLocal.length > 140 ? "text-lg leading-[1.7]" : fullLocal.length > 70 ? "text-[1.35rem] leading-[1.65]" : "text-[1.7rem] leading-[1.6]"}`}>
          {segments.map((x, i) => (
            <motion.span key={i} animate={{ opacity: i <= active ? 1 : 0.28 }} className={`box-decoration-clone rounded-lg px-1 transition-colors ${i === active ? "bg-accent text-primary-deep" : ""}`}>{x.local} </motion.span>
          ))}
        </p>
        {st.english && (
          <p data-testid="speak-english" className="mt-3 text-sm leading-relaxed">
            {segments.map((x, i) => <span key={i} className={`box-decoration-clone rounded-md px-0.5 transition-colors ${i === active ? "bg-secondary font-semibold text-foreground" : "text-muted-foreground"}`}>{x.english} </span>)}
          </p>
        )}
        {st.romanization && fullRoman !== fullLocal && <p className="mt-3 text-sm leading-relaxed text-muted-foreground">{fullRoman}</p>}
        <AnimatePresence>
          {!playing && active >= segments.length && st.listenReply && (
            <motion.button initial={{ opacity: 0, y: 10 }} animate={{ opacity: 1, y: 0 }} onClick={() => { feel.tap(); onListen(); }}
              className="mt-6 flex w-full items-center justify-center gap-2 rounded-full border border-accent bg-card py-4 font-semibold shadow-sm">
              <Mic className="h-5 w-5" />Listen to the waiter's reply
            </motion.button>
          )}
        </AnimatePresence>
      </div>

      <div className="grid shrink-0 grid-cols-[minmax(0,1fr)_5rem_minmax(0,1fr)] items-center gap-3 bg-background px-6 pb-[max(env(safe-area-inset-bottom),1.25rem)] pt-3">
        <span role="timer" aria-label="Playback time" className="text-center text-sm tabular-nums text-muted-foreground">{String(Math.floor(elapsed / 60)).padStart(2, "0")}:{String(elapsed % 60).padStart(2, "0")}</span>
        <Button onClick={togglePlayback} aria-label={!stopped && active < segments.length ? "Stop" : "Say again"} title={!stopped && active < segments.length ? "Stop speaking" : "Play order again"} size="icon" className="h-16 w-16 justify-self-center rounded-full shadow-soft ring-1 ring-primary/25 ring-offset-4 ring-offset-background transition active:scale-95 [&_svg]:size-6">
          {!stopped && active < segments.length ? <Square className="fill-current" /> : <RotateCcw />}
        </Button>
        <Button variant="ghost" aria-label="Show to waiter" onClick={() => { feel.tap(); onShow(fullLocal, fullRoman === fullLocal ? "" : fullRoman); }} className="h-16 w-full min-w-0 flex-col gap-1 whitespace-normal rounded-xl px-1 text-xs leading-tight text-muted-foreground">
          <Maximize2 /> <span>Show to<br />waiter</span>
        </Button>
      </div>
    </div>
  );
}

/* ---------------- bits ---------------- */
function Picks({ dishes }: { dishes: DecodedDish[] }) {
  return (
    <div className="mt-4 rounded-3xl border border-border bg-card p-4">
      <p className="text-xs font-semibold uppercase tracking-wider text-muted-foreground">Picked on this menu</p>
      {dishes.length === 0 ? (
        <p className="mt-2 text-sm text-muted-foreground">Nothing yet — translations sit right on each dish.</p>
      ) : (
        <motion.ul layout className="mt-3 flex flex-wrap gap-2">
          <AnimatePresence>
            {dishes.map((d) => (
              <motion.li key={d.id} layout initial={{ opacity: 0, scale: 0.8 }} animate={{ opacity: 1, scale: 1 }} exit={{ opacity: 0, scale: 0.8 }} transition={spring} className="rounded-full bg-secondary px-3 py-1.5">
                <span dir="auto" className="font-jp text-sm font-bold">{d.localName}</span>
                <span className="ml-1.5 text-xs text-muted-foreground">{d.englishName}</span>
              </motion.li>
            ))}
          </AnimatePresence>
        </motion.ul>
      )}
    </div>
  );
}

function Wave({ className = "", live = false }: { className?: string; live?: boolean }) {
  const bars = [8, 22, 34, 14, 40, 18, 28, 52, 20, 30, 12, 44, 24, 36, 10, 30, 46, 16, 26, 8];
  return (
    <div className={`flex items-center justify-between ${className}`} aria-hidden>
      {bars.map((h, i) => (
        <motion.span key={i} className={`w-[5px] rounded-full ${i % 5 === 3 ? "bg-primary-deep" : "bg-primary-foreground"}`}
          style={{ height: `${h * 1.4}%` }}
          animate={live ? { scaleY: [1, 0.3 + ((i * 7) % 10) / 8, 1] } : { scaleY: 1 }}
          transition={live ? { duration: 0.6 + (i % 4) * 0.15, repeat: Infinity, ease: "easeInOut" } : { duration: 0.3 }} />
      ))}
    </div>
  );
}

function IconBtn({ children, onClick, label }: { children: React.ReactNode; onClick: () => void; label: string }) {
  return <button aria-label={label} onClick={() => { haptic(6); onClick(); }} className="grid h-11 w-11 shrink-0 place-items-center rounded-full bg-card shadow-sm active:scale-95 transition">{children}</button>;
}
