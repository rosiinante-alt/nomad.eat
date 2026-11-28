import { describe, expect, it } from "vitest";
import { autoMode } from "./connection";
describe("connection badge mode", () => {
  it("says offline when there is no internet", () => expect(autoMode(false, true, "Downloadable")).toBe("offline"));
  it("uses cloud when online and cloud is on", () => expect(autoMode(true, true, "Downloadable")).toBe("cloud"));
  it("uses on-device when cloud is off", () => expect(autoMode(true, false, "Available")).toBe("on-device"));
});
