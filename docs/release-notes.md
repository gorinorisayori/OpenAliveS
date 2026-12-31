1.0: the first full version of the unofficial English fork for Samsung phones.

- **In English**, with every feature and bundled wallpaper of the original.
- **Works without root or LSPosed.** The owner of a Galaxy A36 with One UI 9 confirmed that the last test build, 0.4.44-samsung.9, works. 1.0 is the same app apart from the version number and one log message.
- **AOD, lock screen and home screen** can each have their own photo and effect, with the photo, Vivo and Meizu wallpapers.
- **Position** moves and zooms the wallpaper for the home screen, with adjustable speed, smoothness and bounce.
- **Your own colors** for the orb and bubble wallpapers.
- **Update check** on the main page.

Good to know:

- Uninstall the original OpenAlive and any test build first. That deletes their settings and imported photos.
- Samsung's own always-on display stays in charge, so the AOD look may only show briefly when the screen wakes up.
- The Xiaomi super wallpapers have no separate photos and no home position.
- Lenticular and flash card with separate photos were not tested separately.
- This version is signed with a one-time key. If there is ever a newer one, 1.0 has to be uninstalled first.

0.4.44-samsung.9: the photo and position buttons are where you look for them.

- The AOD tab of every photo, Vivo and Meizu wallpaper has an **AOD photo** button next to the animations. The one for the home screen is now called **Home photo**. With a separate photo, the same button offers **Same as lock screen**.
- **Position** is on all three tabs, no longer only under **Launcher**. It still moves the home screen only.
- The Vivo editor says below the preview which photo the chosen screen shows.
- The **AOD**, **Lock** and **Home** pictures on the main page open the Vivo editor if a Vivo wallpaper is applied. Before, they always opened the photo editor, where the Vivo choices are missing.

0.4.44-samsung.8: photos of their own for the Vivo and Meizu live wallpapers.

- **Vivo** (liquid, lenticular, flash card): choose **AOD photo** in the AOD tab and **Home photo** in the Launcher tab. The effect keeps running on each photo, and the photos fade into each other. Every photo has its own zoom and position. With liquid and flash card, the effect covers all of a separate photo, because subject and custom areas belong to the shared one. With lenticular, a separate photo replaces the cover; the other two pictures stay. A tilt video cannot have separate photos.
- **Meizu live wallpapers**: AOD, lock screen and home screen can each show a photo instead of the live wallpaper, which stays on the others. Choose it with the photo or wallpaper button of each tab. AOD animations, lock textures and launcher effects work on these photos too.
- Only liquid was tested on the emulator. Lenticular, flash card and the Meizu live wallpapers were not. Super wallpapers from Xiaomi are unchanged.

0.4.44-samsung.7: a photo of its own for AOD, lock screen and home screen.

- In the photo editor, **AOD** > **Style** now has **AOD photo**, for a photo that only AOD shows, and **Same as lock**. The home screen already had its own photo under **Launcher**. So all three can be different, or share the lock screen's photo. When waking, the AOD photo fades to the lock screen's while the animation opens.
- Leave Light, which already has a separate framed photo, now also allows different photos for lock and home. If you had chosen a home photo with another AOD style, it now appears with Leave Light too; tap **Follow Lockscreen** under **Launcher** to go back to the lock screen's photo.
- Editors that stay open in the background no longer load every change at the same time, which could end the app for lack of memory.
- Nothing changes until you choose a separate photo.
- The owner of the Galaxy A36 confirmed that fingerprint unlock, liquid on the lock screen and the custom colors of samsung.6 work.

0.4.44-samsung.6: all three tabs and own colors for the Meizu live wallpapers.

