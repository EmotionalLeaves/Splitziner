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
