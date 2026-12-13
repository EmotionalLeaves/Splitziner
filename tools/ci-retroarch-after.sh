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

echo "== network commands (in-game menu)"
launch 2-for-commands
adb shell "grep -E 'network_cmd|log_verbosity|config_save_on_exit' /data/media/0/Android/data/com.retroarch/files/retroarch.cfg"
echo "-- UDP sockets (55355 = D86B):"; adb shell "cat /proc/net/udp /proc/net/udp6 2>/dev/null | grep -i ':D86B'" || echo "nothing listening on 55355"
adb logcat -c
timeout 10 adb shell "echo -n SAVE_STATE | timeout 3 toybox nc -u -w 1 127.0.0.1 55355 </dev/null" || echo "(nc timed out)"; sleep 3
echo "-- after shell SAVE_STATE:"; adb logcat -d | grep -E 'RetroArch' | grep -iE 'state|command|network' | cut -c33-200 | head -10
echo "== hotkey variants (which key press does RetroArch notice?)"
launch 3-for-hotkeys
sleep 2
ST="/sdcard/ROMs/gb/Gambatte"
for v in "keyevent KEYCODE_F2" "keyevent --duration 300 KEYCODE_F2"; do
  adb logcat -c; adb shell "rm -rf '$ST'/*.state*" 2>/dev/null
  timeout 10 adb shell "input $v" 2>&1 | head -2
  sleep 3
  echo "HOTKEY [$v]: state files: $(adb shell "ls '$ST' 2>/dev/null | grep -c state")"
  adb logcat -d | grep -E 'RetroArch|Input' | cut -c33-180 | tail -6
done
echo "-- keyboard devices with KEY_F2:"
adb shell "getevent -pl 2>/dev/null" | grep -E "^add device|KEY_F2" | grep -B1 KEY_F2 | head -6
KB=$(adb shell "getevent -pl 2>/dev/null" | grep -E "^add device|KEY_F2" | grep -B1 KEY_F2 | grep -oE '/dev/input/event[0-9]+' | head -1)
echo "keyboard node: $KB"
if [ -n "$KB" ]; then
  adb logcat -c; adb shell "rm -rf '$ST'/*.state*" 2>/dev/null
  adb shell "sendevent $KB 1 60 1; sendevent $KB 0 0 0; sleep 0.3; sendevent $KB 1 60 0; sendevent $KB 0 0 0"
  sleep 3
  echo "HOTKEY [sendevent F2 on $KB]: state files: $(adb shell "ls '$ST' 2>/dev/null | grep -c state")"
  adb logcat -d | grep -E 'RetroArch' | cut -c33-180 | tail -6
fi
echo "== reinstall RetroArch with Lumen's reinstall script (as Settings → Reinstall emulators does)"
adb shell 'stat -c %Y /data/data/com.retroarch; ls /data/data/com.retroarch/cores | head -3'
adb push app/src/main/assets/reinstall-emulator.sh /data/local/tmp/re.sh
timeout 240 adb shell sh /data/local/tmp/re.sh com.retroarch; echo "REINSTALL exit $?"
adb shell pm list packages com.retroarch
adb shell 'ls /data/data/com.retroarch/cores 2>&1 | head -3'
if adb shell pm list packages com.retroarch | grep -q 'package:com.retroarch$'; then echo "RESULT reinstall: RetroArch back, data cleared"; else echo "RESULT reinstall: RetroArch MISSING"; fi
adb unroot
