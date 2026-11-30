import React from 'react';
import {AbsoluteFill, Img, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND, FONT, SIZE} from '../brand';
import {IMG, RATIO} from '../assets';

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
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'center',
          gap: 28,
          marginBottom: 100,
          opacity: titleIn,
          transform: `scale(${interpolate(titleIn, [0, 1], [0.9, 1])})`,
        }}
      >
        <Img src={IMG.firebaseFlame} style={{height: 92, width: 92 * RATIO.firebaseFlame}} />
        <div style={{fontFamily: FONT, fontSize: 60, fontWeight: 800, color: BRAND.gold}}>
          Built with Firebase
        </div>
      </div>

      <div
        style={{
          display: 'grid',
          gridTemplateColumns: 'repeat(2, 1fr)',
          gap: 48,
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
                minHeight: 280,
                padding: 36,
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
          bottom: SIZE.safeBottom - 40,
          left: 0,
          right: 0,
          display: 'flex',
          flexDirection: 'column',
          alignItems: 'center',
          gap: 24,
          opacity: interpolate(frame, [100, 150], [0, 1], {extrapolateRight: 'clamp'}),
        }}
      >
        <div style={{display: 'flex', gap: 26}}>
          <Img src={IMG.badgeOnDevice} style={{width: 250, height: 250 * RATIO.badge}} />
          <Img src={IMG.badgeCloud} style={{width: 250, height: 250 * RATIO.badge}} />
        </div>
        <div style={{fontFamily: FONT, fontSize: 32, fontWeight: 700, color: BRAND.cream}}>
          hybrid inference: one-line policy
        </div>
      </div>
    </AbsoluteFill>
  );
};
