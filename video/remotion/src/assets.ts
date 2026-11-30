// Asset map for the GFX compositions. Files live in video/assets and are
// served through video/remotion/public (symlinked) as publicDir.
// All PNGs are transparent; sizes are the artboard dimensions, so components
// set width and derive height from `ratio` (h/w) to avoid layout shift.
import {staticFile} from 'remotion';

const A = (p: string) => staticFile(`assets/${p}`);

export const IMG = {
  wordmarkPine: A('brand/nomad-eat-wordmark-pine.png'),
  wordmarkCream: A('brand/nomad-eat-wordmark-cream.png'),
  appIcon: A('brand/nomad-eat-app-icon-1024.png'),
  mark: A('brand/nomad-eat-mark-512.png'),

  chipSpanish: A('chips/chip-spanish.png'),
  chipJapanese: A('chips/chip-japanese.png'),
  chipFrench: A('chips/chip-french.png'),

  stat14b: A('stats/stat-1.4b.png'),
  stat59: A('stats/stat-59.png'),
  stat200: A('stats/stat-200.png'),

  badgeOnDevice: A('badges/badge-on-device.png'),
  badgeCloud: A('badges/badge-cloud.png'),
  badgeOffline: A('badges/badge-offline.png'),

  codePolicy: A('code/hybridai-policy.png'),
  code8690: A('code/hybridai-86-90.png'),

  firebaseStandard: A('firebase/firebase-logo-standard.png'),
  firebaseReverse: A('firebase/firebase-logo-reverse.png'),
  firebaseFlame: A('firebase/firebase-flame.png'),

  menuDemo: A('menu/menu-japanese-demo.png'),
  menuPortrait: A('menu/menu-japanese-portrait.png'),
  cameraMockup: A('camera/camera-mockup.png'),
  phoneFrame: A('camera/phone-frame.png'),
} as const;

// h/w for the files above, so `<Img width={w} height={w * RATIO.x} />`
// never distorts.
export const RATIO = {
  wordmark: 320 / 1140,
  chip: 510 / 1560,
  stat: 680 / 1760,
  badge: 288 / 900,
  codePolicy: 1400 / 2120,
  firebaseLogo: 410 / 1498,
  firebaseFlame: 553 / 512,
} as const;
