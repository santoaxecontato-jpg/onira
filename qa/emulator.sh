#!/usr/bin/env bash
# Some hosted runners crash the emulator while it draws WebGL, so try each software renderer until the app survives.
set -uo pipefail
EMULATOR="$ANDROID_HOME/emulator/emulator"
booted() { for _ in $(seq 100); do [ "$(timeout 10 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && return 0; kill -0 "$EMU" 2>/dev/null || return 1; sleep 3; done; return 1; }
for GPU in swangle_indirect guest swiftshader_indirect; do
  echo "== renderer $GPU"
  "$EMULATOR" -avd tablet -no-window -no-audio -no-boot-anim -no-snapshot -wipe-data -gpu "$GPU" > "qa-results/emulator-$GPU.log" 2>&1 &
  EMU=$!
  if booted; then
    sleep 25
    timeout 90 adb install -r app/build/outputs/apk/debug/app-debug.apk
    timeout 60 adb shell am start -W -n com.aiuniverse.nexus/.MainActivity
    sleep 25
    if kill -0 $EMU 2>/dev/null && timeout 20 adb shell pidof com.aiuniverse.nexus; then
      timeout 1320 bash qa/device.sh; CODE=$?
      timeout 30 adb logcat -d -t 300 '*:E' > "qa-results/errors-$GPU.txt" 2>&1
      kill -0 $EMU 2>/dev/null && { kill $EMU; [ $CODE = 0 ] || tail -60 "qa-results/errors-$GPU.txt"; exit $CODE; }
    fi
  fi
  echo "emulator failed with $GPU"; tail -5 "qa-results/emulator-$GPU.log"
  kill -9 $EMU 2>/dev/null; pkill -9 -f qemu-system; timeout 10 adb kill-server; sleep 5
done
exit 1
