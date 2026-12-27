#!/bin/bash
# Checks the connected phone. Usage: tools/call-check/run.sh
set -e; cd "$(dirname "$0")"; SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"; D=$(mktemp -d)
javac --release 11 -cp "$SDK/platforms/android-36/android.jar" -d "$D" CallCheck.java
"$SDK"/build-tools/36.0.0/d8 --lib "$SDK/platforms/android-36/android.jar" --output "$D/check.jar" "$D"/*.class
adb push "$D/check.jar" /data/local/tmp/check.jar >/dev/null
adb shell 'CLASSPATH=/data/local/tmp/check.jar app_process / CallCheck; rm /data/local/tmp/check.jar; dumpsys media.audio_policy | grep -iE "telephony (tx|rx)|in-?call" | sort -u | head -12'