- The Meizu live wallpapers now have their own choices under **AOD**, **Lock screen** and **Launcher**: AOD animation, lock screen texture and launcher effect, with **Position** next to it. The wallpaper keeps moving underneath. With nothing chosen they look as before.
- **Colors** also works on the original orb and bubble wallpapers, such as Nebula Green. Each keeps its own layout; **Use my own colors** switches back to the original colors.
- Without ColorOS, the wallpaper keeps comparing its scene with the lock screen until the home screen is reached. On a Galaxy A36 it sometimes stayed on the lock scene after a fingerprint unlock, until an app was opened and closed. The six Xiaomi wallpapers got the same check. This was not reproduced on the emulator; the phone has to confirm it.
- If a wallpaper cannot start, for example because unpacking the Vivo engine takes too long, it is tried again twice. Before, it stayed black.

0.4.44-samsung.5: mixed Vivo wallpapers and a home screen position.

- The Vivo wallpapers (liquid, lenticular, flash card) now have **AOD**, **Lock screen** and **Launcher** in their editor, like the photo wallpapers. Each has its own choice: AOD animation, lock screen texture and launcher effect. The Vivo motion keeps running underneath. With nothing chosen they look as before.
- **Position** under Launcher in the Vivo and photo editors, and **Home screen position** in the animation settings of live wallpapers: zoom and move the wallpaper for the home screen only, and set speed, smoothness and bounce of the movement from the lock screen. Choosing another wallpaper starts centered again. Super wallpapers from Xiaomi have their own camera path and are not affected.

0.4.44-samsung.4: own app ID. **Not yet confirmed on a phone.**

- The app ID is now `org.openalives` instead of `org.aliveclean`, so hooks of the original LSPosed module that are still loaded no longer affect this fork. Version samsung.3 applied on a Galaxy A36 after the module was off and the phone had been restarted.
- It installs next to older versions as a separate app. Uninstall the old one; settings and imported photos do not carry over.

0.4.44-samsung.3: update check.

- The home page looks for a newer build of this fork at most every 12 hours, and when you tap **Check for updates**. A build signed with the same key can be downloaded and installed from the app; Android still asks you to confirm. For a build with another key, the app explains that the old one has to be uninstalled first and opens the release page.
- The app now needs internet access and the permission to install apps. Its only connection is to `api.github.com`; the network configuration gives the bundled vendor renderers no trusted certificates for other hosts. Downloads run in the system's download service, and the SHA-256 is compared before installing.

0.4.44-samsung.2: custom colors and a more patient apply check. **Applying is not yet confirmed on a phone.**

- New live wallpapers **Custom Bubbles** and **Custom Orb**: tap **Colors** in the editor to choose the main and background colors from presets, sliders or a color code. The preview follows while you choose. They use the layout and motion of Ramune Soda and Nebula Green; all original wallpapers are unchanged.
- On a Galaxy A36, 0.4.44-samsung.1 reported "Not applied" after a screen was chosen in the system preview. The editor now keeps checking for some seconds, also when the system returns early or goes to the home screen. If the app already is the wallpaper but no change is reported, it offers to use your edits. Otherwise it shows details that can be copied into a report.

0.4.44-samsung.1: first build of the unofficial English and Samsung fork. **Not yet confirmed on a phone.**

- The app, wallpaper names, tools and documentation are in English. All wallpapers and features of the original are kept.
- Samsung and other phones without ColorOS: wallpapers no longer declare ambient support, which made Android refuse them for normally installed apps. They are applied through the system live wallpaper preview, without root or LSPosed. AOD look, lock and home follow public Android events.
- LSPosed is optional on Samsung and only gives earlier transition hints. If a hook target is missing, it is skipped and the normal path is used. The phone's own always-on display stays in charge.
- ColorOS behavior is meant to stay the same, but this fork has not been tested on ColorOS either.
- This build is signed with a different key than the original. Uninstall any existing OpenAlive first; this deletes its settings and imported photos.

