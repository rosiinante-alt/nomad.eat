import React from 'react';
import {AbsoluteFill, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND, FONT, SIZE} from '../brand';

// Beat A GFX: wordmark snap-in (script 0:03–0:07).
export const Intro: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const pop = spring({frame, fps, config: {damping: 12}});
  const wordIn = spring({frame: frame - 14, fps, config: {damping: 14}});
  const tagOpacity = interpolate(frame, [40, 60], [0, 1], {extrapolateRight: 'clamp'});

  return (
    <AbsoluteFill style={{backgroundColor: BRAND.pine, justifyContent: 'center', alignItems: 'center'}}>
      <div
        style={{
          width: 320,
          height: 320,
          borderRadius: 160,
          border: `6px solid ${BRAND.gold}`,
          display: 'flex',
          justifyContent: 'center',
          alignItems: 'center',
          transform: `scale(${interpolate(pop, [0, 1], [0.6, 1])})`,
          fontFamily: FONT,
          fontSize: 150,
          fontWeight: 800,
          color: BRAND.gold,
        }}
      >
        n
      </div>
      <div
        style={{
          fontFamily: FONT,
          fontSize: 110,
          fontWeight: 700,
          color: BRAND.cream,
          marginTop: 60,
          letterSpacing: -2,
          opacity: wordIn,
          transform: `translateY(${interpolate(wordIn, [0, 1], [30, 0])}px)`,
        }}
      >
        nomad<span style={{color: BRAND.gold}}>.</span>eat
      </div>
      <div
        style={{
          fontFamily: FONT,
          fontSize: 44,
          color: BRAND.goldSoft,
          marginTop: 28,
          opacity: tagOpacity,
          textAlign: 'center',
          maxWidth: 800,
          lineHeight: 1.4,
        }}
      >
        order any menu, in any language — out loud, offline
      </div>
    </AbsoluteFill>
  );
};