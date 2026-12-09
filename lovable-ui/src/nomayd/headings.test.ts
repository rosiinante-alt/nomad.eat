import { describe, it, expect } from "vitest";
import { isHeading, section, splitEntries } from "./headings";
import { d } from "./data";
import { MENUS } from "./menus";

describe("section titles", () => {
  it("recognises an unpriced section title as a heading", () => {
    expect(isHeading(section(0, "De primero", "Starters", 0, 0, 10, 10))).toBe(true);
  });
  it("keeps a priced dish orderable even when its name looks like a section", () => {
    expect(isHeading(d("x", 0, "Pollo", "pollo", "Chicken", "€9", 0, 0, 10, 10))).toBe(false);
  });
  it("keeps an English-printed dish with unknown price orderable", () => {
    expect(isHeading(d("x", 0, "فول", "fūl", "Foul", "—", 0, 0, 10, 10))).toBe(false);
  });
  it("splits headings out of the dish list", () => {
    const r = splitEntries([section(0, "热菜篇", "Hot Dishes", 0, 0, 1, 1), d("a", 0, "烤虾", "", "Grilled Shrimp", "68元", 0, 0, 1, 1)]);
    expect(r.dishes.map((x) => x.id)).toEqual(["a"]);
    expect(r.headings.map((h) => h.english)).toEqual(["Hot Dishes"]);
  });
  it("no menu lets a heading be ordered", () => {
    for (const m of MENUS) for (const x of m.dishes) expect(x.id.startsWith("h-")).toBe(false);
    expect(MENUS.filter((m) => (m.headings ?? []).length > 0).length).toBeGreaterThanOrEqual(8);
  });
});
