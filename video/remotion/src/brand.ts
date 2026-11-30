// Brand tokens — from assets/brand (nomad-eat-icon.svg: pine ground, gold mark)
export const BRAND = {
  pine: '#1E3B2A',
  pineDeep: '#142A1E',
  gold: '#C9A15E',
  goldSoft: '#E3C98F',
  cream: '#F4EEE2',
  ink: '#0E1F16',
  paper: '#FBF8F1',
  danger: '#C4553B',
} as const;

export const SIZE = {
  width: 1080,
  height: 1920,
  fps: 30,
  // Vertical safe zones: captions bottom third, badges top.
  safeTop: 190,
  safeBottom: 480,
  safeSide: 64,
} as const;

export const FONT =
  '-apple-system, "SF Pro Display", "Helvetica Neue", "Arial", sans-serif';
export const MONO = '"SF Mono", "Menlo", "Consolas", monospace';

export const REPO = 'github.com/rosiinante-alt/nomayd';