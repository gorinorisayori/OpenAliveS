# Six added Flyme 9 wallpapers

Version: 0.4.34-preview / versionCode 50. Only device `3B1F4UE5MS13HQRR` was used.

## Integration

| ID | Name | Render path |
| --- | --- | --- |
| 401 | The Wave | Original 60 fps all-I-frame video + MediaCodec / SurfaceTexture |
| 402 | Deep Diving | Same, keeping the original loop end |
| 403 | The Ripple | Same, keeping the original loop end |
| 501 | 3D Wallpaper V4 | Main image, depth map, two-stage zsstereo shader |
| 502 | 3D Wallpaper V5 | Same |
| 503 | 3D Wallpaper V6 | Same |

The resources come from the common system component 1.8.15 supplied by the user. Source hashes are in `app/assets/flyme-video/source.json` and `app/assets/stereo/provenance.json`. Video files must be ZIP_STORED so that AssetManager.openFd can access them directly; the production build checks this.

Videos follow the existing continuous playback setting. With it off, they use the original timing: 7 seconds of normal playback, 1 second of slowdown, then no more frames are requested. Hiding stops decoding at once and keeps the position; showing rebuilds the decoder. The official thumbnail is shown as the first frame. Asynchronous decode callbacks run on AliveGL, their errors are handed to the render loop for cleanup, and recovery is tried at most twice.

Stereo keeps the original depth maps, four depth layers, hole filling, the 4% crop and displacement limit, scene scales of 0.87 for lock/AOD and 1 for home, and the 1150 ms unlock curve. Meizu's private stationary sensor is replaced by a low angular speed on the standard gyroscope for 0.75 seconds. Devices without a gyroscope still show the picture and scale between scenes.

RenderLoop manages the sensor and decoder lifecycle. Video and Stereo schedule by their own activity state instead of the old 5-second stop time of Cosmic. Videos do not show the keep-lock-on-home switch, which would have no effect, and Stereo does not show the loop animation switch.

## Verification

- The full production build and its required checks passed; log: `build/flyme9-extra-build-final.log`.
- 20 Stereo host tests passed. The video playback clock and decode callback fault injection tests passed.
- GPU and MediaCodec test on the main device's Adreno 830: two rounds for each of the six, 12 cases, 1861 checks, pass marker `FLYME_EXTRA_OK`.
- Actually verified: first-frame picture, real video output (hasFrame and asynchronous callbacks), change between consecutive frames, freeze while hidden, continued playback on resume, three scenes, Stereo parallax and keepLock, repeated creation and release.
- The standalone test package was uninstalled. Logs and screenshots are in `build/flyme-extra/`. Run it again with `python tools/check_flyme9_extra.py --serial SERIAL`.
- The new resources in the APK match the local files byte for byte, and all six catalog mappings are complete.
- The main app was installed over the old one. The APK and the device's base.apk have the same SHA-256: `2be6703d2e12a103266c587da2d270ed3d5083c6313f0f002aa055f39abc3e31`.
- `release/expected.json` matches this build, and `python tools/verify_release.py` passed.

These records describe the verification for 0.4.34. The later 0.4.35 keeps the clock scaling accepted in 0.4.33.

## Added in 0.4.35

The three Stereo wallpapers gained a sensitivity of -50 to +50 and the switch "Keep animating on AOD", on by default. 0 is Flyme's original response. Negative values multiply by `10^(value/50)`, positive ones by `2^(value/50)`. The setting updates live on the GL thread. The AOD switch also controls sensing on a visible AOD. Drawing and sensors stop when the screen is fully black, the wallpaper is not visible, or it is covered by an official music background confirmed to be opaque.

37 Stereo host checks passed, and the user confirmed that 3D works on the main device. The standalone RenderLoop lifecycle test compiled but gave no passing result, so it is not counted as passed on a device; its test package was stopped and uninstalled.

The 0.4.35 APK and the device's base.apk have the same SHA-256: `d8b8fe30809ce9f05b70ef9950f49736689903edee5ce80453cf63d0ebdcaae8`. The release list is `release/expected.json`; a cloud release must rebuild and compare byte for byte first.
