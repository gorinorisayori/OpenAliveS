# Stutter when a music lock screen enters panoramic AOD (2026-10-15)

A load reduction that still needs device verification is in place: when the official full-screen opaque music background fully covers the live wallpaper, only the wallpaper rendering underneath is paused. It resumes when the background starts to fade, on unlock, or when the cover is no longer certain. This is not proven to remove the native display commit block, so the stutter must not be called fixed. The production clock code, the accepted 0.4.33 scaling, and the lyrics and layout behavior are unchanged. The wallpapers added in 0.4.34 are not evidence that this problem is solved.

Confirmed: this reproduction contains a clear render queue wait and one native DRM display commit block of about 75 ms. Java measuring, layout and draw recording of the clock take very little time; no repeated layout and no custom clock spring was found in this transition. Not confirmed: whether the DRM block is triggered by a GPU input fence, the display driver/panel, or a refresh rate or brightness switch. There is also no comparison with the native clock under the same conditions, so this does not prove that the module is completely unrelated.

## Material and scope

- `build/music-aod-20261015/reproduction-logcat.txt`: full reproduction log.
- In the same folder: `reproduction-gfxinfo.txt`, `reproduction.perfetto-trace`, `trace-summary.json`.
- In the same folder, `clock-render-chain.json`: key SQL and results of this report; `clock-perf-evidence.json` holds earlier queries.
- Official SystemUI APK: `build/black-wake/SystemUI.apk`. Only `PlatformBlurManagerImpl.java`, `OplusPanoramicAodCoreStartable.java` and `OplusKgdImmersiveController.java` were decompiled and read this time, with output in the reproduction folder.
- Official clock source: `build/lyric-clock/stock/sources/com/oplus/keyguard/clock/`.

The analysis window uses the Perfetto `ts` range `12879418000000..12880250000000`, about `12:52:10.148..10.980` in the device log. All durations are wall time, and a slice may include waiting. Parent and child slices must not be added up as separate CPU cost.

## Log timeline

| Device time | Event |
| --- | --- |
| 12:52:10.148 | The power key starts the sleep flow. |
| 10.164 | `SmoothTransitionController` KEYGUARD → PANORAMIC_AOD; the black music layer goes from 0 to 0.5; `OplusPanoramicAodCoreStartable.isPanoramicAod=true`. |
| 10.167 | The outer plugin receives `uiState=5, clockSize=2`, still the immersive music clock. |
| 10.177 | The native `PanoramicScreenAnim` starts, duration=720 ms. |
| 10.181 | The clock state size is still size=2; natural big=873, top=320, expected=1452, widgets=0. |
| 10.182 | The official `OplusKgdImmersiveController` attaches the music background surface again because the wallpaper surface/matrix changed. This log alone does not prove a new window or a new layout. |
| 10.201–10.205 | Dreaming starts; a native request keeps the screen ON for 3000 ms; the panoramic AOD brightness ramp starts, and the brightness policy moves from automatic to Doze. |
| about 10.214–10.289 | `DRMAtomicReq::Commit::` on the HAL commit thread lasts 75.432 ms. |
| 10.237–10.239 | `setAodIsInShow=true`, AOD time refresh, repeated state=5/size=2. The module drops repeated equal states and sizes. |
| 10.267 | The official `onFinishedGoingToSleep` clearly records `shouldUpdateUi=true`, allowing panoramic AOD UI updates. |
| 10.631 | The official code reports the end of the panoramic AOD progress animation. |
| 10.904 | The native panel transition ends, clockScale=0.9. |
| from 12:52:13.201 | The screen enters DOZE. |
| 12:52:18.213–18.215 | The official Seedling sets `shouldUpdateUi=false`; the AOD repository emits `(isPanoramicAod=true, shouldUpdateUi=false)`; the platform calls `pauseBlur`, and `com.oplus.blur` confirms that sampling of NotificationShade is paused. |

The actual sleep animation window has no `onStyleWidgetsMorphologyChanged`, no `onClockExpectedHeightChange`, and no flood of ShaderCache, GC or Choreographer skipped logs. ShaderCache logs from other periods cannot explain this reproduction.