Test steps and open questions are in docs/samsung.md. The original project is [Maga-King/OpenAlive](https://github.com/Maga-King/OpenAlive); the notes below are the original author's, translated.

0.4.43-preview: automatic matching of the numbered listener class for the ColorOS panoramic remote animation (compatible with ColorOS 17.0.1 and later).

- Fixed the AOD transition from apps on versions such as ColorOS `17.0.1.202`, where a new anonymous closure moved the listener class of `PanoramicAodAppearAnimRunner$playPanoramicRemoteAnimation` from `$3` to `$4`. The target class is now found at startup by its interface and captured fields, which covers the old `$3`, the new `$4`, later numbers and the `ExternalSyntheticLambda` form.
- Also supports the `APPEAR_ONE_SHOT_PACKAGE_PREFIX_LIST` rule of the new `isNeedOneShotAnim`; older systems without the field ignore it.

0.4.42-preview: fixed the missing AOD transition from apps on newer ColorOS and adapted AOD for all states.

- Fixed the skipped fade-out of the foreground app window when entering AOD outside the home screen. On versions such as ColorOS 17.0.0.105, `dex2oat` background optimization inlines `ValueAnimator.addUpdateListener` into `playPanoramicRemoteAnimation`. The old `ValueAnimator.addUpdateListener` path and method signatures remain as a fallback.
- Fixed the single-frame skip of `isNeedOneShotAnim` after an occluded lock screen is raised to panoramic AOD, the flicker of the translucent black layer that newer versions preset in special scenes, the unlock state reset after sleeping to a black screen without AOD, and compatibility with old and new parameters of the lock clock's `ColorController.setScreenShotEx`.
- Timelines now pause and poses settle consistently for Flyme photo/Leave Light, Cosmic, bubble and 3D wallpapers, Vivo wallpapers and Xiaomi super wallpapers when AOD is entered while hidden behind an app, or after unlocking directly into an app. The animation no longer runs out before the wallpaper is visible or jumps from an old pose.

0.4.41-preview: AOD clock and battery display of the Xiaomi super wallpapers, and Snow Mountain stability.

- The six Xiaomi super wallpapers (Moon, Snow Mountain, Geometry, Saturn's rings, Earth, Mars) share the original battery icon and percentage, on the real AOD and in the home page preview. The level updates through system broadcasts and the listener is released on exit, without polling, wake locks or permanent debug logs.
- Keeps Xiaomi's original digit font; the date and other small text use the bundled MiSans. On the ColorOS default display, sizes are corrected from the official density source instead of guessing a scale from the maximum supported resolution.
- In a normal app, the battery mask is completed with the original APK's public path parser, using the original scale values for charging and level fill. 14 combinations of level and charging match the original icon pixel by pixel.
- Fixed a crash when applying Snow Mountain or switching windows, caused by releasing the last reference of the old surface on a Filament render thread that is not attached to the JVM. The reference is now released on the calling Java thread after the original render queue finishes.
- Rendering of the six clocks, release of the battery listener and fonts were verified on the main device, and the user confirmed the display. A check of past battery use found no evidence of a permanent OpenAlive wake lock; records of mixed use cannot replace a long comparison. Other models and live resolution switching still need real verification.

0.4.38-preview: fixes for ColorOS fingerprint unlock and wallpaper transitions.

- When unlocking by fingerprint from AOD or a fully black screen, the system's immediate UI state update is kept and the window transition is committed after wake. This fixes an empty animation target and a flash of the large clock on unlock.
- The non-panoramic fingerprint branch on a fully black screen uses the existing 600 ms app transition, so the system does not hide the wallpaper early and affect this unlock and the next AOD animation.
- The small clock is not shown while touching the fingerprint sensor on a fully black screen. A normally visible AOD keeps its clock, and it returns after a failed, abandoned or timed-out scan. Clock size and notification layout keep the existing policy.
- Added checks for the unlock queue, the scope of the authentication animation and clock restoration. Statistics are only available through a manual dumpsys, without permanent debug logs. The Actions summary and releases include MD5 and SHA-256 files.
- Known: a short pause when the screen enters low power is not solved. A black wait on retry after one failed fingerprint could not be reproduced again and its root cause is not confirmed.

0.4.35-preview: sensitivity and AOD sensing for the 3D wallpapers.

- 3D Wallpaper V4/V5/V6 gained a sensitivity slider from -50 to +50 with reset; 0 keeps the original response. It updates the current renderer directly, and preview, apply and reopening keep the setting.
- New switch "Keep animating on AOD", on by default. A visible AOD keeps sensing; sensors and drawing stop when the screen is fully black or the wallpaper is not visible.
- Drawing and sensors pause while the official music background fully covers the wallpaper, and the original surface returns on exit. Fixed reflection of a default method in a ColorOS interface. The user tested the lyrics page into AOD again on the main device and confirmed that it is clearly smoother; there is no measured comparison of the display wait for the same operation yet.

0.4.34-preview: six more Flyme 9 video and 3D live wallpapers.

- The Wave, Deep Diving and The Ripple use the original videos, loop bounds, shaders and dark handling. They support the continuous playback switch; with it off, they slow down and stop with the original timing. The decoder is released when hidden and playback continues on resume. The first frame uses the official thumbnail, so there is no black screen while decoding starts.
- 3D Wallpaper V4, V5 and V6 use the original main image, depth map and two-stage parallax shader, with gyroscope, unlock scaling and "keep lock screen look on home". Sensors stop when hidden and on AOD. The private stationary sensor is replaced by detection with the standard gyroscope.
- The list, preview, applied settings and reopening support all six. Each type shows only the animation settings that apply to it.

0.4.33-preview: support for the ColorOS notification height protocol and stable clock geometry on wake.

- Normal large clocks receive the available height from the system. Styles with a recognizable digit line height scale the chosen picture to the space, with the minimum digit height taken from the phone's official plugin. Natural and minimum size are reported separately, the original size returns when there is space, and the system still decides when to use the small clock. Templates with unknown geometry keep a fixed size.
- Large clock adaptation and scene transitions are separate layers. The latest available height is cached during lyrics, and if the space changes during a transition, the target updates from the current visible position. Date and decorations scale with the vendor picture; widgets are not scaled.
- Fixed a 1-pixel change in content measurement caused by the outer wake scaling, which could just cross the system's threshold between large and small clock.

0.4.32-preview: fixed the notification clock switching size repeatedly after leaving lyrics.

- When system widgets return from the lyrics page, the current row count may arrive before the original row count. The large clock now keeps at least the space of the visible widget rows, so the system no longer treats the contradictory sizes as invalid and briefly forces the clock small before enlarging it again. The system still chooses the clock size from the space that players and notifications really take.
- When the clock size changes several times in one frame, the transition continues from the animation start of the last picture actually shown, instead of reading the size of a large clock that was never displayed and enlarging suddenly. An animation replaced by a new transition no longer sends its completion callback early.

0.4.31-preview: dedicated clock layout for lock screen lyrics and immersive music.

- All integrated Meizu, Xiaomi and Vivo clocks use the phone's official ColorOS lyrics clock in immersive music scenes, with the original date, weekday and digit views, fonts, layout and blur. A separate lyrics height and top position is reported to the system, and hidden widgets do not keep their space.
- Leaving the lyrics page restores the chosen style, with the existing scene transition and the existing logic for hiding on unlock, AOD and notification clocks. Date and time follow system time events, the time zone and the 12/24-hour setting.

0.4.30-preview: liquid sensitivity and portrait pages.

- Liquid gained the same sensitivity slider from -50 to +50 as lenticular and flash card; 0 is Vivo's default, with reset. All four liquid effects adjust the motion input after gravity is removed and keep the original gravity filter, touch response and screen-on animation. Changes do not rebuild the wallpaper.
- All 16 activities of the app are locked to portrait.

0.4.29-preview: AOD animation switch for Vivo and a more complete picker fallback.

- Liquid, lenticular and flash card show "Keep animating on AOD" below "Scale wallpaper between AOD and wake", on by default and also for old configurations. Turning it off pauses only the AOD animation; lock and home keep running. Rendering and sensors still pause on a fully black screen.
- The preferred system preview call is unchanged. Only if it fails to start, the app tries a system preview that explicitly supports the interface. All later entries keep the wallpaper component parameter. If a normal wallpaper app ignores it, the app asks you to choose by hand. On return, the actually applied component is still checked; opening an app's home page does not count as success.

0.4.28-preview: fixed Xiaomi Earth failing to load on a cold start on high-resolution devices.

- The original Earth engine requests a fixed render size when the screen is taller than 2400 px. If the system wallpaper window refuses, the system layout size is used, and the real window size is still passed to the engine.
- A failed initialization removes the temporary window callback, so later retries leave none behind. A manual dumpsys shows Earth's native render state, without polling logs.

0.4.27-preview: fixed the Vivo motion area not opening after changing the image, and improved two-finger cropping.

- Image and video lists use the same configuration serialization, so newly imported liquid or flash card media are not mistaken for an outdated edit.
- Continuous two-finger gestures are merged into the latest crop. The liquid mask mesh updates after you lift your fingers, and saving a crop no longer rebuilds the whole scene. A normal one-finger touch does not trigger a new crop.

0.4.26-preview: three independent lenticular media positions and two status checks.

- "Cover image/video", "Lenticular image/video 1" and "Lenticular image/video 2" can mix images and looping videos freely, each with its own crop and rotation. Swapping positions keeps the edits of each item. Choosing several images fills up to three positions in the returned order, and the tilt-controlled video keeps its own entry.
- The home page shows LSPosed active/inactive and root granted/not granted separately, each with a green or red dot.
- Fixed Chinese characters turning into question marks in the bottom buttons and image dialogs of liquid and flash card, caused by writing through a PowerShell pipe in this round.

0.4.25-preview: home screen settings, Vivo media editing, Flyme 9 wallpapers and activation status.

- The button at the top right of the home page uses Xiaomi's new official logo and opens the home screen settings of the super wallpapers. Amplitude and responsiveness range from -100 to +100, with 0 as the original default, and sync to all Xiaomi service processes at once.
- The cover of Vivo lenticular can be an image or a video; the content can be images, a tilt-controlled video or a looping video. Changing the cover does not change the content mode. The atlas keeps at most the cover and two more items.
- Liquid and flash card gained a smear editor with erase, undo, brush size and save. The phone finds the subject, creates an inverted background mask, and supports a selection box and manual edge editing. Recognition is fully offline.
- Added Garden Blue, Merlot, Golden Apricot and Green Grape, and restored the natural splines, animated colors, dark mode and landscape crop of the three original gradients Desert, Aurora and Distant Sea.
- The real state of root and the LSPosed module is shown above the three home page previews. The dot is green only if both are active; otherwise it is red with the matching text.

The Wave, Deep Diving, The Ripple and Stereo V4/V5/V6, not yet integrated in 0.4.25, were added in 0.4.34. For the implementation and verification of the features above, see `docs/flyme9-gradient-20261014.md`, `docs/vivo-editors-20261014.md` and `docs/home-activation-desktop-20261014.md`.

The earlier 0.4.24-preview fixed applying wallpapers, transitions of the Meizu live wallpapers, and Vivo lenticular media and colors:

- Tapping Apply always opens the system wallpaper picker, so the lock screen is no longer skipped when the home screen already uses the same service. If the specific preview cannot start, it tries the live wallpaper list, the system wallpaper entry and the normal entry of the wallpaper/themes app.
- Cancelling the picker keeps your edits and does not report a false success. Returning with a separate lock screen or after the page was recreated is also handled.
- Meizu Cosmic, Phoenix and bubble wallpapers pause transition time while hidden and continue from the current picture on resume or reversal. Frame scheduling is attached again when the display power state changes. The original animation curves are kept.
- Vivo atlas lenticular supports a cover plus one or two images; replacing the cover keeps all three defaults.
- Vivo's default media keep the Display P3 gamut, and photos are converted to the actual output gamut, or to sRGB if the EGL output is not supported. This fixes the color shift caused by lost gamut information.

Details and the scope of verification are in docs/fixes-20261014.md. On ColorOS, root and LSPosed are required. Official programs and assets keep their original rights.
