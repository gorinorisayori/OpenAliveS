# Clock size jitter after leaving lyrics or with music notifications

## Observation and the official chain

Only device `3B1F4UE5MS13HQRR` was used. The logs are in the ignored `build/clock-size-jitter`; no permanent debug log was added.

`full-logcat.txt`, 09:26:21.422 to .431: after leaving lyrics, size=1 arrives first, then the widgets report `cardOccupiedRows=1, originCardOccupiedRows=0`. The small clock height becomes 906 while the large clock is still 873; the system changes the large clock height to 2147483327 and sends size=0. Once the original row count arrives, the large clock returns to 1241 and the system decides again whether to shrink.

Three classes were decompiled from the local `build/black-wake/SystemUI.apk` to `build/clock-size-jitter/stock-systemui`:

- `KeyguardStyleClockCallback.onClockLayoutCalculated` reads the small clock height first and then parses the large clock parameters of the same bundle.
- `KeyguardStyleClockControllerImpl.access$extractBigClockLayoutParams` checks `bigCur==0 || bigMin>bigCur || bigCur<=smallHeight`. If true, it writes `Integer.MAX_VALUE-bigClockTop`, which is 2147483327 on this phone. The number is therefore the host's marker for an invalid size, not a proven floating point or measurement overflow.
- `KeyguardClockSizeChangeWrapper.pluginClockSize` decides whether to send 0 or 1 to the plugin from the system's internal size state and `suppressSmallSizeDeliver`. Whether a player or notification makes the clock small depends on the height that is really left, not only on the number of notifications.
- The official `StyleWidgetState` allows row callbacks to be inconsistent for a moment. This project used to report every callback synchronously, which exposed this invalid combination. The protection below is an adaptation of this project; it does not claim that the original has the same max correction.

The invalid value also has a legitimate use: the official `BaseClockImpl` and `GalleryClockImpl` provide no separate large clock parameters, and the host then steadily uses the small clock layout. A third-party template whose large and small horizontal sizes are natively equal must therefore not be given an artificial large clock that is 1 pixel taller. The regression over all styles checks that a momentary row count does not change the established availability of the large clock, and allows these templates to follow the small clock rule all the time.

## Fix

`NativeClockWidgetBridge.occupiedRows(true)` uses `max(originalRows, occupiedRows)` for the space the large clock keeps free. Both raw row counts are kept, waiting for the normal later callback, and are cleared when both return to 0. The observed values become 873+368=1241 for the large clock and 538+368=906 for the small one, which satisfies the host.

The frame-by-frame regression also reproduced an interruption error with lyrics → large → small in the same frame: before the first part was drawn, the second already read the size from the hidden large clock. The small clock then started at a scale of 1.6099815, and its rectangle grew to 1091×829, beyond both visible end points (lyrics and small clock).

`NativeClockSceneTransition.capture()` keeps the original screen start while still waiting for the first pre-draw; an animation that has already been drawn still captures the current visible position. Only the path "a new transition replaces an old one" drops the old completion callback, so that the old scene does not settle synchronously before the new state is committed. Other cancel calls keep their meaning.

The existing AOD adaptation of uiState=5 was not changed, and the official size suppression was not changed by guessing. The official protocol for querying digit bounds by requested scene still differs from this module. The INTMAX root cause was confirmed by the host source, so the unproven difference was not mixed into this patch.

## Verification

The new `NativeClockJitterInstrumentation` tests frame by frame in a standalone activity and does not change the system's current clock configuration:

- The unfixed package, replaying rows 1/0, fails reliably at `bigCur=873, smallClockHeight=906`: `baseline-unlocked.log`.
- With only the row fix, the same-frame transition fails reliably at the 1.61× scale: `baseline-transition.log`.
- With both fixes, HyperOS Doodle and a representative Flyme style pass with 837 drawn frames and 76 layout callbacks: `fixed-tests.log`, marker `NATIVE_CLOCK_JITTER_OK`.
- Covered: full transitions, redirection in the same frame, redirection after 8 ms, reversal halfway, waking the small clock from state5 to state2 and interrupting it. Each reported size, finite coordinates, the transition range and the final restore are checked.

The regression log of all styles and the official instance is `all-clocks.log`. The real lyrics page and a real double tap on a black screen still have to be checked after installing and restarting SystemUI; a standalone window test does not replace this.

## 1-pixel change caused by ancestor scaling during wake

The real check after installing 0.4.32 also found that the large clock content height changes between 873 and 874 while the outer SystemUI wake scale is 0.9. The local content bounds were computed through the global matrix multiplied by the inverse of the ancestor's matrix. After floor/ceil, the floating point error added 1 pixel to the intrinsic height, just crossing the 1562 threshold recorded below.

