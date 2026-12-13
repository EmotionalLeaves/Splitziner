#!/bin/sh
# Gives the CI emulator a working `su` for Lumen, like Magisk on the handheld: SELinux permissive, a root
# service, and a stand-in su the device tests point Lumen at.
adb root; sleep 3; adb wait-for-device
adb shell setenforce 0
adb shell 'mkdir -p /data/local/tmp/lumen-su/q && chmod 777 /data/local/tmp/lumen-su /data/local/tmp/lumen-su/q'
adb push tools/fakesu/su /data/local/tmp/lumen-su/su
adb push tools/fakesu/service.sh /data/local/tmp/lumen-su/service.sh
adb shell 'chmod 755 /data/local/tmp/lumen-su/su; setsid nohup sh /data/local/tmp/lumen-su/service.sh >/dev/null 2>&1 < /dev/null &'
sleep 1
adb shell 'echo "id" | sh /data/local/tmp/lumen-su/su -c id'
echo "root service: $(adb shell 'ps -A | grep -c service.sh')"
# Make RetroArch's settings look like a long-used handheld's: big (over the 64 KB pipe size that used to
# stall Lumen for 40 s) and holding the old risky settings early Lumen versions wrote.
adb shell 'f=/data/media/0/Android/data/com.retroarch/files/retroarch.cfg; u=$(stat -c %u /data/data/com.retroarch);
  printf "video_driver = \"vulkan\"\nsavestate_auto_load = \"true\"\nsavestate_auto_save = \"true\"\n" >> $f;
  i=0; while [ $i -lt 1500 ]; do echo "lumen_ci_padding_$i = \"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa\"" >> $f; i=$((i+1)); done;
  chown $u:$u $f; ls -l $f'
