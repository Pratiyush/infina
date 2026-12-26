#!/bin/bash
# Usage: guest.sh ID TIMEOUT_SECONDS 'command'. Runs it in Debian as the app (not as adb shell) and prints the result.
export ANDROID_ADB_SERVER_PORT=${ANDROID_ADB_SERVER_PORT:-5047}
P=dev.infinna.spike.dev; B=$(printf %s "$3" | base64 | tr -d '\n')
adb shell "run-as $P rm -f files/out/$1.rc files/out/$1.log; am start-foreground-service -n $P/dev.infinna.TestService --es id $1 --es cmd $B >/dev/null
i=0; while [ \$i -lt $(($2*2)) ] && ! run-as $P test -f files/out/$1.rc; do sleep 0.5; i=\$((i+1)); done
echo \"== $1: \$(run-as $P cat files/out/$1.rc 2>/dev/null || echo TIMEOUT)\"; run-as $P tail -c 3500 files/out/$1.log"