`NativeHyperOsFace.map()` now accumulates only the local matrices, positions and parent scrolling between a digit control and the target ancestor, and maps the rectangle once at the end. Inner rotation and scaling are kept. The target ancestor and the animations outside it are not included, and neither the rounding rule nor an error tolerance was changed.

`local-geometry-unlocked.log`: a standalone real window passed 2 styles, 939 frames and 176 layout callbacks. The test covers outer scales of 0.9/0.95/1/0.99, fractional translations and repeated switching between large and small, and requires the content size to equal the baseline exactly. The earlier `local-geometry-tests.log` has frames=0 because the test window was covered by the lock screen, and was not used as evidence for or against the geometry. These results still do not replace a real check in SystemUI.

## Review of the official size policy for notifications and players

The findings below come from the local APK of the designated device. The host source root is `S=build/clock-size-jitter/stock-systemui`, and the clock plugin source root is `C=build/lyric-clock/stock/sources/com/oplus/keyguard/clock`. These decompiled files are in ignored folders. Line numbers are for local review and do not mean that all ColorOS versions use the same policy.

### Visible notifications decide the internal size first, then the remaining space decides the plugin size

The original has two consecutive decisions. The internal `ClockSize.SMALL` in the log is not the same as the plugin receiving `clockSize=0`.

| Step | Confirmed behavior | Source |
| --- | --- | --- |
| Visible content | `hasVisibleNotifications()` is `StackedNotificationEx.isAnyNotificationVisibleForClock().value` or a visible Oplus Seedling player card. It uses the visible state for the clock layout, not the total number of notifications | `S/NotificationPanelViewController.java:3266` |
| Normal layout | With visible content the internal size is SMALL, otherwise LARGE, written to the repository through `KeyguardClockInteractor.setClockSize()` | `S/NotificationPanelViewController.java:4296`, `S/KeyguardClockInteractor.java:145` |
| Split layout | Besides visible content it also considers `hasActiveMedia()`. With `mDozing && getAlwaysOn()`, active media alone does not force SMALL | `S/NotificationPanelViewController.java:4297` |
| ColorOS extension state | The VM combines the repository size, the notification extension state and the suppress flag. `newState=0` keeps the repository value, `1` forces internal LARGE, `2` forces IMMERSED | `S/OplusKeyguardClockViewModel.java:128`, `S/ClockSizeFlow.java:58` |
| Plugin size | Internal LARGE→1; IMMERSED→2; SMALL with `suppressSmallSizeDeliver=false`→0; SMALL with the flag true→1 | `S/KeyguardClockSizeChangeWrapper.java:95` |

A visible notification or player card therefore first makes the normal notification panel choose internal SMALL. ColorOS may still keep the plugin's large clock 1 and show it in the space above the notifications. Immersive extension states such as lyrics use 2 and are not the same as a normal player card.

`KeyguardStyleClockControllerImpl.onClockExpectedHeightChange()` computes in `S/KeyguardStyleClockControllerImpl.java:3383`:

```text
expectedClockHeight = screenHeight - notificationHeight - keyguardBottomPadding - clockBottomMargin
```

The core comparison of `sendExpectedClockHeight$default()` is on line 2664 of the same file: `enterSmallClock = expectedClockHeight <= bigClockMinHeight + bigClockTop`. If the internal size is not LARGE and the condition is true, suppress is set to false and the small clock 0 may be sent. If the remaining height is strictly greater than the threshold, suppress is set to true and internal SMALL also maps to plugin 1. Internal LARGE also sets suppress to true. Equality belongs to the small clock branch, and the source has no 1-pixel tolerance or hysteresis for this comparison.

This applies to the normal default lock screen branch seen on the device. Devices with low Gaussian blur capability skip some of the expected/suppress updates. A non-default lock screen, using the home size during unlock, and the immersive extension state each have their own branches, so not every scene switches by the same condition. There is also no extra rule "force 0 while any notification remains" when a double tap on a black screen returns from panoramic AOD to the lock screen: `S/KeyguardStyleClockControllerImpl.java:413` reads the current VM state again and sends the wrapper's result.

### The 1562-pixel limit here allows a steady large clock

The later real check in `acceptance.log`, 09:49:02.831 to .832, recorded a 1-pixel flip that is different from the row count error. Notifications take 1102, the screen height is 3168, the bottom reserve 424 and the space between clock and notifications 80, so `expectedClockHeight=1562`; `bigClockTop=320`.

| Reported bigMin | bigMin+top | Comparison | Result of internal SMALL for the plugin |
| ---: | ---: | --- | --- |
| 1242 | 1562 | `1562 <= 1562` | suppress=false, 0 |
| 1241 | 1561 | `1562 > 1561` | suppress=true, 1 |

