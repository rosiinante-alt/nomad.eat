import { AnimatePresence, motion } from "framer-motion";
import { ArrowLeft, BookOpen, Camera, ChevronRight, Cloud, Download, FileJson, Flame, Globe, HardDrive, Mic, Moon, Plane, ShieldAlert, Trash2, Type, Volume2, Wifi } from "lucide-react";
import { useEffect, useState } from "react";
import { haptic } from "./data";
import { ALLERGENS, DIETS, LANGS, TEXT_SIZES, setSettings, useSettings, type Settings as S } from "./settings";
import { feel } from "./sound";

export function SettingsScreen({ onBack, onReplay, onClearHistory }: { onBack: () => void; onReplay: () => void; onClearHistory: () => void }) {
  const s = useSettings();
  const [confirm, setConfirm] = useState<null | "history" | "all">(null);
  const [voices, setVoices] = useState<SpeechSynthesisVoice[]>([]);
  useEffect(() => {
    const synth = window.speechSynthesis;
    if (!synth) return;
    const f = () => setVoices(synth.getVoices());
    f(); synth.addEventListener("voiceschanged", f);
    return () => synth.removeEventListener("voiceschanged", f);
  }, []);
  const set = (p: Partial<S>) => { feel.toggle(); setSettings(p); };

  const exportData = () => {
    const dump: Record<string, unknown> = {};
    for (let i = 0; i < localStorage.length; i++) { const k = localStorage.key(i); if (k?.startsWith("nomayd")) dump[k] = localStorage.getItem(k); }
    const url = URL.createObjectURL(new Blob([JSON.stringify(dump, null, 2)], { type: "application/json" }));
    const a = document.createElement("a"); a.href = url; a.download = "nomayd-data.json"; a.click(); URL.revokeObjectURL(url);
    feel.done();
  };

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <header className="flex items-center gap-3 px-4 pb-2 pr-14 pt-[max(env(safe-area-inset-top),0.75rem)]">
        <button aria-label="Back" onClick={() => { haptic(6); onBack(); }} className="grid h-11 w-11 place-items-center rounded-full bg-card shadow-sm"><ArrowLeft className="h-5 w-5" /></button>
        <div><p className="text-[11px] font-semibold uppercase tracking-[0.28em] text-accent-foreground/80">Réglages</p><h1 className="font-display text-3xl leading-none">Settings</h1></div>
      </header>
      <div className="min-h-0 flex-1 overflow-y-auto px-4 pb-10">
        <ModelCard s={s} />

        <Section icon={Globe} title="Languages" summary={`Menu ${s.destLang === "auto" ? "auto-detect" : s.destLang} · App ${s.appLang === "system" ? "system" : s.appLang}`}>
          <Row icon={Globe} title="Menu language" sub="Auto-detect reads the script; a hint improves accuracy">
            <select aria-label="Menu language" value={s.destLang} onChange={(e) => set({ destLang: e.target.value })} className="max-w-36 rounded-full bg-muted px-3 py-1.5 text-sm">
              <option value="auto">Auto-detect</option>
              {LANGS.map(([c, f, n]) => <option key={c} value={c}>{f} {n}</option>)}
            </select>
          </Row>
          <Row icon={Type} title="App language" sub="Interface and translations">
            <select aria-label="App language" value={s.appLang} onChange={(e) => set({ appLang: e.target.value })} className="max-w-36 rounded-full bg-muted px-3 py-1.5 text-sm">
              <option value="system">System default</option><option value="en">English</option><option value="ja">日本語</option><option value="ko">한국어</option><option value="zh">中文</option><option value="ar">العربية</option><option value="hi">हिन्दी</option>
            </select>
          </Row>
          <Toggle title="Show pronunciation" sub="Romaji, pinyin and transliteration under local names" on={s.romanization} set={(v) => set({ romanization: v })} />
          <Toggle title="Show English" sub="English line under the spoken order" on={s.english} set={(v) => set({ english: v })} />
        </Section>

        <Section icon={Volume2} title="Ordering & voice" summary={`${s.orderStyle === "polite" ? "Polite" : "Short"} · ${s.speakAloud ? "spoken aloud" : "shown only"} · ${s.rate.toFixed(2)}×`}>
          <Row icon={Volume2} title="Order style" sub={s.orderStyle === "polite" ? "Full polite sentence" : "Just the dish names"}>
            <Seg value={s.orderStyle} opts={[["polite", "Polite"], ["short", "Short"]]} set={(v) => set({ orderStyle: v })} />
          </Row>
          <Toggle title="Speak order aloud" sub="Off: show the screen to the waiter instead" on={s.speakAloud} set={(v) => set({ speakAloud: v })} />
          <Row icon={Volume2} title="Speech speed" sub={`${s.rate.toFixed(2)}×`}>
            <input aria-label="Speech speed" type="range" min={0.75} max={1.5} step={0.05} value={s.rate} onChange={(e) => setSettings({ rate: Number(e.target.value) })} className="w-28 accent-primary" />
          </Row>
          <Row icon={Volume2} title="Voice" sub={voices.length ? `${voices.length} voices on this phone` : "Uses the phone's voices"}>
            <select aria-label="Voice" value={s.voice} onChange={(e) => set({ voice: e.target.value })} className="max-w-36 rounded-full bg-muted px-3 py-1.5 text-sm">
              <option value="">Best for language</option>
              {voices.map((v) => <option key={v.voiceURI} value={v.voiceURI}>{v.name} · {v.lang}</option>)}
            </select>
          </Row>
          <Toggle title="Listen for waiter's reply" sub="Mic turns on after your order, on-device" on={s.listenReply} set={(v) => set({ listenReply: v })} />
          <Row icon={Mic} title="Mic timeout" sub="Stop listening after silence">
            <Seg value={String(s.micTimeout)} opts={[["4", "4s"], ["8", "8s"], ["15", "15s"]]} set={(v) => set({ micTimeout: Number(v) as 4 | 8 | 15 })} />
          </Row>
          <Toggle title="Sound & haptic cues" sub="When speaking starts and ends" on={s.cues} set={(v) => set({ cues: v })} />
        </Section>

        <Section icon={Plane} title="Offline & AI" summary={`${s.cloud ? "Cloud fallback on" : "Strict offline"} · ${s.packs.length} ${s.packs.length === 1 ? "pack" : "packs"}`}>
          <Toggle icon={Cloud} title="Use cloud AI when needed" sub={s.cloud ? "Falls back to cloud Gemini for hard menus" : "Strict offline — nothing leaves the phone"} on={s.cloud} set={(v) => set({ cloud: v })} />
          <Toggle icon={Plane} title="Show which model answered" sub="✈ On-device or ☁ Cloud badge on results" on={s.showSource} set={(v) => set({ showSource: v })} />
          <Toggle icon={Wifi} title="Download on Wi-Fi only" sub="Model and language packs" on={s.wifiOnly} set={(v) => set({ wifiOnly: v })} />
          <div className="py-3">
            <p className="text-sm font-semibold">Language packs for your trip</p>
            <p className="text-xs text-muted-foreground">Translation packs, ~30 MB each. Text recognition is built in.</p>
            <div className="mt-2 flex flex-wrap gap-1.5">
              {LANGS.slice(0, 12).map(([c, f, n]) => <Chip key={c} on={s.packs.includes(c)} onClick={() => set({ packs: s.packs.includes(c) ? s.packs.filter((x) => x !== c) : [...s.packs, c] })}>{f} {n}</Chip>)}
            </div>
          </div>
          <Toggle icon={Camera} title="Match menu colours automatically" sub="Read paper and ink colours from the photo" on={s.autoMatch} set={(v) => set({ autoMatch: v })} />
        </Section>

        <Section icon={ShieldAlert} title="Dietary & safety" summary={s.allergens.length ? `${s.allergens.length} ${s.allergens.length === 1 ? "allergen" : "allergens"}${s.allergyPrompt ? " · told to waiter" : ""}` : "No allergens set"}>
          <div className="py-3">
            <p className="text-sm font-semibold">My allergens</p>
            <p className="text-xs text-muted-foreground">Dishes that contain them get a warning</p>
            <div className="mt-2 flex flex-wrap gap-1.5">{ALLERGENS.map((a) => <Chip key={a} on={s.allergens.includes(a)} onClick={() => set({ allergens: s.allergens.includes(a) ? s.allergens.filter((x) => x !== a) : [...s.allergens, a] })}>{a}</Chip>)}</div>
          </div>
          <Toggle icon={ShieldAlert} title="Tell the waiter my allergies" sub={s.allergens.length ? "Added to every order in the local language, spoken and shown" : "Pick your allergens above first"} on={s.allergyPrompt} set={(v) => set({ allergyPrompt: v })} />
          <div className="py-3">
            <p className="text-sm font-semibold">Dietary preference</p>
            <div className="mt-2 flex flex-wrap gap-1.5">{DIETS.map((a) => <Chip key={a} on={s.diet.includes(a)} onClick={() => set({ diet: s.diet.includes(a) ? s.diet.filter((x) => x !== a) : [...s.diet, a] })}>{a}</Chip>)}</div>
          </div>
          <Row icon={Flame} title="Spice tolerance" sub="Flags dishes hotter than this">
            <Seg value={String(s.spice)} opts={[["1", "Mild"], ["2", "Medium"], ["3", "Hot"]]} set={(v) => set({ spice: Number(v) as 1 | 2 | 3 })} />
          </Row>
          <p className="my-2 flex gap-2 rounded-2xl bg-secondary p-3 text-xs text-secondary-foreground"><ShieldAlert className="h-4 w-4 shrink-0" />AI translations can be wrong; verify allergens with staff.</p>
        </Section>

        <Section icon={HardDrive} title="History & data" summary={s.saveMenus ? "Saving menus to journal" : "Not saving menus"}>
          <Toggle icon={HardDrive} title="Save decoded menus" sub="Keep menus in your journal" on={s.saveMenus} set={(v) => set({ saveMenus: v })} />
          <Action icon={Trash2} title="Clear history" sub="Remove saved menus from the journal" onClick={() => setConfirm("history")} />
          <Action icon={FileJson} title="Export my data" sub="Download everything as JSON" onClick={exportData} />
          <Action icon={Trash2} title="Delete all app data" sub="Settings, journal and tour progress" danger onClick={() => setConfirm("all")} />
          <p className="py-3 text-xs leading-relaxed text-muted-foreground">Where your data goes: menu photos never leave the phone — text is read on-device. Cloud fallback sends only the menu text. Your voice is transcribed on-device. No accounts, no ads, no analytics.</p>
        </Section>

        <Section icon={Camera} title="Privacy & permissions" summary="Camera, microphone, policy">
          <Perm name="camera" icon={Camera} title="Camera" sub="To read menus" />
          <Perm name="microphone" icon={Mic} title="Microphone" sub="To hear the waiter's reply" />
          <Action icon={BookOpen} title="Privacy policy" sub="nomayd.dev/privacy" onClick={() => window.open("https://nomayd.dev/privacy", "_blank")} />
          <Action icon={BookOpen} title="Open-source licences" sub="React, framer-motion, lucide and more" onClick={() => feel.tap()} />
        </Section>

        <Section icon={Moon} title="Appearance & accessibility" summary={`${s.theme === "system" ? "Auto" : s.theme === "light" ? "Light" : "Dark"} · ${TEXT_SIZES.find(([v]) => v === s.fontScale)?.[1] ?? "Standard"} text${s.contrast ? " · high contrast" : ""}`}>
          <Row icon={Moon} title="Theme" sub="Parisian Bistro">
            <Seg value={s.theme} opts={[["system", "Auto"], ["light", "Light"], ["dark", "Dark"]]} set={(v) => set({ theme: v })} />
          </Row>
          <div className="py-3">
            <p className="flex items-center gap-2 text-sm font-semibold"><Type className="h-4 w-4" />Text size</p>
            <div role="group" aria-label="Text size" className="mt-2 grid grid-cols-4 gap-1 rounded-2xl bg-secondary p-1">
              {TEXT_SIZES.map(([v, n]) => (
                <button key={n} aria-pressed={s.fontScale === v} onClick={() => set({ fontScale: v })} className={`rounded-xl px-1 py-2 text-xs font-semibold transition ${s.fontScale === v ? "bg-card shadow-sm" : "text-muted-foreground"}`}>{n}</button>
              ))}
            </div>
            <p className="mt-2 rounded-2xl bg-muted px-3 py-2 font-display text-lg">Café de Flore · Croissant &amp; Espresso</p>
          </div>
          <Toggle title="High contrast" sub="Stronger ink and borders" on={s.contrast} set={(v) => set({ contrast: v })} />
          <Action icon={BookOpen} title="Replay the tour" sub="See the folio onboarding again" onClick={onReplay} />
        </Section>
      </div>

      <AnimatePresence>
        {confirm && (
          <>
            <motion.div className="fixed inset-0 z-[80] bg-foreground/40" initial={{ opacity: 0 }} animate={{ opacity: 1 }} exit={{ opacity: 0 }} onClick={() => setConfirm(null)} />
            <motion.div role="alertdialog" aria-label="Confirm" initial={{ opacity: 0, scale: 0.92 }} animate={{ opacity: 1, scale: 1 }} exit={{ opacity: 0, scale: 0.95 }}
              className="fixed left-1/2 top-1/2 z-[81] w-[min(22rem,88vw)] -translate-x-1/2 -translate-y-1/2 rounded-[1.75rem] bg-card p-6 shadow-soft">
              <h2 className="font-display text-2xl">{confirm === "all" ? "Delete all app data?" : "Clear history?"}</h2>
              <p className="mt-2 text-sm text-muted-foreground">{confirm === "all" ? "Your settings, journal and tour progress will be erased from this phone." : "Saved menus disappear from your journal. Sample menus can be restored."}</p>
              <div className="mt-6 flex justify-end gap-2">
                <button onClick={() => setConfirm(null)} className="rounded-full px-4 py-2 font-semibold">Cancel</button>
                <button onClick={() => {
                  feel.remove();
                  if (confirm === "all") { Object.keys(localStorage).filter((k) => k.startsWith("nomayd")).forEach((k) => localStorage.removeItem(k)); location.reload(); }
                  else onClearHistory();
                  setConfirm(null);
                }} className="rounded-full bg-destructive px-4 py-2 font-semibold text-destructive-foreground">{confirm === "all" ? "Delete" : "Clear"}</button>
              </div>
            </motion.div>
          </>
        )}
      </AnimatePresence>
    </div>
  );
}

