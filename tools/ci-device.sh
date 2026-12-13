#!/bin/bash
# Everything run on the CI emulator, in one shell (the emulator step runs each workflow line on its own).
adb logcat -c
RES=app/build/outputs/androidTest-results/connected/release
./gradlew --no-daemon -PnoUpdates=true -PdeviceTest=true :app:connectedReleaseAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=io.github.emotionalleaves.lumen.ScreensTest -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true > device-output.txt 2>&1; echo $? > device-exit.txt
tail -40 device-output.txt
mkdir -p results; cp $RES/*.xml results/screens.xml 2>/dev/null || true
mkdir -p shots; adb pull /sdcard/Android/data/io.github.emotionalleaves.lumen/files/shots/. shots/ || true
adb logcat -d > logcat.txt || true
# Install RetroArch and its Game Boy core, then start a real game through Lumen.
sh tools/ci-retroarch.sh > retroarch-setup.txt 2>&1 || true
cat retroarch-setup.txt
adb logcat -c
./gradlew --no-daemon -PnoUpdates=true -PdeviceTest=true :app:connectedReleaseAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=io.github.emotionalleaves.lumen.RetroArchLaunchTest -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true > device-output-ra.txt 2>&1; echo $? > device-exit-ra.txt
tail -40 device-output-ra.txt
cp $RES/*.xml results/retroarch.xml 2>/dev/null || true
adb logcat -d > logcat-retroarch.txt || true
# With root, like the Retroid: a stand-in su for Lumen, then the rooted launch test.
sh tools/ci-root.sh > root-setup.txt 2>&1 || true
cat root-setup.txt
adb logcat -c
./gradlew --no-daemon -PnoUpdates=true -PdeviceTest=true :app:connectedReleaseAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=io.github.emotionalleaves.lumen.RootedLaunchTest -Pandroid.injected.androidTest.leaveApksInstalledAfterRun=true > device-output-root.txt 2>&1
tail -30 device-output-root.txt
cp $RES/*.xml results/rooted.xml 2>/dev/null || true
adb logcat -d > logcat-rooted.txt || true
grep -E "ROOTED" logcat-rooted.txt | cut -c1-500 | head -80 || true
timeout 600 sh tools/ci-retroarch-after.sh > retroarch-after.txt 2>&1 || true
grep -q "KEYS save: WORKS" retroarch-after.txt && grep -q "KEYS load: WORKS" retroarch-after.txt || { echo "In-game menu key presses didn't reach RetroArch:"; grep -A6 "== Lumen key helper" retroarch-after.txt; echo 1 > device-exit.txt; }
grep -q "RESULT reinstall: RetroArch back" retroarch-after.txt || { echo "Reinstall emulators script failed on the device:"; grep -A8 "== reinstall" retroarch-after.txt; echo 1 > device-exit.txt; }
head -c 60000 retroarch-after.txt
grep -E "RALAUNCH" logcat-retroarch.txt | cut -c1-400 | head -120 || true
adb pull /sdcard/Android/data/io.github.emotionalleaves.lumen/files/shots/. shots/ || true
# Gradle can report success when the test process crashes, so check the results ourselves.
S=$(cat results/screens.xml 2>/dev/null); R=$(cat results/retroarch.xml 2>/dev/null)
if [ -z "$S" ] || echo "$S" | grep -qE 'failures="[1-9]|testRunFailed' || ! echo "$S" | grep -q 'walkThroughEveryScreen'; then echo "Screen tests did not really pass:"; echo "$S" | head -30; echo 1 > device-exit.txt; fi
O=$(cat results/rooted.xml 2>/dev/null)
if [ -z "$O" ] || echo "$O" | grep -qE 'failures="[1-9]|testRunFailed|<skipped' || ! echo "$O" | grep -q 'gbaGameWithRootLikeTheRetroid' || ! echo "$O" | grep -q 'brokenCoreMakesLumenFindAnother'; then echo "Rooted launch test did not really pass:"; echo "$O" | head -40; echo 1 > device-exit.txt; fi
if [ -z "$R" ] || echo "$R" | grep -qE 'failures="[1-9]|testRunFailed|<skipped' || ! echo "$R" | grep -q 'retroArchStartsAGameBoyGameTwice' || ! echo "$R" | grep -q 'everyCoreLumenShipsStartsAGame' || ! echo "$R" | grep -q 'inGameMenuOpensOverTheGame'; then echo "RetroArch launch test did not really pass:"; echo "$R" | head -40; echo 1 > device-exit.txt; fi
