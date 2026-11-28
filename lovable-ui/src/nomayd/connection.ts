import { useSyncExternalStore } from "react";
import { useOnline, useSettings } from "./settings";

/** What the top badge shows. A backend can push any of these with setConnection(). */
export type ConnectionMode = "cloud" | "on-device" | "offline" | "syncing";
export interface ConnectionState { mode: ConnectionMode; label: string; description: string }

export const CONNECTION_LABELS: Record<ConnectionMode, Omit<ConnectionState, "mode">> = {
  cloud: { label: "Cloud", description: "Using cloud AI" },
  "on-device": { label: "On-device", description: "Online, using the on-device model" },
  offline: { label: "Offline · on-device", description: "No internet, working on-device" },
  syncing: { label: "Syncing", description: "Reconnecting to cloud" },
};

let override: ConnectionState | null = null;
const subs = new Set<() => void>();
/** Backend hook: pass a state to force it, or null to go back to automatic detection. */
export function setConnection(next: (Partial<ConnectionState> & { mode: ConnectionMode }) | null) {
  override = next ? { ...CONNECTION_LABELS[next.mode], ...next } : null;
  subs.forEach((f) => f());
}

export function autoMode(online: boolean, cloud: boolean, model: string): ConnectionMode {
  if (!online) return "offline";
  return cloud && model !== "Available" ? "cloud" : "on-device";
}

export function useConnection(): ConnectionState {
  const online = useOnline();
  const s = useSettings();
  const o = useSyncExternalStore((f) => { subs.add(f); return () => subs.delete(f); }, () => override, () => null);
  if (o) return o;
  const mode = autoMode(online, s.cloud, s.model);
  return { mode, ...CONNECTION_LABELS[mode] };
}

// Native backend seam: the Android shell pushes connection state here.
if (typeof window !== "undefined") (window as unknown as { __nomadSetConnection: typeof setConnection }).__nomadSetConnection = setConnection;
