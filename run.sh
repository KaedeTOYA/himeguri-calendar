#!/bin/sh
# エミュレータを起動（未起動なら）し、アプリをビルドして入れて起動する
set -e
# 環境変数があればそれを使い、なければ Homebrew の既定の場所
export JAVA_HOME="${JAVA_HOME:-/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk/Contents/Home}"
export ANDROID_HOME="${ANDROID_HOME:-/opt/homebrew/share/android-commandlinetools}"
ADB="$ANDROID_HOME/platform-tools/adb"
cd "$(dirname "$0")"

if ! "$ADB" devices | grep -q "device$"; then
  echo "エミュレータを起動します..."
  nohup "$ANDROID_HOME/emulator/emulator" -avd Pixel_API35 >/dev/null 2>&1 &
  "$ADB" wait-for-device
  until [ "$("$ADB" shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = "1" ]; do sleep 2; done
fi

# 配布用の鍵で署名したリリース版を入れる（配った版と同じ署名なので上書き更新できる）
./gradlew installRelease
"$ADB" shell am start -n app.himeguri/.MainActivity
