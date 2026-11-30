// The nine beats of the launch film. Each beat owns its own entrance, hold and
// exit; the master timeline only decides when it starts and how long it runs.
import React from 'react';
import {AbsoluteFill, Img, interpolate, staticFile, useCurrentFrame, useVideoConfig} from 'remotion';
import {BRAND, SIZE} from '../brand';
import {IMG, RATIO} from '../assets';
import {
  AppFootage,
  Label,
  MONO,
  Quote,
  Rule,
  SANS,
  SERIF,
  Scrim,
  Still,
  Vignette,
  fadeIn,
  fadeOut,
  rise,
  windowFade,
} from './atoms';

const F = 30; // every beat is authored at 30 fps
const sec = (s: number) => Math.round(s * F);

// ——— 1. COLD OPEN — the gold hairline, then the page ——————————————————
export const ColdOpen: React.FC<{dur: number}> = ({dur}) => {
  const frame = useCurrentFrame();
  const hair = interpolate(frame, [0, sec(0.9)], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });
  const page = fadeIn(frame, sec(0.9), 40);
  const a = fadeIn(frame, sec(1.6), 24);
  const b = fadeIn(frame, sec(2.4), 26);
  const out = fadeOut(frame, sec(dur - 0.7), 21);

  return (
    <AbsoluteFill style={{backgroundColor: '#070F0A', overflow: 'hidden'}}>
      <AbsoluteFill
        style={{
          opacity: page * 0.85,
          transform: `scale(${1.18 - 0.06 * page})`,
          filter: 'blur(2px) brightness(0.34) saturate(0.7) contrast(1.05)',
        }}
      >
        <Img src={IMG.menuPortrait} style={{width: SIZE.width, height: SIZE.height, objectFit: 'cover'}} />
      </AbsoluteFill>
      <div style={{position: 'absolute', inset: 0, backgroundColor: 'rgba(6,13,9,0.5)'}} />
      <div
        style={{
          position: 'absolute',
          inset: 0,
          background:
            'linear-gradient(to top, rgba(6,13,9,0.94) 0%, rgba(6,13,9,0.72) 34%, rgba(6,13,9,0.35) 62%, rgba(6,13,9,0.55) 100%)',
        }}
      />
      <Vignette strength={0.85} />

      {/* the hairline that opens the film */}
      <div
        style={{
          position: 'absolute',
          top: 780,
          left: SIZE.width / 2,
          width: 420 * hair,
          height: 1,
          marginLeft: -210 * hair,
          backgroundColor: BRAND.gold,
          opacity: 0.9 - out,
        }}
      />

      <AbsoluteFill style={{opacity: out}}>
        <div style={{position: 'absolute', left: 88, right: 88, bottom: 330}}>
          <Label size={26} opacity={a} tracking="0.3em" style={{marginBottom: 30}}>
            1.4 billion travelers · every year
          </Label>
          <Quote size={92} opacity={b} color={BRAND.cream} style={{maxWidth: 880}}>
            A menu you
            <br />
            can&apos;t read.
          </Quote>
        </div>
      </AbsoluteFill>
    </AbsoluteFill>
  );
};

// ——— 2. TITLE —————————————————————————————————————————————————————
export const TitleCard: React.FC<{dur: number}> = ({dur}) => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const mark = rise(frame, 2, fps, 26);
  const tag = fadeIn(frame, sec(1.1), 26);
  const line = interpolate(frame, [sec(1.7), sec(2.4)], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });
  const out = fadeOut(frame, sec(dur - 0.55), 16);

  return (
    <AbsoluteFill style={{backgroundColor: BRAND.pineDeep, justifyContent: 'center', alignItems: 'center'}}>
      <div
        style={{
          position: 'absolute',
          inset: 0,
          background:
            'radial-gradient(ellipse at 50% 36%, rgba(201,161,94,0.12) 0%, rgba(201,161,94,0) 64%)',
        }}
      />
      <div style={{display: 'flex', flexDirection: 'column', alignItems: 'center', opacity: out, marginTop: -140}}>
        <Img
          src={IMG.wordmarkCream}
          style={{
            width: 960,
            height: 960 * RATIO.wordmark,
            opacity: mark,
            transform: `scale(${1.06 - 0.06 * mark})`,
          }}
        />
        <Rule width={110} opacity={line} scale={line} style={{marginTop: 64}} />
        <Label size={23} opacity={tag} tracking="0.3em" style={{marginTop: 40, color: BRAND.goldSoft}}>
          read any menu · order out loud · offline
        </Label>
      </div>
    </AbsoluteFill>
  );
};