## Wait chain proven by Perfetto

SystemUI PID=5351, main thread tid=5351, RenderThread tid=5707; SurfaceFlinger PID/tid=5857; display HAL PID=5596; blur service PID=8866 (the log confirms `com.oplus.blur`), Capture tid=9164.

| Slice ID / start ts | Work | Duration |
| --- | --- | --- |
| 50284 / 12879476985044 | SystemUI `Choreographer#doFrame` | 27.747 ms, of which `postAndWait` is 21.490 ms |
| 50492 / 12879480184992 | RenderThread `DrawFrames` | 23.851 ms, of which `queueBuffer` is 21.960 ms |
| 51198 / 12879483970878 | HAL commit thread 6022 `DRMAtomicReq::Commit::` | 75.432 ms; the thread sleeps for 75.192 ms of it |
| 52264 / 12879499786867 | SF `HwcPresentOrValidateDisplay 0` | 60.679 ms |
| 52266 → 52267 | Synchronous Binder call SF → HAL main thread 5596 | 60.583 ms; the HAL main thread sleeps for 59.485 ms |
| 52460 → 52462 | `com.oplus.blur` Capture → SF binder thread 6193 | 57.308 ms |
| 52463 / 12879505359263 | `captureLayers` inside this Binder call | 55.864 ms; the SF binder thread sleeps for 55.583 ms |
| 54907 / 12879561003430 | The same request really enters `captureScreenshot` | 0.211 ms |

The order of wakeups supports this chain further: commit thread 6022 wakes the HAL main thread 5596; 5596 returns and wakes the SF main thread; the SF main thread wakes the capture binder thread 6193. The DRM and HWC blocks already exist when the capture request starts. "One capture takes about 56 ms" therefore mainly shows that it waits for the composition thread. It must not be read as 56 ms of capture or GPU work, and it does not show that the capture caused the 75 ms display block.

This window has 43 `captureLayers` calls, which do add composition load. The SystemUI RenderThread also recorded two native `GradientBlur radius(69.782005x69.782005)`, sized 1440×744 and 1440×1384, 20 times each. These CPU slices are short and do not show the real GPU time. The longest GPU completion wait is 36.743 ms. FrameTimeline shows NotificationShade Buffer Stuffing and SurfaceFlinger Stuffing, which matches queue waiting.

This trace has `gpu_slice` = 0 and no DRM/SDE/DSI/GPU/fence kernel events, so there is not enough evidence to separate an input GPU fence from a display driver wait. The 75 ms native commit block is a proven part of the stutter; its trigger is still unknown.

A further check found that, in the same part, wallpaper PID4248 has `eglSwapBuffers` of 81.054 ms, `queueBuffer` of 80.563 ms, and a wait of 87.541 ms for GPU completion1608. SF waits 82.339 ms for presentFence343. All end close to the completion of the DRM commit above. This supports a fence/commit stall across producers; the wall time of the wallpaper's GPU completion must not be taken directly as shader time.

## Implemented: less work while the wallpaper is covered

The music host of the official `OplusKgdImmersiveController` is a full-screen FrameLayout with a black background, attached to the wallpaper through a full-screen SurfaceControlViewHost. While it is stable and fully opaque, frames submitted by the live wallpaper underneath are avoidable work. In the .832 s window of the original trace the wallpaper has 78 GPU completions, so it kept rendering.

The new `ColorOsImmersiveBackdrop` only observes the official state and informs the wallpaper through a separate message on the existing authenticated Binder. All of these must hold: a wallpaper of this module is selected, currentImmersiveType=2, MUSIC_VIEW, state=4 (ENTERED), KEYGUARD/PANORAMIC_AOD with a visible keyguard, the host is attached and visible, the background is OPAQUE, width and height equal the display size, the host and parent surfaces are valid, both layers have an alpha of exactly 1, and there is no pipeline crossfade. Any reflection failure resumes rendering and stops this optimization.

