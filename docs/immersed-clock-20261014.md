# The official ColorOS lyrics clock

## What the original does

`/system_ext/app/KeyguardPersonalityClocks/KeyguardPersonalityClocks.apk` was pulled from the authorized main device `3B1F4UE5MS13HQRR` and analyzed with jadx 1.5.5. The local output is in `build/lyric-clock/stock`. The system APK is not uploaded to the repository.

- `SceneKt.resolveScene`: `uiState=2/5` with `clockSize=2` means `KEYGUARD_IMMERSED`; `uiState=3` is a separate AOD scene.
- `ClockContainer.createClockView` creates a separate `SingleClockView` for the lyrics scene, with the original date, weekday and five digit/colon controls.
- `KeyguardImmersedViewLayoutHandler` decides layout and font: the date starts 80dp from the top, with the original fixed and variable font branches. It does not reuse the height of the vendor's small notification clock.
- `onClockLayoutCalculated` reports `clockHeightImmersed` and `clockTopImmersed` separately, so the lyrics page can make room.
- The official date and digit controls implement `BlurInterface` and support blur through `setBlurRatio` and RenderEffect. Color mode, HSL depth and background sampling are handled by the official color controller.

## Implementation

`NativeOfficialClockFaces` creates the real `com.oplus.keyguard.clock.digital` plugin through the phone's `OplusStyleClockPluginProvider` and uses its original `ClockViewRoot`, date/weekday and digit views. There is no imitation TextView as a fallback.

The wrapper only cuts away the empty outer space of the full-screen layout. Position, size, font axes, text format and drawing of the content still belong to the official plugin. The crop height is computed from the original content view, not from an estimated font height. In editor or test processes outside SystemUI, only this private instance has its date and time made visible; the global process flag is not changed. Reflected geometry methods are cached, listeners are registered and removed on view attach and detach, release can be called repeatedly, and a failed construction cleans up what it created.

The official `getClockTimeGlobalVisibleRect` takes the global rectangle clipped by the full-screen parent and adds the digit offset. After clipping by an outer container, this counts the top offset twice. The digit bounds are therefore transformed directly from the original `getDigitalTimeViews()` into the wrapper's coordinates. The digit views themselves are not changed.

`NativeImmersedClockFaces` selects this official view in the lyrics scene and the chosen vendor view in all others. Leaving lyrics, notifications, real AOD and hiding on unlock keep their meaning. `NativeOriginalClockPlugin` reports a separate lyrics size and does not count the space of hidden widgets. Time follows the existing `setTime`; no timer or permanent debug log was added.

Native color modes go to the official `setClockColor`; the custom materials 5 to 8 keep the module's own material handling. Clearing a custom HSL restores the phone's official default explicitly, so that the official interface does not keep an old value when the parameter is missing. The blur of the original date and digit controls is kept. Between a vendor's large clock and the lyrics clock, the existing scene spring transition of this project is still used, which is not a full copy of all official blur transitions. The transparent overlay that drives the spring is 1×1 and requests a first frame, because a zero size would not trigger the animation.

The official plugin shares the font cache and the dynamic depth engine manager. This project follows its normal create and release protocol, and does not isolate the ClassLoader or change the global manager. The original release clears the cache and the keepAlive flag. Extreme switching together with the original dynamic depth preview has not been checked specifically.

## Verification

A standalone test package ran on the designated main device, without writing the system's current clock configuration:

`python tools/check_native_clock_fonts.py 3B1F4UE5MS13HQRR --official-immersed --immersed-only`

- A test context with SystemUI identity loads the actual official pipeline and compares date, weekday and the five digits/colon with a separate original instance: control type, text, size, font, font axes, color and layout.
- It checks setting and restoring blur on the seven official text controls, actual pixel drawing, digit bounds and crop size. It also checks restoring the HSL default, removing and re-adding, release after removal, and repeated release.
- For all 63 integrated clocks it checks entering lyrics, `uiState=2/5`, leaving lyrics, AOD, hiding on unlock, and position and opacity after the transition. The official lyrics content height on this phone is 68dp.
- One representative style of each of the three vendors goes through the phone's official outer container, checking the lyrics scene route and the return to the original style.

Log: `build/lyric-clock/final-tests.log`. Success markers: `NATIVE_OFFICIAL_IMMERSED_OK`, `NATIVE_IMMERSED_CLOCK_OK styles=63`. Screenshot: `build/native-clock-test/3B1F4UE5MS13HQRR-immersed-doodle.png`.

The real SystemUI keeps using the hook classes that are already loaded. After installing over the old version, the user still has to restart SystemUI or the phone and look at the real lyrics page. A standalone test does not replace this step.

## Local delivery status, 2026-10-15

After fixing the digit coordinates, the HSL reset and the drawing listener lifecycle, all the standalone device tests above passed. The full `tools/build_release.py` build succeeded, and `tools/verify_release.py` confirmed that the APK, SHA256SUMS and the build report match.

`0.4.31-preview` (versionCode 47) was installed over the old version on the designated main device with `install -r`. The SHA-256 of the device's base.apk matches the local file: `e13242a5c2c6a5bd444fecafe53be1676361d0250ca646e8944a2babb3fd9bc1`. Nothing was uploaded to GitHub or released in this round.

The earlier changes to the AOD switch, liquid sensitivity, picker fallback and portrait lock of 16 activities got a read-only review without a definite new problem. The picker's preferred path and result check match HEAD. The liquid callback fields were compared with the decompiled original package, and the order of stop, callback restore and destroy is correct. The earlier `VIVO_SCENE_OK` and `VIVO_EDITOR_FLOW_OK` records are kept; old tests were not presented as run again in this round.
