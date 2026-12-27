#!/bin/bash
# Builds CallAudio and puts it on the phone. Usage: tools/call/build.sh
set -e; cd "$(dirname "$0")"; SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"; D=$(mktemp -d)
javac -nowarn --release 11 -cp "$SDK/platforms/android-36/android.jar" -d "$D" CallAudio.java 2>&1 | grep -v '^Note' || true
"$SDK"/build-tools/36.0.0/d8 --min-api 33 --lib "$SDK/platforms/android-36/android.jar" --output "$D/call.jar" "$D"/*.class
adb push "$D/call.jar" /data/local/tmp/infina-call.jar >/dev/null
