import React from 'react';
import {AbsoluteFill} from 'remotion';
import {BRAND, FONT, SIZE} from '../brand';

export type CapProps = {text: string};

// One caption card per VO sentence. Rendered as a transparent PNG still
// (see caps.mjs), then composited onto the video track with ffmpeg overlay.
export const Caption: React.FC<CapProps> = ({text}) => {
  return (
    <AbsoluteFill>
      <div
        style={{
          position: 'absolute',
          left: SIZE.safeSide,
          right: SIZE.safeSide,
          bottom: 280,
          display: 'flex',
          justifyContent: 'center',
        }}
      >
        <div
          style={{
            backgroundColor: 'rgba(14,31,22,0.78)',
            borderRadius: 24,
            padding: '22px 36px',
            fontFamily: FONT,
            fontSize: 46,
            fontWeight: 600,
            lineHeight: 1.32,
            color: '#FFFFFF',
            textAlign: 'center',
            maxWidth: SIZE.width - SIZE.safeSide * 2,
          }}
        >
          {text}
        </div>
      </div>
    </AbsoluteFill>
  );
};