The log prints `enterSmallClock=true` for the first set and false right after it for the second, with the wake ancestor at `clockScale=0.9`. What must go is the change of the intrinsic height caused by animation and coordinate conversion. It would be wrong to change the official inequality, raise bigMin or force 0 for every notification just to see a small clock in a check. If the real fixed large clock content of 873 plus 368 for widgets steadily gives 1241, there is really 1 pixel more than the official threshold, and the original allows the large clock 1. "A notification exists" alone does not prove this result wrong.

### Size callback, INTMAX and the limits of the adaptation

`C/common/callback/KeyguardStyleHostCallbackWrapper.java:156` reports the small clock's `clockHeight/clockTop`, the separate lyrics clock parameters and the large clock bundle together. The host's `S/KeyguardStyleClockCallback.java:107` updates the small height first and parses the large clock on line 111. `S/KeyguardStyleClockControllerImpl.java:2218` uses `bigCur==0 || bigMin>bigCur || bigCur<=smallHeight` to decide that there are no usable separate large clock parameters and writes `Integer.MAX_VALUE-bigClockTop`. Line 2269 sends expectedHeight again and requests a notification layout update, and the callback itself requests a new layout of clock and notifications in `S/KeyguardStyleClockCallback.java:126`.

This sentinel is a legitimate result of the protocol. `C/base/BaseClockImpl.java:692` and `C/gallery/GalleryClockImpl.java:584` explicitly pass an empty large clock bundle; the default parameter wrapper keeps it as null, and the host steadily takes the fallback above. `getClockHeightAndTop()` in `S/KeyguardStyleClockControllerImpl.java:2987` chooses the small height and top on this path. The original HyperOS `classic.horizontal`, whose large and small clocks naturally have the same height, should be allowed to use this fallback all the time. `big=small+1` must not be used to create a large clock that does not exist, and "every template must have big>small" is not a valid general assertion. The problem here was a momentary row count that made a usable large clock enter this fallback suddenly and leave it again.

Related differences between 0.4.32 as seen on the device and the original (later adaptations are in the next section):

- The official `C/digital/domain/model/logic/StyleConfigLogic.java:819` accepts the two row counts showing/origin and writes them unchanged on line 437, without a max correction. `C/digital/util/ext/StyleWidgetExKt.java:237` uses them separately for the widget space of the small and large clocks. This project used to report geometry synchronously in every `onWidgetDataRowChanged`, exposing the short combination `showing=1, origin=0`. The max in `NativeClockWidgetBridge.occupiedRows(true)` protects this project's synchronous reports and keeps the raw records.
- The official digital plugin receives expectedHeight in `C/digital/DigitalClockImpl.java:1633` and lets the model adjust the variable font and layout; the current and minimum heights of the large clock may differ. For fixed-size vendor faces, `app/java/org/aliveclean/NativeOriginalClockPlugin.java:347` honestly reported Cur and Min as the actual height of the face plus widget space, without the original's variable font compression. The host therefore decided between 0 and 1 at this fixed height, and the original's numeric threshold cannot be copied directly.
- This project's digit bounds, outer animation rectangle and intrinsic layout height have different purposes. With a scaled wake ancestor, local cropping and measuring must not change 1241 to 1242 through a round trip of screen coordinates and rounding. A later geometry fix should verify that reported values are stable during parent scaling and keep the real local height. The log proves the 1-pixel crossing, but it alone does not show that the real SystemUI problem is fixed or accepted.

In the reviewed ColorOS plugin chain, no setting "force plugin 0 when any notification exists" was found. AOSP's `lockscreen_use_double_line_clock` is watched by `S/KeyguardClockRepositoryImpl.java:63`, and `S/ClockSizePolicy.java:45` can make the selected output of `KeyguardClockInteractor` always SMALL. The ColorOS VM, however, reads the repository's dynamic size flow directly on line 128 and bypasses that output. It cannot be promised that changing this key would shrink third-party clocks in every notification scene on this phone, and this round did not change it.

## Adaptation to the available height in 0.4.33

`NativeOriginalClockPlugin` receives `onClockExpectedHeightChange` and subtracts the fixed top and the actual widget space from the bottom coordinate. `NativeAdaptiveClockFace` keeps the natural measurement of the vendor view, scales the inner picture proportionally to the remaining space, and lets the outer wrapper carry the scene transition separately. The natural min/cur end points do not follow the current visual scale, which avoids a layout feedback loop. The budget is cached during lyrics. When it changes during a transition, the current picture is captured before measuring again and the transition is redirected; a budget change of a hidden large clock does not restart other scenes.

