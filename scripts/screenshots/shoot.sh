#!/usr/bin/env bash
# Takes the store screenshots on a running emulator: sets a phone PIN (Mandat opens only on a phone
# with a screen lock), installs the debug APK, asks for the invented demo base (DemoActivity, loaded
# when Mandat is unlocked) and photographs the eight store screens in Ukrainian and in English into
# fastlane/.../phoneScreenshots: Today, matters, privacy and security, review, time and the calendar,
# Today at night, the look, About.
# Then, for review only (review/, never in the store): a narrow phone with a large font and a tablet.
#   bash scripts/screenshots/shoot.sh path/to/app-debug.apk
set -euo pipefail
APK="$1"; PKG=ua.mandat; HERE="$(cd "$(dirname "$0")" && pwd)"; ROOT="$HERE/../.."
TMP="$(mktemp -d)"; PIN=1590

adb shell locksettings set-pin "$PIN" >/dev/null
# The phone's own time 14:05 today, as on the status bar, so «now» in Mandat matches the clock
adb root >/dev/null; sleep 3
adb shell settings put global auto_time 0
adb shell "date $(date -u +%m%d)1405$(date -u +%Y).00" >/dev/null
adb install -r "$APK" >/dev/null
# A tidy status bar: fixed clock (24-hour), full battery, no notifications.
adb shell settings put system time_12_24 24
adb shell settings put global sysui_demo_allowed 1
demo() { adb shell am broadcast -a com.android.systemui.demo -e command "$@" >/dev/null; }
demo enter; demo clock -e hhmm 1405; demo battery -e level 100 -e plugged false
demo network -e wifi show -e level 4; demo network -e mobile show -e level 4; demo notifications -e visible false

