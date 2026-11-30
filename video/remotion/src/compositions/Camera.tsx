import React from 'react';
import {AbsoluteFill, Img, interpolate, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND} from '../brand';
import {IMG} from '../assets';

// Standalone camera beat. Drop this in wherever the edit wants the "phone
// scanning a printed menu" shot (script 0:00–0:08) — or use the same asset as
// a still. Very slow push-in + a gold scan bar, so a still image still reads
// as "scanning". The push is capped so the phone bezel never leaves frame.
export const Camera: React.FC = () => {
  const frame = useCurrentFrame();
  const {durationInFrames} = useVideoConfig();

  const t = frame / Math.max(1, durationInFrames - 1);
  const zoom = interpolate(t, [0, 1], [1, 1.045]);
  const scanY = interpolate(t, [0, 1], [380, 1160]);
  const fade = interpolate(frame, [0, 18], [0, 1], {extrapolateRight: 'clamp'});

  return (
    <AbsoluteFill style={{backgroundColor: BRAND.ink, overflow: 'hidden'}}>
      <Img
        src={IMG.cameraMockup}
        style={{width: '100%', height: '100%', transform: `scale(${zoom})`, opacity: fade}}
      />
      <div
        style={{
          position: 'absolute',
          left: 206,
          top: scanY,
          width: 668,
          height: 5,
          borderRadius: 3,
          background: `linear-gradient(90deg, ${BRAND.gold}00, ${BRAND.goldSoft}, ${BRAND.gold}00)`,
          opacity: 0.85,
          boxShadow: `0 0 26px ${BRAND.gold}`,
        }}
      />
    </AbsoluteFill>
  );
};
