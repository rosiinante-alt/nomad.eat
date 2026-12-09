import React from 'react';
import {AbsoluteFill, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND, FONT, SIZE} from '../brand';

// Firebase-focused architecture callout
const FIREBASE_TECH = [
  {icon: '📱', label: 'ML Kit', desc: 'OCR on-device'},
  {icon: '⚡', label: 'Gemini Nano', desc: 'LLM on-device'},
  {icon: '☁️', label: 'Cloud', desc: 'Fallback inference'},
  {icon: '📡', label: 'Firestore', desc: 'Offline sync'},
];

export const FirebaseArch: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();

  const titleIn = spring({frame, fps, config: {damping: 10}});
  const gridIn = interpolate(frame, [20, 70], [0, 1], {extrapolateRight: 'clamp'});

  return (
    <AbsoluteFill style={{backgroundColor: BRAND.pineDeep, paddingTop: SIZE.safeTop + 60, paddingBottom: SIZE.safeBottom}}>
      <div
        style={{
          fontFamily: FONT,
          fontSize: 60,
          fontWeight: 800,
          color: BRAND.gold,
          textAlign: 'center',
          marginBottom: 100,
          opacity: titleIn,
          transform: `scale(${interpolate(titleIn, [0, 1], [0.9, 1])})`,
        }}
      >
        Built with Firebase
      </div>

      <div
        style={{
          display: 'grid',
          gridTemplateColumns: 'repeat(2, 1fr)',
          gap: 40,
          paddingLeft: SIZE.safeSide,
          paddingRight: SIZE.safeSide,
          opacity: gridIn,
        }}
      >
        {FIREBASE_TECH.map((tech, i) => {
          const itemIn = spring({frame: frame - (i * 15 + 20), fps, config: {damping: 12}});
          const scale = interpolate(itemIn, [0, 1], [0.7, 1]);

          return (
            <div
              key={tech.label}
              style={{
                borderRadius: 20,
                border: `3px solid ${BRAND.gold}`,
                padding: 32,
                display: 'flex',
                flexDirection: 'column',
                justifyContent: 'center',
                alignItems: 'center',
                gap: 16,
                transform: `scale(${scale})`,
              }}
            >
              <div style={{fontSize: 48}}>{tech.icon}</div>
              <div style={{fontFamily: FONT, fontSize: 28, fontWeight: 700, color: BRAND.gold}}>
                {tech.label}
              </div>
              <div style={{fontFamily: FONT, fontSize: 18, color: BRAND.goldSoft, textAlign: 'center'}}>
                {tech.desc}
              </div>
            </div>
          );
        })}
      </div>

      <div
        style={{
          position: 'absolute',
          bottom: SIZE.safeBottom + 20,
          left: 0,
          right: 0,
          textAlign: 'center',
          fontFamily: FONT,
          fontSize: 32,
          fontWeight: 700,
          color: BRAND.cream,
          opacity: interpolate(frame, [100, 150], [0, 1], {extrapolateRight: 'clamp'}),
        }}
      >
        hybrid inference: one-line policy
      </div>
    </AbsoluteFill>
  );
};
