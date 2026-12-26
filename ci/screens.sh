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

# 1) Uygulama, açık tema (ilk açılışta WebView geç hazırlanıyor: bekle)
night no
adb shell am start -W -n $PKG/.MainActivity > /dev/null
sleep 10
shot app_light_1
adb shell input swipe 540 1900 540 500 600
sleep 2
shot app_light_2
adb shell input swipe 540 1900 540 500 600
sleep 2
shot app_light_3

# 2) Widget görünümleri: verilen dp boyutunda seçilen görünüm
#    a: Android belgesindeki 4×1, 2×2, 4×2   b: Pixel 6'daki 2×2, 4×2   c/d: Pixel 6'daki 4×3, 4×4
preview prev_light_a "276x102,130x220,276x220"
preview prev_light_b "176x222,368x223"
preview prev_light_c "368x340,276x338"
preview prev_light_d "368x456"
preview prev_long_word "130x220,176x222,368x223" 59 0
preview prev_long_example_a "276x220,368x223" 229 0
preview prev_long_example_b "276x338,130x220" 229 0
preview prev_long_meaning "176x222,368x340" 102 0
preview prev_long_single "130x220,176x222" 70 0
adb shell settings put system font_scale 1.3
sleep 2
preview prev_font130_a "176x222,368x223"
preview prev_font130_b "368x340"
adb shell settings put system font_scale 1.0
sleep 2

# 3) Koyu tema
night yes
adb shell am start -W --activity-clear-task -n $PKG/.MainActivity > /dev/null
sleep 5
shot app_dark_1
preview prev_dark_a "176x222,368x223"
preview prev_dark_b "368x456"

# 4) Gerçek ana ekran: telefonun "ana ekrana ekle" penceresiyle widget ekle
night no
adb shell input keyevent KEYCODE_HOME
sleep 3
pin medium
pin small
pin large
next_page() { adb shell input swipe 900 1200 150 1200 400; sleep 2; }
adb shell input keyevent KEYCODE_HOME
sleep 2
next_page; shot home_p2_light
next_page; shot home_p3_light
night yes
adb shell input keyevent KEYCODE_HOME
sleep 3
next_page; shot home_p2_dark
next_page; shot home_p3_dark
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
sleep 2
next_page; shot home_p2_tomorrow
adb shell date

# 6) Widget'a dokununca uygulama açılmalı
adb shell input keyevent KEYCODE_HOME
sleep 2
next_page
adb shell input tap 540 560
sleep 5
shot widget_tap_opens_app
adb shell dumpsys activity activities | grep -E "mResumedActivity|topResumedActivity" > "$OUT/resumed_after_tap.txt" 2>&1 || true

# 7) Kullanıcıya gidecek sürüm (release) eskisinin üzerine kurulur; widget'lar yerinde kalmalı
adb install -r dist/GununKelimesi.apk && log "release installed"
sleep 4
adb shell input keyevent KEYCODE_HOME
sleep 2
next_page; shot home_p2_after_release_install
adb shell am start -W -n $PKG/.MainActivity > /dev/null
sleep 6
shot app_release

# 7b) Kilit ekranı bildirimi (uygulamadaki düğmeye gerçekten dokunarak)
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS
adb shell am start -W -n $PKG/.MainActivity > /dev/null
sleep 5
adb shell input swipe 540 2000 540 300 500
sleep 1
adb shell input swipe 540 2000 540 300 500
sleep 2
adb shell uiautomator dump /sdcard/ui2.xml > /dev/null 2>&1
adb pull /sdcard/ui2.xml "$OUT/ui_note.xml" > /dev/null 2>&1
XY=$(python3 - "$OUT/ui_note.xml" <<'PY'
import re, sys, xml.etree.ElementTree as ET
for n in ET.parse(sys.argv[1]).getroot().iter("node"):
    if "Kilit ekranında göster" in ((n.get("content-desc") or "") + (n.get("text") or "")) and n.get("clickable") == "true":
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds"))); print((x1 + x2) // 2, (y1 + y2) // 2); break
PY
)
log "note toggle at: $XY"
[ -z "$XY" ] && XY="926 1149"  # WebView erişilebilirlik ağacı boşsa: ekran görüntüsündeki konum
adb shell input tap $XY
sleep 3
shot app_note_switch
adb shell svc power stayon false
adb shell input keyevent KEYCODE_POWER
sleep 3
adb shell input keyevent KEYCODE_WAKEUP
sleep 4
shot lockscreen_light
night yes
adb shell input keyevent KEYCODE_POWER
sleep 3
adb shell input keyevent KEYCODE_WAKEUP
sleep 4
shot lockscreen_dark
night no
adb shell wm dismiss-keyguard
sleep 2
adb shell cmd statusbar expand-notifications
sleep 3
shot shade_note
adb shell cmd statusbar collapse
adb shell dumpsys notification --noredact | grep -B2 -A12 "gununkelimesi" > "$OUT/notification.txt" 2>&1 || true

# 8) Kayıtlar
adb shell dumpsys alarm | grep -B3 -A10 "$PKG" > "$OUT/alarm.txt" 2>&1 || true
adb shell dumpsys appwidget > "$OUT/appwidget.txt" 2>&1 || true
adb logcat -d > "$OUT/logcat_full.txt" 2>&1 || true
grep -E "GununKelimesi|AndroidRuntime|FATAL|$PKG" "$OUT/logcat_full.txt" | tail -400 > "$OUT/logcat.txt" || true
rm -f "$OUT/logcat_full.txt"
ls -la "$OUT"
exit 0
