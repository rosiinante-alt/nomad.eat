import { act, cleanup, fireEvent, render, screen, waitFor } from "@testing-library/react";
import { afterEach, describe, expect, it, vi } from "vitest";
import { DecodeRitual } from "@/nomayd/Decoding";

/**
 * The scan screen runs while a traveller stands at a table, phone in hand. A
 * bar that fills and then sits still is indistinguishable from a hung app, so
 * on the phone the screen follows the scan's own stages and offers a way out.
 */
afterEach(() => {
  cleanup();
  vi.useRealTimers();
});

const status = () => screen.getByRole("status");

describe("the scan screen", () => {
  it("waits on the first stage until the phone says otherwise", async () => {
    render(<DecodeRitual chips={[]} live={{ stage: null }} />);
    expect(status()).toHaveTextContent("Reading menu…");

    await new Promise((r) => setTimeout(r, 250));
    expect(status()).toHaveTextContent("Reading menu…");
    expect(status()).not.toHaveTextContent("Arranging courses…");
  });

  it("moves when the phone moves", async () => {
    const { rerender } = render(<DecodeRitual chips={[]} live={{ stage: "reading" }} />);
    rerender(<DecodeRitual chips={[]} live={{ stage: "translating" }} />);
    await waitFor(() => expect(status()).toHaveTextContent("Translating dishes…"));

    rerender(<DecodeRitual chips={[]} live={{ stage: "arranging" }} />);
    await waitFor(() => expect(status()).toHaveTextContent("Arranging courses…"));
  });

  it("does not walk back when the phone retries a stage", async () => {
    const { rerender } = render(<DecodeRitual chips={[]} live={{ stage: "arranging" }} />);
    rerender(<DecodeRitual chips={[]} live={{ stage: "reading" }} />);
    await waitFor(() => expect(status()).toHaveTextContent("Arranging courses…"));
  });

  it("shows the seconds passing and lets the traveller give up", () => {
    vi.useFakeTimers();
    const onCancel = vi.fn();
    render(<DecodeRitual chips={[]} live={{ stage: "reading" }} onCancel={onCancel} />);

    act(() => vi.advanceTimersByTime(6_000));
    expect(status()).toHaveTextContent("0:06");
    expect(status()).toHaveTextContent(/still/i);

    fireEvent.click(screen.getByRole("button", { name: /cancel/i }));
    expect(onCancel).toHaveBeenCalledTimes(1);
  });

  it("rehearses the demo menu on a timer, with no cancel button", () => {
    vi.useFakeTimers();
    const onDemo = vi.fn();
    render(<DecodeRitual chips={["Starters", "Mains"]} onDone={onDemo} />);

    act(() => vi.advanceTimersByTime(1_300));
    expect(status()).toHaveTextContent("Starters found");
    expect(screen.queryByRole("button", { name: /cancel/i })).toBeNull();

    act(() => vi.advanceTimersByTime(10_000));
    expect(onDemo).toHaveBeenCalled();
  });
});