/** On-device model status: Available / Downloadable / Downloading / Unavailable. */
export function ModelCard({ s }: { s: S }) {
  const [pct, setPct] = useState(0);
  useEffect(() => {
    if (s.model !== "Downloading") return;
    const id = window.setInterval(() => setPct((p) => {
      if (p >= 100) { window.clearInterval(id); setSettings({ model: "Available" }); feel.done(); return 100; }
      return p + 4;
    }), 120);
    return () => window.clearInterval(id);
  }, [s.model]);
  const ready = s.model === "Available";
  return (
    <div className={`mt-2 rounded-3xl p-5 ${ready ? "bg-primary text-primary-foreground" : "border border-border bg-card"}`}>
      <div className="flex items-center gap-3">
        <span className={`grid h-11 w-11 place-items-center rounded-full ${ready ? "bg-primary-foreground/15" : "bg-secondary"}`}><Plane className="h-5 w-5" /></span>
        <div className="min-w-0 flex-1">
          <p className="font-display text-xl leading-tight">Gemini Nano</p>
          <p className={`text-xs ${ready ? "opacity-80" : "text-muted-foreground"}`}>{ready ? "Ready — menus decode in airplane mode" : s.model === "Downloading" ? `Downloading… ${pct}%` : "On-device model · 1.2 GB · works offline"}</p>
        </div>
        {s.model === "Downloadable" && <button onClick={() => { feel.select(); setPct(0); setSettings({ model: "Downloading" }); }} className="flex items-center gap-1.5 rounded-full bg-primary px-4 py-2 text-sm font-semibold text-primary-foreground"><Download className="h-4 w-4" />Get</button>}
      </div>
      {s.model === "Downloading" && <div className="mt-4 h-1.5 overflow-hidden rounded-full bg-secondary"><motion.div className="h-full rounded-full bg-primary" animate={{ width: `${pct}%` }} /></div>}
    </div>
  );
}

