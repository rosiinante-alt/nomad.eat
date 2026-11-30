import React from 'react';
import {AbsoluteFill, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND, FONT, SIZE} from '../brand';

// Extended narrative section: repeating manifesto themes + impact showcase
const QUOTES = [
  {text: '1.4B travelers', sub: 'every year'},
  {text: '59 languages', sub: 'offline'},
  {text: '$200 phone', sub: 'airplane mode'},
  {text: 'Open source', sub: 'Apache 2.0'},
];

export const Narrative: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();

  const cycleFrame = frame % (fps * 20); // 20s cycle
  const quoteIndex = Math.floor(cycleFrame / (fps * 5)); // 5s per quote

  return (
    <AbsoluteFill style={{backgroundColor: BRAND.pineDeep, justifyContent: 'center', alignItems: 'center'}}>
      {/* Background gradient effect */}
      <div
        style={{
          position: 'absolute',
          width: '100%',
          height: '100%',
          background: `radial-gradient(circle at 50% 50%, ${BRAND.gold}04, transparent)`,
        }}
      />

      {/* Animated quote carousel */}
      {QUOTES.map((q, i) => {
        const isActive = quoteIndex === i;
        const prevIndex = (i - 1 + QUOTES.length) % QUOTES.length;
        const isNext = (quoteIndex + 1) % QUOTES.length === i;

        const inOut = isActive ? interpolate(cycleFrame % (fps * 5), [fps * 0, fps * 0.5], [0, 1]) : 0;
        const fadeOut = isActive ? interpolate(cycleFrame % (fps * 5), [fps * 4.5, fps * 5], [1, 0]) : 0;
        const opacity = Math.max(inOut, fadeOut);

        return (
          <div
            key={q.text}
            style={{
              position: 'absolute',
              textAlign: 'center',
              opacity,
              transform: `scale(${interpolate(opacity, [0, 1], [0.9, 1])})`,
            }}
          >
            <div style={{fontFamily: FONT, fontSize: 96, fontWeight: 900, color: BRAND.gold}}>
              {q.text}
            </div>
            <div style={{fontFamily: FONT, fontSize: 48, color: BRAND.goldSoft, marginTop: 24}}>
              {q.sub}
            </div>
          </div>
        );
      })}

      {/* Bottom tagline */}
      <div
        style={{
          position: 'absolute',
          bottom: SIZE.safeBottom + 40,
          fontFamily: FONT,
          fontSize: 44,
          fontWeight: 700,
          color: BRAND.cream,
          textAlign: 'center',
          maxWidth: 900,
        }}
      >
        order anything, anywhere, in any language
      </div>
    </AbsoluteFill>
  );
};
