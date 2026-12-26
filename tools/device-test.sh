#!/bin/bash
# Build, install the dev app in place and run the on-device tests. Never uninstalls, unlike connectedAndroidTest,
# which would wipe its Linux install. The real app is not touched. The phone must be unlocked.
set -e; cd "$(dirname "$0")/.."
export ANDROID_ADB_SERVER_PORT=${ANDROID_ADB_SERVER_PORT:-5047} JAVA_HOME=${JAVA_HOME:-/opt/homebrew/opt/openjdk@25/libexec/openjdk.jdk/Contents/Home}
./gradlew -q assembleDev assembleDevAndroidTest :app:testDevUnitTest :runtime:testDebugUnitTest :terminal-emulator:testDebugUnitTest
adb install -r app/build/outputs/apk/dev/app-dev.apk | tail -1
adb install -r app/build/outputs/apk/androidTest/dev/app-dev-androidTest.apk | tail -1
for c in ProjectTest TerminalTest; do # TerminalTest resets Linux, so it goes last
  adb shell am instrument -w -e class dev.infina.$c dev.infinna.spike.dev.test/androidx.test.runner.AndroidJUnitRunner
done
