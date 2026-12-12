# Changelog

The top heading is the version CI builds and releases.

## v3.4.2
- Fixed every game showing up four times (Android treats ROMs, Roms and roms as the same folder).
- Fixed Genesis / Mega Drive games (.md files) being skipped.

## v3.4.1
- If RetroArch is missing the core a game needs, Lumen downloads it from libretro and installs it before starting the game (root).

## v3.4.0
- Lumen is now a game frontend: it finds your ROM folders on its own (ROMs, Emulation/roms, ES-DE's folder, SD cards) and lists every game.
- Games show up on Home with box art, and the screenshot fills the background when one is focused. Play starts the game in the right emulator.
- Picks an installed emulator for each system automatically (and a RetroArch core you actually have). Change it per system from a game's Options if you want.
- Box art comes from ES-DE's scraped media if you have it, otherwise the free libretro thumbnail library. Turn downloads off in Settings.
- The Library has a tab for every system you have games for.
- With root, Lumen sets itself up: it asks for root on first start, then gives itself file access and usage access and makes itself the home screen.
- New Clean up screen: apps you haven't used in the longest time come first with their size. Uninstall them, or turn off apps that came with the device (reversible), and clear app caches.
- Emulator launch definitions come from Daijishou (MIT licence).

## v3.3.0
- Until Lumen is your home screen, the Quick menu starts with a "Make Lumen your home screen" card, and the first launch tells you where to find it.

## v3.2.1
- ES-DE box art now sits in the lower right instead of overlapping the tile row.

## v3.2.0
- Each emulator's performance mode now applies however it was opened, including games started from ES-DE (root).

## v3.1.1
- Tighter Home row: the other tiles sit right after the focused game's name.
- Button hints like "L1 R1" are no longer cut off, and lists fade out under the hint bar.

## v3.1.0
- When ES-DE is focused on Home, your most recently played ES-DE games appear as box art, with the last game and when you played it.
- Reads ES-DE's gamelists through root, or with file access on devices without root (Settings → Show ES-DE's recent games).

## v3.0.0
- Lumen, a console-style home screen for Android handhelds, replaces Splitziner in this repo.
- Games and Media rows with the focused app's color filling the screen, a Play button and an options menu.
- Library of everything installed, with Games, Emulators, Media and Apps filters.
- Full controller navigation (d-pad, stick, A/B/X/Y, shoulders, Start), with a Nintendo-style button swap.
- Quick menu on Start: power menu, CPU performance modes, Wi-Fi, settings and a controller test.
- Root extras: sleep/restart/power off, per-app performance modes, a Select + Start combo that brings you back from any game, and full screen everywhere on Android 10 and older.
- Updates itself: silently with root, otherwise through your browser.