function Section({ icon: I, title, summary, children }: { icon: Icon; title: string; summary: string; children: React.ReactNode }) {
  const [open, setOpen] = useState(false);
  return (
    <section className="mt-3 overflow-hidden rounded-3xl border border-border bg-card shadow-sm">
      <button aria-expanded={open} onClick={() => { feel.tap(); setOpen((o) => !o); }} className="grid w-full grid-cols-[auto_minmax(0,1fr)_auto] items-center gap-3 p-4 text-left">
        <span className="grid h-10 w-10 place-items-center rounded-full bg-secondary"><I className="h-4 w-4 text-accent-foreground" /></span>
        <span className="min-w-0"><span className="block font-display text-lg leading-tight">{title}</span><span className="block truncate text-xs text-muted-foreground">{summary}</span></span>
        <motion.span animate={{ rotate: open ? 90 : 0 }} transition={{ type: "spring", stiffness: 400, damping: 30 }}><ChevronRight className="h-4 w-4 text-muted-foreground" /></motion.span>
      </button>
      <AnimatePresence initial={false}>
        {open && (
          <motion.div initial={{ height: 0, opacity: 0 }} animate={{ height: "auto", opacity: 1 }} exit={{ height: 0, opacity: 0 }} transition={{ duration: 0.28, ease: [0.2, 0.8, 0.2, 1] }}>
            <div className="mx-4 divide-y divide-border border-t border-border pb-1">{children}</div>
          </motion.div>
        )}
      </AnimatePresence>
    </section>
  );
}
type Icon = typeof Globe;
function Row({ icon: I, title, sub, children }: { icon?: Icon; title: string; sub: string; children: React.ReactNode }) {
  return (
    <div className="grid grid-cols-[minmax(0,1fr)_auto] items-center gap-3 py-3">
      <div className="flex min-w-0 items-center gap-3">
        {I && <I className="h-4 w-4 shrink-0 text-accent-foreground" />}
        <div className="min-w-0"><p className="text-sm font-semibold">{title}</p><p className="truncate text-xs text-muted-foreground">{sub}</p></div>
      </div>
      <div className="shrink-0">{children}</div>
    </div>
  );
}
function Toggle({ icon, title, sub, on, set }: { icon?: Icon; title: string; sub: string; on: boolean; set: (v: boolean) => void }) {
  return (
    <Row {...(icon ? { icon } : {})} title={title} sub={sub}>
      <button role="switch" aria-checked={on} aria-label={title} onClick={() => set(!on)} className={`relative h-7 w-12 rounded-full transition-colors ${on ? "bg-primary" : "bg-muted"}`}>
        <motion.span layout transition={{ type: "spring", stiffness: 500, damping: 32 }} className={`absolute top-1 h-5 w-5 rounded-full bg-card shadow ${on ? "right-1" : "left-1"}`} />
      </button>
    </Row>
  );
}
function Seg<T extends string>({ value, opts, set }: { value: T; opts: [T, string][]; set: (v: T) => void }) {
  return (
    <div className="flex rounded-full bg-muted p-0.5 text-xs font-semibold">
      {opts.map(([v, l]) => <button key={v} aria-pressed={value === v} onClick={() => value !== v && set(v)} className={`rounded-full px-2.5 py-1.5 transition ${value === v ? "bg-card shadow-sm" : "text-muted-foreground"}`}>{l}</button>)}
    </div>
  );
}
function Chip({ on, onClick, children }: { on: boolean; onClick: () => void; children: React.ReactNode }) {
  return <button aria-pressed={on} onClick={onClick} className={`rounded-full border px-3 py-1 text-xs font-medium capitalize transition ${on ? "border-primary bg-primary text-primary-foreground" : "border-border bg-background"}`}>{children}</button>;
}
function Action({ icon: I, title, sub, onClick, danger }: { icon: Icon; title: string; sub: string; onClick: () => void; danger?: boolean }) {
  return (
    <button onClick={() => { haptic(6); onClick(); }} className="grid w-full grid-cols-[minmax(0,1fr)_auto] items-center gap-3 py-3 text-left">
      <div className="flex min-w-0 items-center gap-3"><I className={`h-4 w-4 shrink-0 ${danger ? "text-destructive" : "text-accent-foreground"}`} /><div className="min-w-0"><p className={`text-sm font-semibold ${danger ? "text-destructive" : ""}`}>{title}</p><p className="truncate text-xs text-muted-foreground">{sub}</p></div></div>
      <ChevronRight className="h-4 w-4 text-muted-foreground" />
    </button>
  );
}
function Perm({ name, icon, title, sub }: { name: "camera" | "microphone"; icon: Icon; title: string; sub: string }) {
  const [state, setState] = useState("checking");
  useEffect(() => {
    navigator.permissions?.query({ name: name as PermissionName }).then((p) => { setState(p.state); p.onchange = () => setState(p.state); }).catch(() => setState("ask"));
  }, [name]);
  const label = state === "granted" ? "Allowed" : state === "denied" ? "Blocked — change in phone settings" : "Asks when needed";
  return <Row icon={icon} title={title} sub={`${sub} · ${label}`}><span className={`h-2.5 w-2.5 rounded-full ${state === "granted" ? "bg-jade" : state === "denied" ? "bg-destructive" : "bg-border"}`} /></Row>;
}
