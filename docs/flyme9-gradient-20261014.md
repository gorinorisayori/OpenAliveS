# Restoring the Flyme 9 gradients

The source is `com.meizu.flyme.sdkstage.wallpaper.gradient` in the common system component 1.8.15. The three wallpapers are Desert, Aurora and Distant Sea. The original shaders and list images come straight from the APK, and the colors were extracted by following the bindings of the original renderer. Sources and SHA-256 values are in `app/assets/gradient/source.json`.

The earlier implementation compiled, but the curve coefficients were only constants, four vertices could not represent the inner curve, the color arrays did not match the uniform upload order, vertex attribute locations were hard-coded, and absolute time in nanoseconds was added again and again as an animation delta. Pausing also stopped the animation for good, and the dark mode parameters were never uploaded.

It now uses natural cubic splines (second derivative zero at both ends), normalized to x/1080 and y/2340, and uploads the four polynomial coefficients of each segment. The algorithm is a separate tridiagonal solver, without a run-time dependency on Apache Commons Math. The six curves update in the original dependency order b/f/g/d/c/e and keep the 30-second blend period of the initial shape and the sine parameters. The mesh uses the original 100 columns and binds to the actual attribute locations after linking. Color names have one consistent order, and the dark theme uses the brightness and contrast handling of the original shader. Only visible frames count as time; hiding and showing reset the time base but keep the current shape. Continuous motion follows the user setting in the shared RenderLoop.

The original DEX also confirmed two more points. In landscape, the mesh height is the long side and the camera height is `h*h/w`, so the vertical UV crop is `(w/h)²`. Color time is not multiplied by the slowdown factor; only the shape uses the clamped frame delta times the speed. Both behaviors are kept as in the original.

The standalone test package ran on the user's designated spare device `10.101.1.221:5555` (Adreno 725). For three wallpapers × light/dark × portrait/landscape it read the GPU output at the start, at 8, 25 and 30 seconds and across the period, and compared it with colors and curve positions computed on the CPU. It verified full opacity, C0/C1/C2 continuity and natural boundaries of the splines, the return to the shape after 30 seconds, no accumulation of hidden time, continued animation after resume, a separate color clock, and that a limited shape motion can stop. The test passed, the package was removed automatically, and the main app's data was not changed. Images are in `build/gradient-render/` and the report in `result.txt`. The pixel reference reuses the production curve coefficients, so it cannot prove the six animation formulas alone; those were compared separately with the original classes b to g.

Inventory of the original package: Garden Blue, Merlot, Golden Apricot and Green Grape, named by the user, are kept separately as IDs 16 to 19 and do not replace newer colors with the same number. The three gradients are IDs 301 to 303. The package also has three videos (The Wave, Deep Diving, The Ripple) and three depth wallpapers (Stereo V4/V5/V6) that were not yet in the live wallpaper list. The Alive photo is a feature entry. The app already has an ALIVE photo editor, so a missing list item of the same name does not mean that the feature is missing. The effects of the Flyme 9 version have not been compared one by one.

To reproduce:

```powershell
python tools/check_gradient_render.py --serial 10.101.1.221:5555
```

The test compiles the original production classes and shaders and uses the existing `build/release/classes` for the compile-time symbols of the other wallpaper types, so a full build must exist first. Page interaction and installation of the full APK are recorded separately. The standalone GPU test does not mean that the fingerprint hook was tested on a device.