The cover is lifted first when a fade starts, the music surface is released, or a pipeline crossfade, rotation or unlock happens. It is checked again after the host's layout or attachment changes. The receiver lifts the cover when SystemUI disconnects or the owner is replaced, and a reconnect replays the current state. A normal lock screen has no valid MUSIC_VIEW/currentType2/state4 and is never paused. The cover state is sent only through the authenticated Binder, after removing duplicates. System blur is not started or stopped, and the wallpaper surface is neither removed nor hidden, because that would also hide the official music surface attached to it.

`ImmersiveBackdropPolicyTest` covers leaving, not entered, non-music, non-lock-screen, failed opacity/size/validity, and fading alpha/NaN. `tools/check_layout.py` passes in full, and the new hook, bridge and SceneChannel passed a standalone Android javac. A device still has to confirm that the log shows `Native music backdrop covered=true/false`, that AliveGL stops submitting while covered, and that it resumes on fade, unlock, rotation and disconnect. Device results should be added from an actual capture.

## Why changing the clock state or disabling blur is not recommended now

On main thread 5351 in the analysis window, `NativeOfficialClockFaces` records drawing only once, for 0.062 ms. There are 9 `measure` calls, at most 1.983 ms; 7 `layout` calls, at most 1.265 ms; and 98 `Record View#draw()` calls in total, at most 1.813 ms. This does not support "the clock is rebuilt or laid out every frame and causes the stutter". A `measure()` call may also hit Android's cache, so the real cost cannot be derived from the number of calls in the source.

`NativeOriginalClockPlugin` drops repeated states, and KEYGUARD→PANORAMIC_AOD with size=2 keeps the same immersed view. `NativeClockSceneTransition.start()` finishes at once when `previous==incoming`, so no module clock spring was created here. The log shows `coloringType=2`, for which the module turns off its own material in this immersive scene.

`NativeOfficialClockFaces` does initialize its private official instance with uiState=2/size=2 and does not forward uiState=5 when the outer state changes. However, the official `digital/domain/state/SceneKt.resolveScene()` returns `KEYGUARD_IMMERSED` for both `(2,2)` and `(5,2)`; `StateUtil.isKeyguardUiLayout()` accepts 2 and 5; and the music immersive mask branch of `DigitalClockColorCoordinator` returns WHITE for both. It is therefore not a missed switch from a normal lock scene to another AOD view. Forwarding state and wakefulness could be a separate correctness topic, but there is no evidence that it would remove the render wait, and it would touch the accepted lyrics and geometry behavior. It must not be presented as a proven performance fix.

The gate in the official `PlatformBlurManagerImpl.updatePlatformBlurState()` is:

- `isPanoramicAod && shouldUpdateUi`: blur updates are allowed.
- `isPanoramicAod && !shouldUpdateUi`: pause is called (volume blur has its own native protection).
- Its AOD callback only recomputes this gate; the end of the 720 ms panel animation is not a pause condition.

`OplusPanoramicAodCoreStartable` passes `shouldUpdateUi` from the official notification plugin to the platform blur service. The full log shows that the pause at 18.215 follows this protocol; it is not "the animation ended but we failed to call pause". This project has no hook on `PlatformBlurManagerImpl`, `OplusPanoramicAodCoreStartable`, `pauseWindowBlur` or `resumeWindowBlur`, and the new `OplusKgdImmersiveController` hook only observes the cover condition. The panoramic background mask, wallpaper fade and screen window adaptation in `ColorOsBridge` do not rewrite `shouldUpdateUi` in that repository either. These facts rule out a direct interception of pause. They still do not rule out that other wallpaper or composition settings add render load indirectly.

The official music background itself uses a full-screen `SurfaceControlViewHost` attached to the wallpaper surface and attaches again when the wallpaper surface, scale or offset changes. It is a different render object from the private official clock instance. The identity of the anonymous layer `#9120` is not reliably confirmed and must not be equated with the clock or a third-party plugin.

## Next steps that can be verified

With the cover optimization in place, the main task responsible for the device should run comparisons under the same conditions:

