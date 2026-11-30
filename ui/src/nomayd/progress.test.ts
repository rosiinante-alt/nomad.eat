import { describe, expect, it } from "vitest";
import {
  SCAN_STAGES,
  advanceStage,
  elapsedClock,
  patienceNote,
  stageIndex,
  stagePercent,
} from "./progress";

/**
 * The scan screen is the only part of the app that has to dance to the phone's
 * tune: OCR, the cloud and the on-device model all take as long as they take.
 * What it must never do is show a finished progress bar while the phone is
 * still working — that is what makes a slow scan look like a frozen app.
 */
describe("scan progress", () => {
  it("names the three things the phone actually does", () => {
    expect(SCAN_STAGES.map((s) => s.id)).toEqual(["reading", "translating", "arranging"]);
    for (const s of SCAN_STAGES) {
      expect(s.label.endsWith("…")).toBe(true);
      expect(s.done.length).toBeGreaterThan(0);
    }
  });

  it("reads an unknown or missing stage as the first one", () => {
    expect(stageIndex("reading")).toBe(0);
    expect(stageIndex("translating")).toBe(1);
    expect(stageIndex("arranging")).toBe(2);
    expect(stageIndex("warming-up")).toBe(0);
    expect(stageIndex(undefined)).toBe(0);
    expect(stageIndex(null)).toBe(0);
    expect(stageIndex("")).toBe(0);
  });

  it("only ever moves forward, because the phone never works backwards", () => {
    expect(advanceStage(0, "translating")).toBe(1);
    expect(advanceStage(1, "translating")).toBe(1);
    expect(advanceStage(1, "arranging")).toBe(2);
    expect(advanceStage(2, "reading")).toBe(2);
    expect(advanceStage(1, "nonsense")).toBe(1);
    expect(advanceStage(2, undefined)).toBe(2);
  });

  it("never fills the bar while the phone is still working", () => {
    expect(stagePercent(0)).toBeLessThan(stagePercent(1));
    expect(stagePercent(1)).toBeLessThan(stagePercent(2));
    expect(stagePercent(2)).toBeLessThan(100);
    expect(stagePercent(2, true)).toBe(100);
    expect(stagePercent(0)).toBeGreaterThan(0);
    expect(stagePercent(-4)).toBe(stagePercent(0));
    expect(stagePercent(99)).toBe(stagePercent(2));
  });

  it("counts the seconds a traveller is standing there waiting", () => {
    expect(elapsedClock(0)).toBe("0:00");
    expect(elapsedClock(-500)).toBe("0:00");
    expect(elapsedClock(900)).toBe("0:00");
    expect(elapsedClock(7_400)).toBe("0:07");
    expect(elapsedClock(65_000)).toBe("1:05");
    expect(elapsedClock(600_000)).toBe("10:00");
  });

  it("says something reassuring only once the wait is long enough to notice", () => {
    expect(patienceNote(0)).toBeNull();
    expect(patienceNote(5_999)).toBeNull();
    expect(patienceNote(6_000)!.toLowerCase()).toContain("still");
    expect(patienceNote(30_000)).toBe(patienceNote(6_000));
  });
});
