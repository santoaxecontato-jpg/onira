#!/usr/bin/env bash
# Two tiny apps for the emulator: one to be uninstalled and a stand-in for the Claude app screen. They never leave the test machine.
set -euo pipefail
B=$(ls -d "$ANDROID_HOME"/build-tools/* | sort -V | tail -1); P=$(ls -d "$ANDROID_HOME"/platforms/android-* | sort -V | tail -1)/android.jar; O=/tmp/fakes; rm -rf $O; mkdir -p $O; cd "$(dirname "$0")"
keytool -genkeypair -storetype PKCS12 -keystore $O/k.p12 -storepass teste12 -alias t -keyalg RSA -validity 9 -dname CN=teste
make() { # name package label class
  mkdir -p "$O/$1/c" "$O/$1/d"; printf '<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="%s"><uses-sdk android:minSdkVersion="29" android:targetSdkVersion="33"/><application android:label="%s"><activity android:name="teste.%s" android:exported="true" android:launchMode="singleTask" android:windowSoftInputMode="adjustResize"><intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity></application></manifest>' "$2" "$3" "$4" > "$O/$1/AndroidManifest.xml"
  [ -z "${5:-}" ] || sed -i "s#<application#$5<application#" "$O/$1/AndroidManifest.xml"
  javac -nowarn --release 11 -cp "$P" -d "$O/$1/c" "$4.java"; "$B/d8" --lib "$P" --min-api 29 --output "$O/$1/d" $(find "$O/$1/c" -name '*.class')
  "$B/aapt2" link -I "$P" --manifest "$O/$1/AndroidManifest.xml" -o "$O/$1.u.apk"; (cd "$O/$1/d" && zip -qj "$O/$1.u.apk" classes.dex); "$B/zipalign" -f 4 "$O/$1.u.apk" "$O/$1.apk"; "$B/apksigner" sign --ks $O/k.p12 --ks-type PKCS12 --ks-pass pass:teste12 "$O/$1.apk"
}
make claude com.anthropic.claude Claude Conversa
make lanterna teste.lanterna "Lanterna Teste" Vazia
make zap com.whatsapp.w4b "WhatsApp Teste" Zap '<uses-permission android:name="android.permission.POST_NOTIFICATIONS"/>'
make loja teste.loja "Loja Teste" Loja
make caderno teste.caderno "Caderno Teste" Caderno
ls -la $O/*.apk