// ——— 3. CHAPTER ———————————————————————————————————————————————————
export const ChapterCard: React.FC<{dur: number; title: string; sub: string}> = ({dur, title, sub}) => {
  const frame = useCurrentFrame();
  const w = windowFade(frame, 8, sec(dur) - 16, 16, 12);
  return (
    <AbsoluteFill style={{backgroundColor: BRAND.pine, justifyContent: 'center', alignItems: 'center'}}>
      <div style={{opacity: w, display: 'flex', flexDirection: 'column', alignItems: 'center'}}>
        <Label size={24} color={BRAND.gold} tracking="0.42em">
          {title}
        </Label>
        <Rule width={72} opacity={0.85} style={{margin: '34px 0 32px'}} />
        <Quote size={58} color={BRAND.cream} style={{textAlign: 'center'}}>
          {sub}
        </Quote>
      </div>
    </AbsoluteFill>
  );
};

// ——— 4. PRODUCT FOOTAGE ————————————————————————————————————————————
export const FootageBeat: React.FC<{
  clip: string;
  dur: number;
  label?: string;
  line?: string;
  atLabel?: number;
  atLine?: number;
  zoom?: number;
  scrim?: number;
}> = ({clip, dur, label, line, atLabel = 1.1, atLine = 1.8, zoom = 0.03, scrim = 0.86}) => {
  const frame = useCurrentFrame();
  const l = label ? fadeIn(frame, sec(atLabel), 22) : 0;
  const t = line ? fadeIn(frame, sec(atLine), 26) : 0;
  return (
    <AppFootage clip={clip} dur={dur} zoom={zoom}>
      {line ? <Scrim strength={scrim} /> : <Vignette strength={0.35} />}
      {(label || line) ? (
        <div style={{position: 'absolute', left: 72, right: 72, bottom: 286}}>
          {label ? (
            <Label size={20} opacity={l} tracking="0.3em" color={BRAND.goldSoft} style={{marginBottom: 22}}>
              {label}
            </Label>
          ) : null}
          {line ? (
            <div style={{display: 'flex', alignItems: 'flex-start'}}>
              <Rule width={44} opacity={t * 0.75} style={{marginTop: 20, marginRight: 24}} />
              <Quote size={48} opacity={t} color={BRAND.cream} style={{maxWidth: 760}}>
                {line}
              </Quote>
            </div>
          ) : null}
        </div>
      ) : null}
    </AppFootage>
  );
};

// ——— 5. LISTEN — the card, held still ——————————————————————————————
export const ListenBeat: React.FC<{dur: number; split: number}> = ({dur, split}) => {
  const frame = useCurrentFrame();
  const t = fadeIn(frame, sec(split) + 14, 28);
  return (
    <AbsoluteFill style={{backgroundColor: '#170E0A'}}>
      <AbsoluteFill style={{opacity: frame < sec(split) ? 1 : 0}}>
        <AppFootage clip="c5" dur={split} zoom={0.02} />
      </AbsoluteFill>

      {/* the waiter card, softened: it is the subject, not the copy */}
      <AbsoluteFill style={{opacity: frame >= sec(split) ? 1 : 0}}>
        <Still
          src="stills/hold-68.5.jpg"
          dur={dur - split}
          zoom={0.04}
          filter="blur(9px) brightness(0.36) saturate(0.8)"
        />
        <div
          style={{
            position: 'absolute',
            inset: 0,
            background:
              'radial-gradient(ellipse at 50% 46%, rgba(9,24,16,0.55) 0%, rgba(9,24,16,0.9) 78%)',
          }}
        />
        <AbsoluteFill style={{justifyContent: 'center', alignItems: 'center', opacity: t}}>
          <Label size={21} tracking="0.38em" color={BRAND.gold} style={{marginBottom: 48}}>
            listen
          </Label>
          <Quote size={72} color={BRAND.cream} style={{textAlign: 'center', maxWidth: 880}}>
            A conversation,
            <br />
            not a translation.
          </Quote>
          <Rule width={96} opacity={t * 0.75} style={{marginTop: 56}} />
          <div
            style={{
              marginTop: 40,
              fontFamily: SANS,
              fontSize: 24,
              letterSpacing: '0.16em',
              textTransform: 'uppercase',
              color: BRAND.cream,
              opacity: 0.6,
            }}
          >
            speak · reply · translate
          </div>
        </AbsoluteFill>
      </AbsoluteFill>
    </AbsoluteFill>
  );
};

// ——— 6. OFFLINE — one honest shot per proof ————————————————————————
export const OfflineShot: React.FC<{clip: string; dur: number}> = ({clip, dur}) => (
  <AppFootage clip={clip} dur={dur} zoom={0.025} />
);

