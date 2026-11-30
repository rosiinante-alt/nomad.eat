import React from 'react';
import {AbsoluteFill, Img, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND} from '../brand';
import {IMG, RATIO} from '../assets';

const CARDS = [
  {src: IMG.stat14b, key: '1.4b'},
  {src: IMG.stat59, key: '59'},
  {src: IMG.stat200, key: '200'},
];

// Beat E GFX: impact stat cards (script 2:20–2:30).
// The card art (pine + gold border + numeral) comes from video/assets/stats.
export const StatCards: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();

  return (
    <AbsoluteFill style={{backgroundColor: BRAND.pine, justifyContent: 'center', alignItems: 'center', gap: 70, paddingBottom: 460}}>
      {CARDS.map((c, i) => {
        const inAt = i * 40 + 6;
        const s0 = spring({frame: frame - inAt, fps, config: {damping: 13}});
        return (
          <div
            key={c.key}
            style={{
              opacity: s0,
              transform: `translateY(${interpolate(s0, [0, 1], [80, 0])}px)`,
            }}
          >
            <Img src={c.src} style={{width: 880, height: 880 * RATIO.stat}} />
          </div>
        );
      })}
    </AbsoluteFill>
  );
};
