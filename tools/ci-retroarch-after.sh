#!/bin/sh
# After the launch test: where is RetroArch stuck, and does a plain shell launch (like ES-DE's) work?
adb root; sleep 3; adb wait-for-device
P=$(adb shell pidof com.retroarch | tr -d '\r')
echo "== RetroArch pid: $P"
[ -n "$P" ] && adb shell "debuggerd -b $P" > ra-stacks.txt 2>&1
grep -nE '^"|#0[0-9] ' ra-stacks.txt | head -120
echo "== window focus"; adb shell dumpsys window | grep -iE 'mCurrentFocus|mFocusedApp' | head
echo "== control: shell launch, fresh"
adb shell am force-stop com.retroarch; adb logcat -c
adb shell am start -W -n com.retroarch/com.retroarch.browser.retroactivity.RetroActivityFuture -e ROM "'/sdcard/ROMs/gb/Lumen Test (World).gb'" -e LIBRETRO /data/data/com.retroarch/cores/gambatte_libretro_android.so -e CONFIGFILE /storage/emulated/0/Android/data/com.retroarch/files/retroarch.cfg --activity-clear-task --activity-clear-top
sleep 15
adb exec-out screencap -p > shots/31-control-shell-launch.png
adb logcat -d | grep -E 'RetroArch|libretro|DEBUG|F libc' | cut -c1-260 | head -150
P=$(adb shell pidof com.retroarch | tr -d '\r'); [ -n "$P" ] && adb shell "debuggerd -b $P" > ra-stacks-control.txt 2>&1
grep -nE '^"|#0[0-9] ' ra-stacks-control.txt | head -60
adb unroot
