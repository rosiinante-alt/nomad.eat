import React from 'react';
import {AbsoluteFill, useCurrentFrame, useVideoConfig, Sequence, Audio, staticFile} from 'remotion';
import {SIZE} from '../brand';
import {Intro} from './Intro';
import {Manifesto} from './Manifesto';
import {MultiLang} from './MultiLang';
import {DishSelection} from './DishSelection';
import {FirebaseArch} from './FirebaseArch';
import {ArchStrip} from './ArchStrip';
import {CodeFlash} from './CodeFlash';
import {StatCards} from './StatCards';
import {EndCard} from './EndCard';
import {Narrative} from './Narrative';

// Master composition: assembles all GFX + VO narration into final video
// Timeline locked to docs/VIDEO_SCRIPT.md (175s / 2:55)
export const Master: React.FC = () => {
  const {fps} = useVideoConfig();

  return (
    <AbsoluteFill>
      {/* VO narration layer (all 20 clips) */}
      <Sequence from={0} durationInFrames={fps * 4.687}>
        <Audio src={staticFile("sentences/A1.wav")} volume={1} />
      </Sequence>
      <Sequence from={fps * 5} durationInFrames={fps * 4.292}>
        <Audio src={staticFile("sentences/A2.wav")} volume={1} />
      </Sequence>
      <Sequence from={fps * 9.7} durationInFrames={fps * 8.669}>
        <Audio src={staticFile("sentences/A3.wav")} volume={1} />
      </Sequence>

      <Sequence from={fps * 18.7} durationInFrames={fps * 2.897}>
        <Audio src={staticFile("sentences/B1.wav")} volume={1} />
      </Sequence>
      <Sequence from={fps * 22.4} durationInFrames={fps * 14.089}>
        <Audio src={staticFile("sentences/B2.wav")} volume={1} />
      </Sequence>
      <Sequence from={fps * 38} durationInFrames={fps * 6.891}>
        <Audio src={staticFile("sentences/B3.wav")} volume={1} />
      </Sequence>
      <Sequence from={fps * 47.5} durationInFrames={fps * 6.299}>
        <Audio src={staticFile("sentences/B4.wav")} volume={1} />
      </Sequence>
      <Sequence from={fps * 56} durationInFrames={fps * 4.819}>
        <Audio src={staticFile("sentences/B5.wav")} volume={1} />
      </Sequence>

      <Sequence from={fps * 66} durationInFrames={fps * 3.071}>
        <Audio src={staticFile("sentences/C1.wav")} volume={1} />
      </Sequence>
      <Sequence from={fps * 71} durationInFrames={fps * 5.962}>
        <Audio src={staticFile("sentences/C2.wav")} volume={1} />
      </Sequence>
      <Sequence from={fps * 85} durationInFrames={fps * 5.544}>
        <Audio src={staticFile("sentences/C3.wav")} volume={1} />
      </Sequence>
      <Sequence from={fps * 94} durationInFrames={fps * 7.276}>
        <Audio src={staticFile("sentences/C4.wav")} volume={1} />
      </Sequence>
      <Sequence from={fps * 101.6} durationInFrames={fps * 3.154}>
        <Audio src={staticFile("sentences/C5.wav")} volume={1} />
      </Sequence>

      <Sequence from={fps * 107} durationInFrames={fps * 4.687}>
        <Audio src={staticFile("sentences/D1.wav")} volume={1} />
      </Sequence>
      <Sequence from={fps * 112} durationInFrames={fps * 10.155}>
        <Audio src={staticFile("sentences/D2.wav")} volume={1} />
      </Sequence>
      <Sequence from={fps * 122.5} durationInFrames={fps * 10.286}>
        <Audio src={staticFile("sentences/D3.wav")} volume={1} />
      </Sequence>

      <Sequence from={fps * 133.5} durationInFrames={fps * 7.496}>
        <Audio src={staticFile("sentences/E1.wav")} volume={1} />
      </Sequence>
      <Sequence from={fps * 142.5} durationInFrames={fps * 9.741}>
        <Audio src={staticFile("sentences/E2.wav")} volume={1} />
      </Sequence>
      <Sequence from={fps * 152.5} durationInFrames={fps * 5.59}>
        <Audio src={staticFile("sentences/E3.wav")} volume={1} />
      </Sequence>

      <Sequence from={fps * 161} durationInFrames={fps * 5.599}>
        <Audio src={staticFile("sentences/F1.wav")} volume={1} />
      </Sequence>
      <Sequence from={fps * 168} durationInFrames={fps * 2.021}>
        <Audio src={staticFile("sentences/F2.wav")} volume={1} />
      </Sequence>

      {/* GFX video layer: timeline with correct durations */}
      
      {/* 0–5s: Intro */}
      <Sequence from={0} durationInFrames={fps * 5}>
        <Intro />
      </Sequence>

      {/* 5–12s: Manifesto (problem statement) */}
      <Sequence from={fps * 5} durationInFrames={fps * 7}>
        <Manifesto />
      </Sequence>

      {/* 12–22s: MultiLang (3-language showcase) */}
      <Sequence from={fps * 12} durationInFrames={fps * 10}>
        <MultiLang />
      </Sequence>

      {/* 22–34s: DishSelection (menu, prices, allergens) */}
      <Sequence from={fps * 22} durationInFrames={fps * 12}>
        <DishSelection />
      </Sequence>

      {/* 34–48s: FirebaseArch (4-panel Firebase tech callouts) */}
      <Sequence from={fps * 34} durationInFrames={fps * 14}>
        <FirebaseArch />
      </Sequence>

      {/* 48–60s: ArchStrip (architecture deep-dive) */}
      <Sequence from={fps * 48} durationInFrames={fps * 12}>
        <ArchStrip />
      </Sequence>

      {/* 60–70s: StatCards (impact stats) */}
      <Sequence from={fps * 60} durationInFrames={fps * 10}>
        <StatCards />
      </Sequence>

      {/* 70–76s: CodeFlash (hybrid inference policy) */}
      <Sequence from={fps * 70} durationInFrames={fps * 6}>
        <CodeFlash />
      </Sequence>

      {/* 76–160s: Narrative (rotating quotes + manifesto themes) */}
      <Sequence from={fps * 76} durationInFrames={fps * 84}>
        <Narrative />
      </Sequence>

      {/* 160–175s: EndCard (closing, branding, Firebase AI Logic) */}
      <Sequence from={fps * 160} durationInFrames={fps * 15}>
        <EndCard />
      </Sequence>
    </AbsoluteFill>
  );
};