dump() { adb shell rm -f /sdcard/ui.xml >/dev/null 2>&1 || true; rm -f "$TMP/ui.xml"; adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1 || true; adb pull /sdcard/ui.xml "$TMP/ui.xml" >/dev/null 2>&1 || true; }
tap() {
  for i in 1 2 3 4 5; do
    dump
    if XY=$(python3 "$HERE/find.py" "$TMP/ui.xml" "$1"); then adb shell input tap $XY; sleep 2; return 0; fi
    sleep 2
  done
  echo "::error::'$1' not found on screen"; grep -o 'text="[^"]\{1,40\}\|content-desc="[^"]\{1,40\}' "$TMP/ui.xml" | head -40 || true
  adb exec-out screencap -p > "$OUT/missing.png" || true; return 1
}
# Taps the label only if it is on screen (an optional reminder), quietly
tap_if() { dump; if XY=$(python3 "$HERE/find.py" "$TMP/ui.xml" "$1"); then adb shell input tap $XY; sleep 2; fi; return 0; }
shot() { sleep 2; adb exec-out screencap -p > "$OUT/$1.png"; echo "shot $LANG_DIR/$1"; }
up() { adb shell input swipe 540 1900 540 $((1900 - ${UP_DY:-1000})) 800; sleep 2; }
to_top() {  # label [target y]
  local TARGET="${2:-380}"
  for i in $(seq 1 ${MAX_UP:-15}); do
    dump
    if XY=$(python3 "$HERE/find.py" "$TMP/ui.xml" "$1"); then
      Y=${XY#* }
      # Too near the bottom edge: a drag from there is the system's «Home» gesture, so scroll first
      if [ "$Y" -gt 2000 ]; then up; continue; fi
      if [ "$Y" -gt $((TARGET + 40)) ]; then adb shell input swipe 540 "$Y" 540 "$TARGET" 900; fi
      sleep 2; return 0
    fi
    up
  done
  adb exec-out screencap -p > "$OUT/missing.png" || true
  grep -o 'text="[^"]\{1,40\}' "$TMP/ui.xml" | head -40 || true
  echo "::error::'$1' not found while scrolling"; return 1
}
back() { adb shell input keyevent KEYCODE_BACK; sleep 2; }
# The phone's lock screen (after the restart that changes the language): wake, swipe away, PIN
unlock_phone() {
  adb shell input keyevent KEYCODE_WAKEUP; sleep 1; adb shell wm dismiss-keyguard; sleep 2
  adb shell input text "$PIN"; adb shell input keyevent KEYCODE_ENTER; sleep 4
}
# The phone's own lock prompt: the PIN, as a person types it
enter_pin() { sleep 3; adb shell input text "$PIN"; adb shell input keyevent KEYCODE_ENTER; sleep 6; }
# Mandat opens locked after every start and asks for the phone's PIN at once (the system prompt
# «Open Mandat»); its own «Unlock» button is there only if that prompt was dismissed.
start_app() {
  adb shell am force-stop $PKG; adb shell am start -W -n $PKG/.ui.MainActivity >/dev/null; sleep 5
  unlock_app
}
unlock_app() {
  dump
  if python3 "$HERE/find.py" "$TMP/ui.xml" "$(s ${RES:-values} unlock)" >/dev/null || python3 "$HERE/find.py" "$TMP/ui.xml" "$(s ${RES:-values} first_run_start)" >/dev/null; then
    tap_if "$(s ${RES:-values} unlock)"; tap_if "$(s ${RES:-values} first_run_start)"
  fi
  enter_pin
}

s() { grep -o "name=\"$2\">[^<]*" "$ROOT/app/src/main/res/$1/strings.xml" | cut -d'>' -f2 | sed "s/\\\\'/'/g"; }

run() {
  local LOCALE="$1" RES="$3"; LANG_DIR="$2"
  OUT="$ROOT/fastlane/metadata/android/$LANG_DIR/images/phoneScreenshots"
  rm -rf "$OUT"; mkdir -p "$OUT"
  adb shell am force-stop $PKG
  # The whole phone in this language, as people have it (a restart of the Android framework).
  adb root >/dev/null; sleep 3
  adb shell "setprop persist.sys.locale $LOCALE; setprop ctl.restart zygote"
  sleep 10; adb wait-for-device
  for i in $(seq 1 60); do [ "$(adb shell getprop sys.boot_completed | tr -d '\r')" = 1 ] && break; sleep 3; done
  sleep 15
  unlock_phone
  demo enter; demo clock -e hhmm 1405; demo notifications -e visible false
  adb shell cmd uimode night no >/dev/null
  # Asks for the demo base; it is loaded as soon as Mandat is unlocked
  adb shell am start -W -n $PKG/.DemoActivity >/dev/null; sleep 5
  unlock_app
  # Opened once more, so every screen reads the demo base; the backup reminder is put off
  start_app; start_app; tap_if "$(s $RES backup_due_later)"
  shot 01_today
  tap "$(s $RES tab_matters)"; shot 02_matters
  tap "$(s $RES tab_review)"; sleep 3; shot 04_review
  tap "$(s $RES tab_time)"; sleep 3; shot 05_time
  tap "$(s $RES options)"; tap "$(s $RES opt_privacy)"; sleep 2; shot 03_privacy
  back
  adb shell cmd uimode night yes >/dev/null; start_app; tap_if "$(s $RES backup_due_later)"; shot 06_today_night
  adb shell cmd uimode night no >/dev/null; start_app
  tap "$(s $RES options)"; tap "$(s $RES opt_look)"; sleep 2; shot 07_look
  # About is the last group: opened, then the page scrolled to its end
  MAX_UP=4 to_top "$(s $RES about_title)" 300 || true; tap "$(s $RES about_title)"; sleep 2; up; up; shot 08_about
  # A failed look for a label leaves a picture for the log; it never goes to the store
  rm -f "$OUT/missing.png"
}

# For review: a narrow phone with a large font, and a tablet by day and at night.
review() {
  local RES=values
  OUT="$ROOT/review"; rm -rf "$OUT"; mkdir -p "$OUT"
  adb shell settings put system font_scale 1.3; adb shell wm density 480   # about 360 dp wide
  start_app; shot narrow_big_font_today
  tap "$(s $RES tab_matters)" || true; shot narrow_big_font_matters
  adb shell settings put system font_scale 2.0; start_app; shot narrow_font_2x_today
  adb shell settings put system font_scale 1.0; adb shell wm size 1600x2560; adb shell wm density 320
  start_app; shot tablet_today
  tap "$(s $RES tab_time)" || true; sleep 3; shot tablet_time
  adb shell cmd uimode night yes >/dev/null; start_app; shot tablet_today_night
  adb shell cmd uimode night no >/dev/null
  adb shell wm size 2560x1600; start_app; shot tablet_landscape_today
  adb shell wm size reset; adb shell wm density reset
}

run uk-UA uk values-uk
run en-US en-US values
LANG_DIR=review review
