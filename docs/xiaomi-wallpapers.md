# Xiaomi Alive wallpapers

The entry on the home page is below "Vivo Alive wallpapers". The list, preview, progress bar and landing site controls come from the original DEX and resources of Xiaomi's themes app; the host provides local data, system state and the apply action. Initialization, account and download services of the original themes app are not called.

Notes about "the main device" and "the user" below are the original author's records on ColorOS and HyperOS. Nothing here was tested on Samsung.

## Scenes and offline use

| Scene | Original renderer | Landing sites |
| --- | --- | --- |
| Moon | Filament / MoonMrePlayer | 5 |
| Snow Mountain | Snow JNI | 1 |
| Geometry | Unity | 1 |
| Saturn's rings | Unity | 1 |
| Earth | Filament / EarthMrePlayer | 5 |
| Mars | Unity | 5 |

All six are built in and are prepared in the background after you tap them, without a download or manual import. A valid original package cached earlier or a matching installed version can still be reused. Versions and SHA-256 values are fixed in `app/assets/xiaomi/catalog.json`. A damaged cache is restored from the built-in resources, and a temporary file replaces the target only after a full check.

The six original scene packages total 434,688,109 bytes (414.6 MiB). They are split along large ZIP entries, equal content is stored once, and the result is compressed losslessly with XZ: 521 shared blocks, 330,241,580 bytes (314.9 MiB). On first use, only the chosen original package is restored, with the same full SHA-256 as the original. No texture, landing site, code, ABI or time-dependent branch was removed. The original UI package is about 27.6 MiB and reuses the existing HyperOS clock assets. Each scene has its own process and a native library folder named by the digest of its package, so Unity libraries with the same name do not overwrite each other.

Restoring runs in the background with a cross-process file lock and read-only temporary files. Length and digest of every block are verified, then the digest of the APK, and then it is committed atomically. The XZ decoder is compiled from a fixed version of the Java source with decoding memory limited to 32 MiB. After preparation, the files on disk are reused; nothing is unpacked while rendering, and unused scenes are not unpacked early.

The full 0.4.23-preview package is about 570.4 MiB. The main ColorOS device passed 46 checks in a separate empty folder: byte-for-byte restoration of the six packages, cache reuse, rollback on errors, repair of damage and concurrent preparation. The existing 198 clock and resource checks passed as well. First preparation took about 2.4 s for Moon, 1.8 s for Snow Mountain, 3.4 s for Geometry, 4.3 s for Saturn's rings, 3.1 s for Earth and 18.8 s for Mars. These are single measurements on one device, not a promise. Preparation longer than 300 ms shows a waiting message. Going back only stops the preview from opening automatically; a preparation that has started finishes in the background.

On the same day a screenshot confirmed opening the Moon preview from the real list on the main device. For Mars, the existing cache was moved away temporarily; tapping it in the list showed the preparation message, restored it from the built-in data and opened the original live preview. The digest of the new file matched the original package, and the temporary backup was removed afterwards. The user's current wallpaper was not applied or changed. The final installed package matched the local SHA-256, and the test package and temporary folder were cleaned up.

## State and applying

- The original AOD, lock and home animations are driven by the existing ColorOS SystemUI state channel. Other systems use wallpaper commands, screen state and keyguard state as a fallback.
- The original renderer pauses when the wallpaper is not visible or the display is off, and resumes when it is visible again.
- The system page position `0..1` becomes the original `Offset_0..100`. Each changed sample reaches the renderer 100 ms later, as in the original service, without dropping intermediate positions. The total range is fixed and divided by the actual number of home pages; the movement per page is not enlarged.
- The surface is bound and rendering resumed only after the message queue of the Unity render thread is ready, then the original `InitFinish` callback is awaited. This avoids a black screen caused by a lost resume message on a cold start.
- Applying saves the landing site. The root path accepts only the six wallpaper components of this app and checks the results for lock and home. Without root, the system live wallpaper confirmation page is used. Cancelling there restores the previous landing site.
- The AOD preview prefers Xiaomi's original snapshot interface. If it does not exist, the existing original MIUI AOD renderer creates the preview; no imitation clock is drawn.
- The real AOD reuses the original SuperWallpaperClock with the clock hiding, notification space and restore channel of Leave Light. The real lock screen keeps the ColorOS clock. Xiaomi wallpapers do not use Leave Light's condition that the photo opening frame is confirmed.
- The candidate lock command on waking from AOD keeps Xiaomi's 100 ms wait. An authenticated unlock within it cancels the candidate, so the camera does not move toward the lock position before going home.
- The three small previews on the home page use `aod_small_preview`, `lockscreen_small_preview`, `home_small_preview_N` and the dark versions from the original package; the home image follows the saved landing site. They are the original static thumbnails and do not start three more native renderers. Tapping opens the live preview at that stage. The small AOD clock follows the current time and stops updating when you leave the home page.

