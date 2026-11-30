import React from 'react';
import {AbsoluteFill, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND, FONT, SIZE} from '../brand';

// Beat C GFX overlay: "100% OFFLINE" stamp (script 1:38–1:44).
// Transparent background — render as a PNG sequence and overlay with ffmpeg.
export const OfflineStamp: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const pop = spring({frame, fps, config: {damping: 11, stiffness: 220}});
  const fade = interpolate(frame, [70, 100], [1, 0.9], {extrapolateLeft: 'clamp', extrapolateRight: 'clamp'});

  return (
    <AbsoluteFill style={{justifyContent: 'center', alignItems: 'center'}}>
      <div
        style={{
          border: `10px solid ${BRAND.gold}`,
          borderRadius: 32,
          padding: '36px 84px',
          backgroundColor: 'rgba(20,42,30,0.82)',
          transform: `rotate(-6deg) scale(${interpolate(pop, [0, 1], [1.6, 1])})`,
          opacity: pop * fade,
        }}
      >
        <div style={{fontFamily: FONT, fontSize: 92, fontWeight: 800, color: BRAND.gold, letterSpacing: 2}}>
          ✈ 100% OFFLINE
        </div>
      </div>
    </AbsoluteFill>
  );
};