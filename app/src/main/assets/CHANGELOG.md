# Changelog

The top heading is the version CI builds and releases.

## v4.1.0
- Quick menu → Airplane: one press turns every radio off (Wi-Fi, Bluetooth, mobile) for longer battery while you play offline, and back on again. With root it switches right there; without, it opens Android's airplane-mode screen.

## v4.0.1
- Your 2026: the "added" tile no longer cuts off, and the note under it fits on one line.

## v4.0.0
- Lumen 4 is about making it yours. The highlights since 3.94:
- Your own lists (game menu → Add to a list): each is a Library tab, in Search and on Home; X in the panel renames, merges or deletes.
- Rename any game; Search still finds its old name.
- Profile: Milestones (16 goals Lumen notices by itself, announced when you reach them), time by system, and new: Your 2026, a year recap (days played, best streak, finished, added, top games).
- In-game menu: how long you've been playing, and Write a note without leaving the game for long.
- Your play time, notes, lists and settings survive a reinstall (Lumen/lumen-data.json, also in saves backups).
- Library: Just added tab, Biggest first sort, Take off Recent; Settings → Storage shows space used by each system.
- Game info: lists, old name, size, and how many days you've played lately.

## v3.99.9
- When you reach a milestone (after playing, finishing a game or making a list), Lumen says so once: "★ Milestone reached: Ten-hour journey".

## v3.99.8
- Profile → Milestones: 16 small goals Lumen notices by itself (an hour in one game, five games finished, a week-long streak, games on five systems…), with how close you are to each. All offline.
- Sorting by Biggest first shows each game's size under it in the Library.

## v3.99.7
- New Library sort, Biggest first (Select cycles sorts): the games taking the most space on top, for when you need room. Game info shows each game's size too.
- Small files no longer read as "0 KB"; the Lumen data row's text fits on one line.

## v3.99.6
- Settings → Storage → Space used by games: how much room each system's games take, biggest first, with a bar for each (all discs and versions counted).
- Writing a note from inside a game: the keyboard now says Done goes back to the game.

