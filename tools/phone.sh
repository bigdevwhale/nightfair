#!/usr/bin/env bash
# Helpers for the Mi 9 test phone (d7a925e6). Never touches the real app.nightfair install.
#   tools/phone.sh install          build + install the .dev build (-Popenall if OPENALL=1)
#   tools/phone.sh open <page>      start the .dev build on a page: caramel | play:gallery | pets | road | settings
#   tools/phone.sh shot <name>      screenshot to art/phone/<name>.png
#   tools/phone.sh done             stop the .dev build and bring PhoneBox back
set -e
export ANDROID_SERIAL=d7a925e6 MSYS_NO_PATHCONV=1
PKG=app.nightfair.dev
cd "$(dirname "$0")/.."
case "$1" in
  install)
    export JAVA_HOME="C:/Program Files/Android/Android Studio/jbr"
    ./gradlew assembleDebug -q ${OPENALL:+-Popenall}
    adb install -r app/build/outputs/apk/debug/app-debug.apk ;;
  open)
    adb shell am force-stop $PKG
    adb shell am start -n $PKG/app.nightfair.MainActivity ${2:+--es open "$2"} >/dev/null ;;
  shot)
    mkdir -p art/phone
    adb exec-out screencap -p > "art/phone/$2.png" ;;
  done)
    adb shell am force-stop $PKG
    adb shell monkey -p net.oxog.phonebox.deskpanel -c android.intent.category.LAUNCHER 1 >/dev/null 2>&1 ;;
esac
