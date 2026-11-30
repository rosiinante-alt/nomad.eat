import {Config} from '@remotion/cli/config';

Config.setVideoImageFormat('jpeg');
Config.setOverwriteOutput(true);
// 1080x1920 vertical — the phone screen IS the video.
Config.setChromiumOpenGlRenderer('angle');