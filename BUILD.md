# Building

## Test builds on GitHub

The workflow `Android build and release` runs for pull requests, for pushes to `main`, for `v*` tags, and by hand. Its result is the artifact `OpenAlive-arm64-v8a`, with the APK, its checksums and a build report.

GitHub disables workflows in a new fork. Open the **Actions** tab once and press **I understand my workflows, go ahead and enable them**. To start a build by hand, choose **Android build and release**, then **Run workflow**, pick the branch and leave `release` unticked.

### Test builds use a one-time key

If the repository has no signing secret, each build creates a new key and throws it away with the build machine. Android only updates an app when the key is the same, so **uninstall the old OpenAlive before you install such a build**. This applies to the original app and to earlier test builds. Uninstalling deletes the app's settings and imported photos.

To get builds that update each other, create one keystore, keep it outside the repository, and add it as the repository secrets `OPENALIVE_KEYSTORE_B64` (the file in Base64) and `OPENALIVE_STORE_PASSWORD`. The key alias must be `development`. Never commit a keystore or a password.

On a computer with a JDK, this creates the keystore. It asks for a password twice; use the same one for the `OPENALIVE_STORE_PASSWORD` secret:

```bash
keytool -genkeypair -keystore openalive.jks -alias development -keyalg RSA -keysize 3072 -validity 10000 -dname "CN=OpenAlive"
```

Keep a backup of the file and the password. If either is lost, later builds cannot update installed ones.

### Releases

Only `v*` tags, or a manual run with `release` ticked, publish a release signed with the permanent key. That needs the signing secret and a passing `python tools/verify_release.py`: the APK, SHA256SUMS, MD5SUMS and build-report.json must match the reviewed local build recorded in `release/expected.json`, byte for byte. If anything differs, nothing is published, and the build artifact can still be downloaded. `release/expected.json` still describes the original author's 0.4.43-preview; replace it with the hashes of a reviewed local build before the first release of this fork.

Version 1.0 was published without a permanent key, by a manual run with `release_one_time_key` ticked. It makes a full release from the APK of that run, without the signing secret and the byte-for-byte check. An app installed from it cannot be updated by a later build and has to be uninstalled first.

For phone tests, a manual run with a `test_tag` such as `test-1` publishes the APK of that run as a pre-release, with its SHA-256. It skips the signing secret and the byte-for-byte check, so it is not a verified release. The notes end with the SHA-256 of the signing certificate. The app's update check reads that line and offers an update in the app only if the key matches. Raise `versionCode` and the last number of `versionName` for each published build, because the check compares version numbers. Without the secret, every test build has a new one-time key, and the previous one must be uninstalled first.

The run summary shows the MD5 and SHA-256 of the APK, so you can compare them without downloading it. ZIP timestamps, permissions, entry order and compression level are fixed, reports use LF line endings, and Rust build paths are mapped to a fixed prefix.

## Requirements

- Ubuntu 24.04, JDK 17, Python 3.12.
- Rust 1.96.0 (pinned in `rust-toolchain.toml`) with the `aarch64-linux-android` target.
- Android SDK Platform 35, Build Tools 35.0.0, NDK 29.0.14206865.
- Xposed API 82, only for compiling. The script downloads and verifies it.

Set `ANDROID_HOME`, `ANDROID_NDK_HOME` and `JAVA_HOME`, then run:

```sh
rustup target add aarch64-linux-android
python3 tools/build_release.py
```

The result is in `dist/`. The script compiles the host app and the render library from Java and Rust sources and recompiles the UI resources. The prebuilt DEX of Meizu's official UI is in `vendor/flyme/`; this project does not compile it from source.

Without a configured key, the script creates a local development key in `local/`, which git ignores. Later builds on the same computer reuse it, so they can update each other. Set `OPENALIVE_KEYSTORE`, `OPENALIVE_STORE_PASSWORD` and `OPENALIVE_KEY_ALIAS` (default `development`) to use another key.

If `OPENALIVE_KEYSTORE` is not set, the script first looks for `keystore`, `alias` and `password` in `.openalive-signing/signing.json` in your home directory. Keep that folder readable only by you. This way no password appears in a build command. On Windows, the script uses the Windows JDK and Android SDK for resources and Java, and calls `~/.cargo/bin/cargo` and `~/android-ndk-r29` in the default WSL distribution for Rust.

## Bundled components

Vivo subject segmentation runs offline. The pinned U2NetP model is in `app/assets/vivo/models/`, and the Java classes and arm64 library of ONNX Runtime Android are in `vendor/onnxruntime/`. The build checks the SHA-256 values in the source lists and the 16 KB page alignment of the native libraries, and packs the licenses. User images are never uploaded.

Resource tables are stored uncompressed and aligned to 4096 bytes, and checked again after signing. The APK contains the original Flyme 9 videos The Wave, Deep Diving and The Ripple. MP4 files stay uncompressed so that `AssetManager.openFd` can decode them. Vivo lenticular wallpapers accept your own images and videos.

The list and preview of the Xiaomi super wallpapers use the original controls in `app/assets/xiaomi/ui.apk`, and the build verifies every file kept in it. To regenerate them, run `python tools/import_xiaomi_ui.py ThemeManager.apk SCENE_APK_FOLDER`, then `python tools/import_xiaomi_packs.py SCENE_APK_FOLDER`. The input versions are pinned and the original packages are verified. The folder must contain `moon.apk`, `snowmountain.apk`, `geometry.apk`, `saturn.apk`, `earth.apk` and `mars.apk`.

The six scenes are stored as shared XZ blocks and restored to the original packages on first use. The build decompresses every block and verifies the SHA-256 of the six complete APKs, keeping their signatures, ZIP layout and all assets. A fresh checkout compiles directly, without a local decompiled folder. The pinned original source of XZ for Java 1.12 is in `vendor/xz/`; only its Java 8 part is compiled and no extra native library is added. The `.xz` blocks stay STORED in the final APK, which avoids a second compression that would add size and slow down the first use.
