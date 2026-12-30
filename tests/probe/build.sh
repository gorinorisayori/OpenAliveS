#!/usr/bin/env bash
# Builds the wallpaper test app with a key made for this one run.
# Usage: build.sh ANDROID_JAR OUTPUT.apk. Needs aapt2, zipalign, apksigner, and d8 or dalvik-exchange.
set -euo pipefail
jar=$(realpath "$1"); out=$(realpath -m "$2"); here=$(dirname "$(realpath "$0")"); work=$(mktemp -d); trap 'rm -rf "$work"' EXIT
aapt2 compile --dir "$here/res" -o "$work/res.zip"
aapt2 link -I "$jar" --manifest "$here/AndroidManifest.xml" --java "$work/gen" -o "$work/base.apk" "$work/res.zip"
mkdir "$work/classes"
javac -nowarn -source 8 -target 8 -classpath "$jar" -d "$work/classes" "$here"/java/org/aliveprobe/*.java
if command -v d8 >/dev/null; then d8 --min-api 28 --lib "$jar" --output "$work" "$work"/classes/org/aliveprobe/*.class
else dalvik-exchange --dex --min-sdk-version=28 --output="$work/classes.dex" "$work/classes"; fi
(cd "$work" && zip -q base.apk classes.dex)
zipalign -f 4 "$work/base.apk" "$work/aligned.apk"
keytool -genkeypair -keystore "$work/key.jks" -storepass temporary -alias probe -keyalg RSA -keysize 2048 -validity 3650 -dname CN=OpenAliveProbe 2>/dev/null
apksigner sign --ks "$work/key.jks" --ks-pass pass:temporary --out "$out" "$work/aligned.apk"
apksigner verify --min-sdk-version 28 "$out"; rm -f "$out.idsig"; ls -l "$out"
