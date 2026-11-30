import React from 'react';
import {AbsoluteFill, Img, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND, FONT, REPO} from '../brand';
import {IMG, RATIO} from '../assets';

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
      <Img
        src={IMG.appIcon}
        style={{
          width: 260,
          height: 260,
          borderRadius: 130,
          transform: `scale(${interpolate(pop, [0, 1], [0.5, 1])})`,
        }}
      />
      <Img
        src={IMG.wordmarkCream}
        style={{
          width: 720,
          height: 720 * RATIO.wordmark,
          marginTop: 56,
          opacity: lineIn,
        }}
      />
      <div style={{fontFamily: FONT, fontSize: 42, color: BRAND.goldSoft, marginTop: 30, opacity: urlIn}}>
        {REPO}
      </div>
      <Img
        src={IMG.firebaseReverse}
        style={{width: 380, height: 380 * RATIO.firebaseLogo, marginTop: 64, opacity: urlIn}}
      />
      <div style={{fontFamily: FONT, fontSize: 36, color: BRAND.cream, marginTop: 34, opacity: urlIn, textAlign: 'center', lineHeight: 1.7}}>
        Apache-2.0 · Built with Firebase AI Logic
        <br />
        <span style={{color: BRAND.gold}}>#BuildHybridAI</span>
      </div>
    </AbsoluteFill>
  );
};
