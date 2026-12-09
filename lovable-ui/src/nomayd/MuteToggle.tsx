import { Volume2, VolumeX } from "lucide-react";
import { haptic } from "./data";
import { setMuted, useMuted } from "./sound";

/** Small corner switch: silences sound effects, haptics keep working. */
export function MuteToggle() {
  const muted = useMuted();
  return (
    <button
      aria-label={muted ? "Turn sound effects on" : "Mute sound effects"}
      aria-pressed={muted}
      onClick={() => { haptic(muted ? [6, 20, 10] : 10); setMuted(!muted); }}
      className="fixed right-3 top-[max(env(safe-area-inset-top),0.75rem)] z-[70] grid h-9 w-9 place-items-center rounded-full border border-accent/70 bg-card/90 text-foreground shadow-sm backdrop-blur transition active:scale-90"
    >
      {muted ? <VolumeX className="h-4 w-4 text-muted-foreground" /> : <Volume2 className="h-4 w-4 text-accent-foreground" />}
    </button>
  );
}
