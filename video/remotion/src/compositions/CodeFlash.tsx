import React from 'react';
import {AbsoluteFill, Img, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND, FONT, SIZE} from '../brand';
import {IMG, RATIO} from '../assets';

// Beat D backup GFX: the real on-device policy as a code card (script §6).
// The artboard is generated from HybridAi.kt lines 107–123 by
// video/assets/render.sh — line 119 (`InferenceMode.ONLY_ON_DEVICE`) is the
// highlighted line. Do not retype the snippet here: the PNG is the source of
// truth, so it cannot drift from the code again.
export const CodeFlash: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const pop = spring({frame, fps, config: {damping: 14}});

  return (
    <AbsoluteFill style={{backgroundColor: BRAND.pine, justifyContent: 'center', alignItems: 'center'}}>
      <Img
        src={IMG.codePolicy}
        style={{
          width: 940,
          height: 940 * RATIO.codePolicy,
          transform: `scale(${interpolate(pop, [0, 1], [0.9, 1])})`,
          opacity: pop,
        }}
      />
      <div style={{position: 'absolute', bottom: SIZE.safeBottom - 60, display: 'flex', alignItems: 'center', gap: 28}}>
        <Img src={IMG.firebaseFlame} style={{height: 72, width: 72 * (512 / 553)}} />
        <div style={{fontFamily: FONT, fontSize: 38, color: BRAND.goldSoft}}>
          Firebase AI Logic · hybrid inference
        </div>
      </div>
    </AbsoluteFill>
  );
};
