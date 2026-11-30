import React from 'react';
import {Composition} from 'remotion';
import {SIZE} from './brand';
import {Intro} from './compositions/Intro';
import {Manifesto} from './compositions/Manifesto';
import {MultiLang} from './compositions/MultiLang';
import {DishSelection} from './compositions/DishSelection';
import {FirebaseArch} from './compositions/FirebaseArch';
import {ArchStrip} from './compositions/ArchStrip';
import {StatCards} from './compositions/StatCards';
import {EndCard} from './compositions/EndCard';
import {CodeFlash} from './compositions/CodeFlash';
import {OfflineStamp} from './compositions/OfflineStamp';
import {Camera} from './compositions/Camera';
import {Caption, type CapProps} from './compositions/Caption';
import {Master} from './compositions/Master';
import {Narrative} from './compositions/Narrative';
import {Launch, LAUNCH_FRAMES} from './launch/Launch';

// One composition per GFX beat of the script (docs/VIDEO_SCRIPT.md).
// Durations in seconds @30fps, all 1080x1920.
export const Root: React.FC = () => {
  return (
    <>
      <Composition id="Launch" component={Launch} durationInFrames={LAUNCH_FRAMES} fps={SIZE.fps} width={SIZE.width} height={SIZE.height} />
      <Composition id="Master" component={Master} durationInFrames={SIZE.fps * 175} fps={SIZE.fps} width={SIZE.width} height={SIZE.height} />
      <Composition id="Intro" component={Intro} durationInFrames={SIZE.fps * 5} fps={SIZE.fps} width={SIZE.width} height={SIZE.height} />
      <Composition id="Manifesto" component={Manifesto} durationInFrames={SIZE.fps * 7} fps={SIZE.fps} width={SIZE.width} height={SIZE.height} />
      <Composition id="MultiLang" component={MultiLang} durationInFrames={SIZE.fps * 8} fps={SIZE.fps} width={SIZE.width} height={SIZE.height} />
      <Composition id="DishSelection" component={DishSelection} durationInFrames={SIZE.fps * 10} fps={SIZE.fps} width={SIZE.width} height={SIZE.height} />
      <Composition id="FirebaseArch" component={FirebaseArch} durationInFrames={SIZE.fps * 12} fps={SIZE.fps} width={SIZE.width} height={SIZE.height} />
      <Composition id="ArchStrip" component={ArchStrip} durationInFrames={SIZE.fps * 12} fps={SIZE.fps} width={SIZE.width} height={SIZE.height} />
      <Composition id="StatCards" component={StatCards} durationInFrames={SIZE.fps * 10} fps={SIZE.fps} width={SIZE.width} height={SIZE.height} />
      <Composition id="EndCard" component={EndCard} durationInFrames={SIZE.fps * 9} fps={SIZE.fps} width={SIZE.width} height={SIZE.height} />
      <Composition id="CodeFlash" component={CodeFlash} durationInFrames={SIZE.fps * 6} fps={SIZE.fps} width={SIZE.width} height={SIZE.height} />
      <Composition id="Narrative" component={Narrative} durationInFrames={SIZE.fps * 84} fps={SIZE.fps} width={SIZE.width} height={SIZE.height} />
      <Composition id="OfflineStamp" component={OfflineStamp} durationInFrames={SIZE.fps * 4} fps={SIZE.fps} width={SIZE.width} height={SIZE.height} />
      <Composition id="Camera" component={Camera} durationInFrames={SIZE.fps * 8} fps={SIZE.fps} width={SIZE.width} height={SIZE.height} />
      <Composition id="Cap" component={Caption} durationInFrames={1} fps={SIZE.fps} width={SIZE.width} height={SIZE.height} defaultProps={{text: ''} satisfies CapProps} />
    </>
  );
};