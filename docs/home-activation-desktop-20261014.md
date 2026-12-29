# Activation status on the home page and Xiaomi home screen settings

The Xiaomi button in the toolbar of the home page uses the new orange logo from the official page `https://www.mi.com/us/`. The original SVG, the static MI state and the source record are in `app/assets/branding/`. `ic_xiaomi_official.xml` keeps the original paths and color, is shown as a 30 dp vector, and is not tinted in dark mode. The button opens "Home screen settings".

Both home screen controls range from -100 to +100. The initial 0 keeps the input and delay of the original service:

- Amplitude: scales around the original offset center of 50 by `1 + value/100`, then clamps to the native valid range `Offset_0..100`. -100 is still, +100 doubles the input gain. It saturates at the native limits; the model is not promised to go beyond the original camera limits.
- Responsiveness: each valid offset sample is delivered after `100 - value` milliseconds, from 0 to 200 ms. 0 keeps the original 100 ms. Samples during a swipe are kept, not merged into the last one.

The evidence for the original 100 ms is `com.miui.miwallpaper.basesuperwallpaper.SuperWallpaper.SuperWallpaperEngine.onOffsetsChanged()`: it first converts `xOffset` to `((int)(xOffset * 1000f))/10f`, then calls `filamentResume()`, then `mHandler.postDelayed(...sendFilamentMessage("Offset_" + offset)..., 100L)`. The decompiled file was in the old workspace at `research/super-wallpaper-20260928/earth-src/sources/com/miui/miwallpaper/basesuperwallpaper/SuperWallpaper.java`, with the method starting near line 1194. Rollout 49429 of the old session `01a0be1d-6045-7e01-b51d-4b92f37776a0` stored the actual file output; this time only that part was read by keyword and checked. A copy is in the local `build/home-activation/original-offset-method.txt`.

Settings are broadcast across the Xiaomi service processes, and a new process reads the current values when it subscribes. After a change of settings or surface owner, samples still waiting with old parameters are dropped. The page schedules at most one background save every 40 ms, and commits the last value at once when you leave the page or finish dragging. Saving does not wait for the disk on the UI thread. The reset button returns both values to 0.

A status row is shown above the three previews:

- Root: runs `su -c 'id -u'` in the background. Only exit code 0 with the output UID 0 counts as granted. A 15-second timeout ends the child process. Unavailable, not granted and timed out are reported separately.
- LSPosed: checks whether this module has really entered SystemUI. `ModuleActivationHook` registers a query receiver in SystemUI and hands a Binder receipt of that process to the existing `NativeClockStatusProvider`. The provider checks that the calling UID belongs to SystemUI. The state is cleared when the Binder dies, and "active" is never stored. A receipt of the system clock module that is still alive also proves that the module is loaded.
- Each has its own dot and text, `LSPosed: active/inactive` and `Root: granted/not granted`, green for success and red for failure. A neutral color is shown while checking. On the home page the module state refreshes about every 2 seconds and stops when you leave. Tap the row to check root again.

In this fork, phones without ColorOS show LSPosed as optional in a neutral color and never run the root check. See [samsung.md](samsung.md).

Module queries run one at a time in the background, and the next is scheduled only after the previous one returns, so slow queries do not pile up. Root checks are merged per app process: only one bounded request runs at a time, and its thread does not hold the Activity. Leaving the home page invalidates the old query generation and removes the root listener, so a late result does not update a hidden page. A pause caused by the permission dialog does not cancel the su request that the user is confirming. A resumed or recreated page joins an unfinished check. Results from the last 15 seconds are reused, so the dialog does not reappear right after it was denied; tapping the row bypasses the cache. Without a listener, the check still finishes or destroys its child process after 15 seconds. Destroying the page closes its module query thread pool.

`NativeClockStatusProvider.dump()` takes a snapshot of the Binder and API state inside the lock, then writes the output and asks SystemUI for diagnostics outside it, so a remote Binder does not block normal status queries.

The row checks OpenAlive's SystemUI module. An installed LSPosed manager or an installed APK alone does not count as active. It does not mean that every system interface is adapted, and it does not replace the existing clock API version check.

Local verification: the full build passed; `check_xiaomi_desktop.py` passed 20,301 input combinations; `check_clock_scope.py` passed 41 checks. A screenshot of the home page on the spare device confirmed two separate green dots and texts, saved locally as `build/final-ui/home-0426.png`. The actual feel of each responsiveness level on the Xiaomi home screen has not been compared by hand.
