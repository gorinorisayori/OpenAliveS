# Vivo AOD switch and wallpaper picker fallback

## AOD switch

The three Vivo editors now show "Keep animating on AOD" below "Scale wallpaper between AOD and wake". `VivoOptions.aodAnimation` defaults to true, also for old configurations without the field. The JSON stores both the editor draft and the applied settings.

`VivoEngineScene` starts and stops the original controller, lenticular video and sensors by this switch when mode=0 and visible. A change updates live without rebuilding the scene or recomputing masks. Lock and home are not affected; the controller still stops when the screen is fully off or not visible. Scaling and brightness transitions are kept independently.

A standalone test of the production render code ran on device `3B1F4UE5MS13HQRR`:

- Three wallpaper types: on by default, off and on again, lock screen resume, pause on a fully black screen and resume.
- All 36 combinations of liquid and flash card effects and areas: the switch does not rebuild the controller, and no sensor is left on when it is off.
- AOD switch for the tilt video and the original tilt seek; all 8 image/video combinations of the three positions, and the crop and rotation regression.

Command: `python tools/check_vivo_runtime.py --serial 3B1F4UE5MS13HQRR`, plus `--media` for video. Logs are in the local `build/vivo-aod-test.log` and `build/vivo-aod-media-test.log`.

## Picker

The preferred original call of `ACTION_CHANGE_LIVE_WALLPAPER` + `EXTRA_LIVE_WALLPAPER_COMPONENT` is unchanged.

Only after the preferred call throws a launch exception:

1. Query exported activities that support the action and retry with an explicit component, keeping the target wallpaper service parameter.
2. Try the known public AOSP/OEM `com.android.wallpaper.livepicker.LiveWallpaperChange`, for implementations that lack the intent-filter.
3. The live wallpaper list, the normal wallpaper app entry and finally the generic SET_WALLPAPER all carry the same service parameter. The generic SET_WALLPAPER may open an image gallery, so it comes last.

A normal app's MAIN entry may not read the wallpaper parameter, so automatic selection cannot be promised. In that case the app asks you to choose the matching OpenAlive wallpaper. The result check of the actual component and wallpaper ID keeps its logic, and cancelling or applying another wallpaper does not commit the configuration.

Basis: both [LineageOS LiveWallpaperChange](https://github.com/LineageOS/android_packages_wallpapers_LivePicker/blob/lineage-22.2/src/com/android/wallpaper/livepicker/LiveWallpaperChange.java) on GitHub and the same class in the main device's `/product/app/WallpaperChooser/WallpaperChooser.apk` read the standard component extra and then query the matching service. No attempt was made to call the non-exported `LiveWallpaperPreview`, and no private OEM extra was guessed.

The LSPosed log supplied by the user shows activity of the ColorOS 17 normal wallpaper/theme page but no exception from the failed direct preview, so the exact cause on the reporting device cannot be determined from it.

The local `tools/check_wallpaper_picker.py` covers the original main path, the explicit retry, missing entries, security exceptions, keeping the component in all fallbacks, and cancelled or wrong wallpaper results. The standalone `tools/check_wallpaper_picker_device.py --serial ...` uses a test activity that forces the preferred entry to fail and then starts the real system preview; on the main device the system bound the OpenAlive engine. The automatic return check was disturbed by the user operating the phone at the same time; the user checked by eye that the apply page leads to the picker. The standalone package does not tap Apply and does not change the current wallpaper.

Production has no new polling or per-frame debug log. Test output is written only in the standalone package or the local build folder.

## Additional observation on the device

The user once saw the lock screen wallpaper turn black briefly while the clock was fine. At 22:22:24 both logcat and `dumpsys activity exit-info org.aliveclean` clearly record `reason=16 (PACKAGE UPDATED)` and `killDueToPackageUpdate`, which matches this install over the old version. The captured window has no OpenAlive rendering exception or fatal crash. This supports an interruption by the update, but the user gave no exact time, so other occasional causes cannot be ruled out. The user then reported that the liquid AOD looked normal, so the sensor strategy was not changed further.

The finally installed APK and the local 0.4.29 build have the same SHA-256: `32d3b5b2474184313f9f60cd0a392ca679554d0e8a934244446042028d5ad1cc`. This round was not released.

Assertions for the switch position, default, saving and reopening in the real editor were added to `VivoEditorFlowProbe` and compile. To avoid disturbing the user's current wallpaper further, this instrumentation against the main app was not run in this round. The standalone APK tests of rendering and video passed.

## Follow-up: liquid sensitivity and portrait

The user also asked for the same sensitivity slider for liquid as for lenticular and flash card, and for a fixed portrait orientation on all pages.

- The four liquid effects use the original package's `e4.b` accelerometer listener. Its `e4.a.p(x,y,z)` callback already has gravity removed and rotation handled. `VivoLiquidSensitivity` applies the existing `VivoSensorGain.multiplier` only to the motion input of this step. The default 0 means 1×, and the range -50 to +50 maps to 0.1× to 2×. The original touch, screen-on impulse, gravity filter and sensor registration are unchanged.
- All four effects adjust the gain in a live configuration update without rebuilding the controller, and restore the original callback on release. The default gain passes the original callback values through.
- All 16 activities in the manifest set `screenOrientation="portrait"`.
- The standalone device test used original accelerometer events to verify several gains, the return to the default, identical filter state, unmodified original events and callback release. The regression of rendering, AOD, pause and resume passed for the 36 liquid/flash card combinations. Log: `build/vivo-liquid-sensitivity-test.log`.
- 0.4.30 was installed over the old version on the designated main device; the local and device APK have the same SHA-256: `17be2d0e45cd06e17acadbb769b17511719ea3655316401f763dfee7a7bc5826`. `release/expected.json` was updated and passed the check. Nothing was uploaded or released.
- During the first run of the real editor test the device was dozing with the keyguard showing, so no preview was created and there was no UI pass result. The test entry now requires an unlocked device and keeps the screen on only while the test page is visible, so that a missing picture caused by the lock screen is not mistaken for a render failure.
- After the user unlocked the phone, the real editor test passed (`VIVO_EDITOR_FLOW_OK`): dragging, saving and reopening sensitivity for three wallpaper types; position, default on, saving off and reopening of the AOD switch; and the portrait declaration of all activities. The smear and subject area dialogs after importing new photos for liquid/flash card, and continuous two-finger cropping, also passed; gesture and queue handling took 788 and 778 ms. At the end the original editor draft was restored, test media were cleaned up and the standalone package was uninstalled. The applied wallpaper configuration was not changed. Log: `build/liquid-portrait-editor-test.log`.
