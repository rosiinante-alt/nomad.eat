import { describe, expect, it } from "vitest";
import { allergySegment, orderTotal } from "./order";
import type { DecodedDish } from "./data";

const dish = (priceText: string): DecodedDish => ({ id: priceText, localName: "x", englishName: "x", romanized: "x", priceText, page: 0, box: { x: 0, y: 0, w: 1, h: 1 } });

describe("orderTotal", () => {
  it("multiplies price by quantity and keeps the currency", () => {
    expect(orderTotal([{ dish: dish("€7.00"), qty: 2 }, { dish: dish("€7.50"), qty: 1 }])).toBe("€21.50");
  });
  it("adds whole-number prices", () => {
    expect(orderTotal([{ dish: dish("14"), qty: 1 }, { dish: dish("39"), qty: 2 }])).toBe("92");
  });
  it("skips bundle prices and returns null when nothing is priced", () => {
    expect(orderTotal([{ dish: dish("5 for $15"), qty: 1 }, { dish: dish("—"), qty: 1 }])).toBeNull();
  });
});

describe("allergySegment", () => {
  it("is empty without allergens", () => { expect(allergySegment("es", [])).toBeNull(); });
  it("names each allergen in the menu language", () => {
    expect(allergySegment("es", ["shellfish", "egg"])?.local).toContain("marisco, huevo");
  });
});
