#!/usr/bin/env bash
# Emülatörde uygulamayı ve widget'ları çalıştırıp ekran görüntüsü alır (GitHub Actions'ta).
set -u
PKG=com.mehmetbezenk.gununkelimesi
OUT=shots
mkdir -p "$OUT"
log() { echo "== $*"; }
shot() { adb exec-out screencap -p > "$OUT/$1.png"; log "shot $1"; }
night() { adb shell cmd uimode night "$1"; sleep 3; }
preview() { # ad boyutlar [kelime-sırası] [dilim]
  local extra=""
  [ -n "${3:-}" ] && extra="$extra --ei slot $3"
  [ -n "${4:-}" ] && extra="$extra --ei part $4"
  adb shell am start -W --activity-clear-task -n $PKG/.WidgetPreviewActivity --es sizes "$2" $extra > /dev/null
  sleep 3
  shot "$1"
}
pin() { # small | medium | large
  adb shell am start -W --activity-clear-task -n $PKG/.WidgetPreviewActivity --es pin "$1" > /dev/null
  sleep 4
  adb shell uiautomator dump /sdcard/ui.xml > /dev/null 2>&1
  adb pull /sdcard/ui.xml "$OUT/ui_pin_$1.xml" > /dev/null 2>&1
  shot "pin_dialog_$1"
  local xy
  xy=$(python3 ci/find_button.py "$OUT/ui_pin_$1.xml")
  log "pin $1 -> button at: $xy"
  if [ -n "$xy" ]; then adb shell input tap $xy; sleep 4; fi
  adb shell input keyevent KEYCODE_HOME
  sleep 3
}

adb wait-for-device
for i in $(seq 1 90); do
  [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = "1" ] && break
  sleep 2
done
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell settings put system screen_off_timeout 1800000
adb shell svc power stayon true
adb shell settings put global auto_time 0
adb install -r app/build/outputs/apk/debug/app-debug.apk
sleep 2
adb logcat -c

# 1) Uygulama, açık tema
night no
adb shell am start -W -n $PKG/.MainActivity > /dev/null
sleep 5
shot app_light_1
adb shell input swipe 540 1900 540 500 600
sleep 2
shot app_light_2
adb shell input swipe 540 1900 540 500 600
sleep 2
shot app_light_3

# 2) Widget görünümleri (sistemin seçeceği görünüm, gerçek dp boyutlarında)
preview prev_light_a "276x102,130x220,276x220"
preview prev_light_b "276x338,130x102,276x52"
preview prev_light_c "276x456,349x220"
preview prev_light_d "380x250,380x390"
preview prev_long_word "130x220,276x220,276x102" 59 0
preview prev_long_example "276x220,276x338" 229 0
preview prev_long_meaning "130x220,276x338,276x456" 102 0
adb shell settings put system font_scale 1.3
sleep 2
preview prev_font130 "130x220,276x220,276x338"
adb shell settings put system font_scale 1.0
sleep 2

# 3) Koyu tema
night yes
adb shell am start -W --activity-clear-task -n $PKG/.MainActivity > /dev/null
sleep 5
shot app_dark_1
preview prev_dark_a "276x102,130x220,276x220"
preview prev_dark_b "276x338,276x456"

# 4) Gerçek ana ekran: telefonun "ana ekrana ekle" penceresiyle widget ekle
night no
adb shell input keyevent KEYCODE_HOME
sleep 3
shot home_before
pin medium
shot home_medium
pin small
shot home_small_medium
pin large
shot home_large
adb shell input swipe 900 1200 150 1200 400
sleep 2
shot home_page2
adb shell input swipe 150 1200 900 1200 400
sleep 2
night yes
adb shell input keyevent KEYCODE_HOME
sleep 4
shot home_dark
night no
adb shell input keyevent KEYCODE_HOME
sleep 3

# 5) Saat ileri alınınca (yarın 08:30) widget yeni kelimeye ve 2. örneğe geçmeli
TOMORROW=$(adb shell 'date -d @$(( $(date +%s) + 86400 )) +%Y-%m-%d' | tr -d '\r')
log "tomorrow: $TOMORROW"
T_MS=$(python3 -c "import datetime,sys; d=datetime.datetime.strptime(sys.argv[1]+' 08:30','%Y-%m-%d %H:%M'); print(int(d.replace(tzinfo=datetime.timezone.utc).timestamp()*1000))" "$TOMORROW")
adb shell cmd alarm set-time "$T_MS" || (adb root && sleep 3 && adb shell "date @$((T_MS/1000))")
sleep 8
adb shell input keyevent KEYCODE_HOME
sleep 3
shot home_after_time_change
adb shell date

# 6) Kayıtlar
adb shell dumpsys alarm | grep -B3 -A10 "$PKG" > "$OUT/alarm.txt" 2>&1 || true
adb shell dumpsys appwidget > "$OUT/appwidget.txt" 2>&1 || true
adb logcat -d > "$OUT/logcat_full.txt" 2>&1 || true
grep -E "GununKelimesi|AndroidRuntime|FATAL|$PKG" "$OUT/logcat_full.txt" | tail -400 > "$OUT/logcat.txt" || true
rm -f "$OUT/logcat_full.txt"
ls -la "$OUT"
exit 0
