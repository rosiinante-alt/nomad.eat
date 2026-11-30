import React from 'react';
import {AbsoluteFill, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND, FONT, SIZE} from '../brand';

const CARDS = [
  {big: '1.4B', small: 'people travel every year'},
  {big: '59', small: 'languages, translated offline'},
  {big: '$200', small: 'the phone it runs on · airplane mode'},
];

// Beat E GFX: impact stat cards (script 2:20–2:30).
export const StatCards: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();

  return (
    <AbsoluteFill style={{backgroundColor: BRAND.pine, justifyContent: 'center', alignItems: 'center', gap: 90, paddingBottom: 520}}>
      {CARDS.map((c, i) => {
        const inAt = i * 40 + 6;
        const s0 = spring({frame: frame - inAt, fps, config: {damping: 13}});
        return (
          <div
            key={c.big}
            style={{
              width: 880,
              padding: '56px 64px',
              borderRadius: 40,
              border: `4px solid ${BRAND.gold}`,
              backgroundColor: 'rgba(244,238,226,0.06)',
              opacity: s0,
              transform: `translateY(${interpolate(s0, [0, 1], [80, 0])}px)`,
            }}
          >
            <div style={{fontFamily: FONT, fontSize: 130, fontWeight: 800, color: BRAND.gold, lineHeight: 1}}>
              {c.big}
            </div>
            <div style={{fontFamily: FONT, fontSize: 46, color: BRAND.cream, marginTop: 16}}>
              {c.small}
            </div>
          </div>
        );
      })}
    </AbsoluteFill>
  );
};