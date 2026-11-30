import React from 'react';
import {AbsoluteFill, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND, FONT, SIZE} from '../brand';

// Revolutionary opening: manifesto beat
export const Manifesto: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();

  const lineIn = spring({frame, fps, config: {damping: 10}});
  const taglineIn = interpolate(frame, [45, 70], [0, 1], {extrapolateRight: 'clamp'});
  const heroScale = interpolate(frame, [0, 30], [0.85, 1], {extrapolateRight: 'clamp'});

  return (
    <AbsoluteFill style={{backgroundColor: BRAND.pineDeep, justifyContent: 'center', alignItems: 'center'}}>
      {/* Background accent */}
      <div
        style={{
          position: 'absolute',
          width: 800,
          height: 800,
          borderRadius: '50%',
          background: `radial-gradient(circle, ${BRAND.gold}08, transparent)`,
          top: -200,
          left: -200,
        }}
      />

      {/* Main message */}
      <div style={{zIndex: 1, textAlign: 'center', maxWidth: 900}}>
        <div
          style={{
            fontFamily: FONT,
            fontSize: 96,
            fontWeight: 900,
            color: BRAND.cream,
            lineHeight: 1.1,
            opacity: lineIn,
            transform: `scale(${heroScale})`,
            letterSpacing: -2,
          }}
        >
          language is{' '}
          <span style={{color: BRAND.gold, fontStyle: 'italic'}}>not</span>
          {' '}a barrier
        </div>

        <div
          style={{
            fontFamily: FONT,
            fontSize: 48,
            fontWeight: 600,
            color: BRAND.goldSoft,
            marginTop: 56,
            opacity: taglineIn,
            lineHeight: 1.5,
          }}
        >
          order any menu, in any language,
          <br />
          from your phone.
          <br />
          <span style={{fontSize: 40, color: BRAND.gold, fontWeight: 700}}>even offline.</span>
        </div>
      </div>

      {/* Accent line bottom */}
      <div
        style={{
          position: 'absolute',
          bottom: 120,
          width: interpolate(lineIn, [0, 1], [0, 300]),
          height: 4,
          backgroundColor: BRAND.gold,
          borderRadius: 2,
        }}
      />
    </AbsoluteFill>
  );
};
