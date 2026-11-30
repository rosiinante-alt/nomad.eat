import React from 'react';
import {AbsoluteFill, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND, FONT, SIZE} from '../brand';

// Multilingual onboarding showcase: 3 languages
const LANGS = [
  {lang: '日本語', emoji: '🇯🇵', phrase: 'いらっしゃいませ'},
  {lang: 'Español', emoji: '🇪🇸', phrase: 'Bienvenido'},
  {lang: '普通话', emoji: '🇨🇳', phrase: '欢迎来临'},
];

export const MultiLang: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();

  return (
    <AbsoluteFill style={{backgroundColor: BRAND.pineDeep, justifyContent: 'center', alignItems: 'center'}}>
      <div
        style={{
          fontFamily: FONT,
          fontSize: 56,
          fontWeight: 700,
          color: BRAND.cream,
          marginBottom: 120,
          opacity: interpolate(frame, [0, 20], [0, 1], {extrapolateRight: 'clamp'}),
        }}
      >
        order in any language
      </div>

      <div style={{display: 'flex', gap: 80, justifyContent: 'center'}}>
        {LANGS.map((item, i) => {
          const inAt = i * 30 + 25;
          const s0 = spring({frame: frame - inAt, fps, config: {damping: 12}});
          const scale = interpolate(s0, [0, 1], [0.6, 1]);
          const opacity = interpolate(s0, [0, 1], [0, 1]);

          return (
            <div
              key={item.lang}
              style={{
                width: 240,
                height: 240,
                borderRadius: 20,
                border: `4px solid ${BRAND.gold}`,
                display: 'flex',
                flexDirection: 'column',
                justifyContent: 'center',
                alignItems: 'center',
                gap: 16,
                transform: `scale(${scale})`,
                opacity,
              }}
            >
              <div style={{fontSize: 64}}>{item.emoji}</div>
              <div style={{fontFamily: FONT, fontSize: 32, fontWeight: 700, color: BRAND.gold}}>
                {item.lang}
              </div>
              <div style={{fontFamily: FONT, fontSize: 24, color: BRAND.cream, textAlign: 'center'}}>
                {item.phrase}
              </div>
            </div>
          );
        })}
      </div>

      <div
        style={{
          position: 'absolute',
          bottom: 100,
          fontFamily: FONT,
          fontSize: 36,
          color: BRAND.goldSoft,
          opacity: interpolate(frame, [80, 120], [0, 1], {extrapolateRight: 'clamp'}),
        }}
      >
        59 languages, offline
      </div>
    </AbsoluteFill>
  );
};
