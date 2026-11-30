import {Config} from '@remotion/cli/config';
import path from 'path';

Config.setVideoImageFormat('jpeg');
Config.setOverwriteOutput(true);
// 1080x1920 vertical — the phone screen IS the video.
Config.setChromiumOpenGlRenderer('angle');
// publicDir holds the VO sentences (symlinked from vo/) and the video asset
// kit (symlinked from ../assets), so staticFile('assets/...') resolves.
Config.setPublicDir('public');