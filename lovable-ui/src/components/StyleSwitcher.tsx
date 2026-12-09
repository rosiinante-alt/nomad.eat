import { useEffect, useState } from "react";
import { Palette } from "lucide-react";

export const STYLES = [
  { id: "classic", name: "Original" },
  { id: "swiss", name: "Swiss Dot-Matrix" },
  { id: "kyoto", name: "Kyoto Warm" },
  { id: "paris", name: "Parisian Bistro" },
  { id: "midnight", name: "Midnight Obsidian" },
  { id: "lumina", name: "Frosted Lumina" },
] as const;

export function StyleSwitcher() {
  const [style, setStyle] = useState<string>("classic");
  const [open, setOpen] = useState(false);
  useEffect(() => {
    const saved = localStorage.getItem("nomayd-style");
    if (saved) setStyle(saved);
  }, []);
  useEffect(() => {
    document.documentElement.dataset["style"] = style;
    localStorage.setItem("nomayd-style", style);
  }, [style]);
  return (
    <div className="fixed right-3 top-[calc(max(env(safe-area-inset-top),0.75rem)+3rem)] z-[60] flex flex-col items-end gap-2">
      <button aria-label="Change style" onClick={() => setOpen((o) => !o)} className="grid h-10 w-10 place-items-center rounded-full bg-card text-foreground shadow-soft border">
        <Palette className="h-5 w-5" />
      </button>
      {open && (
        <div className="w-52 rounded-2xl border bg-popover p-1.5 text-popover-foreground shadow-soft">
          {STYLES.map((s) => (
            <button key={s.id} onClick={() => { setStyle(s.id); setOpen(false); }}
              className={`block w-full rounded-xl px-3 py-2 text-left text-sm font-semibold ${style === s.id ? "bg-primary text-primary-foreground" : "hover:bg-muted"}`}>
              {s.name}
            </button>
          ))}
        </div>
      )}
    </div>
  );
}
