import React from 'react';
import {AbsoluteFill, Img, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND, FONT} from '../brand';
import {IMG, RATIO} from '../assets';

// Multilingual onboarding showcase: the three chips from the asset kit.
// (Chips are 1560×510 artboards, displayed at 760 wide = 248 high.)
const LANGS = [
  {chip: IMG.chipJapanese, phrase: 'いらっしゃいませ', label: 'Japanese'},
  {chip: IMG.chipSpanish, phrase: 'Bienvenido', label: 'Spanish'},
  {chip: IMG.chipFrench, phrase: 'Bienvenue', label: 'French'},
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
          marginBottom: 84,
          opacity: interpolate(frame, [0, 20], [0, 1], {extrapolateRight: 'clamp'}),
        }}
      >
        order in any language
      </div>

      <div style={{display: 'flex', flexDirection: 'column', gap: 44, alignItems: 'center'}}>
        {LANGS.map((item, i) => {
          const inAt = i * 26 + 20;
          const s0 = spring({frame: frame - inAt, fps, config: {damping: 12}});
          const scale = interpolate(s0, [0, 1], [0.75, 1]);

          return (
            <div
              key={item.label}
              style={{
                display: 'flex',
                flexDirection: 'column',
                alignItems: 'center',
                transform: `scale(${scale})`,
                opacity: s0,
              }}
            >
              <Img src={item.chip} style={{width: 760, height: 760 * RATIO.chip}} />
              <div style={{fontFamily: FONT, fontSize: 34, color: BRAND.cream, marginTop: 18}}>
                {item.phrase}
              </div>
            </div>
          );
        })}
      </div>

      <div
        style={{
          position: 'absolute',
          bottom: 120,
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
