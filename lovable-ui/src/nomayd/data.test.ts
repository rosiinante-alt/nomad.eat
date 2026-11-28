import { describe, it, expect } from "vitest";
import { composeOrder, DEMO_DISHES } from "./data";

describe("composeOrder", () => {
  it("lists each selected dish as its own spoken line between greeting and closing", () => {
    const a = DEMO_DISHES[0]!, b = DEMO_DISHES[1]!;
    const segs = composeOrder([{ dish: a, qty: 1 }, { dish: b, qty: 2 }]);
    expect(segs).toHaveLength(4);
    expect(segs[1]!.local).toBe("親子丼をひとつ、");
    expect(segs[2]!.local).toBe("サラダセットをふたつ。");
  });
});
