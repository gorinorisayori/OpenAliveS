# Chinese text that stays

The app's own screens, catalogs, code comments, tools, workflow and documents are in English. The following still contains Chinese, on purpose.

## Prebuilt programs from the phone makers

Their text is compiled in. Changing it would break the recorded hashes and could break the wallpapers. The packages follow the phone's language. The table shows how many default strings, used on an English phone, are still Chinese. This comes from reading the resource tables; the screens have not been looked at on a phone.

| File | Default strings | Still Chinese | Can you see them here? |
| --- | ---: | ---: | --- |
| `app/assets/ui/settings-ui.apk` (Flyme wallpaper pages) | 288 | 0 | No |
| `app/assets/ui/editor-ui.apk`, `vendor/flyme/editor-ui.dex` (Flyme editor) | 711 | 14 | Unlikely: names of Flyme themes and sample dates that this app does not refer to |
| `app/assets/xiaomi/ui.apk` (Xiaomi list, preview, landing sites) | 2946 | 186 | Unlikely: store, legal and advertising text of the themes app; none was found for the super wallpaper pages |
| `app/assets/vivo/runtime/engine.apk` | 630 | 2 | No: voice command words |
| `app/assets/native-clock/vivo/layouts.apk` | 3140 | 128 | Unlikely: internal preset names |
| `app/assets/native-clock/runtime/hyperos/runtime.apk` | 1490 | 167 | Possibly, on ColorOS only: lunar calendar words and the date formats of some HyperOS clock designs |

The six Xiaomi scene packs in `app/assets/xiaomi/packs` and the original preview pictures were not searched for text. Pictures can contain Chinese characters that belong to the design.

## Language versions, not leftovers

`vendor/flyme/res/values-zh-rCN`, `values-zh-rHK`, `values-zh-rTW` and `values-ja` are Flyme's own Chinese and Japanese translations. Android uses them only if the phone is set to those languages. The default file `vendor/flyme/res/values/selected.xml` has one Chinese label, `editor_proxy_test_title`, which this app does not use.

## Never shown

| File | Why it stays |
| --- | --- |
| `app/assets/shader/**`, `app/assets/stereo/fragment_blur.glsl` | Comments in original shaders, which are kept byte for byte |
| `app/assets/gradient/damos.json`, `jiguang.json`, `yuanhai.json` | Original name field in files recorded by hash. The app shows the English names from its catalog |
| `app/assets/native-clock/templates/flyme/**` (`aod.xml`, `manifest.xml`) | Comments in original clock templates |
| `app/assets/vivo/runtime/source.json`, `tools/import_vivo_runtime.py` | A folder name inside Vivo's original package. Changing it would break the lookup |
| `app/assets/notification/circle.svga` | Compressed binary animation. A text search may report random matches |

To list the text files again, search the repository for characters in the range U+4E00 to U+9FFF.
