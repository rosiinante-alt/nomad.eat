import React from 'react';
import {AbsoluteFill, interpolate, spring, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND, FONT, MONO, SIZE} from '../brand';

// Beat D backup GFX: the one-line policy as a code card (script §6).
// Also the fallback if CODE-01's on-screen font is too small.
export const CodeFlash: React.FC = () => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const pop = spring({frame, fps, config: {damping: 14}});

  return (
    <AbsoluteFill style={{backgroundColor: BRAND.pine, justifyContent: 'center', alignItems: 'center'}}>
      <div
        style={{
          width: 940,
          borderRadius: 40,
          backgroundColor: '#101D16',
          border: `3px solid ${BRAND.gold}`,
          padding: 64,
          transform: `scale(${interpolate(pop, [0, 1], [0.9, 1])})`,
          opacity: pop,
        }}
      >
        <div style={{display: 'flex', gap: 16, marginBottom: 40}}>
          {[0, 1, 2].map((i) => (
            <div key={i} style={{width: 26, height: 26, borderRadius: 13, backgroundColor: i === 0 ? BRAND.danger : i === 1 ? BRAND.gold : BRAND.goldSoft}} />
          ))}
        </div>
        <div style={{fontFamily: MONO, fontSize: 34, color: '#7E9C86', lineHeight: 1.5}}>
          {'/** Competition policy: always try'}
        </div>
        <div style={{fontFamily: MONO, fontSize: 34, color: '#7E9C86', lineHeight: 1.5}}>
          {'    Gemini Nano before cloud AI. */'}
        </div>
        <div style={{fontFamily: MONO, fontSize: 44, color: BRAND.cream, lineHeight: 1.6, marginTop: 12}}>
          {'private val '}
          <span style={{color: BRAND.goldSoft}}>INFERENCE_MODE</span>
        </div>
        <div style={{fontFamily: MONO, fontSize: 44, color: BRAND.cream, lineHeight: 1.6, paddingLeft: 40}}>
          {'= '}
          <span style={{color: BRAND.gold}}>InferenceMode.PREFER_ON_DEVICE</span>
        </div>
        <div style={{fontFamily: FONT, fontSize: 30, color: BRAND.goldSoft, marginTop: 48, textAlign: 'center'}}>
          app/src/main/java/eat/nomad/app/ai/HybridAi.kt
        </div>
      </div>
      <div style={{position: 'absolute', bottom: 720, fontFamily: FONT, fontSize: 38, color: BRAND.goldSoft}}>
        Firebase AI Logic · hybrid inference
      </div>
    </AbsoluteFill>
  );
};