import { fireEvent, render, screen } from "@testing-library/react";
import { beforeAll, beforeEach, describe, expect, it } from "vitest";

import { Onboarding } from "@/nomayd/Onboarding";

// jsdom has no PointerEvent, so the coordinates a swipe reads never reach the
// handlers. MouseEvent carries the same clientX/clientY fields.
beforeAll(() => {
  const w = window as unknown as { PointerEvent?: unknown };
  if (!w.PointerEvent) Object.defineProperty(window, "PointerEvent", { writable: true, value: window.MouseEvent });
});

// The tour turns pages on a horizontal swipe across the folio.
const surface = (c: HTMLElement) => {
  const el = c.querySelector("[data-folio]");
  if (!el) throw new Error("folio swipe surface missing");
  return el as HTMLElement;
};

const currentPage = (c: HTMLElement) => {
  const dots = Array.from(c.querySelectorAll<HTMLElement>('button[aria-label^="Page "]'));
  return dots.findIndex((d) => d.className.includes("w-6"));
};

const swipe = (el: HTMLElement, from: number, to: number, y = 200) => {
  fireEvent.pointerDown(el, { clientX: from, clientY: y, pointerId: 1 });
  fireEvent.pointerMove(el, { clientX: (from + to) / 2, clientY: y, pointerId: 1 });
  fireEvent.pointerMove(el, { clientX: to, clientY: y, pointerId: 1 });
  fireEvent.pointerUp(el, { clientX: to, clientY: y, pointerId: 1 });
};

describe("Onboarding page swipes", () => {
  beforeEach(() => localStorage.clear());

  it("turns forward on a left swipe and back on a right one", () => {
    const { container } = render(<Onboarding onFinish={() => {}} />);
    const folio = surface(container);
    expect(currentPage(container)).toBe(0);

    swipe(folio, 320, 180);
    expect(currentPage(container)).toBe(1);

    swipe(folio, 120, 300);
    expect(currentPage(container)).toBe(0);
  });

  it("leaves a mostly vertical drag to the page's own scrolling", () => {
    const { container } = render(<Onboarding onFinish={() => {}} />);
    const folio = surface(container);

    fireEvent.pointerDown(folio, { clientX: 200, clientY: 320, pointerId: 2 });
    fireEvent.pointerMove(folio, { clientX: 210, clientY: 140, pointerId: 2 });
    fireEvent.pointerUp(folio, { clientX: 210, clientY: 140, pointerId: 2 });

    expect(currentPage(container)).toBe(0);
    expect(screen.getByText(/Turn the corner to begin/)).toBeInTheDocument();
  });
});