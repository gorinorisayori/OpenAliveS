# Samsung notes and test steps

Target: Galaxy A36 (SM-A366U1), One UI 9, Android 17 (SDK 37). The app targets SDK 35.

## Why the original did not apply

The original wallpaper declares `supportsAmbientMode="true"`. Android's `WallpaperManagerService` refuses to bind such a wallpaper unless the app holds `AMBIENT_WALLPAPER`, a permission for system and preinstalled apps. This was checked in the Android 17 framework classes. On ColorOS the LSPosed module grants it; on other phones applying fails.

This fork declares `false`. On ColorOS the active module still reports ambient support, the same way it already does for the six Xiaomi wallpapers.

## Old LSPosed hooks

On the A36, test-3 was still refused while three plain test wallpapers from `tests/probe` were set without a problem. After the OpenAlive module was turned off and the phone was restarted without root, the same build applied.

The likely cause is the module of the original app. It reports ambient support for every wallpaper of the package `org.aliveclean`, and a hook that is loaded in the system server stays until the next restart, even after the app is uninstalled. The refusal itself was not read from a system log. This fork therefore has its own package since 0.4.44-samsung.5, `org.openalives`, which that module does not match. The Java classes keep the name `org.aliveclean`. Whether this build applies while LSPosed is active is not tested yet.

## How it works without root or LSPosed

- Applying opens the system preview, `CHANGE_LIVE_WALLPAPER`. On the A36 this action resolves to `com.android.wallpaper.livepicker/.LiveWallpaperChange`.
- After the preview closes, `ApplyCheck` looks for the result for about six seconds while the editor is visible. It accepts a confirmed result, a changed wallpaper ID with this app's component, or a wallpaper engine of this app that keeps running after the preview.
- The scene follows screen on, screen off and unlock broadcasts, the wallpaper commands `goingtosleep`, `wakingup` and `keyguardgoingaway`, and the keyguard state. `StandardScenes` holds the rules, and `tests/host` checks them.
- These events can be late or missing, above all when a fingerprint wakes and unlocks at once. While the screen is on and the home scene is not reached, the keyguard state is read four times per second. On the home screen nothing is polled. The owner of the A36 confirmed that this fixed the fingerprint unlock in samsung.6.
- While the screen sleeps, the wallpaper goes to its AOD look, so waking plays the transition to the lock scene. Samsung's own always-on display stays in charge.
- The app never runs `su` on Samsung, and the ColorOS setup is skipped.

## Optional: LSPosed

Enable the module for **System UI** only. The status row in the app then shows `LSPosed: active`. The module adds earlier sleep, wake and unlock hints through three methods known from AOSP SystemUI. It is not known whether One UI 9 still has them. Missing ones are logged as `OpenAlive: optional ... not found` and skipped, and the wallpaper keeps using the public events.

There is also an ambient mode test for the AOD, off by default. It hooks the system server, so use it only if you can recover the phone. Enable the module for **System Framework** too, run the command below, and restart the framework:

```sh
adb shell setprop persist.log.tag.OpenAliveAmbient DEBUG
```

Set the property to `""` to turn it off again. A failed start of the framework also ends a temporary root, because that is lost on reboot.

## Not confirmed on a phone

- Whether the current build applies while LSPosed is active. See [Old LSPosed hooks](#old-lsposed-hooks).
- Whether One UI accepts the wallpaper for the lock screen, or only for the home screen.
- What the AOD shows when the option to show the lock screen wallpaper on it is on.
- Transition timing, battery use, and the Vivo and Xiaomi renderers on this phone's GPU.

## Test steps

1. Uninstall the existing OpenAlive (`org.aliveclean`). It would stay next to this one as a second app. Its settings and imported photos are deleted.
2. Install the APK. On a computer: `adb install OpenAlive-0.4.44-samsung.9-arm64-v8a.apk`.
3. Keep the module disabled in LSPosed for the first round. Open the app. The status row should read `LSPosed: off (optional)` and `Root: not needed`, without a superuser prompt.
4. Open **Alive wallpapers**, choose a photo and tap **Apply**. For three different photos, choose one with **AOD photo** in the AOD tab, one with the wallpaper button under **Lock screen** and one with **Home photo** under **Launcher** first. The Vivo and Meizu live wallpapers have the same choice in their AOD and Launcher tabs. In the system preview choose home and lock screen if it is offered. Note which choices appear.
5. Go to the home screen. The wallpaper should be there.
6. Turn the screen off, wait five seconds and turn it on. The lock screen should animate from the AOD look.
7. Unlock, once by swipe and PIN and once by fingerprint. The wallpaper should move to its home look without jumping back.
8. Repeat steps 4 to 7 with one Meizu live wallpaper, one Vivo wallpaper and one Xiaomi wallpaper, for example Moon.
9. Turn the AOD option for the lock screen wallpaper on and off, and note what the AOD shows.
10. Enable the module in LSPosed for System UI, restart System UI and open the app. The row should read `LSPosed: active`. Repeat steps 6 and 7.

If applying fails, tap **Copy details** in the message. For other failures, save a log right after it:

```sh
adb logcat -d -s AliveClean OpenAliveXiaomi WallpaperManagerService AndroidRuntime LSPosed-Bridge > openalive.txt
```
