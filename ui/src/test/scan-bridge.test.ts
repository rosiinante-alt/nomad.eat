import { readFileSync } from "node:fs";
import { resolve } from "node:path";
import { afterEach, beforeEach, describe, expect, it, vi } from "vitest";

/**
 * The scan handshake with the phone, exercised through the real shim the
 * Android shell injects into the WebView.
 *
 * The scan runs on the phone and answers by pushing a "scan-result" event at
 * some later moment. The failure this guards against is silent death: a page
 * that waits forever because the result arrived a hair before the page started
 * listening, or because nothing ever arrived at all.
 */

const SHIM = readFileSync(resolve(process.cwd(), "..", "app/src/main/assets/web-shim.js"), "utf8");

interface Sent {
  [k: string]: unknown;
}

function boot(sent: Partial<Record<string, (...args: unknown[]) => unknown>>) {
  const calls: Record<string, unknown[][]> = {};
  const bridge = new Proxy(
    { ...sent },
    {
      get(target, key: string) {
        if (key in target) {
          const fn = target[key] as (...a: unknown[]) => unknown;
          return (...args: unknown[]) => {
            (calls[key] ??= []).push(args);
            return fn(...args);
          };
        }
        return undefined;
      },
    },
  );
  (window as unknown as { Nomad: unknown }).Nomad = bridge;
  new Function(SHIM)();
  return calls;
}

const menu = { id: "scan-1", name: "Chez Nous", dishes: [] };

beforeEach(() => {
  vi.useFakeTimers();
  delete (window as unknown as { __nomadDecode?: unknown }).__nomadDecode;
});

afterEach(() => {
  vi.useRealTimers();
  vi.restoreAllMocks();
});

describe("scan bridge", () => {
  it("hands the photo to the phone and waits for the result", async () => {
    const calls = boot({ scan: () => JSON.stringify({ id: "scan-1", pending: true }) });
    const registered: unknown[] = [];
    (window as unknown as { __nomadRegisterMenu: (m: unknown) => void }).__nomadRegisterMenu = (
      m,
    ) => registered.push(m);

    const pending = window.__nomadDecode!({
      kind: "gallery",
      dataUrl: "data:image/jpeg;base64,AAAA",
    });
    expect(calls["scan"]?.[0]?.[0]).toBe("AAAA");

    window.nomadEvent({
      t: "scan-result",
      id: "scan-1",
      result: { ok: true, menu, source: "IN_CLOUD" },
    });

    await expect(pending).resolves.toBe("scan-1");
    expect(registered).toEqual([menu]);
  });

  it("keeps a result that lands before the page starts listening", async () => {
    // The phone is fast enough — on a cached menu or an instant error — to
    // answer inside the very call that started it.
    boot({
      scan: () => {
        window.nomadEvent({
          t: "scan-result",
          id: "scan-fast",
          result: { ok: true, menu: { ...menu, id: "scan-fast" }, source: "ON_DEVICE" },
        });
        return JSON.stringify({ id: "scan-fast", pending: true });
      },
    });
    (window as unknown as { __nomadRegisterMenu: () => void }).__nomadRegisterMenu = () => {};

    await expect(
      window.__nomadDecode!({ kind: "camera", dataUrl: "data:image/jpeg;base64,AAAA" }),
    ).resolves.toBe("scan-fast");
  });

  it("rejects with the phone's own words when the menu could not be read", async () => {
    boot({ scan: () => JSON.stringify({ id: "scan-2", pending: true }) });
    const pending = window.__nomadDecode!({
      kind: "camera",
      dataUrl: "data:image/jpeg;base64,AAAA",
    });
    window.nomadEvent({
      t: "scan-result",
      id: "scan-2",
      result: { ok: false, error: "No menu text found — hold steady." },
    });
    await expect(pending).rejects.toThrow("No menu text found — hold steady.");
  });

  it("gives up at the deadline and tells the phone to stop", async () => {
    const calls = boot({
      scan: () => JSON.stringify({ id: "scan-3", pending: true }),
      cancelScan: () => {},
    });
    const pending = window.__nomadDecode!({
      kind: "camera",
      dataUrl: "data:image/jpeg;base64,AAAA",
    });
    const settled = expect(pending).rejects.toThrow(/took too long|timed out/i);
    // The page waits as long as the phone's own scan timeout (90 s): a first
    // scan may be fetching a translation pack.
    await vi.advanceTimersByTimeAsync(96_000);
    await settled;
    expect(calls["cancelScan"]?.[0]?.[0]).toBe("scan-3");
  });

  it("lets the traveller give up first", async () => {
    boot({ scan: () => JSON.stringify({ id: "scan-4", pending: true }) });
    const pending = window.__nomadDecode!({
      kind: "camera",
      dataUrl: "data:image/jpeg;base64,AAAA",
    });
    const settled = expect(pending).rejects.toThrow(/cancel/i);
    window.__nomadCancelScans!();
    await settled;
  });

  it("passes the phone's real stages to the screen that shows them", async () => {
    boot({ scan: () => JSON.stringify({ id: "scan-5", pending: true }) });
    const seen: string[] = [];
    const stop = window.__nomadScanStage!((e) => seen.push(e.stage));

    window.nomadEvent({ t: "scan-progress", id: "scan-5", stage: "reading" });
    window.nomadEvent({ t: "scan-progress", id: "scan-5", stage: "translating" });
    expect(seen).toEqual(["reading", "translating"]);

    stop();
    window.nomadEvent({ t: "scan-progress", id: "scan-5", stage: "arranging" });
    expect(seen).toEqual(["reading", "translating"]);
  });

  it("restores the saved menus the phone kept for the journal", () => {
    const registered: string[] = [];
    (
      window as unknown as { __nomadRegisterMenu: (m: { id: string }) => void }
    ).__nomadRegisterMenu = (m) => registered.push(m.id);
    boot({ savedMenus: () => JSON.stringify([{ id: "kept-1" }, { id: "kept-2" }, null]) });

    window.dispatchEvent(new CustomEvent("nomad:menus-ready"));
    expect(registered).toEqual(["kept-1", "kept-2"]);
  });
});

declare global {
  interface Window {
    nomadEvent: (e: Sent) => void;
    __nomadDecode?: (src: { kind: string; dataUrl: string | null }) => Promise<string | null>;
    __nomadCancelScans?: () => void;
    __nomadScanStage?: (fn: (e: { stage: string }) => void) => () => void;
  }
}
