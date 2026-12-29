# Black-screen fingerprint and the next AOD entry (local, still to be verified on a device)

System events from the designated device `3B1F4UE5MS13HQRR` show this: when a fingerprint on a black screen returns to an app, the fast unlock branch leaves AOD early and the remote animation has no target. The next AOD entry first replays `uiState=1, clockSize=11` and only then delivers `uiState=5, clockSize=1`. Unlocking from the home screen and unlocking from an app must not be treated as the same system animation path.

The shared clock plugin now treats UNLOCK as a hidden state. It keeps the size of the last visible face and does not convert the hidden state into a large lock face; the next visible state restores the matching clock. All Meizu, HyperOS and vivo clocks that inherit from this plugin share the fix.

The shared fingerprint hook calls the system's registered single-tap AOD callback when an OpenAlive wallpaper is selected, the screen is black, the device is still dreaming and the keyguard has not exited. It respects the AOD switch and the proximity and upside-down conditions. For 600 ms after this request, the mask of the native panoramic AOD appear animation uses a 160 ms linear transition without a start delay. Native listeners, screen requests and wake cancellation are kept. Authentication results are not changed, no local HBM capability is faked, and the unlock thread is not blocked. Normal finger lift and failed authentication are still handled by the system.

This shared hook does not distinguish wallpaper families, but it has not been verified loaded in SystemUI. In particular, a fast fingerprint authentication may end dreaming before AOD is shown. The current implementation does not delay authentication and does not guarantee that AOD is drawn first. After installing a package with the same signature and reloading the module, check both paths (app and home) and the real screen. A standalone clock test does not replace this.

Verification: a standalone container on the designated device passed all 63 registered clocks and 567 cycles. These cover lock screen and two AOD sources, three sizes, repeated UNLOCK(size 11), repeated AOD, fast reversals and late callbacks. The native clock transport test passed. The test package was uninstalled automatically and did not replace the main app.

```powershell
python tools/check_native_clock_fonts.py 3B1F4UE5MS13HQRR --fingerprint
python tools/check_native_clock_fonts.py 3B1F4UE5MS13HQRR --transport
```

The code was pushed to the fix branch as `5bbb02c`, without a release. The original private signing key was not found. With the user's permission, local builds and GitHub Actions both moved to a new signature (certificate SHA-256: `34266f7a129ba55dbb1d013308857fe6139159408b2eebfa89517389309e3632`). Local builds read `.openalive-signing/signing.json` from the user's home directory; neither the configuration nor the key enters the repository. The user said that the test device allows installing over a different signature. The result of the earlier install on the main test device is unconfirmed, and the real fingerprint status is still as described above.
