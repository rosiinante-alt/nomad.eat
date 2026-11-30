// Shared design language for the launch film: one serif, one sans, one mono,
// gold spent sparingly. Nothing here bounces — everything eases.
import React, {useEffect, useState} from 'react';
import {
  AbsoluteFill,
  Img,
  OffthreadVideo,
  continueRender,
  delayRender,
  interpolate,
  spring,
  staticFile,
  useCurrentFrame,
  useVideoConfig,
} from 'remotion';
import {BRAND, SIZE} from '../brand';

export const SERIF = '"PlayfairItalic", "Playfair Display", "Times New Roman", serif';
export const SANS = '-apple-system, "SF Pro Display", "Helvetica Neue", "Arial", sans-serif';
export const MONO = '"SF Mono", "Menlo", "Consolas", monospace';

// The TTF ships in video/assets/fonts. Remotion renders before fonts settle
// unless we hold the frame, so every Launch render waits for it.
export const useSerif = () => {
  const [handle] = useState(() => delayRender('playfair'));
  useEffect(() => {
    const face = new FontFace('PlayfairItalic', `url(${staticFile('assets/fonts/PlayfairDisplay-Italic.ttf')})`);
    face
      .load()
      .then((loaded) => {
        document.fonts.add(loaded);
        continueRender(handle);
      })
      .catch(() => continueRender(handle));
  }, [handle]);
};

const clamp = {extrapolateLeft: 'clamp', extrapolateRight: 'clamp'} as const;

export const fadeIn = (f: number, at: number, len = 18) => interpolate(f, [at, at + len], [0, 1], clamp);
export const fadeOut = (f: number, at: number, len = 14) => interpolate(f, [at, at + len], [1, 0], clamp);
export const windowFade = (f: number, at: number, hold: number, inLen = 18, outLen = 14) =>
  Math.min(fadeIn(f, at, inLen), fadeOut(f, at + hold - outLen, outLen));

export const rise = (f: number, at: number, fps: number, damping = 20) =>
  spring({frame: f - at, fps, config: {damping, mass: 0.9, stiffness: 80}});

export const Label: React.FC<{
  children: React.ReactNode;
  color?: string;
  size?: number;
  opacity?: number;
  tracking?: string;
  weight?: number;
  style?: React.CSSProperties;
}> = ({children, color = BRAND.gold, size = 26, opacity = 1, tracking = '0.24em', weight = 600, style}) => (
  <div
    style={{
      fontFamily: SANS,
      fontSize: size,
      fontWeight: weight,
      letterSpacing: tracking,
      textTransform: 'uppercase',
      color,
      opacity,
      ...style,
    }}
  >
    {children}
  </div>
);

export const Quote: React.FC<{
  children: React.ReactNode;
  size?: number;
  color?: string;
  opacity?: number;
  style?: React.CSSProperties;
}> = ({children, size = 64, color = BRAND.cream, opacity = 1, style}) => (
  <div
    style={{
      fontFamily: SERIF,
      fontStyle: 'italic',
      fontSize: size,
      lineHeight: 1.18,
      color,
      opacity,
      ...style,
    }}
  >
    {children}
  </div>
);

export const Rule: React.FC<{
  width?: number;
  color?: string;
  opacity?: number;
  scale?: number;
  style?: React.CSSProperties;
}> = ({width = 140, color = BRAND.gold, opacity = 1, scale = 1, style}) => (
  <div style={{width: width * scale, height: 1, backgroundColor: color, opacity, ...style}} />
);

// Full-bleed app take, cropped from 1440x3120 to the 1080x1920 page.
// The take ships as JPEG frame sequences (scripts/extract-clips.sh) so the
// render never seeks a video: one file per frame, no decoder, no drift.
export const CLIP_FRAMES: Record<string, number> = {
  c1: 387,
  c2: 404,
  c3: 236,
  c4: 248,
  c5: 122,
  c6: 203,
  c7: 140,
  c8: 110,
};

export const AppFootage: React.FC<{
  clip: string;
  dur: number; // timeline seconds
  zoom?: number;
  tilt?: number;
  children?: React.ReactNode;
}> = ({clip, dur, zoom = 0.025, tilt = 0, children}) => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const n = CLIP_FRAMES[clip] ?? 1;
  const durF = Math.max(1, Math.round(dur * fps));
  const idx = Math.min(n, 1 + Math.floor((frame * (n - 1)) / Math.max(1, durF - 1)));
  const p = interpolate(frame, [0, durF], [0, 1], clamp);
  return (
    <AbsoluteFill style={{backgroundColor: '#170E0A', overflow: 'hidden'}}>
      <AbsoluteFill style={{transform: `scale(${1 + zoom * p}) translateY(${tilt * p}px)`}}>
        <Img
          src={staticFile(`app/clips/${clip}/f${String(idx).padStart(4, '0')}.jpg`)}
          style={{width: SIZE.width, height: SIZE.height}}
        />
      </AbsoluteFill>
      {children}
    </AbsoluteFill>
  );
};

export const Still: React.FC<{
  src: string;
  dur: number;
  zoom?: number;
  filter?: string;
  children?: React.ReactNode;
}> = ({src, dur, zoom = 0.03, filter, children}) => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const p = interpolate(frame, [0, dur * fps], [0, 1], clamp);
  return (
    <AbsoluteFill style={{backgroundColor: '#170E0A', overflow: 'hidden'}}>
      <AbsoluteFill style={{transform: `scale(${1 + zoom * p})`, filter}}>
        <Img src={staticFile(src)} style={{width: SIZE.width, height: SIZE.height}} />
      </AbsoluteFill>
      {children}
    </AbsoluteFill>
  );
};

export const Scrim: React.FC<{from?: 'bottom' | 'top'; strength?: number}> = ({from = 'bottom', strength = 0.82}) => (
  <div
    style={{
      position: 'absolute',
      inset: 0,
      background:
        from === 'bottom'
          ? `linear-gradient(to top, rgba(9,24,16,${strength}) 0%, rgba(9,24,16,${strength * 0.42}) 24%, rgba(9,24,16,0) 48%)`
          : `linear-gradient(to bottom, rgba(9,24,16,${strength}) 0%, rgba(9,24,16,${strength * 0.42}) 24%, rgba(9,24,16,0) 48%)`,
      pointerEvents: 'none',
    }}
  />
);

export const Vignette: React.FC<{strength?: number}> = ({strength = 0.55}) => (
  <div
    style={{
      position: 'absolute',
      inset: 0,
      background: `radial-gradient(ellipse at 50% 42%, rgba(0,0,0,0) 34%, rgba(6,16,10,${strength}) 100%)`,
      pointerEvents: 'none',
    }}
  />
);

export const Grain: React.FC<{opacity?: number}> = ({opacity = 0.06}) => (
  <div
    style={{
      position: 'absolute',
      inset: 0,
      opacity,
      backgroundImage:
        'url("data:image/svg+xml;utf8,<svg xmlns=%22http://www.w3.org/2000/svg%22 width=%22200%22 height=%22200%22><filter id=%22n%22><feTurbulence type=%22fractalNoise%22 baseFrequency=%220.9%22 numOctaves=%222%22/></filter><rect width=%22200%22 height=%22200%22 filter=%22url(%23n)%22/></svg>")',
      mixBlendMode: 'overlay',
      pointerEvents: 'none',
    }}
  />
);
