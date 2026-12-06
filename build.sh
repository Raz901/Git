#!/bin/bash
set -eu
sdk=${ANDROID_HOME:?}
bt=${BT:-$sdk/build-tools/35.0.0}
lib=$sdk/platforms/android-35/android.jar
out=build
mkdir -p "$out/classes"
"$bt/aapt2" compile --dir res -o "$out/res.zip"
"$bt/aapt2" link -I "$lib" --manifest AndroidManifest.xml -o "$out/base.apk" "$out/res.zip"
if [ -n "${ECJ:-}" ]; then
 java -jar "$ECJ" -8 -proc:none -classpath "$lib" -d "$out/classes" Main.java
else
 javac -encoding UTF-8 -source 8 -target 8 -classpath "$lib" -d "$out/classes" Main.java
fi
"$bt/d8" --min-api 28 --lib "$lib" --output "$out" "$out"/classes/ro/stanescus/builder/*.class
(cd "$out" && zip -q base.apk classes.dex)
"$bt/zipalign" -f 4 "$out/base.apk" "$out/aligned.apk"
if [ -z "${KS:-}" ]; then
 KS=build/debug.jks
 export PASS=android
 [ -f "$KS" ] || keytool -genkeypair -keystore "$KS" -storepass android -alias debug -keyalg RSA -validity 10000 -dname CN=Debug
fi
"$bt/apksigner" sign --ks "$KS" --ks-pass env:PASS --out build/Razvan-Builder.apk build/aligned.apk
"$bt/apksigner" verify --print-certs build/Razvan-Builder.apk
