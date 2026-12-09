import React from 'react';
import {AbsoluteFill, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND, FONT, MONO, SIZE} from '../brand';

const STEPS = [
  {title: 'ML Kit OCR', sub: '4 scripts · on-device'},
  {title: 'Gemini Nano → cloud', sub: 'InferenceMode.PREFER_ON_DEVICE', accent: true},
  {title: 'Room journal', sub: 'scans survive restart'},
  {title: 'TTS + STT', sub: 'speaks & hears · on-device'},
];

// Beat D GFX: vertical architecture strip (script 1:58–2:10).
// Kept inside the vertical safe band (top badges / bottom caption card) so the
// burned captions never cover a step.
export const ArchStrip: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();

  return (
    <AbsoluteFill
      style={{
        backgroundColor: BRAND.pineDeep,
        paddingTop: SIZE.safeTop + 40,
        paddingBottom: 700,
        justifyContent: 'center',
      }}
    >
      <div style={{fontFamily: FONT, fontSize: 46, fontWeight: 700, color: BRAND.cream, textAlign: 'center', marginTop: 30}}>
        one gateway, every AI call
      </div>
      <div style={{display: 'flex', flexDirection: 'column', alignItems: 'center', marginTop: 54, gap: 26}}>
        {STEPS.map((s, i) => {
          const inAt = 8 + i * 55;
          const s0 = spring({frame: frame - inAt, fps, config: {damping: 14}});
          const isLast = i === STEPS.length - 1;
          return (
            <React.Fragment key={s.title}>
              <div
                style={{
                  width: 860,
                  padding: '18px 46px',
                  borderRadius: 34,
                  backgroundColor: s.accent ? BRAND.gold : 'rgba(244,238,226,0.08)',
                  border: `3px solid ${BRAND.gold}`,
                  opacity: s0,
                  transform: `translateY(${interpolate(s0, [0, 1], [60, 0])}px) scale(${interpolate(s0, [0, 1], [0.92, 1])})`,
                }}
              >
                <div style={{fontFamily: FONT, fontSize: 42, fontWeight: 700, color: s.accent ? BRAND.pine : BRAND.cream}}>
                  {s.title}
                </div>
                <div style={{fontFamily: s.accent ? MONO : FONT, fontSize: 26, color: s.accent ? BRAND.pineDeep : BRAND.goldSoft, marginTop: 6}}>
                  {s.sub}
                </div>
              </div>
              {!isLast && (
                <div
                  style={{
                    width: 6,
                    height: 28,
                    backgroundColor: BRAND.gold,
                    opacity: interpolate(frame, [inAt + 40, inAt + 55], [0, 1], {extrapolateLeft: 'clamp', extrapolateRight: 'clamp'}),
                  }}
                />
              )}
            </React.Fragment>
          );
        })}
      </div>
    </AbsoluteFill>
  );
};