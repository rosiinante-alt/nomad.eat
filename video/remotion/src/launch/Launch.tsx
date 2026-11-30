// The launch film: nine beats, one continuous timeline, the tone read over it.
// Picture and voice are authored together here so a re-render is the only thing
// between a new line and a new cut.
import React from 'react';
import {AbsoluteFill, Audio, Sequence, staticFile} from 'remotion';
import {BRAND, SIZE} from '../brand';
import {
  ChapterCard,
  ColdOpen,
  FirebaseBeat,
  FootageBeat,
  ListenBeat,
  OfflineShot,
  ReachBeat,
  SignatureBeat,
  TitleCard,
} from './beats';
import {useSerif} from './atoms';

const F = 30;
const s = (x: number) => Math.round(x * F);

// ——— timeline, in seconds ————————————————————————————————————————
export const T = {
  cold: {at: 0, len: 12.5},
  title: {at: 12.5, len: 5.0},
  read: {at: 17.5, len: 12.8},
  chapOrder: {at: 30.3, len: 2.8},
  es: {at: 33.1, len: 13.4},
  ja: {at: 46.5, len: 7.8},
  fr: {at: 54.3, len: 8.2},
  listen: {at: 62.5, len: 9.7},
  offlineA: {at: 72.2, len: 6.7},
  offlineB: {at: 78.9, len: 4.7},
  offlineC: {at: 83.6, len: 3.6},
  firebase: {at: 87.2, len: 24.6},
  reach: {at: 111.8, len: 13.0},
  sign: {at: 124.8, len: 11.6},
} as const;

export const TOTAL = 136.4;

// ——— voice, in seconds (start, absolute) ————————————————————————————
const VO = [
  {file: 'F1', at: 1.2},
  {file: 'F2', at: 12.9},
  {file: 'F3', at: 30.6},
  {file: 'F4', at: 63.1},
  {file: 'F5', at: 72.8},
  {file: 'F6', at: 87.9},
  {file: 'F7', at: 112.5},
  {file: 'F8', at: 125.4},
];

// The app's own order, spoken. Japanese and French only: the Spanish line
// would talk over the read.
const ORDERS = [
  {file: 'order-JA', at: 46.7},
  {file: 'order-FR', at: 54.5},
];

export const Launch: React.FC = () => {
  useSerif();
  return (
    <AbsoluteFill style={{backgroundColor: BRAND.ink}}>
      <Sequence from={s(T.cold.at)} durationInFrames={s(T.cold.len)} name="cold open">
        <ColdOpen dur={T.cold.len} />
      </Sequence>

      <Sequence from={s(T.title.at)} durationInFrames={s(T.title.len)} name="title">
        <TitleCard dur={T.title.len} />
      </Sequence>

      <Sequence from={s(T.read.at)} durationInFrames={s(T.read.len)} name="read">
        <FootageBeat clip="c1" dur={T.read.len} zoom={0.03} />
      </Sequence>

      <Sequence from={s(T.chapOrder.at)} durationInFrames={s(T.chapOrder.len)} name="chapter order">
        <ChapterCard dur={T.chapOrder.len} title="order out loud" sub="In the language of the room." />
      </Sequence>

      <Sequence from={s(T.es.at)} durationInFrames={s(T.es.len)} name="es">
        <FootageBeat clip="c2" dur={T.es.len} zoom={0.02} />
      </Sequence>

      <Sequence from={s(T.ja.at)} durationInFrames={s(T.ja.len)} name="ja">
        <FootageBeat clip="c3" dur={T.ja.len} zoom={0.015} />
      </Sequence>

      <Sequence from={s(T.fr.at)} durationInFrames={s(T.fr.len)} name="fr">
        <FootageBeat clip="c4" dur={T.fr.len} zoom={0.015} />
      </Sequence>

      <Sequence from={s(T.listen.at)} durationInFrames={s(T.listen.len)} name="listen">
        <ListenBeat dur={T.listen.len} split={4.3} />
      </Sequence>

      <Sequence from={s(T.offlineA.at)} durationInFrames={s(T.offlineA.len)} name="offline allergies">
        <OfflineShot clip="c6" dur={T.offlineA.len} />
      </Sequence>

      <Sequence from={s(T.offlineB.at)} durationInFrames={s(T.offlineB.len)} name="offline pack">
        <OfflineShot clip="c7" dur={T.offlineB.len} />
      </Sequence>

      <Sequence from={s(T.offlineC.at)} durationInFrames={s(T.offlineC.len)} name="offline bon appetit">
        <OfflineShot clip="c8" dur={T.offlineC.len} />
      </Sequence>

      <Sequence from={s(T.firebase.at)} durationInFrames={s(T.firebase.len)} name="firebase">
        <FirebaseBeat dur={T.firebase.len} />
      </Sequence>

      <Sequence from={s(T.reach.at)} durationInFrames={s(T.reach.len)} name="reach">
        <ReachBeat dur={T.reach.len} />
      </Sequence>

      <Sequence from={s(T.sign.at)} durationInFrames={s(T.sign.len)} name="signature">
        <SignatureBeat dur={T.sign.len} />
      </Sequence>

      {/* audio — the voice sits on top of the picture, the app speaks for itself */}
      {VO.map((v) => (
        <Sequence key={v.file} from={s(v.at)} name={`vo ${v.file}`}>
          <Audio src={staticFile(`vo/${v.file}.mp3`)} />
        </Sequence>
      ))}
      {ORDERS.map((o) => (
        <Sequence key={o.file} from={s(o.at)} name={`vo ${o.file}`}>
          <Audio src={staticFile(`vo/${o.file}.mp3`)} />
        </Sequence>
      ))}
    </AbsoluteFill>
  );
};

export const LAUNCH_FRAMES = Math.round(TOTAL * SIZE.fps);
