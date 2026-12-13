#!/bin/sh
# Downloads the RetroArch cores Lumen ships inside its APK (arm64), so games start with no internet.
# The list is the first-choice core for every system in GameLauncher.BEST_CORES.
set -e
OUT=app/src/main/assets/cores
mkdir -p "$OUT"
B=https://buildbot.libretro.com/nightly/android/latest/arm64-v8a
for c in gambatte mgba mesen snes9x genesis_plus_gx pcsx_rearmed mupen64plus_next_gles3 melondsds flycast yabasanshiro \
         mednafen_pce_fast mame2003_plus fbneo mednafen_ngp mednafen_wswan handy stella mednafen_vb; do
  f="$OUT/${c}_libretro_android.so.zip"
  [ -s "$f" ] && continue
  for i in 1 2 3; do curl -fsSL -o "$f" "$B/${c}_libretro_android.so.zip" && break; rm -f "$f"; sleep 5; done
  [ -s "$f" ] || { echo "could not fetch $c"; exit 1; }
done
ls -la "$OUT" | tail -n +2
