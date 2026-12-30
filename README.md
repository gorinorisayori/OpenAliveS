# OpenAlive (English, Samsung fork)

> **Original project: [Maga-King/OpenAlive](https://github.com/Maga-King/OpenAlive).** The idea, the renderers' integration, the ColorOS work and nearly all of the code are by Maga-King and the OpenAlive contributors.
>
> This repository, [gorinorisayori/OpenAliveS](https://github.com/gorinorisayori/OpenAliveS), is an **unofficial fork** maintained by gorinorisayori and made with the help of Claude. It adds an English translation and Samsung support. It is not endorsed by Maga-King, Samsung, Meizu, Vivo, Xiaomi or OPPO. Please report problems with this fork in its [issues](https://github.com/gorinorisayori/OpenAliveS/issues), not to the original author.

OpenAlive brings the continuous animations of Flyme Alive wallpapers to other phones, so the always-on display (AOD), lock screen and home screen flow into each other.

## Wallpapers and features

- **Alive photo wallpapers.** Set Sail, Leave Light, Moon & Star, Light Start, Mountain and Galaxy, with your own photos. Photos can be cropped to the full screen shape with pinch, drag and reset. Leave Light supports a separate framed photo with its own crop and angle, and shows the time, date and lunar date on the AOD. In this fork AOD, lock screen and home screen can each have their own photo, or share one, also with the Vivo and Meizu live wallpapers.
- **Meizu live wallpapers.** The Cosmic, Phoenix, bubble, gradient, 3D and video series. This fork adds **Custom Bubbles** and **Custom Orb**, and your own colors on the original orb and bubble wallpapers. All of them can have an AOD animation, lock screen texture and launcher effect.
- **Vivo Alive wallpapers.** Liquid, lenticular and flash card wallpapers using the original renderer, with your own media and adjustable sensor sensitivity. They pause when fully hidden. In this fork they can be combined with the photo effects: AOD animation, lock screen texture and home screen effect.
- **Home screen position** (this fork). Zoom and move the wallpaper for the home screen only, and choose speed, smoothness and bounce of the movement from the lock screen. For all wallpapers except Xiaomi's.
- **Xiaomi Alive wallpapers.** Moon, Snow Mountain, Geometry, Saturn's rings, Earth and Mars, using Xiaomi's original list, preview controls and renderer. All six are built in and are prepared the first time you tap them. Earth, Moon and Mars have five landing sites each. They follow home screen page swipes. See the [integration and test notes](docs/xiaomi-wallpapers.md).
- **Notification light effects** (ColorOS only): briefly show the AOD, the system light, or Flyme's ring and edge lights. The ring supports presets and custom colors.
- **Lock screen clocks** (ColorOS only): Meizu, HyperOS and Vivo clocks inside the ColorOS lock screen editor, with adjustable font, color and effects, including Vivo glass and blur that follow the wallpaper.

Every wallpaper of the original project is included.

## What works where

| | Samsung (One UI) | ColorOS |
| --- | --- | --- |
| Apply a wallpaper | System live wallpaper preview, no root | System live wallpaper preview |
| Lock to home transition | Yes, from public Android events | Yes, linked to SystemUI |
| Wake transition | Starts from the AOD look when the screen turns on | Continues from the real AOD |
| Picture on the always-on display | Samsung's own AOD stays in charge | Yes, needs root and LSPosed |
| Clocks and notification lights | No | Yes, needs root and LSPosed |
| Root | Never used | Needed for the AOD setup |
| LSPosed | Optional, slightly earlier transition timing | Needed for the linked AOD |

Samsung support is written for the Galaxy A36 on One UI 9 (Android 17). **The test-5 build works on a Galaxy A36 with the LSPosed module off.** Newer builds are marked as untested until someone has run them on a phone. Whether One UI accepts the wallpaper for the lock screen, and what its AOD shows, still has to be tested. Details and the test steps are in [docs/samsung.md](docs/samsung.md).

## Install

**Samsung:** uninstall the original OpenAlive or an older version of this fork, because this one installs as a separate app. That deletes their settings and imported photos. Download the `.apk` from the [Releases page](https://github.com/gorinorisayori/OpenAliveS/releases) (newest at the top), install it, open the app, choose a wallpaper and apply it. LSPosed is optional: enable the module for System UI only and restart System UI.

**ColorOS:** root and LSPosed are required. Enable the module for System Framework, System UI and Wallpapers & style (`com.oplus.wallpapers`), reboot, then open the app and apply a wallpaper. The original author developed this mainly on ColorOS 17 and also reports 17.0.202 as supported.

**Updates:** the home page checks GitHub for a newer build of this fork and shows a message. Builds signed with the same key can be downloaded and installed from there. This is the app's only network access.

The Samsung builds are on this fork's [Releases page](https://github.com/gorinorisayori/OpenAliveS/releases). They are test builds, so GitHub lists them as pre-releases. The original ColorOS builds are on [Maga-King's Releases page](https://github.com/Maga-King/OpenAlive/releases). To build it yourself, see [BUILD.md](BUILD.md).

## License and credits

- Self-written code is under the [MIT license](LICENSE), copyright Maga-King and OpenAlive contributors.
- **Some assets come from Flyme OS on the Meizu 22**, and others from Vivo and Xiaomi software. Official UI, fonts, wallpapers and effect assets are not covered by the MIT license. See [THIRD_PARTY.md](THIRD_PARTY.md).
- Parts that are still in Chinese, and why, are listed in [docs/remaining-chinese.md](docs/remaining-chinese.md).

## Support the original author

This donation code belongs to **Maga-King, the author of the original OpenAlive**, not to the maintainer of this fork. In their words: if you enjoy using it, you are welcome to buy them a milk tea.

<img src="docs/donate.png" alt="WeChat donation code of Maga-King, the original author" width="320" />
