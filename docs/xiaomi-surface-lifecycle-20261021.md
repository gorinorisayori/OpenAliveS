# Snow Mountain crash during surface handover (2026-10-21)

The device is the OnePlus `3B1F4UE5MS13HQRR`. After Snow Mountain was applied in the system wallpaper picker with
0.4.38-preview, `FEngine::loop` in `org.aliveclean:xiaomi_snowmountain` hit SIGSEGV several times.
The last record with the old version is from 19:09:34. It is not a Java exception and not a user mistake.

## Confirmed root cause

- The stack is `eglDestroySurfaceImpl -> egl_surface_t -> BBQSurface -> BLASTBufferQueue
  -> JavaBBinderExt::~JavaBBinderExt`. The phone's libandroid_runtime.so confirms that the last frame calls
  JVM GetEnv and then dereferences the null JNIEnv of an unattached thread without checking it.
- The original Snow Mountain `nSetSurface` releases the old ANativeWindow first and then binds the new window.
  `GraphicSystem::updateSwapChain` puts the destruction of the old swapchain on the Filament queue
  without a flush or fence, so the last window reference may be released on the native render thread.
- `nSetSurface(null)` does not destroy the old swapchain and cannot be used as a detach fix.
- The original package exports `MI::GEngine` and `filament::Engine::flushAndWait`. GEngine is the real
  Filament Engine pointer, so no object layout or address has to be hard-coded.
- `nDestroy` finally destroys the Filament Engine and joins the render thread. The window reference can be released after it returns.

## Fix and review of the previous round

The Snow Mountain adapter takes an extra ANativeWindow reference before SysRes/nSetSurface. After the new window is bound,
it waits for the native destroy queue, and then the Java main thread that called JNI releases the old reference. The current window is
kept until the next bind or until nDestroy returns. The failure path keeps the reference; it neither guesses a delay nor releases early.
The bridge class is loaded by Snow Mountain's own class loader, and RTLD_NOLOAD only looks up the existing native library instead of creating another engine.
The native class loading of the other Xiaomi families is unchanged.

The previous trial change that sent Force* again on every resume in refresh was reverted. It could override normal AOD and unlock animations,
and nothing showed that it fixed the Earth black screen. Ending the separate process after the Snow Mountain service is finally destroyed matches the original, but
it is not a fix for the surface handover crash.

## Verification record

- Rust unit tests, the arm64 build, the full release build checks, and the signature and resource alignment checks passed.
- `tools/check_xiaomi_surface.py --serial 3B1F4UE5MS13HQRR`: a standalone package uses a real
  SurfaceView, destroys the old window and binds again; 12 PixelCopy non-black checks and the final shutdown passed.
  The old version also passed this standalone window test, so it only shows that nothing regressed and that the bridge works. It cannot
  prove alone that the crash is gone on the system wallpaper path.
- 0.4.39-preview / versionCode 55 was installed over the old version at 19:13:02. The APK on the device and the local one
  have the same SHA-256: `7624e3f8d6f9c528f3696444874905336808d1f6741198974b9b10958362e067`.
- At 19:13:59 the system picker applied the real Snow Mountain service again. The log collected after the install has no new native crash,
  bridge error or service crash and reconnect, and the user said that it "no longer seems to crash". This still does not claim verification on all models.
- Nothing was pushed to GitHub or released, and no other device was used in this verification.

## Separate open points

The source of the holder callback for Earth preview/home needs its own verification; the Snow Mountain fix does not cover it.
The user then pointed out that the AOD clock of the Xiaomi super wallpapers differs from the original in size and font. Density,
the official layout and the font should be compared separately, keeping the existing animation, lock and AOD state protocol.
