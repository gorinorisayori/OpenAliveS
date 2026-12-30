**Test build. This version has not been run on a phone yet.** It is meant for Samsung phones with One UI 9. An earlier one, test-5, works on a Galaxy A36 with the LSPosed module off.

New since test-7: the AOD photo and Position buttons are easier to find. New since test-6: the Vivo and Meizu live wallpapers can have separate photos for AOD and home screen too. Of these, only liquid was tested on the emulator. New since test-5: photo wallpapers can have a different photo for AOD, lock screen and home screen. New since test-4: the Meizu live wallpapers have their own AOD, lock screen and launcher effects, and the original orb and bubble wallpapers can use your own colors too. New since test-3: Vivo wallpapers can be combined with the AOD animations, lock textures and home effects; every wallpaper except Xiaomi's can have its own home screen position with an adjustable movement; and the app has its own app ID, `org.openalives`, so leftover hooks of the original LSPosed module should no longer block it. New since test-2: the app checks for newer builds of this fork and can download and install them if they are signed with the same key. New since test-1: the **Custom Bubbles** and **Custom Orb** live wallpapers with your own colors, and a changed apply check. If applying still fails, tap **Copy details** and include them in your report.

- **Remove the old app.** This build installs as a separate app. Uninstall the original OpenAlive and test-1 to test-7, so you do not have two. That deletes their settings and stored photos.
- **Root is not needed. LSPosed is optional.** Leave the module off for the first try.
- Download the `.apk` below and open it on the phone. `SHA256SUMS` has its checksum.
- What to try, and what is still unknown: [test steps](https://github.com/gorinorisayori/OpenAliveS/blob/claude/lucid-ptolemy-m50ukd/docs/samsung.md#test-steps).

This is an unofficial fork of [Maga-King/OpenAlive](https://github.com/Maga-King/OpenAlive), made with Claude. Please report problems here, not to the original author.

The bundled wallpapers, fonts and interface parts from phone makers belong to their owners and are not covered by the MIT license. See `THIRD_PARTY.md` in the source.