The minimum digit line height comes from the phone's official `TextFontHeightUtil.getMinClockHeight`, with the horizontal or vertical rule chosen by whether the actual digit leaf nodes are on separate lines, instead of a fixed scale factor. If the vendor's digit line height cannot be recognized reliably, the size stays fixed. A style that is already below the official minimum is not shrunk further. This scales the original picture proportionally, so date and decorations change with it; it does not copy the official per-element layout with variable fonts. Widgets are not scaled, and materials stay bound to the original vendor face.

Verification record:

- `adaptive-all-clocks-final.log`: after completing the single-baseline font metrics of the original TimeView, 63 styles and three official outer hosts pass the comparison. 43 styles have a measurable scaling range on this phone and 20 keep a fixed size. For each, an intermediate budget, the return to the original size, stable natural end points and the lyrics/AOD scenes are checked. Hours and minutes of TimeView are separate controls; digits 0 to 9 are measured with a copy of the original paint, and the combined height of two lines is not used as the digit line height.
- `retarget-tests.log`: representative styles of three vendors pass 2007 frames and 414 layout callbacks, including a redirection from shrinking to unlimited space and to shrinking again during an animation.
- `clipping-effects-v3.log`: three styles, 15 hardware transitions and 402 frames checked for clipping pass in the official outer container, also verifying actual pixels of the glass material and coloring. This is a test of the official container in a standalone process and still does not replace a real SystemUI check.
- The hardware probe found that the phone's official color controller has a new fold parameter. `NativeClockMaterialBootstrap` prefers the new signature with the official default false and keeps the old one for older versions. It falls back only if the method does not exist; exceptions from the call are not swallowed.

## Pixel comparison of the clipped bottom edge in the test animation

The user saw that the bottom of the digits was sometimes cut off in a straight line in the standalone test. `NativeClockPixelClippingInstrumentation` holds the 2nd and 5th visible frame of the real spring and takes PixelCopy on black, white and black backgrounds. It uses a mask of the original digit leaf nodes to find completely missing inner pixels, and confirms that the geometry and repeated captures on black are stable. No container clipping flag was changed to make the test pass.

`pixel-clipping.log` has 10 groups. Each of two hosts is tested with the natural large clock end point, two frames of large→small and two frames of large→lyrics. In the old direct wrap_content host, all four intermediate pictures have missing pixels, and the lower edge matches the bounds of `root` after shrinking from the large clock to the target content. In the host of the official package, all five groups have 0 missing and 0 unstable pixels.

| Fixed pose | Missing pixels, old direct host | Missing pixels, official host |
| --- | ---: | ---: |
| Large→small, frame 2 | 49053 | 0 |
| Large→small, frame 5 | 27750 | 0 |
| Large→lyrics, frame 2 | 117983 | 0 |
| Large→lyrics, frame 5 | 67250 | 0 |

The evidence is in the ignored folder `build/clock-size-jitter/pixel-evidence`: actual screenshots, masks, images of missing pixels, CSV per line and the full clipping chain. This probe returned FAILED because it correctly detected the old direct path used for comparison, so the round must not be described as fully passed. The normal jitter test window now uses the same full-screen root as the official `KeyguardClockPluginContainer`, and clockContainer still takes the height of its real content. A passed hardware comparison in the official container does not mean that every real SystemUI scene has been checked.

Regression with the full-screen test window, `fullscreen-jitter.log`: three styles, 1996 frames and 414 layout callbacks pass, and the full trace has no `GEOMETRY_CLIP_RISK`. The old direct fixture is kept in the pixel comparison to reproduce the original test condition.

## Install record

The full build of 0.4.33-preview (versionCode 49) and `verify_release.py` passed. It was installed over the old version only on `3B1F4UE5MS13HQRR`. The device's base.apk and the local APK have the same SHA256: `1c091365c2be088cb20e47c23dd83281189ecba56b50be2c4644130cbbfaa9b6`. SystemUI was restarted as permitted by the user for this task, old PID 32625, new PID 5351. `acceptance-0.4.33.log` is a log limited to 120 seconds, and the capture has ended. Nothing was uploaded to GitHub or released.

On the phone the user first confirmed "no more jitter" and "the clock on the lock screen lyrics page is OK", then clearly accepted it: "just keep it like this... this version is completely fine now". The fix is accepted, and no extra policy "always shrink a little with notifications" is added. With notifications taking 1102, the usable bottom edge was 1562 and the bottom of the large clock with widgets 1561, so keeping the original size follows the protocol. When the space gets tighter, the continuous adaptation that is already in place is used.

Final review: the 0.9 in the official `ClockScalePanelMap` comes from the panel expansion ratio, and the 0.9 in `OplusPanelKeyguardAnimControllerImpl` from the panoramic AOD animation. This scale applies to this project's root, and nothing in the project was found to reset it. It must not be described as "any notification shrinks to 0.9". The later research only added decompiled evidence in ignored folders and did not change the accepted production source.
