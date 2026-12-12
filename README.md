# Lumen

A console-style home screen for Android gaming handhelds. It sits in front of ES-DE, your emulators and your Android games, so the whole device feels like a console instead of a phone.

*(This repo used to hold Splitziner. Its history and old releases are still here.)*

## Install

1. Open the latest release on your device and tap the `Lumen-….apk` file.
2. Open Lumen, then Quick menu (Start) → Settings → **Make Lumen your home screen**, pick Lumen and choose **Always**.
3. If your device is rooted, Lumen asks for root the first time. Grant it to unlock the power menu, performance modes and the return-home combo.

## Controls

| Button | Does |
|---|---|
| D-pad / left stick | Move |
| A (or B with the Nintendo layout) | Play / open |
| B | Back |
| X, Y or Select | Options for the focused app |
| Start | Quick menu |
| L1 / R1 | Switch Games / Media, or library filters |

## Building

Every push to `main` is tested and built by GitHub Actions. If the top `## vX.Y.Z` heading in `CHANGELOG.md` has no release yet, the run publishes the APK as that release, and Lumen picks it up as an update. A second job runs Lumen on an emulator, drives every screen with controller key codes and uploads screenshots to the `screens` pre-release.

## Credits

The emulator launch definitions in `app/src/main/assets/platforms.json` are converted from [Daijishou](https://github.com/TapiocaFox/Daijishou)'s platform files (MIT licence, copyright TapiocaFox; see `app/src/main/assets/daijishou-LICENSE.txt`) by `tools/build_platforms.py`. Box art comes from the libretro thumbnail library.
