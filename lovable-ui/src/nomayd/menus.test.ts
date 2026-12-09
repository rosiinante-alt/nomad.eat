import { describe, it, expect } from "vitest";
import { MENUS, composeFor, orientPages } from "./menus";

const menu = (id: string) => MENUS.find((m) => m.id === id)!;

describe("composeFor", () => {
  it("orders each Spanish dish as its own line with the quantity", () => {
    const [a, b] = menu("bodega").dishes;
    const segs = composeFor("es", [{ dish: a!, qty: 1 }, { dish: b!, qty: 2 }]);
    expect(segs).toHaveLength(4);
    expect(segs[1]!.local).toBe("Una de sopa de marisco,");
    expect(segs[2]!.local).toBe("Dos de gazpacho andaluz casero.");
  });
  it("orders Chinese dishes with portion counters", () => {
    const d = menu("sichuan").dishes[1]!;
    const segs = composeFor("zh", [{ dish: d, qty: 2 }]);
    expect(segs[1]!.local).toBe("香辣鱼，两份。");
  });
  it("every dish sits inside its menu image", () => {
    for (const m of MENUS) for (const d of m.dishes) {
      expect(d.box.x + d.box.w).toBeLessThanOrEqual(m.w);
      expect(d.box.y + d.box.h).toBeLessThanOrEqual(m.h);
      const pg = m.pages[d.page]!;
      expect(d.box.y).toBeGreaterThanOrEqual(pg.y0);
      expect(d.box.y + d.box.h).toBeLessThanOrEqual(pg.y1);
    }
  });
});

describe("page orientation", () => {
  it("orders pages by the printed page number and moves dishes with them", () => {
    const m = orientPages({ ...menu("urdu"), pages: [...menu("urdu").pages].reverse(), dishes: [{ ...menu("urdu").dishes[0]!, page: 1 }] });
    expect(m.pages.map((p) => p.printed)).toEqual([1, 2]);
    expect(m.dishes[0]!.page).toBe(0);
  });
  it("speaks an Urdu order with counts", () => {
    const segs = composeFor("ur", [{ dish: menu("urdu").dishes[0]!, qty: 2 }]);
    expect(segs[1]!.local).toBe("بٹیر کڑاہی دیسی گھی میں، دو۔");
  });
});