## v3.99.5
- Game menu → Take off Recent: removes a game from your recently played (the Recent tab and Home's first spots). Its play time and notes stay.
- In-game Write a note also works for games started outside the Library (from ES-DE, for example).

## v3.99.4
- In-game menu → Write a note: Lumen's keyboard opens for that game's note, and Done (or Back) takes you straight back into the game. Handy for "beat gym 3, go to Lilycove" before you stop.

## v3.99.3
- New Library tab, Just added: games you've put on the device in the last month, newest first (games found on Lumen's first scan don't count).

## v3.99.2
- Game info now shows the lists a game is in, its old name if you renamed it, and on how many days you've played it ("3 h · on 9 days").

## v3.99.1
- The in-game menu shows how long you've been playing this time, and the game's total once it passes an hour ("Playing for 42 min · 13 h in all").
- Fix: the Lumen data copy no longer carries over which game was running, so a restore can't show a stale "Return to game".

## v3.99.0
- Profile shows where your time goes, system by system ("GBA 12 h · SNES 3 h"), once you've played on more than one.
- Settings → Storage → Your Lumen data: shorter description.

## v3.98.1
- Settings → Storage → Your Lumen data shows when the copy of your play time, notes, lists and settings was last saved. Press it to save right now (handy before reinstalling).

## v3.98.0
- Lumen now keeps a copy of its own data (play time, favorites, notes, lists, renamed games, finished games and settings) in Lumen/lumen-data.json on your storage, updated whenever you leave Lumen.
- If Lumen is ever reinstalled or wiped, it finds that file on first start and puts everything back ("Welcome back").
- Saves backups now include it too; restoring a backup onto a fresh install brings your play time and lists back with the saves.

## v3.97.1
- In the Lists panel, press X on a list to rename it. Clear the name to delete the list (its games stay in your Library); type another list's name to merge the two.

## v3.97.0
- Search finds your lists: type "couch" to jump to Couch co-op.
- On Home, a game that's in one of your lists gets a card under Play that opens the list on that game.

## v3.96.1
- Lists panel: each list shows how many games it holds, without the left/right arrows that suggested it could be changed sideways.
- Search finds a renamed game by its old file name too ("v211" still finds Pokemon Unbound).

## v3.96.0
- Make your own lists of games, like "Couch co-op" or "Comfort games": game menu → Add to a list. Each list becomes a Library tab, mixing any systems, and can be sorted like the rest.
- Put a game in or take it out of a list from the same panel; a list with no games left goes away by itself.

## v3.95.0
- Rename any game from its menu (Rename): fixes hacks and odd files like "unbound_v211" for good. The new name is used everywhere in Lumen and survives rescans.
- Clear the name (or type the original) to put it back; the menu shows what it was.

## v3.94.4
- The Quick menu's sleep-timer card now fits on one line ("Sleep in 42m").

## v3.94.3
- While the sleep timer is on, the Quick menu shows a "Sleep in 42 min" card; press it to turn the timer off.

## v3.94.2
- L2/R2 letter jumps in the Library are quicker on big lists: each game's letter is worked out once instead of on every press (in a 6,000-game test, five jumps went from about 70 ms to about 12 ms).

## v3.94.1
- After a long session (10 minutes or more) with a game that has no note, Lumen suggests writing one so you remember where you stopped. It only says this the first three times.

## v3.94.0
- Settings → Controllers has a new "Buttons in each emulator" row. It lists your emulators and shows which ones Lumen keeps in step with the Retroid's Retro and Xbox modes (RetroArch, PPSSPP, Dolphin, the Citra family and melonDS), and which use their own button settings.

## v3.93.4
- Search keeps up with your typing on big libraries: each extra letter only re-checks the games that already matched. In a 6,000-game test, a keystroke went from about 76 ms of work to about 6 ms.

## v3.93.3
- The Library's tab row is no longer rebuilt on every frame: with a 6,000-game library, the work per frame dropped from about a millisecond to almost nothing, so moving around the Library stays smooth on big collections.

## v3.93.2
- Home, Captures and the Library tabs do less work on every frame (series and screenshot names are worked out once, not each time), so scrolling stays smooth with thousands of games and lots of screenshots.

## v3.93.1
- The "Missing games" card on Home now shows how many of the system's best-known games you own (for example "1 of 50 owned"), which fits on the card instead of being cut off.

## v3.93.0
- When a game is your only one for its system, the card under it on Home now offers "Missing Genesis games" (or that system) instead of a list of just one game, opening the best-known ones you don't have yet.

## v3.92.3
- The Play time card under a game on Home now reads "Played today" (or yesterday, and so on) for a game you've only just tried, instead of a lone "today".

## v3.92.2
- Leave Search or Settings and come back within five minutes, and you pick up where you were: the same search words, the same Settings section.

## v3.92.1
- The Library tile on Home now takes you back to the tab and game you left the Library on, not the top of the list.

## v3.92.0
- Each Library tab now remembers where you were: flick to another system with L1/R1 and back, and you land on the same game instead of the top of the list.

## v3.91.6
- Opening the BIOS check from a game that didn't start now puts the focus on that game's system, so you see straight away whether its BIOS is missing or already in place.

## v3.91.5
- When a game fails to start and the likely reason is a missing BIOS file, the message now offers "Check BIOS files", which opens the BIOS check so you can find and place it.

## v3.91.4
- In menus, the small line under an option now uses the full width, even when the option shows a value on the right, so hints like "Same as other Genesis games · ◀ ▶ for just this one" are no longer cut off.

## v3.91.3
- In the game menu, long values (like an emulator's name) no longer squeeze the text beside them, and "Missing Genesis games" (or your system) fits on one line.

## v3.91.2
- Settings → Games lists your game folders briefly ("Download/EmuDeck-ROMs/Emulation/roms: snes, gba, psx, megadrive") instead of every full path.
- Play times read "1 h" instead of "1 h 0 min", so Profile's summary fits on one line more often.
- Device monitor shows a dash instead of "0 MHz" when the CPU speed can't be read without root.

## v3.91.1
- Profile's summary line now also counts the games you've finished this month, next to your week's play time.

## v3.91.0
- Lumen now remembers the day you mark a game as finished. Game info shows the date, and the Finished tab lists your most recent ones first. Games finished earlier keep their place at the end.

## v3.90.2
- On the Power menu's sleep timer, left and right now make it shorter or longer (pressing it still steps through the lengths). The line under it is shorter so it fits on one line.

## v3.90.1
- The Power menu's sleep timer now also says the exact time the device will sleep, like "Sleeps at 11:45 PM".

## v3.90.0
- The in-game Lumen menu has a "Button shortcuts" row at the bottom. Open it to see which buttons do what while you play (this menu, back to Lumen, screenshot, video clip, RetroArch's menu). It only lists the ones that are turned on.

## v3.89.2
- While the sleep timer is on, Home's top bar shows a moon and the minutes left, and the in-game menu says when the device will sleep (in amber for the last five minutes).

## v3.89.1
- Fixed: turning the sleep timer off (or changing it) could leave the old timer waiting, so the device might still go to sleep at the first time you chose. Includes everything from v3.89.0.

## v3.89.0
- The Power menu has a sleep timer (with root). Press it to step through 15, 30, 60 and 90 minutes, then off. The device goes to sleep on its own when time's up, even in the middle of a game, which is handy at bedtime.

## v3.88.1
- Profile's "Most played" list no longer shows games you've since deleted (they appeared as a bare file name).

## v3.88.0
- While a RetroArch game is running, the Quick menu (with root) has "Save and close" too: Lumen saves your place in the game, closes it and comes back.
- Coming back from a game now checks for a new save straight away, so its Continue card is ready on Home.

## v3.87.0
- The in-game Lumen menu has a new "Save and close" for RetroArch games (with root): it saves your place, closes the game and takes you back to Lumen, ready to pick up with Continue.

## v3.86.0
- Profile now sums up your week above the chart, for example "5h 20m across 4 games this week, up from 3h", comparing with the week before.

## v3.85.1
- The in-game Lumen menu now shows the battery and roughly how long it will last, so you can check mid-game. When it's low (15% or under, or less than half an hour left) it turns amber and says "save soon".
- Home's battery reading turns amber when it's low too.

## v3.85.0
- The top of Home now shows roughly how long the battery will last, like "62% · 2h 40m". The Quick menu shows it too. It's worked out from how fast the battery has really been going down, game time included, so it starts once the battery has dropped a few percent.

## v3.84.3
- Fixed: starting a game with Continue (or Surprise me, or a retry after a failed start) didn't move it to the front of Home until Lumen restarted. Every way of starting a game now puts it first right away.

## v3.84.2
- Fixed: a screenshot could stay blank in Captures (and behind its game on Home) if Lumen first looked at it while it was still being saved, or if it was saved with root permissions Lumen couldn't read. Lumen now tries again and reads it with root if needed.

## v3.84.1
- In the Library, the game you're on now shows how long you've played it (or "Not played yet") under its name.

## v3.84.0
- When you've taken a screenshot of a game, Home shows your latest one behind it when you pick that game, a reminder of where you left off. Games without screenshots show their usual picture.
- The "▲▼ scroll" hint in Game info and other reading panels only appears when there's more to scroll.

## v3.83.3
- Game info now scrolls with up and down when it has more lines than fit (a note, series, versions, play history…), so nothing is cut off at the bottom.

## v3.83.2
- Search results now scroll to follow your selection, so moving down past the first few results no longer hides the one you're on.
- What's new, the launch report and the missing-games list now scroll with up and down on the pad; any other button closes them, as before.

## v3.83.1
- Fixed: the game menu (options button on a game) didn't scroll, so its lower options (Write a note, Mark as finished, Screenshots and clips, Hide and Delete) could sit below the screen where you couldn't see them. It now scrolls to follow your selection. Includes everything from v3.83.0.

## v3.83.0
- A game's menu (press the options button on it) now has "Screenshots and clips" when you've captured any, opening Captures with just that game's pictures and clips.

## v3.82.0
- In Captures, L1 and R1 now show one game's screenshots and clips at a time, then everything again. The line at the top names the game you're looking at.

## v3.81.0
- Screenshots and clips you take while playing (Select + R1, Select + L1, or Screenshot in the in-game menu) are now named after the game, like "Lumen_Pokemon-Emerald_20261214_183000.png".
- Captures shows the game's name on each picture, and the game and date when you open one. Older captures still show as before.

## v3.80.1
- In Settings, L1 and R1 now jump to the previous or next section from anywhere, even while you're in a section's list.

## v3.80.0
- A system's Library tab now shows its collection count in the line under the tabs, for example "SNES · 120 games · by name · 31 of the 50 best-known". It updates by itself when your games change.

## v3.79.0
- Settings → Storage → Game files now shows, for each system, how many of its 50 best-known games you have, for example "SNES: 12 of the 50 best-known". Press confirm on a system to see which ones you're missing.

## v3.78.2
- Open Search without typing and, after your recent games, you'll see the "Play next" games from series you've finished.
- In the in-game menu, "Mark as finished" no longer shows ‹ › arrows, since it's a switch you press, not a value you slide.

## v3.78.1
- The in-game Lumen menu now scrolls to follow your selection. Before, moving down past the bottom of the screen hid the item you were on (Volume, Brightness, Close game and the rest).
- Its rows are a little more compact, so more of the menu fits on screen at once. Includes everything from v3.78.0.

## v3.78.0
- Credits rolling? The in-game Lumen menu now has "Mark as finished", so you can put the game on your Finished shelf the moment you beat it, without leaving the game. Choose it again to undo.

## v3.77.2
- The play-streak tile in Profile now reads "day streak" on one line, so all the stat tiles stay the same height.

## v3.77.1
- "Surprise me" no longer picks games you've marked as finished, unless they're the only ones you have.

## v3.77.0
- Profile now shows your play streak: how many days in a row you've played, plus your best run if it was longer. Not played yet today? The streak stays until tomorrow ends.

## v3.76.0
- When you mark a game as finished, Lumen picks the best-known game from the same series that you haven't started yet and puts it on Home with a "Play next" tag. For example, finish Pokémon Ruby and Pokémon Emerald shows up, right after the games you've been playing.

## v3.75.0
- Beat a game? Press the options button on it and choose "Mark as finished". It gets a gold "Finished" tag, goes on a new Finished tab in the Library, and your Profile counts how many games you've finished.

## v3.74.1
- Your game note now also shows on the screen while the game starts, and in the in-game Lumen menu, so the reminder of where you left off is there right when you play.

## v3.74.0
- Write a note on any game, like where you left off, a password or what to do next. Press the options button on a game and choose "Write a note". The note shows under the game's name on Home and in Game info, so you can pick up right where you stopped.
- The Library's button hint now says L1 R1 "Tabs", since the tabs include series as well as systems.

## v3.73.0
- Every game's menu (press the options button on it) now has "<system> games you don't have", so you can see the best-known games still missing for that system straight from the Library or Home.

## v3.72.2
- Fixed for real this time: a game you already own no longer shows up under its Japanese title in the "well-known games you don't have" list. Version 3.72.1 got fooled by titles with "World" in the name. Includes everything from v3.72.0.

## v3.72.1
- The "well-known games you don't have" list no longer shows a game you already own under its Japanese title (it listed "Super Mario World - Super Mario Bros. 4" next to an owned Super Mario World). Includes everything from v3.72.0.

## v3.72.0
- In Settings → Storage → Game files, press the confirm button on a system to see the 15 best-known games for it that aren't in your library yet, ranked by how many Wikipedia languages have an article on each. It works offline.
- Japanese releases of games you'd know under a western name (Bio Hazard and Resident Evil, say) are counted once.

## v3.71.0
- On Home, move down from a game to find an "All Pokémon games" card (or Mario, Zelda and so on). It shows how many games of that series you have and on how many systems, and opens them all in one list.
- Game info now names the game's series and how many of its games you have.

## v3.70.0
- Your biggest game series now get their own Library tabs, for example Pokémon, Mario or Zelda, with every game from every system in one place. Press L1/R1 to reach them, right after Favorites.
- Smaller series show up in Search: type "zelda" and pick the series to see all of its games.
- The game menu has a new "More from this series" option that jumps straight to the rest of the series.

## v3.69.0
- Settings → Storage → Game files now explains each system: how many games it found, how many duplicate versions it merged into one, and which files it skipped and why (for example .rar files the emulators can't open).
- Folders full of games that Lumen doesn't recognize as a system get their own row, telling you what to rename them to so the games show up.

## v3.68.0
- **No more duplicates:** the same game in several files now shows once. That covers other regions or revisions (USA, Europe, Rev 1), a copy in another folder (your ROMs folder and Download, internal storage and the SD card), and a .zip next to the unpacked game. Lumen shows the version you played most recently, otherwise the USA version, then World, Europe and Japan, never a beta. Press X on the game and use **Version** (← →) to play a different one. Game info lists them all.
- **More games found:** Lumen now looks three folder levels deep inside a system folder (for example roms/psx/RPG/Final Fantasy VII/) instead of one. It also recognizes more system folder names used by other frontends and ROM sets, such as "Sega - Mega Drive - Genesis", "Sony - PlayStation", "gg" and "psone".
- Your files aren't touched: duplicates are only grouped on screen. Deleting a game removes only the version that's shown; rescan and the next one takes its place.

## v3.67.1
- **Fix:** after a crash, Lumen starts RetroArch in a safe mode that turns its screen filters off, but they never came back on afterwards. So the new handheld LCD filters (and any screen filter you'd chosen) could stay off for good. They now come back as soon as safe mode is over, while Settings > Screen > Handheld screen filters is on. Includes everything from v3.67.0.

## v3.67.0
- **Handheld games look like the real screen:** Game Boy, Game Boy Color and Game Boy Advance games in RetroArch now get RetroArch's own LCD grid filter, with the matching colour correction, so they look like the original handheld's screen instead of big blocky pixels on the Retroid's 1080p display. They're added only where you have no screen filter of your own for that core.
- **Settings > Screen > Handheld screen filters** turns them off. That removes only Lumen's filters; any you set up in RetroArch stay.

## v3.66.0
- **Sharper Saturn games:** YabaSanshiro now renders at twice the Saturn's resolution. Set once, only while it's still at the core's default, like the N64, PS1 and Dreamcast settings.
- The test device now also checks that the built-in picture list opens on the device and matches "Super Mario World" to its art.

## v3.65.1
- **Fix: the Most popular sort, Top picks and the built-in picture list didn't work on the device.** Android's packaging quietly unpacked and renamed the two data files inside the app, so Lumen couldn't open them. The popularity sort fell back to plain name order, no game was ever a Top pick, and art matching went online instead of using the built-in list. The files now keep their names, the app is about 20 MB smaller, and the test device now checks that the table really loads. Includes everything from v3.65.0.

## v3.65.0
- **Sharper Dreamcast games:** Flycast now renders at twice the Dreamcast's resolution (1280x960). Like the N64 and PS1 settings, it's set once and only while it's still at the core's default.
- Fix: Top picks and the Most popular sort could stay missing until something else changed on screen, because the popularity table loads in the background when Lumen starts. They now show as soon as it's ready.

## v3.64.0
- **Top picks on Home:** Home now always suggests at least two games you haven't played yet. Games added in the last few days come first, then the best-known games in your library (from the popularity table), tagged "Top pick". There's always something good to try a press away, even with a long recently-played list. ROM hacks and homebrew aren't called top picks, and Steam games that still need downloading aren't suggested.

## v3.63.0
- **Stick dead zone for GameCube games in Dolphin:** the game menu's **Stick dead zone** (press both sticks in) now works in Dolphin too, saved per game, for the Retroid's own controller. Auto gives a small dead zone (8%) that hides stick jitter. It's only filled in where Dolphin is still at its factory setting, so a value you set in Dolphin yourself stays. Dolphin has no sensitivity setting, so only the dead zone shows there. Applies the next time the game starts.

## v3.62.0
- **Pictures predownloaded:** Lumen now ships the names of all 324,000 pictures in the libretro art library inside the app, so it matches every ROM to its art without looking anything up. Whenever there's internet, it downloads the box art and screenshots for your whole library in one go (box art first, recently played games first) and keeps them on the device for good, so they're all there offline afterwards.
- **Settings > Games > Download all pictures now** starts it right away and shows progress, for example "812 of 940 have box art". The art itself is several gigabytes across all systems, too big to put inside the app, so it needs one trip online. Games with no art anywhere keep their drawn covers.
- Fix: refreshing your Steam library cut the picture download short. Games that found no art before get another try with the new matching.

## v3.61.0
- **Sharper N64 and PlayStation games:** N64 games now render at twice their resolution (1280x960 instead of 640x480), and PS1 games get RetroArch's "Enhanced Resolution" (double resolution for 3D). The Retroid's chip runs both at full speed. Each option is set once, and only while it's still at the core's default, so a setting you picked yourself is kept.

## v3.60.0
- **Stick sensitivity and dead zone for PSP games in PPSSPP:** the two stick settings in the game menu (press both sticks in) now also work in PPSSPP, saved per game. Auto leaves PPSSPP's own tuned feel; your values are relative to it, so 120% is a bit more than PPSSPP's normal. Changes apply the next time the game starts.

## v3.59.0
- **Stick sensitivity and dead zone in the game menu:** press both sticks in during a RetroArch game and use **Stick sensitivity** (50–200%) and **Stick dead zone** (0–30%) with ← →. They're saved for that game. Each starts on **Auto**, tuned for its system: a little extra sensitivity for N64 (its games expect a shorter stick throw) and the 3D consoles, and a small dead zone that hides jitter without making small movements sticky. Changes apply the next time the game starts, because RetroArch on Android can't take new stick settings mid-game.
- **Fix (v3.58.0):** the run-ahead settings went to RetroArch's app folder, but with the full storage access Lumen gives it, RetroArch reads its config from /RetroArch/config. Lumen now writes them where RetroArch actually looks, so the lower input lag really applies. Includes everything from v3.58.0 (Most popular sort, RetroArch tuning).

## v3.58.0
- **Most popular sort:** press Select in the Library until it says "Most popular". The best-known games come first: Super Mario World, Chrono Trigger, Pokémon FireRed and the like. Popularity is how many Wikipedia languages have an article about the game, from Wikidata (free to use), for about 57,000 console games and 8,000 Steam games. It's built into the app, so it works offline. Games it doesn't know (ROM hacks, homebrew) come after, by name. Game info shows a game's score.
- **RetroArch tuned for the Retroid:** RetroArch's on-screen touch buttons no longer cover the game (the Retroid has real buttons), fast-forward runs at 4x instead of as fast as possible, and there are fewer pop-ups when a game starts. Each setting is set once, and only if it's still at RetroArch's default, so anything you've changed stays yours.
- **Less input lag on retro systems:** run-ahead (one frame) is turned on for the light cores, Snes9x, Genesis Plus GX, Mesen, FCEUmm, Nestopia, Gambatte, SameBoy, PicoDrive, SMS Plus GX and Beetle PCE Fast, as RetroArch per-core settings, only where you don't already have your own.

## v3.57.0
- **More box art found:** when online, Lumen now also finds art for ROMs that aren't named exactly the way the libretro art library names them. "Super Mario World.sfc" finds "Super Mario World (USA)", and spelling, punctuation and region tags don't matter. Lumen fetches the library's list of pictures once per system (from its GitHub mirror), keeps it for a month, and prefers USA, then World, Europe and Japan art, never betas or demos.
- **A cover for every game:** games with no art anywhere (ROM hacks, homebrew, or while offline) get a cover drawn for them instead of a plain tile: their system's colour, the system name on a band, a big initial and the title. Every game has a picture, even with no internet.

## v3.56.0
- **Screen care:** after 3 minutes with no input, Lumen fades to a dark screen so a still picture doesn't sit on the Retroid's AMOLED screen. Press any button, or tap, to bring it back. That first press only wakes it, so it can't start anything by accident. It never dims over an open menu or while a game is starting.
- The last on-screen hint with a fixed letter ("X deletes" on the keyboard) now follows Xbox/Retro mode too.

## v3.55.1
- The first time Lumen sees your Retroid's controller style, and whenever you switch it, a short message says which button confirms, for example "Xbox mode: B confirms (bottom)".
- The test device now also checks that Lumen really rewrites an emulator's button file with root (PPSSPP), not only the logic behind it.

## v3.55.0
- **melonDS follows Xbox and Retro mode:** melonDS's default buttons assume Xbox mode, so in Retro mode the DS A and B were swapped. Before a DS game starts, Lumen now keeps A, B, X and Y where a DS has them (A on the right) in either mode. Buttons you remapped yourself are left alone.

## v3.54.0
- **Azahar (and other Citra-family 3DS emulators) follow Xbox and Retro mode:** Azahar's auto-map treats only Nintendo-made controllers as Nintendo layout, so in Retro mode the 3DS A button ended up on the bottom button. Before a 3DS game starts, Lumen now keeps A, B, X and Y where a 3DS has them (A on the right) in either mode. Buttons you remapped yourself are left alone.

## v3.53.0
- **Dolphin follows Xbox and Retro mode:** Dolphin ties its button mapping to the controller's name, and the Retroid uses a different name in each mode ("Retroid Pocket Controller" or "Xbox Wireless Controller"). So switching modes made Dolphin lose your controls entirely. Before a GameCube or Wii game starts, Lumen now moves the mapping to the right controller name and swaps A/B and X/Y, so every button stays in the same physical spot. That includes mappings you made yourself, and it works for Dolphin's Android forks too.

## v3.52.0
- **PPSSPP follows Xbox and Retro mode:** PPSSPP picks a Retroid button layout once, the first time it runs, and keeps it. In Xbox mode that put Cross on the right-hand button. Now, before a PSP game starts, Lumen sets PPSSPP's Cross, Circle, Square and Triangle for the mode you're in, so Cross is always where PlayStation games expect it. Buttons you remapped by hand in PPSSPP are left alone.
- Checked on the test device: RetroArch already has both official Pocket 5 profiles, and Lumen's copies keep RetroArch's own file owner and security label.

## v3.51.0
- **Xbox and Retro mode just work:** Lumen spots the Retroid's controller style (Handheld settings > Input > Controller style) by itself, and notices the moment you switch it. Nothing to set up.
- **Lumen's menus:** in Retro mode the right button (A) confirms, Nintendo-style. In Xbox mode the bottom button confirms, Xbox-style. Every on-screen hint shows the letter printed on the button you actually press, so in Xbox mode "Play" shows B and "Options" shows Y.
- **RetroArch:** Lumen installs RetroArch's official Pocket 5 controller profiles for both modes, so A, B, X and Y stay in the right place in every game whichever mode you use. RetroArch's menu confirms with the same button as Lumen. Any old A/B/X/Y binding saved for only one mode is cleared, so the profile decides.
- Settings > **Buttons** shows the mode and which button confirms, for example "Xbox mode · B confirms (bottom)". Press A on it to swap confirm and back if you prefer.

## v3.50.1
- Fix: Surprise me no longer picks a Steam, Epic or GOG game that GameNative still has to download. It only picks games that start right away.
- Fix: when GameNative first shares your Steam library, the games you own but haven't downloaded don't all get a "New" tag or a "300 new games" message.

## v3.50.0
- The **Library** tile on Home takes you back to the tab you were last on (a system, Recent or Favorites) instead of always starting at All games.

## v3.49.1
- The Library remembers the sort order you picked with Select (Name, Recently played, Recently added, Most played or Not played yet), even after a restart.

## v3.49.0
- **Not played yet sort:** press Select in the Library until it says "Not played yet". Games you've never started come first, newest additions on top, then the ones you haven't touched in the longest time. A quick way to work through your backlog.

## v3.48.0
- **New games are announced:** when you copy games onto the device and come back to Lumen, it tells you what it found, for example "New: Golden Sun" or "3 new games, like Golden Sun". A rescan from Settings also says how many are new.

## v3.47.0
- **Faster Search with big libraries:** Lumen now cleans up each game's name once instead of on every key press, and reuses results while nothing changes. With 6,000 games, each letter takes about a quarter of the time it did, so typing keeps up on the handheld.

## v3.46.1
- Fix: for systems without a friendly name, Surprise me and the "More … games" card on Home opened a tab the Library didn't recognise, so the tab highlight and L1/R1 started from the wrong place. Every screen now uses the same name for a system.
- Fix: the save picture on the Continue card updates as soon as you save again.

## v3.46.0
- The disc you pick for a multi-disc game is remembered, even after a restart.
- The game menu's **Continue from your save** row shows the picture of where you saved.

## v3.45.0
- **See where you left off:** RetroArch now saves a small picture with each save state, and the **Continue** card under a game on Home shows it, like a console's resume card. (It starts with your next save.)

## v3.44.0
- **Multi-disc games are one game:** PlayStation, Sega CD and other games split over discs ("Final Fantasy VII (Disc 1/2/3)") now show once instead of once per disc.
- **Start from any disc:** press X on such a game and use **Start from** (← →) to pick a disc, then Play. The launch screen says which disc is starting.
- Game info lists how many discs a game has, and its size counts every disc and track. Deleting a multi-disc game removes all its discs.

## v3.43.0
- **Launch tip:** for your first few games, the launch screen gives one short tip: press both sticks in while playing for the game menu (save, load, fast-forward and more), or Start + Select for the emulator's menu. After 5 launches it stops showing.

## v3.42.0
- **Game info:** press X on a game and choose **Game info** to see its file name, the folder it's in, its size, which emulator plays it, your play time, when you last played, when your save state was made and when Lumen found it. B goes back to the menu.

## v3.41.0
- **Recent tab:** the Library now has a **Recent** tab right after All games, with the games you've played, newest first. Press L1/R1 once from All games to get back to what you were playing, without changing the sort.

## v3.40.0
- **Library line:** under the Library tabs, a quiet line shows how many games are here, which one you're on and the sort order, for example "42 games · 7 of 42 · by name".
- **Launch screen note:** when a game starts, a line under its name says what's opening it ("Starting in RetroArch"), "Continuing from your save" when you picked Continue, or that GameNative will download a PC game first.

## v3.39.0
- **Surprise me:** can't decide what to play? Press Y and pick **Surprise me** (it's at the bottom of the list, or type "random"), or use the new card under a game on Home. Lumen opens the Library on a random game you haven't played in the last two weeks, with it selected. Press A to play it, or roll again for a different one.
- The cards under a game on Home now always fit on screen, however many there are.

## v3.38.0
- **"New" badges:** games added in the last 3 days that you haven't played yet get a small blue "New" tag on their tiles, on Home, in the Library and in Search. Lumen remembers when it first found each game (copied ROMs often keep old file dates), and games already there when Lumen first looked never count as new.

## v3.37.0
- **Favorites on Home:** games you've marked as favorites show up on Home even if you haven't played them lately, right after your recently played games.
- The Hub's Play time card also says when you last played ("2 h 10 min · yesterday").
- Behind the scenes: releases are published in one step again, and the device tests no longer wait in line behind older ones.

## v3.36.0
- **L2 / R2 jump by letter** in the Library's game lists: straight to the next or previous letter, shown big on screen as you go. "The Legend of Zelda" files under L, and numbers under #. If the list is sorted another way, it switches to A–Z first. Elsewhere L2 / R2 work like L1 / R1, as before.

## v3.35.0
- **Continue from your save:** when a game has a save state (like one made with Save state in the in-game menu), its options (X) and its Hub show "Continue from your save" with when you saved. Lumen starts the game, waits for RetroArch to load it, then loads your save, so you're right back where you were. Needs root, like the in-game menu.
- The Hub's cards now act on what they say even when a Continue card is added first.

## v3.34.0
- **Emulator choice per game:** in a game's options (X), ← → on Emulator now changes it for that game only, since some games run better on a different core. "Use it for every <system> game" appears when you want that choice everywhere.
- When Lumen finds a working setup after a crash, it's saved for that game (and becomes the system's choice only if you hadn't picked one).
- Fixed: looking at a game's options or Hub while Lumen was switching cores could make the next retry use the wrong core.

## v3.33.1
- **Fixed: Search never showed its results.** The text box stretched across the whole screen and squeezed the results column to nothing. Results now appear on the right as you type, and pressing ☰ (or moving right) jumps into them.

## v3.33.0
- **Y opens Search** from Home, the Library, Settings and Profile (like a console's search button).
- **Search finds everything:** games, apps, Lumen apps, systems (opens that system's games), every setting (opens right on it), and quick actions like Restart, Wi-Fi, Bluetooth, Volume and Performance. It also understands what you mean: "battery" finds the charge limit, "restart" finds Power, "why" finds the launch report.
- **Forgiving matching:** words in any order and no punctuation needed ("zelda link" finds The Legend of Zelda: A Link to the Past), accents optional ("pokemon" finds Pokémon), and initials work ("smw" finds Super Mario World). Opening Search with nothing typed shows your recently played games.
- **Home music is warm and friendly now:** a bright major-key tune with a soft marimba melody, instead of the dark, droning one.

## v3.32.3
- Fixed: Clean up could offer to remove a hidden Magisk app (Magisk gives it a random name, often "Settings"), which would lose your root manager. Lumen now asks Magisk which app is its own and never offers it. KernelSU Next and APatch are protected too.
- Fixed: a ROM folder with an apostrophe in its name (like "Jade's games") broke save backups.

## v3.32.2
- Fixed: leaving a RetroArch game within a few seconds on purpose counted as a crash. Lumen would relaunch it and switch RetroArch to safe settings for good. Now only a real crash starts the retries.
- Fixed: RetroArch's safe settings stayed on forever. Reinstall emulators now resets them.
- Fixed: an unfinished round of core retries could cut a later launch of the same game short. A launch you start yourself now begins fresh.
- Fixed: during a Steam/PC game, the in-game menu (L3 + R3) showed the previous RetroArch game, and its Close game closed RetroArch instead of GameNative. The Quick menu's Close game also did nothing for PC games. Both now act on GameNative.
- Fixed: Game files listed Steam, Epic and GOG as systems using 0 KB (those games belong to GameNative).
- Fixed: coming back to Lumen copied GameNative's library every time (extra root calls, sometimes a Superuser popup). Now it's at most every 30 seconds.
- Fixed: Home music stayed off after an emulator failed to open.

## v3.32.1
- **Fixed: Lumen thought it was always offline.** Its network check needed an Android permission Lumen never asked for, so since v3.21.0 box art wasn't downloaded, backup cores weren't fetched, and switching cores after a crash couldn't download anything. All three work again on Wi-Fi.
- The Profile week chart's day letters no longer get squeezed under a full bar.

## v3.32.0
- **Home music:** soft, slowly shifting ambient music plays while you're in Lumen's menus, like a console's home screen. It fades in, and fades out the moment a game or any other app is in front. Switch it off in Settings → Sound → Home music. It's made by Lumen itself, so it works offline.
- **Fixed: switching cores after a crash stopped after two tries** (the same core, then the same core with safe settings) instead of moving on. Lumen now always continues to the next core. Cores that aren't on the device yet are downloaded when tried, and a core that can't be had just counts as a failed try.

## v3.31.0
- **Your week (Profile):** a bar chart of how long you played on each of the last 7 days (today highlighted), the week's total, and your most played games this week.
- Lumen now keeps two weeks of day-by-day play time for this. Older days are dropped automatically.

## v3.30.0
- Back from GameNative (after signing in, or installing or removing a game), Lumen re-reads your Steam, Epic and GOG library right away, without rescanning every ROM folder, and says when a game just finished installing.
- PC games that aren't downloaded yet show a "Not installed" label on their tiles and are dimmed, so you can tell at a glance what's ready to play.

## v3.29.2
- **Fixed: cores Lumen installed didn't appear in RetroArch's Load Core list** until you used "Install or Restore a Core". RetroArch keeps a cache of its cores and ignores ones added from outside, so Lumen now clears that cache whenever it adds cores (and before a game if any core is newer), and RetroArch rebuilds it with every core.

## v3.29.1
- **Fixed: RetroArch couldn't use the cores Lumen installed** (they only worked after "Install or Restore a Core" in RetroArch). Cores copied in with root now get RetroArch's own owner and SELinux security label, so RetroArch is allowed to load them, and every core already there is repaired before each game.
- Includes v3.29.0: Steam, Epic and GOG games through GameNative, plus GeForce NOW and Boosteroid.

## v3.29.0
- **Steam & PC games (Lumen apps):** Lumen installs GameNative, an open-source app that signs into Steam (and Epic, GOG), downloads your PC games and runs them on this device, no streaming. Sign in once in GameNative; you never give Lumen your password.
- **Your Steam library inside Lumen:** with root, Lumen reads GameNative's library. Your Steam, Epic and GOG games show up on Home and in their own Library tabs, with Steam box art. Installed games come first. Press Play to start one; for a game that isn't installed yet, GameNative downloads it first.
- **GeForce NOW and Boosteroid:** new Lumen apps that open them, or open the Play Store if they aren't installed yet. Once installed, they sit on Home and in a new Cloud gaming tab. They stream from the cloud, so they need internet.

## v3.28.1
- Cores Lumen installs now also go into the folder RetroArch's own settings use for cores (what its Load Core list shows), and a copy goes into Download/RetroArch cores, so RetroArch's "Install or Restore a Core" can add them too.

## v3.28.0
- **If RetroArch crashes or closes, Lumen tries again by itself:** first the same core with RetroArch's safest settings (OpenGL, no threaded video, OpenSL audio), then every other core for that system, one after another, until one runs. The setup that works becomes that system's default.
- **Backup cores:** on Wi-Fi, Lumen quietly downloads every RetroArch core for the systems you have games for (up to 8 per system, not the giant arcade ones), so switching cores works offline later.
- **Clear crash reports:** Settings → Games → Last launch now starts with every setup tried and a one-line summary of each crash (what RetroArch died of, and in which file). RetroArch's own log is switched on so failures can be explained.
- Core downloads now match what each RetroArch actually runs as.

## v3.27.0
- **Fixed: GBA games (like Pokémon Unbound) crashing.** Lumen was using 32-bit RetroArch with the gpSP core, which crashes on new Android. On a 64-bit handheld, Lumen now installs 64-bit RetroArch the first time you start a game (one time, needs Wi-Fi or RetroArch_aarch64.apk in Download), adds all its built-in cores, and uses mGBA for GBA.
- Lumen now prefers cores it can install from its own copy over weaker ones that happen to be installed already, and only uses gpSP as a last resort.
- A choice made earlier for 32-bit RetroArch no longer sticks once 64-bit RetroArch is installed.
- Set up emulators and Reinstall emulators also add 64-bit RetroArch on a 64-bit handheld.

## v3.26.1
- A crash of some other program (like the "Fatal signal 6 … (main)" message, which comes from one of Android's command-line tools, not RetroArch) is never blamed on your game any more, so Lumen won't close a game because of it.
- If RetroArch itself does crash, the report says so and includes RetroArch's own reason.
- Includes v3.26.0: no more 40-second wait, and the old settings that caused the black screen are cleaned out of RetroArch.

## v3.26.0
- **Fixed: the ~40-second wait after pressing Play.** Lumen read RetroArch's settings file with root, but waited for the command to finish before reading what it printed. Once RetroArch's settings grow past 64 KB (they do after RetroArch has been used for a while), the read stalled until a 20-second timeout, twice.
- **Fixed: the black screen.** Because of that stall, Lumen's RetroArch settings fix was never applied, so settings from early Lumen versions stayed in RetroArch: the Vulkan video driver and automatic loading of save states. Both are cleaned out now, the first time you start a game.
- Settings → Games → Last launch now shows how long each step of starting a game took, and any slow root command.
- Behind the scenes: the test device now runs Lumen with root, starts a GBA game with a big, old RetroArch settings file like a long-used handheld's, and fails the build if the game takes more than 15 seconds to start, if those old settings survive, or if Save state in the in-game menu doesn't work.

## v3.25.0
- **Fixed: Lumen's 12-second check could close a game that was actually running.** It read every log line that mentioned RetroArch, so a harmless line (an optional library missing, a BIOS-free mode) counted as an error. Now only RetroArch's own clear failures count: the game file couldn't be opened, the core couldn't be loaded, or a crash.
- **In-game menu actions now reach RetroArch.** RetroArch ignores keys that Android injects, so Lumen now carries a tiny helper that creates a real keyboard with root and presses RetroArch's hotkeys on it (Save state, Load state, Fast-forward, FPS, screen filter, Restart).
- Behind the scenes: the test device now runs with root like your handheld, so Lumen's root steps around a game (storage prep, closing RetroArch first, RetroArch settings, game boost, quiet mode, the 12-second check, the in-game menu) are tested with a real GBA game every build.

## v3.24.0
- **Fixed: Save state, Load state, Fast-forward, Show FPS, Next screen filter and Restart game in the in-game menu (L3 + R3) did nothing in RetroArch.** RetroArch on Android never opens the command port Lumen was sending to. Lumen now presses RetroArch's own hotkeys with root instead (F2 save, F4 load, Space fast-forward, F3 FPS, M filter, H restart), and makes sure those hotkeys are set in RetroArch.
- Reinstall emulators is now tested on a real Android device in every build: RetroArch is fully uninstalled and reinstalled with Lumen's own script.

## v3.23.0
- **New: Settings → Games → Reinstall emulators.** With root, Lumen backs up your saves, completely uninstalls every emulator, installs each one fresh, sets them all up again (first run, storage access, cores, BIOS, settings) and puts your saves back.
- RetroArch comes back as the newest version (downloaded on Wi-Fi, or from a RetroArch APK in Download). Other emulators are reinstalled from their own app files, so they need no download. Nothing is uninstalled unless its replacement is ready.
- If your saves can't be backed up, nothing is uninstalled.
- Restored saves are given back to the right app even when the app was just reinstalled.
- Behind the scenes: the device test now checks that the in-game menu's Save state and Load state really reach RetroArch.

## v3.22.0
- **RetroArch without Wi-Fi:** if RetroArch is missing, Lumen now looks for a RetroArch APK already on the device (in Download or on the SD card, copied over USB) and installs it from there with root. The 64-bit build is picked automatically.
- **Lumen updates without Wi-Fi:** copy a newer Lumen-X.Y.Z.apk into Download and Lumen offers it in the Quick menu like any other update, then installs it with root.
- Installs from shared storage now go through the path root can always read.
- Behind the scenes: every build now starts a real GBA, NES, SNES and Genesis game through Lumen (with the cores Lumen ships), not just Game Boy.

## v3.21.0
- **Box art without internet.** Lumen now finds art already on your device: images next to your games (a same-name picture, or media, boxart, covers or Imgs folders), RetroArch's downloaded thumbnails (copied out of RetroArch's hidden folder with root) and ES-DE's media, before ever trying to download.
- Fixed: with no connection, Lumen used to decide a game had no art and not look again for a week. Now a game is only marked as having no art when the art library actually says so, and nothing is tried while offline.
- Game files shows the same short system names as the Library.

## v3.20.0
- **New Lumen app: Game files.** See how many games each system has and how much space they take, biggest first.
- **Sort loose games:** games lying outside a system folder (in Download, say) are moved into the right system's folder in one press. Disc games keep their track files together.
- **Delete a game:** press X on a game and choose Delete game. It asks first (Cancel is selected), removes all of a disc game's tracks, and leaves your saves alone.
- Works completely offline.

## v3.19.0
- **No internet needed to play.** The RetroArch cores for every system (Game Boy, GBA, NES, SNES, Genesis, PlayStation, N64, DS, Dreamcast, Saturn, PC Engine, arcade, Neo Geo Pocket, WonderSwan, Lynx, Atari 2600, Virtual Boy) now ship inside Lumen. With root, Lumen puts them into RetroArch the first time it starts, offline.
- Lumen never waits on the internet before a game any more. If a core is somehow missing it installs it from its own copy instantly, and only goes online for cores it doesn't carry (and only if there's a connection).
- Before every emulator launch Lumen grants the storage access old-style emulators like RetroArch actually use (RetroArch ignores "All files access"), then starts the emulator fresh.
- Includes v3.18.1's fixes for the black screen and the 40-second wait.

## v3.18.1
- **Fixed: games opening to a black screen in RetroArch.** A RetroArch that was already open (from an earlier game, or Lumen's own preparation step) ignored the new game. Lumen now closes RetroArch and starts it fresh for every game, the way ES-DE and Daijishou do.
- **Fixed: the 40-second wait before a game.** Lumen looked for RetroArch's files in a place Android 13 hides even from root, decided RetroArch wasn't set up, and ran a 45-second preparation every time. It now looks in the right place and only ever prepares once.
- Lumen's RetroArch settings now actually get applied (same hidden-folder problem). Automatic save-state loading is switched off: one bad automatic save could make a game open black every time.
- 12 seconds into a game Lumen reads RetroArch's own log. If RetroArch reported an error, Lumen comes back and says what went wrong instead of leaving a black screen. Settings → Games → Last launch shows the full report.
- Behind the scenes: every build now installs RetroArch on a test device and starts a Game Boy game through Lumen twice in a row; the build fails if RetroArch doesn't load it.

## v3.18.0
- **New Lumen app: Save backup.** One tap backs up saves and save states from RetroArch (including saves next to your ROMs), Dolphin, PPSSPP, DuckStation, NetherSX2, Azahar and Eden into Lumen/Backups.
- Backs up on its own once a day (with root) and keeps the last 5. Turn it off in Settings or in the app.
- Restore asks first, and puts files back with the right owners so emulators can still write to them. X deletes a backup.
- Behind the scenes: the on-device tests had been crashing silently for several releases; they run again and CI now fails if they don't.

## v3.17.0
- In-game menu (root): press L3 + R3 (both sticks in) while playing and a Lumen panel slides over the paused game. Also in the Quick menu as Game settings while a game is running.
- In RetroArch games: save state, load state, fast-forward, show FPS, next screen filter, restart game. Lumen turns on RetroArch's built-in command feature for this.
- In any game: performance mode, volume, brightness, screenshot, close game, go to Lumen. Back closes the panel and the game carries on.

## v3.16.1
- Fixed Game Boy games opening to a black screen. When RetroArch is installed, Lumen now uses it first for older systems (Game Boy, NES, SNES, Genesis, PS1 and more) instead of small standalone apps that often can't open a game handed to them. Dedicated apps stay first where they're clearly better (GameCube, Wii, PS2, PSP, 3DS, Switch).
- Better default RetroArch cores, such as mGBA for GBA and a PlayStation core that doesn't need a BIOS.
- If an emulator app still can't open a game, Lumen switches that system to RetroArch and tries again by itself.

## v3.16.0
- Fixed RetroArch opening to a black screen and freezing. Lumen no longer gives RetroArch its own separate settings file (an old one held a graphics setting that could hang it). RetroArch uses its own settings again, with Lumen's few preferences added into them, and the old file is deleted.
- If a game still fails to start, Lumen shows RetroArch's actual error message (root) and saves a full report to Lumen/last-launch.txt.
- BIOS files are also copied into RetroArch's own BIOS folder.
- Game boost now runs the graphics chip at full speed too, and puts it back when you return (root).
- Clips (root): in any game, Select + L1 starts recording and pressing it again stops (up to 3 minutes). Clips show in Quick menu → Captures with a play button.

## v3.15.0
- Battery care (root): stops charging at 95% to protect the battery when the Retroid stays plugged in. It uses the device's own charge limit if it has one, otherwise pauses charging at 95% and resumes at 93%. Change or turn off in Settings → Power and performance (Off, 80, 85, 90 or 95%).

## v3.14.0
- BIOS check (Lumen apps): lists the BIOS files your systems need (only systems you have games for), shows what's ready and what's missing, and Find searches the whole device, including emulators' own folders with root, and puts them where RetroArch looks.
- Emulator setup now also finds BIOS files on the device and puts them in place automatically.

## v3.13.0
- Lumen apps: Lumen's own built-in apps, in a new Library tab and a Quick menu card.
- Device monitor: live CPU speed, CPU and GPU temperature, GPU load, memory, battery draw and fan speed, each with a one-minute graph. Handy for tuning emulator settings. Some readings need root.

## v3.12.0
- After an update, Lumen shows a short What's new panel once. Any button closes it. See it any time in Settings → System → What's new.

## v3.11.0
- Favorites: open a game's Options and choose Add to Favorites. Favorites get their own tab at the front of the Library, and a gold star on their tile.

## v3.10.0
- Volume and Brightness cards in the Quick menu, right after Power. Highlight one and press up or down to adjust; A on Volume mutes and unmutes. (Brightness needs root.)

## v3.9.1
- Fixed RetroArch freezing ("isn't responding") when Lumen started a game right after installing it. Lumen now lets RetroArch finish its own first-time setup in the background first (root).
- Removed three RetroArch settings Lumen used to preset (graphics driver, audio latency, menu style) that could hang it on some devices. RetroArch's own defaults are used instead.

## v3.9.0
- Quiet while playing (root): Do Not Disturb and no pop-up notifications during games, back to normal when you return.
- Capture button (root): press Select + R1 inside any game to save a screenshot. See them in Quick menu → Captures, where A opens one big and X deletes.
- No pop-in: box art for the tiles around where you are loads ahead of time, and Home and the Library keep their place when you come back to them.
- Holding a direction speeds up the longer you hold it, on the d-pad and the stick.

## v3.8.0
- Smoother: screens zoom and fade into each other, focused library tiles spring up, and starting a game zooms its art up to fill the screen.
- The Retroid gives a light vibration tick as you move (Settings → Controllers → Vibration).
- Root:
  - Snappy animations: Android's own app-switching animations run twice as fast (Settings → Screen).
  - Game boost: before each game Lumen closes background apps, frees memory and runs the CPU at full speed, then puts it back when you return (Settings → Power and performance).
  - Close game: closes the game you were playing, from the Quick menu.

## v3.7.1
- With root, every emulator Lumen starts can read the game file, even ones that never ask for storage access (a common reason RetroArch opened and then failed).

## v3.7.0
- Emulators come set up. With root, on Wi-Fi, Lumen installs RetroArch from libretro's official server and the cores for every system you have games for, all by itself. It also gives RetroArch console-style settings: games auto-save and resume where you left off, Start + Select opens its menu, it runs full screen, and controllers are detected automatically.
- Pressing Play when no emulator is installed now offers to set one up and then starts the game.
- If an emulator closes right after starting a game, Lumen says so and offers to try again, try another emulator, or set things up again. Settings → Games and emulators → Last launch shows what was started.
- Smoother: the background no longer redraws every frame, box art updates only its own tile, lists aren't re-sorted on every frame, tiles grow smoothly, and the app is optimized (13 MB → 2 MB).

## v3.6.0
- Finds ROMs anywhere on the device and SD card, at any depth: inside Download, unzipped archives, EmuDeck's Emulation/roms, folders named like "Nintendo - Game Boy Advance", and loose ROM files whose file type only one system uses (.gba, .sfc, .nds, .z64…).
- New Settings → Games and emulators → Add a ROM folder, to point Lumen at a folder yourself.
- When nothing is found, Settings shows where Lumen looked.

## v3.5.4
- The clock and top bar stay readable over bright game screenshots.

## v3.5.3
- The game hub only appears when you move down into it, instead of peeking out under the button hints.

## v3.5.2
- Games that showed no art on earlier versions get their box art now too.

## v3.5.1
- Box art now downloads from libretro's GitHub mirror (their thumbnail server was returning "not found").

## v3.5.0
- Console-style menus throughout:
  - Press up on Home to reach Search, Settings and your profile in the top bar.
  - Press down past Play to open the game hub: more games for that system, its emulator, and your play time.
  - Settings now has sections down the left (Games and emulators, Home screen, Controllers, Sound, Screen, Network, Power and performance, Storage, System).
- Lumen's own Wi-Fi (scan, enter a password, connect), Bluetooth, volume, brightness, battery and storage pages, so Android's settings are rarely needed (root for Wi-Fi and brightness).
- "Match Android to Lumen": dark mode and Lumen's blue in Android's own screens (root).
- Search games and apps with an on-screen keyboard.
- Profile with your name, play time and most played games. Lumen now tracks play time.
- "Return to game" at the top of the Quick menu takes you back to what you were playing.
- Select sorts the game library: name, recently played, recently added or most played.
- Every system's emulator can be chosen in Settings → Games and emulators.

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
