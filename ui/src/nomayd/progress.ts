/**
 * What the phone says it is doing, and how the scan screen shows it.
 *
 * A scan runs on the phone: OCR, then a decode, then assembling the menu. The
 * screen used to guess with its own timer, which meant a full progress bar
 * could sit motionless for a minute while the phone was still working — the
 * scan looked frozen. These helpers keep the picture true: stages only move
 * when the phone says they moved, and the bar never fills before the menu
 * exists.
 */
export type ScanStageId = "reading" | "translating" | "arranging";

export interface ScanStageSpec {
  id: ScanStageId;
  /** Shown as the headline while this stage runs. */
  label: string;
  /** Shown in the checklist underneath, past tense, once the stage is done. */
  done: string;
}

export const SCAN_STAGES: ScanStageSpec[] = [
  { id: "reading", label: "Reading menu…", done: "Read the printed text" },
  { id: "translating", label: "Translating dishes…", done: "Translated the dishes" },
  { id: "arranging", label: "Arranging courses…", done: "Arranged into courses" },
];

/** Index of a stage, or the first stage for anything the phone did not name. */
export function stageIndex(id: string | null | undefined): number {
  const i = SCAN_STAGES.findIndex((s) => s.id === id);
  return i < 0 ? 0 : i;
}

/** The furthest stage reached so far: the phone never works backwards. */
export function advanceStage(current: number, incoming: string | null | undefined): number {
  const next = stageIndex(incoming);
  return Math.max(clampStage(current), next);
}

/** How full the bar is. Only a finished scan fills it. */
export function stagePercent(stage: number, done = false): number {
  if (done) return 100;
  // 8 / 42 / 76: enough movement to read as progress, never enough to claim
  // the menu is ready while the phone is still arranging it.
  return [8, 42, 76][clampStage(stage)]!;
}

/** "0:07" — the clock next to the spinner, so the wait has a size. */
export function elapsedClock(ms: number): string {
  const total = Math.max(0, Math.floor(ms / 1000));
  const minutes = Math.floor(total / 60);
  const seconds = total % 60;
  return `${minutes}:${String(seconds).padStart(2, "0")}`;
}

/** A line of reassurance once the wait is long enough to worry about. */
export function patienceNote(ms: number): string | null {
  return ms >= 6_000 ? "Still reading — long menus take a moment." : null;
}

function clampStage(stage: number): number {
  if (!Number.isFinite(stage)) return 0;
  return Math.min(Math.max(Math.trunc(stage), 0), SCAN_STAGES.length - 1);
}
