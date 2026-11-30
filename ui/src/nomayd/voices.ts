/**
 * The voices a phone offers, and the one voice an order speaks in.
 *
 * Android's TTS engine boots asynchronously: asking for voices in the first
 * second after the page opens can answer with an empty list, and a phone that
 * speaks each line as it is composed would then start in its default voice
 * and switch to the chosen one a line later. The order therefore waits for
 * the list once, picks one voice for the whole run, and keeps it.
 */

/** Wait in these steps (ms) for a TTS engine that lists its voices late. */
const VOICE_WAITS = [200, 500, 900, 1500];

/** The phone's voices, waiting a moment for a late TTS engine. */
export function phoneVoices(
  synth: SpeechSynthesis | undefined,
  waits: number[] = VOICE_WAITS,
): Promise<SpeechSynthesisVoice[]> {
  if (!synth) return Promise.resolve([]);
  const now = synth.getVoices();
  if (now.length) return Promise.resolve(now);
  return new Promise((resolve) => {
    let done = false;
    const settle = (force: boolean) => {
      if (done) return;
      const list = synth.getVoices();
      if (!list.length && !force) return;
      done = true;
      synth.removeEventListener("voiceschanged", check);
      resolve(list);
    };
    const check = () => settle(false);
    synth.addEventListener("voiceschanged", check);
    waits.forEach((ms, i) => window.setTimeout(() => settle(i === waits.length - 1), ms));
  });
}

/** The one voice an order uses: the chosen one, else the first in its language. */
export function pickVoice(
  voices: SpeechSynthesisVoice[],
  voiceId: string,
  lang: string,
): SpeechSynthesisVoice | undefined {
  return (
    voices.find((v) => v.voiceURI === voiceId) ??
    voices.find((v) => v.lang.toLowerCase().startsWith(lang))
  );
}
