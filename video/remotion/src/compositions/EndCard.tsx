import React from 'react';
import {AbsoluteFill, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND, FONT, REPO, SIZE} from '../brand';

// Beat F GFX: end card (script 2:38–2:55).
export const EndCard: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const pop = spring({frame, fps, config: {damping: 13}});
  const lineIn = spring({frame: frame - 25, fps, config: {damping: 15}});
  const urlIn = spring({frame: frame - 45, fps, config: {damping: 15}});
  const fadeOut = interpolate(frame, [235, 270], [1, 0.85], {extrapolateLeft: 'clamp', extrapolateRight: 'clamp'});

  return (
    <AbsoluteFill style={{backgroundColor: BRAND.pine, justifyContent: 'center', alignItems: 'center', opacity: fadeOut}}>
      <div
        style={{
          width: 260,
          height: 260,
          borderRadius: 130,
          border: `5px solid ${BRAND.gold}`,
          display: 'flex',
          justifyContent: 'center',
          alignItems: 'center',
          fontFamily: FONT,
          fontSize: 120,
          fontWeight: 800,
          color: BRAND.gold,
          transform: `scale(${interpolate(pop, [0, 1], [0.5, 1])})`,
        }}
      >
        n
      </div>
      <div style={{fontFamily: FONT, fontSize: 100, fontWeight: 700, color: BRAND.cream, marginTop: 48, opacity: lineIn}}>
        nomad<span style={{color: BRAND.gold}}>.</span>eat
      </div>
      <div style={{fontFamily: FONT, fontSize: 42, color: BRAND.goldSoft, marginTop: 20, opacity: urlIn}}>
        {REPO}
      </div>
      <div style={{fontFamily: FONT, fontSize: 38, color: BRAND.cream, marginTop: 64, opacity: urlIn, textAlign: 'center', lineHeight: 1.7}}>
        Apache-2.0 · Built with Firebase AI Logic
        <br />
        <span style={{color: BRAND.gold}}>#BuildHybridAI</span>
      </div>
    </AbsoluteFill>
  );
};