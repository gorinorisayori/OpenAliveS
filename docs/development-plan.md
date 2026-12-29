# Work plan (original author's record, translated)

| Order | Item | Status and acceptance |
| --- | --- | --- |
| 1 | Leave Light: making room for the player, notifications and widgets | Fixed locally. The spare device passed the tests with no row, one row, two rows, a removed player and restored coordinates. Still to be checked on a real ColorOS device, so it must not be declared fixed. |
| 2 | Keep the original size of native cards | The notification layout cache and the clock bottom override were removed. The separate notification container is moved after the real card layout. Tests confirm that card size, scale and inner coordinates are not changed. |
| 3 | Official live wallpaper catalog | AliveWallPaper 13.0.5 of the Meizu 22 declares 31 services, including 13 Cosmic, 5 Phoenix, 5 bubble, 4 video, 2 music, and 1 photo and 1 text wallpaper. Some are hidden by default in the official menu. |
| 4 | Cosmic series | The official model, shaders, 13 light/dark color sets and three-state preview are integrated; the GPU check on the spare device passed. Real AOD position and switching on the main device still need verification. |
| 5 | Phoenix, bubbles | Next, check the camera, animation and resource dependencies of each and implement them separately; replacing thumbnails is not enough. |
| 6 | Video, music, text | Handle playback lifecycle, resource size and data access separately; do not replace live features with still images. |
| 7 | Release | Keep local fixes and feature checkpoints. Before verification on the main device, do not push to GitHub or copy the test package to the phone's shared storage. |

Wallpaper sources are divided into **Alive live wallpapers / Meizu static wallpapers / your own photos**. Live wallpapers are chosen by their official names and still use the existing three-state editor. Framing, texture and pairing settings of photos are kept.

Leave Light replaces only the AOD clock. The new Cosmic wallpapers use the system clock and do not apply Leave Light's hiding policy. The normal lock screen, widget content, fingerprint area and the confirmed ball positioning are outside this change.

Local checks of this round: the spare device passed 596 font and layout checks and 379 GPU and state switching checks of live wallpapers. Light and dark configurations and all three states of the 13 wallpapers were rendered. Switching from a live wallpaper back to Leave Light in the editor was also checked. These results do not mean that making room for a real ColorOS player, or frame-by-frame equality with the official animation, has passed.

The test package is `OpenAlive-0.4.18-cosmic-test1.apk`, installed on the spare device. The resource tables of the outer and embedded UI are uncompressed and aligned to 4096 bytes. The existing Rust render library and the official UI DEX are unchanged.
