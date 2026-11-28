import { describe, it, expect } from "vitest";
import { cartKey, resolveKey } from "./data";
import { MENUS, composeFor } from "./menus";

const sichuan = MENUS.find((m) => m.id === "sichuan")!;
const byId = Object.fromEntries(sichuan.dishes.map((d) => [d.id, d]));

describe("dish variants", () => {
  it("one printed dish carries several options, each with its own price", () => {
    const fish = byId["wushan"]!;
    expect(fish.variants?.map((v) => v.priceText)).toEqual(["50元", "68元", "88元"]);
  });
  it("a chosen option becomes its own order line with its own name and price", () => {
    const d = resolveKey(byId, cartKey("wushan", "luyu"))!;
    expect(d.priceText).toBe("68元");
    expect(composeFor("zh", [{ dish: d, qty: 1 }])[1]!.local).toBe("巫山烤鲈鱼，一份。");
  });
  it("an unknown option resolves to nothing", () => {
    expect(resolveKey(byId, "wushan|nope")).toBeUndefined();
  });
});
