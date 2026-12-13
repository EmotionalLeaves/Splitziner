#!/bin/sh
# After the launch test: find out what RetroArch needs to read a game file, one fix at a time.
adb root; sleep 3; adb wait-for-device
ROM="/sdcard/ROMs/gb/Lumen Test (World).gb"
launch() {
  adb shell am force-stop com.retroarch; adb logcat -c
  adb shell am start -W -n com.retroarch/com.retroarch.browser.retroactivity.RetroActivityFuture -e ROM "'$ROM'" -e LIBRETRO /data/data/com.retroarch/cores/gambatte_libretro_android.so -e CONFIGFILE /storage/emulated/0/Android/data/com.retroarch/files/retroarch.cfg --activity-clear-task --activity-clear-top >/dev/null
  sleep 10
  adb exec-out screencap -p > "shots/32-$1.png"
  L=$(adb logcat -d | grep -E 'RetroArch' | grep -E 'Content|Video|Could not|Core\]' | cut -c33-200)
  if echo "$L" | grep -q 'Could not read'; then echo "RESULT $1: cannot read game"; else echo "RESULT $1: read OK"; fi
  echo "$L" | head -12
}
echo "== file"; adb shell ls -lZ "'$ROM'"
echo "== permissions before"; adb shell dumpsys package com.retroarch | grep -iE 'EXTERNAL_STORAGE|restrict' | head -20
echo "== appops before"; adb shell appops get com.retroarch | head -30
launch 0-as-installed
echo "== applying prepare-emulator.sh"
adb push app/src/main/assets/prepare-emulator.sh /data/local/tmp/prep.sh
adb shell sh -x /data/local/tmp/prep.sh com.retroarch 2>&1 | tail -30
echo "== permissions after"; adb shell dumpsys package com.retroarch | grep -iE 'EXTERNAL_STORAGE|restrict' | head -20
echo "== appops after"; adb shell appops get com.retroarch | head -30
launch 1-after-prepare
echo "== game in Download instead"; adb shell cp "'$ROM'" /sdcard/Download/t.gb; ROM=/sdcard/Download/t.gb; launch 2-download-folder
adb unroot