## Variations within a scene

- The original Moon has 15 lock camera/light setups, random satellites and orbit animation. The real wallpaper calls the original pure functions to compute the moon phase and sends `Phrase_`. The preview follows the original package and does not inject the moon phase command, which only the real service uses.
- The original Earth computes sun, day and night from the local time. Day and night assets of all five landing sites are kept.
- `CameraCtrl.lua` in the original Snow Mountain package uses `os.time` / `os.date` to divide the local day into 9 periods, mapped to texture, light and clouds. The original update time and fades are kept; the system's dark mode switch does not replace the periods.
- Mars, Saturn's rings and Geometry load the full original Unity data and native libraries, and no scene branch was removed. Their internal camera combinations have not been listed one by one, so the number of variants cannot be derived from the number of landing sites.

## Test scope, 2026-09-28

Device: Redmi Note 12 Turbo, Android 17 / HyperOS 4, `arm64-v8a`.

- All six native renderers and the original preview pages are displayed. The Earth landing site page and selection were checked.
- Start, pause behind other windows and resume were checked for all six real wallpaper services. After fixing the Unity race, Mars, Saturn's rings, Geometry and Snow Mountain were tested again.
- 60 device checks passed: verification of original packages, offline import, rollback of a bad import, saving and loading all landing sites, font loading in an external SystemUI host, and the original UI and offline AOD preview with MIUI framework classes blocked.
- A test window called the real `WallpaperManager.setWallpaperOffsets`, and the native wallpaper service received `0 / 50 / 100`.
- The release build ran source checks, 35 Rust tests, digest checks of 5669 original UI files, and the APK signature and resource alignment checks.

Some service checks use a transparent test window above the secure lock screen so that the real system wallpaper is visible. The window does not unlock the device. It can verify the render lifecycle and the passing of offsets, but does not replace real home page swipes or a system AOD check.

After this first test, home and system apply were checked further on the main ColorOS device, with the results below. System attachment of the separate AOD clock and the direct fingerprint unlock transition still have to be checked on the main device after loading the new SystemUI module. A preview page showing the AOD scene does not mean that the system AOD was verified.

### Later device checks

- On the real home screen of the main ColorOS device, the Snow Mountain service received `50 / 60 / 70 / 80`, a step of `0.1`, which matches 11 pages. On the spare device, the original Snow Mountain received `0 / 50 / 100` for real swipes, which matches 3 pages.
- `.gnu_debugdata` in `libapp.so` of the HyperOS launcher keeps Dart function symbols. The ARM64 code confirms that `WorkspaceGetxController._updateWallpaperOffset` is `page / (screenCount - 1)`, and the original service converts this to `Offset_0..100`. The different movement per page on the two phones comes from the number of pages. The user confirmed keeping the original algorithm.
- 152 device checks of the signed APK passed, including attaching, drawing and restoring the six original clocks, day/night thumbnails of all scenes and landing sites, three entry stages, and independence of the Leave Light clock. This does not replace a check of the real ColorOS SystemUI AOD and fingerprint authentication.
- After applying OpenAlive's Snow Mountain temporarily on the spare device, screenshots confirmed the three small previews and entering the AOD/lock/home stage from each. The service has `running=false` while the app covers the wallpaper and `running=true` back on the home screen. At the end the spare device's original Xiaomi Snow Mountain service was restored.

### Fixes for switching and AOD size

