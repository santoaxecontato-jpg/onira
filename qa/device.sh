#!/usr/bin/env bash
# Runs the agent on an emulator. Screen control is enabled the same way the user does it, but by adb.
set -euo pipefail
PKG=com.aiuniverse.nexus
mkdir -p qa-results
# A busy emulator can drop a connection; repeat only idempotent setup steps.
sh_() { for n in 1 2 3 4; do timeout 60 adb shell "$@" && return 0; sleep 6; done; return 1; }
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
# The slow emulator shows "Process system isn't responding" over the app under test. Hide those windows; a freeze of NEXUS itself is still caught at the end.
sh_ settings put global hide_error_dialogs 1; adb logcat -G 8M || true
adb install -r /tmp/fakes/claude.apk; adb install -r /tmp/fakes/lanterna.apk; adb install -r /tmp/fakes/zap.apk; adb install -r /tmp/fakes/loja.apk; adb push /tmp/fakes/caderno.apk /data/local/tmp/caderno.apk; adb shell pm grant com.whatsapp.w4b android.permission.POST_NOTIFICATIONS
sh_ appops set --uid $PKG MANAGE_EXTERNAL_STORAGE allow; sh_ appops set $PKG WRITE_SETTINGS allow
for p in READ_CALENDAR WRITE_CALENDAR RECORD_AUDIO POST_NOTIFICATIONS; do sh_ pm grant $PKG android.permission.$p; done
sh_ cmd notification allow_listener $PKG/$PKG.Avisos
( sleep 8; for i in 1 2 3 4 5 6 7 8 9; do sh_ settings put secure enabled_accessibility_services $PKG/$PKG.ScreenService; sh_ settings put secure accessibility_enabled 1; sh_ cmd notification post -t Fornecedor aviso$i Caixa$i || true; sleep 6; done ) &
adb shell am instrument -w $PKG.test/$PKG.AgentDeviceTest | tee qa-results/device.txt
wait
adb shell am start -W -n $PKG/.MainActivity; sleep 9; adb exec-out screencap -p > qa-results/android-home.png
echo "SCREEN_BEGIN"; base64 -w0 qa-results/android-home.png; echo; echo "SCREEN_END"
# The Agenda button left the main navigation; this touch is on "Painel", where it can be opened now.
adb shell input tap 303 678; sleep 5; adb exec-out screencap -p > qa-results/android-painel.png; echo "PAINEL_BEGIN"; base64 -w0 qa-results/android-painel.png; echo
# Unattended update: same key, higher version, NEXUS out of sight.
version() { adb shell dumpsys package $PKG | grep -m1 -oE 'versionCode=[0-9]+' | cut -d= -f2; }
BEFORE=$(version)
adb push /tmp/next.apk /data/local/tmp/next.apk
adb shell "run-as $PKG sh -c 'cat /data/local/tmp/next.apk > cache/nexus-update.apk'"
sh_ appops set --uid $PKG REQUEST_INSTALL_PACKAGES allow
adb shell input keyevent KEYCODE_HOME; sleep 3
timeout 80 adb shell am instrument -w -e mode update $PKG.test/$PKG.AgentDeviceTest || true
for _ in $(seq 20); do AFTER=$(version); [ "${AFTER:-0}" -gt "$BEFORE" ] && break; sleep 3; done
echo "UPDATE $BEFORE -> $AFTER"
if [ "$AFTER" -gt "$BEFORE" ]; then echo "PASS atualiza sozinho, sem toque na tela"; echo "UPDATE $BEFORE -> $AFTER" > qa-results/update.txt; else echo "FAIL atualização não entrou"; exit 1; fi
adb logcat -d -s AndroidRuntime:E chromium:W NEXUS_TEST:I > qa-results/logcat.txt || true
adb logcat -d -s ActivityTaskManager:* PackageInstaller:* UninstallerActivity:* | grep -i "lanterna\|DELETE\|packageinst" | tail -12 || true
adb logcat -d -s ActivityManager:E > qa-results/anr.txt || true
if grep -E "ANR in $PKG( |$)" qa-results/anr.txt; then echo "FAIL o NEXUS travou durante o teste"; exit 1; fi; grep -A1 "ANR in" qa-results/anr.txt | cut -c1-220 || true; echo "PASS o NEXUS não travou (outros processos do emulador: $(grep -c "ANR in" qa-results/anr.txt || true))"
grep -q DEVICE_TESTS_OK qa-results/device.txt