1. With the same wallpaper, music, lyrics, color, brightness, refresh rate and notification list, switch only between the official native clock and this module's clock, at least 3 times each. Align the start of the power key and panel animation, and compare the maximum and distribution of DRM commits, the SF HWC wait, SystemUI queueBuffer and the share of slow frames. Keep the full log and trace.
2. With the same module clock, turn the immersive music scene on and off, then compare a static wallpaper with the current live wallpaper. This separates the load of the official music background and blur, the live wallpaper and the private clock instance, instead of turning off all system blur at once.
3. If only the module clock reproduces it, add temporary read-only counters or traces: `onClockStateChanged`, `setWallpaperBitmap`, geometry callbacks and `requestLayout` of the official instance, and `isPanoramicAod/shouldUpdateUi` of the native repository. Design a minimal code fix only after seeing abnormal updates or a different gate.
4. If the official native clock also shows long DRM commits, capture GPU render stages, fences and available DRM/SDE kernel events, and check brightness/VRR switches and input fence waits. The existing trace is not enough for a driver-level fix.

The capture template is `build/music-aod-20261015/perfetto-music-aod.pbtxt`, 12 s/64 MB, with main thread and render atrace, FrameTimeline, GPU render stages and candidate fence/DRM/SDE events. Read `/sys/kernel/tracing/available_events` on the device first (or `/sys/kernel/debug/tracing/available_events` if needed) and adjust the template to the real event names. Events that do not exist and GPU data sources that are not provided must not be counted as captured. After the capture starts, keep about 2 s of a steady music lock screen, then press the power key and wait until AOD is stable. Save the full logcat and the wallpaper and clock configuration each time. Compare before and after the optimization with the same clock, then with the official clock.

A hard pause of system blur at the start of the AOD transition or after 720 ms is not recommended. It would bypass the official `shouldUpdateUi` protocol and could freeze notifications, lyrics, the music background or wallpaper effects that are still updating. Its effect can be tested in a clearly temporary experiment, but it must not be released as a fix without comparison evidence.

## SQL for review

Open the trace above with `from perfetto.trace_processor import TraceProcessor`. `clock-render-chain.json` holds the full queries and raw results. The shortest entry points for a review are:

```sql
-- Levels of commit, Binder and capture, without counting parents and children twice.
SELECT s.id,s.ts,s.dur/1e6 AS ms,s.name,t.tid,p.pid,s.parent_id
FROM slice s
JOIN thread_track tt ON tt.id=s.track_id
JOIN thread t USING(utid)
LEFT JOIN process p USING(upid)
WHERE s.id IN (51198,52264,52266,52267,52460,52462,52463,52464,54907)
ORDER BY s.ts;

-- Matching synchronous Binder calls.
SELECT * FROM flow WHERE slice_out IN (52266,52460);

-- Sleep/run states and who woke the thread; waker_utid is on the state after the wakeup.
SELECT s.ts,s.dur/1e6 AS ms,s.state,t.tid,w.tid AS waker_tid
FROM thread_state s
JOIN thread t USING(utid)
LEFT JOIN thread w ON w.utid=s.waker_utid
WHERE t.tid IN (6022,5596,5857,6193)
  AND s.ts BETWEEN 12879483000000 AND 12879562000000
ORDER BY s.ts;

-- Measure/layout/official clock recording on the main thread.
SELECT s.name,COUNT(*) AS n,MAX(s.dur)/1e6 AS max_ms
FROM slice s
JOIN thread_track tt ON tt.id=s.track_id
JOIN thread t USING(utid)
WHERE t.tid=5351
  AND s.ts BETWEEN 12879418000000 AND 12880250000000
  AND (s.name IN ('measure','layout','Record View#draw()')
       OR s.name LIKE 'org.aliveclean.NativeOfficialClockFaces%')
GROUP BY s.name;
```

Time conversion uses the clock snapshot of this trace: `REALTIME(ns) = ts + (1792039893936944074 - 12843206995579)`. The log shows the device's local time zone, UTC+8.
