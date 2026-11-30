import React from 'react';
import {AbsoluteFill, Img, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND, FONT} from '../brand';
import {IMG, RATIO} from '../assets';

// Beat A GFX: wordmark snap-in (script 0:03–0:07).
export const Intro: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const pop = spring({frame, fps, config: {damping: 12}});
  const wordIn = spring({frame: frame - 14, fps, config: {damping: 14}});
  const tagOpacity = interpolate(frame, [40, 60], [0, 1], {extrapolateRight: 'clamp'});

  return (
    <AbsoluteFill style={{backgroundColor: BRAND.pine, justifyContent: 'center', alignItems: 'center'}}>
      <Img
        src={IMG.appIcon}
        style={{
          width: 320,
          height: 320,
          borderRadius: 160,
          transform: `scale(${interpolate(pop, [0, 1], [0.6, 1])})`,
        }}
      />
      <Img
        src={IMG.wordmarkCream}
        style={{
          width: 860,
          height: 860 * RATIO.wordmark,
          marginTop: 70,
          opacity: wordIn,
          transform: `translateY(${interpolate(wordIn, [0, 1], [30, 0])}px)`,
        }}
      />
      <div
        style={{
          fontFamily: FONT,
          fontSize: 44,
          color: BRAND.goldSoft,
          marginTop: 40,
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