- The Meizu editor checks the specific component `CleanWallpaper` to decide whether the system apply flow is needed, so a Xiaomi service in the same package is not mistaken for an applied one. On the main device, cancelling kept the original configuration and the Snow Mountain service; the system then switched to `CleanWallpaper`.
- The super wallpaper AOD clock gained the original MIUIX density computation. It affects only its own resource context and keeps the original dp limits of the window. The computed value on the main device is 586 dpi, while the host stays at 640 dpi. 157 checks passed, including unchanged density and size of other HyperOS clocks and attaching and restoring the six clocks. The final size in SystemUI must be checked after a restart.
- The Filament versions of Earth and Moon do not handle the generic `ForceAOD`, so their native `ForceStaticAOD_1` is sent when restoring state. The original models and projection were not changed and the scenes were not scaled down. On the main device, the Moon on the real AOD is about 60% of the screen width, as in the original reference. The real Snow Mountain AOD picture was checked.
- The five Meizu bubble wallpapers keep their original RGB blending and animation; only the final output alpha is kept opaque, so that window composition does not show the layer below. Before the fix all five had translucent pixels. After it, RGBA readback on the device GPU of 90 frames in light/dark and three stages always had alpha 255. The user confirmed that the whitish look when returning home is gone.

### AOD clock fade, 2026-09-29

- In `DozeHost.startEnterAnim` of the original `MIUIAod.apk`, the normal super wallpaper clock container fades in with a 1000 ms `AccelerateInterpolator` and a default style delay of 0. The original lock screen has another 500 ms clock animation; its sleep call, missing in JADX, was checked with baksmali. This implementation does not take over the ColorOS lock clock animation.
- Only the separate AOD clock fades. The fade-in is also multiplied by the opacity of the native display window. A fully black screen cancels the enter animation, and showing AOD again by a tap fades in again. No display request, wake lock or timed wake was added.
- From AOD to the lock screen, the separate AOD clock fades out in 500 ms, and the lock clock is given back to ColorOS at once, as before the new animation. **The 500 ms AOD exit is a choice of this adaptation** and must not be taken as a confirmed original parameter. Xiaomi's timeout to black differs from the ColorOS screen window control; ColorOS remains responsible for ending the display.
- Repeated time updates do not restart the animation. With a fast off/on, AOD reverses from the current opacity. The existing hiding of the AOD clock, and keeping the mask until keyguardGone on a direct unlock, are unchanged. The submitted frame confirmation and the 167 ms restore animation of Leave Light are unchanged.
- The original preview page keeps its own scene animation, and its 200 / 250 / 300 ms parameters were not replaced. The real lock screen still uses the ColorOS clock chosen by the user.
- `tests/android/XiaomiFidelityTest.java` passed 198 checks on the main device, covering the six clocks and resources as before, plus AOD opacity, interruption, repeated updates, waking after black, authenticated unlock, cleanup and independence of Leave Light. New checks confirm that entering AOD creates no lock fade-out, returning to the lock screen releases the original clock at once, and the original clock's opacity does not change during the AOD fade-out. The new APK was installed and its hash checked. A standalone window test does not replace a real SystemUI lock screen check, which needs a restart to load the new module.

### Device motion and orientation permission

- On the main device, root set the `DIRECTION_SENSORS` operation of this package to `allow`, confirmed by reading it back. Before that it read `default` with recent denials. This only shows that the system had limited the operation, not that it explains every occasional lenticular failure or extra battery use.
- The new root platform adapter looks up the operation number by the ROM's name `android:direction_sensors`, grants it to `org.aliveclean` of the main user and checks again. It runs along with a successful AOD setup and also as the separate command `motion-permission`. It does not change other apps' permissions or rewrite system settings in a loop. Systems without the operation return "not supported", which does not affect applying the wallpaper.
- The `motion-permission` adapter of the new APK ran twice in a row on the main device. Both returned `motionAllowed=true`, and the system then read `DIRECTION_SENSORS: allow`, so repeated calls also work.
- The power and process logs saved this time do not show why the lit screen stuttered for a few seconds. At the user's request there were no more attempts to reproduce it, and the pause logic of the original renderers was not changed because of it.
