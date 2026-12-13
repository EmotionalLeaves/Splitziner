#!/bin/sh
# Installs RetroArch (x86_64 build) and the gambatte core on the CI emulator. Prints what it did.
set -x
B=https://buildbot.libretro.com
V=$(curl -fsSL $B/stable/ | grep -oE 'stable/[0-9]+\.[0-9]+\.[0-9]+/' | grep -oE '[0-9]+\.[0-9]+\.[0-9]+' | sort -t. -k1,1n -k2,2n -k3,3n | tail -1)
echo "newest stable: $V"
ok=
for u in "$B/stable/$V/android/RetroArch.apk" "$B/nightly/android/RetroArch.apk" "$B/stable/$V/android/RetroArch_x86_64.apk"; do
  rm -f ra.apk
  curl -fsSL -o ra.apk "$u" || continue
  unzip -l ra.apk | grep -q 'lib/x86_64/' || { echo "no x86_64 in $u"; continue; }
  adb install -r -g ra.apk && { ok=1; echo "installed $u"; break; }
done
[ -n "$ok" ] || { echo "RetroArch could not be installed"; exit 1; }
adb shell appops set com.retroarch MANAGE_EXTERNAL_STORAGE allow
adb shell pm grant com.retroarch android.permission.POST_NOTIFICATIONS 2>/dev/null
for c in gambatte mgba mesen snes9x genesis_plus_gx; do curl -fsSL -o core.zip "$B/nightly/android/latest/x86_64/${c}_libretro_android.so.zip" && unzip -o core.zip; done
adb root; sleep 3; adb wait-for-device
for so in *_libretro_android.so; do adb push "$so" /data/local/tmp/; done
adb shell 'mkdir -p /data/data/com.retroarch/cores && cp /data/local/tmp/*_libretro_android.so /data/data/com.retroarch/cores/ && u=$(stat -c %u /data/data/com.retroarch) && chown -R $u:$u /data/data/com.retroarch/cores && chmod 755 /data/data/com.retroarch/cores && chmod 644 /data/data/com.retroarch/cores/* && restorecon -R /data/data/com.retroarch/cores; ls -l /data/data/com.retroarch/cores'
# Turn on RetroArch's own logging (off by default) so the test can see what it does, plus the
# network commands Lumen's in-game menu uses (Lumen adds those itself with root).
adb shell 'd=/data/media/0/Android/data/com.retroarch/files; mkdir -p $d && printf "log_verbosity = \"true\"\nfrontend_log_level = \"0\"\nlibretro_log_level = \"0\"\nlog_to_file = \"false\"\nnetwork_cmd_enable = \"true\"\nnetwork_cmd_port = \"55355\"\n" > $d/retroarch.cfg && u=$(stat -c %u /data/data/com.retroarch) && chown -R $u:$u /data/media/0/Android/data/com.retroarch && cat $d/retroarch.cfg'
# --- What does RetroArch see? (SELinux enforcing, like the handheld) ---
echo "== selinux: $(adb shell getenforce)"
adb shell 'ls -lZ /data/data/com.retroarch/ /data/data/com.retroarch/cores/ 2>&1 | head -30'
adb shell 'stat -c "%C %U %n" /data/data/com.retroarch /data/data/com.retroarch/cores /data/data/com.retroarch/cores/* 2>&1 | head'
adb shell am force-stop com.retroarch
adb shell am start -n com.retroarch/com.retroarch.browser.mainmenu.MainMenuActivity
sleep 12
adb shell "grep -E '^(libretro_directory|libretro_info_path|core_assets_directory|core_updater_buildbot|menu_driver)' /data/media/0/Android/data/com.retroarch/files/retroarch.cfg"
mkdir -p shots; adb exec-out screencap -p > shots/50-ra-menu.png
H="$(adb shell pm path io.github.emotionalleaves.lumen | head -1 | sed 's/^package://; s/base.apk$//' | tr -d '\r')lib/x86_64/liblumenkeys.so"
adb shell "$H 28"; sleep 3
adb exec-out screencap -p > shots/51-ra-after-enter.png
adb shell "$H 45"; sleep 3
adb exec-out screencap -p > shots/52-ra-after-x.png
adb shell "$H 1"; sleep 1
adb logcat -d | grep -E 'RetroArch' | grep -iE 'core info|Core\]|cores|libretro_directory|info' | cut -c33-200 | tail -25
adb shell am force-stop com.retroarch
# --- A core added after RetroArch built its cache (the handheld's order) ---
curl -fsSL -o fc.zip "$B/nightly/android/latest/x86_64/fceumm_libretro_android.so.zip" && unzip -o fc.zip
adb push fceumm_libretro_android.so /data/local/tmp/
adb shell 'cp /data/local/tmp/fceumm_libretro_android.so /data/data/com.retroarch/cores/ && u=$(stat -c %u /data/data/com.retroarch) && chown $u:$u /data/data/com.retroarch/cores/fceumm_libretro_android.so && chmod 644 /data/data/com.retroarch/cores/fceumm_libretro_android.so; restorecon /data/data/com.retroarch/cores/fceumm_libretro_android.so'
for step in 53-with-old-cache 54-cache-cleared; do
  [ "$step" = 54-cache-cleared ] && adb shell rm -f /data/data/com.retroarch/info/core_info.cache
  adb shell am force-stop com.retroarch
  adb shell am start -n com.retroarch/com.retroarch.browser.mainmenu.MainMenuActivity >/dev/null
  sleep 10
  adb shell "$H 45"; sleep 3
  adb exec-out screencap -p > shots/$step.png
done
adb shell am force-stop com.retroarch
adb unroot; sleep 3; adb wait-for-device
adb shell pm list packages | grep retroarch
