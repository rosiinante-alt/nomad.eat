import {Config} from '@remotion/cli/config';
import path from 'path';

Config.setVideoImageFormat('jpeg');
Config.setOverwriteOutput(true);
// 1080x1920 vertical — the phone screen IS the video.
Config.setChromiumOpenGlRenderer('angle');
// Serve VO files from publicDir
Config.setPublicDir('vo');