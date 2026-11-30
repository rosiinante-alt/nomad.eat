import { describe, expect, it } from "vitest";

import { phoneVoices, pickVoice } from "@/nomayd/voices";

/**
 * The failure this guards against: an order that starts speaking before the
 * phone has listed its voices, so the first lines use the engine default and
 * the rest switch to the chosen voice. One voice is resolved per order.
 */

type Fake = {
  voices: SpeechSynthesisVoice[];
  listeners: Array<() => void>;
  getVoices: () => SpeechSynthesisVoice[];
  removeEventListener: (kind: string, fn: () => void) => void;
  addEventListener: (kind: string, fn: () => void) => void;
};

function fakeSynth() {
  const f: Fake = {
    voices: [],
    listeners: [],
    getVoices: () => f.voices,
    addEventListener: (kind, fn) => {
      if (kind === "voiceschanged") f.listeners.push(fn);
    },
    removeEventListener: (kind, fn) => {
      if (kind !== "voiceschanged") return;
      const i = f.listeners.indexOf(fn);
      if (i >= 0) f.listeners.splice(i, 1);
    },
  };
  return f as unknown as SpeechSynthesis & {
    voices: SpeechSynthesisVoice[];
    listeners: Array<() => void>;
  };
}

const voice = (voiceURI: string, lang: string) =>
  ({
    voiceURI,
    name: voiceURI,
    lang,
    default: false,
    localService: true,
  }) as unknown as SpeechSynthesisVoice;

describe("order voice", () => {
  it("waits for a phone that lists its voices late", async () => {
    const synth = fakeSynth() as unknown as {
      voices: SpeechSynthesisVoice[];
      listeners: Array<() => void>;
    };
    const real = synth as unknown as SpeechSynthesis;
    const zh = voice("Google 普通话", "zh-CN");
    // The engine answers empty at first, then announces its voices.
    setTimeout(() => {
      synth.voices = [zh];
      synth.listeners.forEach((fn) => fn());
    }, 60);
    const voices = await phoneVoices(real, [50, 120]);
    expect(voices.map((v) => v.voiceURI)).toEqual(["Google 普通话"]);
  });

  it("returns an empty list when the phone has no voices at all", async () => {
    const synth = fakeSynth() as unknown as SpeechSynthesis;
    await expect(phoneVoices(synth, [30, 60])).resolves.toEqual([]);
  });

  it("picks the chosen voice, then the first voice in the language", () => {
    const chosen = voice("chosen", "zh-CN");
    const other = voice("other", "zh-CN");
    expect(pickVoice([other, chosen], "chosen", "zh")?.voiceURI).toBe("chosen");
    expect(pickVoice([other], "", "zh")?.voiceURI).toBe("other");
    expect(pickVoice([voice("jp", "ja-JP")], "", "zh")).toBeUndefined();
  });
});
