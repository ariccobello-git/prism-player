#!/usr/bin/env bash
# Runs inside the emulator: install, pair a fake list, play a remote-only tour from tour.txt, save screenshots.
set -u
OUT="$PWD/tvsim-out"; mkdir -p "$OUT"
APK=app/build/outputs/apk/debug/app-debug.apk
PKG=dev.red74.prismplayer
adb install -r "$APK" >/dev/null && echo installed
adb shell settings put global window_animation_scale 1; adb shell settings put global transition_animation_scale 1
adb shell wm size | tee "$OUT/wm.txt"; adb shell wm density >> "$OUT/wm.txt"; adb shell getprop ro.build.version.release >> "$OUT/wm.txt"
n=0
shot() { n=$((n+1)); adb exec-out screencap -p > "$OUT/$(printf %02d $n)-$1.png" </dev/null
  adb shell uiautomator dump /sdcard/u.xml </dev/null >/dev/null 2>&1; adb pull /sdcard/u.xml "$OUT/u.xml" >/dev/null 2>&1
  echo "== $n $1" >> "$OUT/focus.log"; python3 -I tools/tvsim/focus.py "$OUT/u.xml" >> "$OUT/focus.log"; }
key() { adb shell input keyevent "KEYCODE_$1" </dev/null; }
dump() { adb shell uiautomator dump /sdcard/u.xml </dev/null >/dev/null 2>&1; adb pull /sdcard/u.xml "$OUT/${1}.xml" >/dev/null 2>&1; }
adb logcat -c
adb shell monkey -p $PKG -c android.intent.category.LEANBACK_LAUNCHER 1 >/dev/null 2>&1
sleep 6; shot splash; sleep 8; shot home-empty; dump home-empty
while IFS= read -r line; do
  line="${line%%#*}"; [ -z "${line// }" ] && continue
  set -- $line
  case "$1" in
    key) shift; for k in "$@"; do key "$k"; sleep 0.7; done ;;
    wait) sleep "$2" ;;
    text) adb shell input text "$2" </dev/null ;;
    shot) shot "$2" ;;
    dump) dump "$2" ;;
    locale)
      # Changes the TV's language (needs a rootable emulator image), restarts the framework and reopens the app.
      adb root </dev/null >/dev/null 2>&1; sleep 3
      adb shell setprop persist.sys.locale "$2" </dev/null
      adb shell stop </dev/null; sleep 3; adb shell start </dev/null
      adb wait-for-device </dev/null
      until [ "$(adb shell getprop sys.boot_completed </dev/null | tr -d '\r')" = 1 ]; do sleep 2; done
      sleep 12
      adb shell monkey -p $PKG -c android.intent.category.LEANBACK_LAUNCHER 1 </dev/null >/dev/null 2>&1
      sleep 12 ;;
    gfxreset) adb shell dumpsys gfxinfo $PKG reset </dev/null >/dev/null ;;
    gfx) adb shell dumpsys gfxinfo $PKG </dev/null | grep -E "Total frames|Janky|50th|90th|95th|99th" > "$OUT/gfx-$2.txt" ;;
    pair)
      dump pairscreen
      if r=$(python3 -I tools/tvsim/pair.py "$OUT/pairscreen.xml"); then
        set -- $r; adb forward tcp:18080 tcp:$1
        curl -s -o "$OUT/pair-result.html" -w "pair http %{http_code}\n" -X POST http://127.0.0.1:18080/submit \
          --data-urlencode "c=$2" --data-urlencode "n=Lista Prova" --data-urlencode "u=http://10.0.2.2:8099/get.php?username=demo&password=demo&type=m3u_plus"
      else echo "pair: code not found in UI dump"; fi ;;
  esac
done < tools/tvsim/tour.txt
adb logcat -d -v time '*:E' > "$OUT/logcat-errors.txt"
adb logcat -d -v time | grep -iE "AndroidRuntime|ANR in|Skipped [0-9]+ frames|Davey" > "$OUT/logcat-jank.txt"
echo done