// ——— 7. FIREBASE ——————————————————————————————————————————————————
export const FirebaseBeat: React.FC<{dur: number}> = ({dur}) => {
  const frame = useCurrentFrame();
  const a = windowFade(frame, 0, sec(5.4), 22, 16);
  const b = windowFade(frame, sec(5.2), sec(8.4), 20, 16);
  const c = windowFade(frame, sec(13.3), sec(5.6), 20, 14);
  const d = windowFade(frame, sec(18.7), sec(dur - 18.7), 18, 14);
  const flip = interpolate(frame, [sec(19.6), sec(21.4)], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  const row = (k: string, v: string, at: number, badge?: 'on' | 'cloud') => {
    const o = fadeIn(frame, sec(at), 18);
    return (
      <div
        style={{
          opacity: o,
          transform: `translateY(${26 * (1 - o)}px)`,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between',
          borderTop: '1px solid rgba(201,161,94,0.2)',
          padding: '34px 0',
        }}
      >
        <div>
          <Label size={18} color={BRAND.gold} tracking="0.22em" style={{marginBottom: 12}}>
            {k}
          </Label>
          <div style={{fontFamily: SANS, fontSize: 31, color: BRAND.cream, fontWeight: 400, letterSpacing: '0.005em'}}>
            {v}
          </div>
        </div>
        {badge ? (
          <Img
            src={badge === 'on' ? IMG.badgeOnDevice : IMG.badgeCloud}
            style={{width: 200, height: 200 * RATIO.badge, opacity: 0.95}}
          />
        ) : null}
      </div>
    );
  };

  return (
    <AbsoluteFill style={{backgroundColor: BRAND.pineDeep, padding: '0 84px'}}>
      <div
        style={{
          position: 'absolute',
          inset: 0,
          background:
            'radial-gradient(ellipse at 50% 24%, rgba(201,161,94,0.10), rgba(201,161,94,0) 62%)',
        }}
      />

      {/* A — one gateway */}
      <AbsoluteFill style={{justifyContent: 'center', alignItems: 'center', opacity: a, transform: `translateY(${20 * (1 - a)}px)`}}>
        <Label size={21} tracking="0.36em" style={{marginBottom: 60}}>
          one gateway
        </Label>
        <Img src={IMG.firebaseReverse} style={{width: 480, height: 480 * RATIO.firebaseLogo}} />
        <div style={{fontFamily: SANS, fontSize: 27, color: BRAND.cream, opacity: 0.66, marginTop: 62, letterSpacing: '0.02em'}}>
          Hybrid inference. One policy.
        </div>
      </AbsoluteFill>

      {/* B — the policy, literally */}
      <AbsoluteFill style={{justifyContent: 'center', alignItems: 'center', opacity: b, transform: `translateY(${32 * (1 - b)}px)`}}>
        <Img src={IMG.codePolicy} style={{width: 940, height: 940 * RATIO.codePolicy, borderRadius: 20}} />
        <div style={{display: 'flex', alignItems: 'center', marginTop: 50, gap: 22}}>
          <Label size={17} color={BRAND.goldSoft} tracking="0.16em">
            hybridai.kt · line 119
          </Label>
          <div style={{width: 1, height: 22, backgroundColor: 'rgba(201,161,94,0.45)'}} />
          <div style={{fontFamily: MONO, fontSize: 23, color: BRAND.cream}}>ONLY_ON_DEVICE</div>
        </div>
      </AbsoluteFill>

      {/* C — the whole system */}
      <div
        style={{
          position: 'absolute',
          left: 84,
          right: 84,
          top: 0,
          bottom: 0,
          display: 'flex',
          flexDirection: 'column',
          justifyContent: 'center',
          opacity: c,
        }}
      >
        <Label size={21} tracking="0.32em" style={{marginBottom: 36, display: 'block'}}>
          the whole system
        </Label>
        {row('ml kit', 'Reads the page. OCR, on the phone.', 13.5)}
        {row('gemini nano', 'Structures every dish. On the phone.', 14.5, 'on')}
        {row('firebase ai logic', 'App Check · schema · cloud fallback', 15.5, 'cloud')}
      </div>

      {/* D — nano when it can, cloud when it must */}
      <AbsoluteFill style={{justifyContent: 'center', alignItems: 'center', opacity: d}}>
        <div style={{position: 'relative', width: 300, height: 300 * RATIO.badge, marginBottom: 70}}>
          <Img
            src={IMG.badgeOnDevice}
            style={{position: 'absolute', width: 300, height: 300 * RATIO.badge, opacity: 1 - flip}}
          />
          <Img
            src={IMG.badgeCloud}
            style={{position: 'absolute', width: 300, height: 300 * RATIO.badge, opacity: flip}}
          />
        </div>
        <Quote size={62} color={BRAND.cream} style={{textAlign: 'center', maxWidth: 900}}>
          Online, the cloud answers.
          <br />
          Offline, Nano does.
        </Quote>
        <Rule width={100} opacity={0.8} style={{margin: '46px 0 36px'}} />
        <Label size={19} color={BRAND.goldSoft} tracking="0.28em">
          hybrid by design · offline by default
        </Label>
      </AbsoluteFill>
    </AbsoluteFill>
  );
};

// ——— 8. REACH — evidence on top, numbers on pine ——————————————————
export const ReachBeat: React.FC<{dur: number}> = ({dur}) => {
  const frame = useCurrentFrame();
  const top = fadeIn(frame, 6, 30);
  const rows = [
    {n: '1.4B', l: 'travelers, every year', at: 3.4},
    {n: '59', l: 'languages, offline', at: 4.8},
    {n: '$200', l: 'phones. zero bars.', at: 6.2},
  ];
  const out = fadeOut(frame, sec(dur - 1.0), 30);

  return (
    <AbsoluteFill style={{backgroundColor: BRAND.ink, opacity: out}}>
      {/* the dining journal, cropped to its own proof strip */}
      <div style={{position: 'absolute', left: 0, right: 0, top: 0, height: 880, opacity: top, overflow: 'hidden'}}>
        <Img
          src={staticFile("stills/hold-89.2.jpg")}
          style={{width: SIZE.width, height: SIZE.height, marginTop: -380}}
        />
        <div
          style={{
            position: 'absolute',
            inset: 0,
            background: 'linear-gradient(to bottom, rgba(9,20,13,0) 40%, rgba(9,20,13,0.55) 74%, #0E1F16 100%)',
          }}
        />
      </div>

      <div style={{position: 'absolute', left: 84, right: 84, top: 960}}>
        {rows.map((r) => {
          const o = fadeIn(frame, sec(r.at), 24);
          return (
            <div
              key={r.n}
              style={{
                opacity: o,
                transform: `translateY(${28 * (1 - o)}px)`,
                display: 'flex',
                alignItems: 'baseline',
                gap: 30,
                borderTop: '1px solid rgba(201,161,94,0.2)',
                padding: '34px 0',
              }}
            >
              <div style={{fontFamily: SERIF, fontStyle: 'italic', fontSize: 96, color: BRAND.goldSoft, width: 280}}>
                {r.n}
              </div>
              <Label size={22} color={BRAND.cream} tracking="0.24em" style={{opacity: 0.86}}>
                {r.l}
              </Label>
            </div>
          );
        })}
        <Label size={19} tracking="0.3em" color={BRAND.gold} style={{marginTop: 44, opacity: fadeIn(frame, sec(10.4), 24)}}>
          nine menus · 183 dishes · five languages
        </Label>
      </div>
    </AbsoluteFill>
  );
};

// ——— 9. SIGNATURE —————————————————————————————————————————————————
export const SignatureBeat: React.FC<{dur: number}> = ({dur}) => {
  const frame = useCurrentFrame();
  const {fps} = useVideoConfig();
  const mark = fadeIn(frame, 0, 30);
  const l1 = fadeIn(frame, 30, 24);
  const l2 = fadeIn(frame, 46, 24);
  const fb = fadeIn(frame, 78, 26);
  const l3 = fadeIn(frame, 92, 24);
  const vary = rise(frame, 0, fps, 28);
  const black = interpolate(frame, [sec(dur - 1.15), sec(dur - 0.15)], [0, 1], {
    extrapolateLeft: 'clamp',
    extrapolateRight: 'clamp',
  });

  return (
    <AbsoluteFill style={{backgroundColor: BRAND.paper, justifyContent: 'center', alignItems: 'center'}}>
      <div style={{display: 'flex', flexDirection: 'column', alignItems: 'center', marginTop: -70}}>
        <Img
          src={IMG.wordmarkPine}
          style={{
            width: 780,
            height: 780 * RATIO.wordmark,
            opacity: mark,
            transform: `scale(${1.04 - 0.04 * vary})`,
          }}
        />
        <Rule width={80} opacity={l1 * 0.7} style={{margin: '56px 0 42px', backgroundColor: BRAND.gold}} />
        <div style={{fontFamily: MONO, fontSize: 25, color: BRAND.pine, opacity: l1, letterSpacing: '0.07em'}}>
          OPEN SOURCE · APACHE 2.0
        </div>
        <div style={{fontFamily: MONO, fontSize: 21, color: BRAND.pine, opacity: l2, marginTop: 18, letterSpacing: '0.02em'}}>
          github.com/rosiinante-alt/nomayd
        </div>
        <Img
          src={IMG.firebaseStandard}
          style={{width: 340, height: 340 * RATIO.firebaseLogo, opacity: fb, marginTop: 116}}
        />
        <Label size={18} color={BRAND.pine} opacity={l3} tracking="0.26em" style={{marginTop: 30, fontWeight: 600}}>
          built with firebase ai logic
        </Label>
      </div>

      <AbsoluteFill style={{backgroundColor: '#000', opacity: black}} />
    </AbsoluteFill>
  );
};
