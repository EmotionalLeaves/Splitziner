package io.github.emotionalleaves.lumen

import io.github.emotionalleaves.lumen.games.ArtKind
import io.github.emotionalleaves.lumen.games.ArtStore
import io.github.emotionalleaves.lumen.games.Game
import io.github.emotionalleaves.lumen.games.GameLauncher
import io.github.emotionalleaves.lumen.games.GameScanner
import io.github.emotionalleaves.lumen.games.Platforms
import io.github.emotionalleaves.lumen.games.RomFolder
import io.github.emotionalleaves.lumen.games.StartSpec
import io.github.emotionalleaves.lumen.games.EmulatorSetup
import io.github.emotionalleaves.lumen.games.LaunchCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

class GamesTest {
    private val platforms = Platforms(File("src/main/assets/platforms.json").readText())

    @Test fun bundledPlatformsLoad() {
        assertTrue(platforms.all.size > 100)
        assertNotNull(platforms["gc"]); assertNotNull(platforms["ps2"]); assertNotNull(platforms["switch"])
        assertEquals("Nintendo - GameCube", platforms["gc"]!!.libretro)
    }

    @Test fun folderNamesFromOtherFrontends() {
        assertEquals("3ds", platforms.forFolder("n3ds")!!.id)
        assertEquals("genesis", platforms.forFolder("megadrive")!!.id)
        assertEquals("psx", platforms.forFolder("PSX")!!.id)
        assertEquals("gc", platforms.forFolder("gc")!!.id)
        assertEquals("master", platforms.forFolder("mastersystem")!!.id)
        assertNull(platforms.forFolder("bios"))
    }

    @Test fun titles() {
        assertEquals("The Legend of Zelda - Ocarina of Time" to "USA", GameScanner.cleanTitle("Legend of Zelda, The - Ocarina of Time (USA) (Rev 1)"))
        assertEquals("Metroid Prime" to "USA", GameScanner.cleanTitle("Metroid Prime (USA)"))
        assertEquals("Super Mario World" to null, GameScanner.cleanTitle("Super_Mario_World"))
        assertEquals("Pokemon Emerald" to "USA, Europe", GameScanner.cleanTitle("Pokemon Emerald (USA, Europe) [!]"))
    }

    @Test fun scanFindsGamesAndSkipsDiscParts() {
        val root = Files.createTempDirectory("roms").toFile()
        File(root, "ROMs/psx").mkdirs(); File(root, "ROMs/snes").mkdirs(); File(root, "ROMs/bios").mkdirs(); File(root, "ROMs/gba/media").mkdirs()
        File(root, "ROMs/psx/Crash (USA).cue").writeText("FILE \"Crash (USA).bin\" BINARY\n")
        File(root, "ROMs/psx/Crash (USA).bin").writeText("x")
        File(root, "ROMs/snes/Super Mario World (USA).sfc").writeText("x")
        File(root, "ROMs/snes/notes.txt").writeText("x")
        File(root, "ROMs/megadrive").mkdirs(); File(root, "ROMs/megadrive/Sonic The Hedgehog (USA, Europe).md").writeText("x")
        File(root, "ROMs/bios/scph1001.bin").writeText("x")
        File(root, "ROMs/gba/media/cover.png").writeText("x")
        val s = GameScanner(platforms)
        val roots = s.candidateRoots(listOf(root))
        val games = s.scan(s.folders(roots))
        assertEquals(listOf("Crash", "Sonic The Hedgehog", "Super Mario World"), games.map { it.title })
        assertEquals("psx", games[0].platform)
        assertEquals("Crash (USA).cue", games[0].fileName)
    }

    @Test fun findsRomsAnywhere() {
        val root = Files.createTempDirectory("vol").toFile()
        // Like a GitHub artifact unzipped into Download, plus loose files and a full-name folder elsewhere.
        File(root, "Download/EmuDeck-ROMs/Emulation/roms/gba").mkdirs()
        File(root, "Download/EmuDeck-ROMs/Emulation/roms/gba/Metroid Fusion (USA).gba").writeText("x")
        File(root, "Download/EmuDeck-ROMs/Emulation/roms/n3ds").mkdirs()
        File(root, "Download/EmuDeck-ROMs/Emulation/roms/n3ds/Pokemon X (USA).3ds").writeText("x")
        File(root, "Games/Nintendo - Super Nintendo Entertainment System").mkdirs()
        File(root, "Games/Nintendo - Super Nintendo Entertainment System/Super Metroid (USA).sfc").writeText("x")
        File(root, "Download/random").mkdirs()
        File(root, "Download/random/Super Mario 64 (USA).z64").writeText("x")
        File(root, "Download/random/Unknown Disc.iso").writeText("x")
        File(root, "Android/data/org.ppsspp.ppsspp/files/PSP").mkdirs()
        File(root, "Android/data/org.ppsspp.ppsspp/files/PSP/x.cso").writeText("x")
        val s = GameScanner(platforms)
        val (folders, loose) = s.discover(listOf(root))
        val games = s.scan(folders) + loose
        assertEquals(setOf("Metroid Fusion/gba", "Pokemon X/3ds", "Super Metroid/snes", "Super Mario 64/n64"), games.map { "${it.title}/${it.platform}" }.toSet())
    }

    @Test fun parsesAmStartArguments() {
        val args = "-n org.dolphinemu.dolphinemu/.ui.main.MainActivity -a android.intent.action.MAIN -e AutoStartFile {file.uri} --ez resume 1 --activity-clear-task"
        val spec = GameLauncher.parse(args, "/storage/emulated/0/ROMs/gc/a.rvz", "content://x/a.rvz")
        assertEquals("org.dolphinemu.dolphinemu" to "org.dolphinemu.dolphinemu.ui.main.MainActivity", spec.component)
        assertEquals("android.intent.action.MAIN", spec.action)
        assertEquals(StartSpec.Str("AutoStartFile", "content://x/a.rvz"), spec.extras[0])
        assertEquals(StartSpec.Bool("resume", true), spec.extras[1])
        assertEquals(GameLauncher.FLAG_ACTIVITY_CLEAR_TASK, spec.flags)
    }

    @Test fun retroArchGetsTheFullCorePath() {
        val args = platforms["snes"]!!.players.first { it.id == "snes.ra64.snes9x" }.args
        val spec = GameLauncher.expandCore(GameLauncher.parse(args, "/r/snes/a.sfc", "content://x"))
        assertTrue(spec.extras.contains(StartSpec.Str("LIBRETRO", "/data/data/com.retroarch.aarch64/cores/snes9x_libretro_android.so")))
        assertTrue(spec.extras.contains(StartSpec.Str("ROM", "/r/snes/a.sfc")))
    }

    @Test fun retroArchBeatsSmallAppsButNotDolphin() {
        val gb = platforms["gb"]!!
        // Pizza Boy installed alongside RetroArch: RetroArch (Gambatte) wins for Game Boy.
        val p = GameLauncher.choose(gb, "a.gb", setOf("it.dbtecno.pizzaboy", "com.retroarch.aarch64"), null, { null })!!
        assertEquals("com.retroarch.aarch64", p.pkg); assertEquals("gambatte", p.core)
        // Only Pizza Boy: it's still used.
        assertEquals("it.dbtecno.pizzaboy", GameLauncher.choose(gb, "a.gb", setOf("it.dbtecno.pizzaboy"), null, { null })!!.pkg)
        // GameCube keeps Dolphin first even with RetroArch installed.
        assertEquals("org.dolphinemu.dolphinemu", GameLauncher.choose(platforms["gc"]!!, "a.rvz", setOf("org.dolphinemu.dolphinemu", "com.retroarch.aarch64"), null, { null })!!.pkg)
        // Best cores: mGBA for GBA, a PS1 core that needs no BIOS.
        assertEquals("mgba", GameLauncher.choose(platforms["gba"]!!, "a.gba", setOf("com.retroarch.aarch64"), null, { null })!!.core)
        assertEquals("pcsx_rearmed", GameLauncher.choose(platforms["psx"]!!, "a.cue", setOf("com.retroarch.aarch64"), null, { null })!!.core)
    }

    @Test fun picksAnInstalledEmulatorWithNoSetup() {
        val gc = platforms["gc"]!!
        assertEquals("gc.org.dolphinemu.dolphinemu", GameLauncher.choose(gc, "a.rvz", setOf("org.dolphinemu.dolphinemu", "com.retroarch.aarch64"), null, { null })!!.id)
        val snes = platforms["snes"]!!
        val ra = GameLauncher.choose(snes, "a.sfc", setOf("com.retroarch.aarch64"), null, { setOf("bsnes_libretro_android.so", "snes9x_libretro_android.so") })!!
        assertEquals("com.retroarch.aarch64", ra.pkg)
        assertEquals("snes9x", ra.core)
        // The person's own choice wins.
        assertEquals("snes.ra64.higan_sfc", GameLauncher.choose(snes, "a.sfc", setOf("com.retroarch.aarch64"), "snes.ra64.higan_sfc", { null })!!.id)
        assertNull(GameLauncher.choose(gc, "a.rvz", setOf("com.whatever"), null, { null }))
    }

    @Test fun retroArchSetup() {
        val listing = """<a href="/stable/1.9.9/">1.9.9</a><a href="/stable/1.21.0/">1.21.0</a><a href="/stable/1.20.0/">"""
        assertEquals("1.21.0", io.github.emotionalleaves.lumen.games.EmulatorSetup.newestVersion(listing))
        val cfg = io.github.emotionalleaves.lumen.games.EmulatorSetup.configText("video_fullscreen = \"false\"\n")
        assertTrue(cfg.contains("video_fullscreen = \"false\"")) // the person's own choice is kept
        assertTrue(cfg.contains("savestate_auto_save = \"false\""))
        assertTrue(cfg.contains("input_menu_toggle_gamepad_combo = \"4\""))
        // Settings an earlier version preset that could hang RetroArch are taken out again.
        val fixed = io.github.emotionalleaves.lumen.games.EmulatorSetup.configText("video_driver = \"vulkan\"\nvideo_fullscreen = \"true\"\n")
        assertTrue(!fixed.contains("vulkan"))
    }

    @Test fun biosFoundAnywhereAndPutInPlace() {
        val vol = Files.createTempDirectory("bios").toFile()
        val sys = File(vol, "Lumen/system")
        File(vol, "Download/old stuff/BIOS").mkdirs()
        File(vol, "Download/old stuff/BIOS/SCPH1001.BIN").writeText("ps1")
        File(vol, "Download/dc_boot.bin").writeText("dc")
        val reqs = io.github.emotionalleaves.lumen.games.Bios.forSystems(setOf("psx", "dreamcast", "gb"))
        assertEquals(3, reqs.size)
        assertTrue(io.github.emotionalleaves.lumen.games.Bios.check(reqs, sys).all { it.found == null })
        val added = io.github.emotionalleaves.lumen.games.Bios.findAndInstall(reqs, listOf(vol), useRoot = false, systemDir = sys)
        assertEquals(2, added)
        assertTrue(File(sys, "scph1001.bin").isFile)
        assertTrue(File(sys, "dc/dc_boot.bin").isFile)
        val after = io.github.emotionalleaves.lumen.games.Bios.check(reqs, sys)
        assertEquals(listOf(true, true, false), after.map { it.found != null })
    }

    @Test fun backupAndRestoreRoundTrip() {
        val base = Files.createTempDirectory("media").toFile()
        val dir = File(base, "Lumen/Backups").absolutePath
        File(base, "Android/data/com.retroarch.aarch64/files/saves").mkdirs()
        File(base, "Android/data/com.retroarch.aarch64/files/saves/Metroid.srm").writeText("save1")
        File(base, "ROMs/snes").mkdirs()
        File(base, "ROMs/snes/Zelda.srm").writeText("save2")
        File(base, "ROMs/snes/Zelda.sfc").writeText("rom")
        File(base, "Jade's games").mkdirs()
        File(base, "Jade's games/Mario.srm").writeText("save3")
        fun sh(cmd: String): Int = ProcessBuilder("sh", "-c", cmd).redirectErrorStream(true).start().let { p -> p.inputStream.readBytes(); p.waitFor() }
        fun local(cmd: String) = cmd.replace("/data/media/0", base.absolutePath).replace(io.github.emotionalleaves.lumen.data.Backups.DIR, dir)
        val out = "$dir/test.tar.gz"
        assertEquals(0, sh(local(io.github.emotionalleaves.lumen.data.Backups.backupCommand(out, listOf("/storage/emulated/0/ROMs/snes", "/storage/emulated/0/Jade's games")))))
        assertTrue(File(out).length() > 0)
        File(base, "Android/data/com.retroarch.aarch64/files/saves/Metroid.srm").delete()
        File(base, "ROMs/snes/Zelda.srm").writeText("overwritten")
        File(base, "Jade's games/Mario.srm").delete()
        assertEquals(0, sh(local(io.github.emotionalleaves.lumen.data.Backups.restoreCommand(out))))
        assertEquals("save1", File(base, "Android/data/com.retroarch.aarch64/files/saves/Metroid.srm").readText())
        assertEquals("save2", File(base, "ROMs/snes/Zelda.srm").readText())
        assertEquals("save3", File(base, "Jade's games/Mario.srm").readText())
        assertEquals("rom", File(base, "ROMs/snes/Zelda.sfc").readText()) // ROMs themselves aren't in backups
    }

    @Test fun retroArchAlwaysStartsFresh() {
        val spec = GameLauncher.expandCore(GameLauncher.parse("-n com.retroarch.aarch64/com.retroarch.browser.retroactivity.RetroActivityFuture -e ROM {file.path} -e LIBRETRO gambatte -e CONFIGFILE /storage/emulated/0/Android/data/com.retroarch.aarch64/files/retroarch.cfg", "/storage/emulated/0/ROMs/gb/T.gb", "content://x"))
        assertTrue(spec.extras.any { it is StartSpec.Str && it.key == "LIBRETRO" && it.value == "/data/data/com.retroarch.aarch64/cores/gambatte_libretro_android.so" })
        assertEquals("com.retroarch.browser.retroactivity.RetroActivityFuture", spec.component?.second)
    }

    @Test fun rootSeesAndroidDataThroughDataMedia() {
        assertEquals("/data/media/0/Android/data/com.retroarch.aarch64/files/retroarch.cfg", EmulatorSetup.rootPath("/storage/emulated/0/Android/data/com.retroarch.aarch64/files/retroarch.cfg"))
        assertEquals("/data/data/x", EmulatorSetup.rootPath("/data/data/x"))
    }

    @Test fun retroArchConfigNeverAutoLoadsStatesAndSettles() {
        val user = "savestate_auto_load = \"true\"\nvideo_driver = \"vulkan\"\nvideo_smooth = \"true\"\n"
        val once = EmulatorSetup.configText(user)
        assertTrue(once.contains("savestate_auto_load = \"false\""))
        assertFalse(once.contains("savestate_auto_load = \"true\""))
        assertFalse(once.contains("vulkan"))
        assertTrue(once.contains("video_smooth = \"true\""))
        // Re-sorted by RetroArch, it's still recognised as already done.
        val resorted = once.lines().filter { it.isNotBlank() }.sorted().joinToString("\n")
        assertEquals(once.lines().filter { it.isNotBlank() }.toSet(), EmulatorSetup.configText(resorted).lines().filter { it.isNotBlank() }.toSet())
    }

    @Test fun crashesOfOtherProcessesAreNeverBlamedOnTheGame() {
        val other = "F/libc    (17039): Fatal signal 6 (SIGABRT), code -1 (SI_QUEUE) in tid 17039 (main), pid 17039 (main)\nI/RetroArch( 4866): [Content] Loading content file: /x/Unbound.gba"
        assertFalse(LaunchCheck.read(other, "4866", "com.retroarch.aarch64").failed)
        val own = "F/libc    ( 4866): Fatal signal 6 (SIGABRT), code -1 (SI_QUEUE) in tid 4887 (main), pid 4866 (etroarch.aarch64)\n" +
            "F/DEBUG   ( 5000): pid: 4866, tid: 4887, name: main  >>> com.retroarch.aarch64 <<<\nF/DEBUG   ( 5000): Abort message: 'vulkan init failed'"
        val v = LaunchCheck.read(own, "", "com.retroarch.aarch64")
        assertTrue(v.failed); assertTrue(v.summary.contains("vulkan init failed"))
    }

    @Test fun launchCheckReadsRetroArchLog() {
        assertTrue(LaunchCheck.read("E/RetroArch( 123): [ERROR] [Content] Could not read content file: \"/x.gba\".").failed)
        assertTrue(LaunchCheck.read("E/RetroArch( 123): dlopen failed: library \"/data/data/x/cores/mgba_libretro_android.so\" not found").failed)
        assertEquals("Game running", LaunchCheck.read("I/RetroArch( 1): [INFO] [Content] Loading content file: /x/T.gb").summary)
        // Harmless lines never close a running game.
        assertFalse(LaunchCheck.read("I/RetroArch( 1): [mGBA] GBA BIOS not found, using HLE\nW/libc( 1): dlopen failed: libvulkan_x.so not found\nI/RetroArch( 1): permission denied for optional feature").failed)
    }

    @Test fun everySystemsFirstCoreShipsInsideLumen() {
        val script = File("../tools/fetch-cores.sh").readText()
        GameLauncher.BEST_CORES.values.map { it.first() }.toSet().forEach { core ->
            assertTrue("$core isn't bundled, so it would need internet", Regex("\\b${Regex.escape(core)}\\b").containsMatchIn(script))
        }
    }

    @Test fun storagePrepScriptIsValidShell() {
        val f = File("src/main/assets/prepare-emulator.sh")
        val p = ProcessBuilder("sh", "-n", f.absolutePath).redirectErrorStream(true).start()
        assertEquals(p.inputStream.bufferedReader().readText(), 0, p.waitFor())
    }

    @Test fun looseGamesAreSortedWithTheirDiscTracks() {
        val base = Files.createTempDirectory("store").toFile()
        val roms = File(base, "ROMs"); val snes = File(roms, "snes").apply { mkdirs() }
        File(snes, "Have.sfc").writeText("x")
        val dl = File(base, "Download").apply { mkdirs() }
        File(dl, "Mario.sfc").writeText("rom")
        File(dl, "Crash (Track 1).bin").writeText("t1"); File(dl, "Crash (Track 2).bin").writeText("t2")
        File(dl, "Crash.cue").writeText("FILE \"Crash (Track 1).bin\" BINARY\n  TRACK 01 MODE2/2352\nFILE \"Crash (Track 2).bin\" BINARY\n  TRACK 02 AUDIO\n")
        File(dl, "Crash (Track 1).bin").let { assertTrue(it.isFile) }
        val p = Platforms(File("src/main/assets/platforms.json").readText())
        val folders = listOf(RomFolder(snes, p["snes"]!!))
        val loose = listOf(
            Game(File(dl, "Mario.sfc").path, "snes", "Mario", null, "Mario.sfc", 0),
            Game(File(dl, "Crash.cue").path, "psx", "Crash", null, "Crash.cue", 0),
        )
        assertEquals(3, io.github.emotionalleaves.lumen.games.GameFiles.companions(File(dl, "Crash.cue")).size)
        val root = io.github.emotionalleaves.lumen.games.GameFiles.pickRoot(folders, base)
        assertEquals(roms.absolutePath, root.absolutePath)
        val moves = io.github.emotionalleaves.lumen.games.GameFiles.planMoves(loose, folders, root)
        assertEquals(2, io.github.emotionalleaves.lumen.games.GameFiles.apply(moves))
        assertTrue(File(snes, "Mario.sfc").isFile)
        assertTrue(File(roms, "psx/Crash.cue").isFile && File(roms, "psx/Crash (Track 2).bin").isFile)
        assertEquals(0, dl.list()!!.size)
        // Space per system, biggest first; deleting takes the disc tracks too.
        val crash = Game(File(roms, "psx/Crash.cue").path, "psx", "Crash", null, "Crash.cue", 0)
        val stats = io.github.emotionalleaves.lumen.games.GameFiles.stats(listOf(crash, Game(File(snes, "Mario.sfc").path, "snes", "Mario", null, "Mario.sfc", 0))) { it }
        assertEquals("psx", stats.first().platform)
        assertTrue(io.github.emotionalleaves.lumen.games.GameFiles.delete(crash))
        assertEquals(0, File(roms, "psx").list()!!.size)
    }

    @Test fun boxArtKeptNextToGamesIsFoundOffline() {
        val dir = Files.createTempDirectory("roms").toFile()
        val rom = File(dir, "Tetris (World).gb").apply { writeText("x") }
        assertNull(ArtStore.localNextToGame(rom, "Tetris (World)", ArtKind.Box))
        File(dir, "media/covers").mkdirs()
        val cover = File(dir, "media/covers/Tetris (World).png").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        assertEquals(cover, ArtStore.localNextToGame(rom, "Tetris (World)", ArtKind.Box))
        val same = File(dir, "Tetris (World).jpg").apply { writeBytes(byteArrayOf(1)) }
        assertEquals(same, ArtStore.localNextToGame(rom, "Tetris (World)", ArtKind.Box)) // a same-name image wins
        assertNull(ArtStore.localNextToGame(rom, "Tetris (World)", ArtKind.Snap))
    }

    @Test fun offlineArtIsNeverMarkedMissing() {
        val cache = Files.createTempDirectory("art").toFile()
        val store = ArtStore(cache, { emptyList() })
        store.online = { false }
        val game = Game("/nope/Tetris (World).gb", "gb", "Tetris", "World", "Tetris (World).gb", 0)
        val p = Platforms(File("src/main/assets/platforms.json").readText())
        assertFalse(store.ensure(game, p["gb"], ArtKind.Box))
        assertTrue(cache.walkTopDown().none { it.name.endsWith(".miss2") })
    }

    @Test fun retroArchApkOnTheDeviceIsPicked() {
        val d = Files.createTempDirectory("dl").toFile()
        fun apk(n: String, mb: Int) = File(d, n).apply { java.io.RandomAccessFile(this, "rw").use { it.setLength(mb * 1_000_000L) } }
        apk("RetroArch_ra32.apk", 120); val a64 = apk("RetroArch_aarch64.apk", 180); apk("notes.apk", 50); apk("RetroArch_tiny.apk", 1)
        assertEquals(a64, EmulatorSetup.pickRetroArchApk(d.listFiles()!!.toList()))
        assertNull(EmulatorSetup.pickRetroArchApk(listOf(File(d, "notes.apk"))))
    }

    @Test fun newerLumenApkOnTheDeviceIsOffered() {
        val d = Files.createTempDirectory("dl").toFile()
        listOf("Lumen-3.20.0.apk", "Lumen-3.22.1 (1).apk", "lumen-3.22.0.apk", "Lumen-notes.apk").forEach { File(d, it).writeText("x") }
        val (v, f) = io.github.emotionalleaves.lumen.update.Updater.newestLocal(d.listFiles()!!.toList(), "3.21.0")!!
        assertEquals("3.22.1", v); assertEquals("Lumen-3.22.1 (1).apk", f.name)
        assertNull(io.github.emotionalleaves.lumen.update.Updater.newestLocal(d.listFiles()!!.toList(), "3.23.0"))
    }

    @Test fun rootCommandsWithBigOutputDontStall() {
        val root = io.github.emotionalleaves.lumen.root.Root
        val before = root.su
        try {
            root.su = "sh" // "sh -c <command>" stands in for "su -c <command>"
            val t = System.currentTimeMillis()
            val r = root.run("head -c 300000 /dev/zero | tr '\\0' 'a'", 10)
            assertTrue("a 300 KB output (like RetroArch's settings file) must not stall: ${r.out.take(40)}", r.ok)
            assertEquals(300000, r.out.length)
            assertTrue(System.currentTimeMillis() - t < 5000)
        } finally { root.su = before }
    }

    @Test fun gbaUses64BitRetroArchWithMgbaNotGpsp() {
        val p = Platforms(File("src/main/assets/platforms.json").readText())["gba"]!!
        val ra32 = setOf("com.retroarch.ra32")
        val gpspOnly: (String) -> Set<String>? = { setOf("gpsp_libretro_android.so") }
        // Only 32-bit RetroArch with only gpSP: gpSP is the last resort, but it's what's there.
        assertEquals("gpsp", GameLauncher.choose(p, "Unbound.gba", ra32, null, gpspOnly)?.core)
        // With 32-bit and an mGBA core it can use, mGBA wins over gpSP.
        assertEquals("mgba", GameLauncher.choose(p, "Unbound.gba", ra32, null, { setOf("gpsp_libretro_android.so", "mgba_libretro_android.so") })?.core)
        // Once 64-bit RetroArch is there, it's used with mGBA (Lumen installs mGBA from its own copy),
        // even if 32-bit RetroArch with gpSP had been chosen before.
        val both = setOf("com.retroarch.ra32", "com.retroarch.aarch64")
        val pick = GameLauncher.choose(p, "Unbound.gba", both, "gba.ra32.gpsp", { emptySet() }) { pkg, core -> pkg == "com.retroarch.aarch64" && core == "mgba" }
        assertEquals("com.retroarch.aarch64", pick?.pkg); assertEquals("mgba", pick?.core)
    }

    @Test fun crashReportBecomesOneLine() {
        val t = """signal 6 (SIGABRT), code -6 (SI_TKILL), fault addr --------
Abort message: 'Scudo ERROR: corrupted chunk header'
      #00 pc 000000000005e5bc  /apex/com.android.runtime/lib64/bionic/libc.so (abort+164) (BuildId: 1)
      #01 pc 0000000000041c10  /apex/com.android.runtime/lib64/bionic/libc.so (scudo::die()+8) (BuildId: 1)
      #02 pc 00000000001a2b30  /data/data/com.retroarch.aarch64/cores/mgba_libretro_android.so (GBALoadROM+80)
      #03 pc 0000000000123456  /data/app/~~x/com.retroarch.aarch64-y/lib/arm64/libretroarch-activity.so"""
        val s = io.github.emotionalleaves.lumen.games.CrashReport.summarize(t)!!
        assertTrue(s, s.startsWith("Crash: SIGABRT"))
        assertTrue(s, s.contains("Scudo ERROR: corrupted chunk header"))
        assertTrue(s, s.contains("mgba_libretro_android.so (GBALoadROM)"))
        assertNull(io.github.emotionalleaves.lumen.games.CrashReport.summarize(""))
    }

    @Test fun safeSettingsAfterACrash() {
        val normal = EmulatorSetup.configText("video_driver = \"vulkan\"\nvideo_threaded = \"true\"\n")
        assertTrue(normal.contains("log_verbosity = \"true\""))
        val safe = EmulatorSetup.configText("video_driver = \"vulkan\"\nvideo_threaded = \"true\"\n", safe = true)
        assertTrue(safe.contains("video_driver = \"gl\"")); assertTrue(safe.contains("video_threaded = \"false\"")); assertTrue(safe.contains("audio_driver = \"opensl\""))
        assertFalse(safe.contains("vulkan"))
    }

    @Test fun gameNativeLibraryBecomesLumenGames() {
        val pc = io.github.emotionalleaves.lumen.games.PcGames
        val games = pc.toGames(listOf(
            io.github.emotionalleaves.lumen.games.PcGames.Row("steam", "1145360", "Hades", true), io.github.emotionalleaves.lumen.games.PcGames.Row("steam", "413150", "Stardew Valley", false),
            io.github.emotionalleaves.lumen.games.PcGames.Row("gog", "1207658924", "Cuphead", true), io.github.emotionalleaves.lumen.games.PcGames.Row("epic", "x", "Broken id", true), io.github.emotionalleaves.lumen.games.PcGames.Row("steam", "1", "", true),
        ))
        assertEquals(listOf("Cuphead", "Hades", "Stardew Valley"), games.map { it.title }) // installed first
        val hades = games.first { it.title == "Hades" }
        assertEquals("gamenative://run?appid=1145360&gamesource=STEAM", hades.path)
        assertTrue(pc.isPc(hades)); assertNull(hades.region)
        assertEquals("Not installed", games.first { it.title == "Stardew Valley" }.region)
        assertTrue(pc.steamArtUrls("1145360").first().contains("/1145360/library_600x900"))
        assertEquals(io.github.emotionalleaves.lumen.data.Kind.Cloud, io.github.emotionalleaves.lumen.data.Classifier.classify("com.nvidia.geforcenow", "GeForce NOW", true, 0))
    }

    @Test fun playLogKeepsTwoWeeksAndRanksTheWeek() {
        val pl = io.github.emotionalleaves.lumen.data.PlayLog
        val today = java.time.LocalDate.of(2026, 12, 13)
        var log = emptyMap<String, Long>()
        log = pl.add(log, "game:old", 99_000_000, today.minusDays(20))
        log = pl.add(log, "game:a", 3_600_000, today.minusDays(1))
        log = pl.add(log, "game:a", 1_800_000, today)
        log = pl.add(log, "game:b", 600_000, today)
        log = pl.add(log, "game:c", 9_000_000, today.minusDays(9)) // last week: not this week's top
        assertFalse(log.keys.any { it.contains("game:old") }) // older than two weeks: dropped
        val week = pl.week(log, today)
        assertEquals(7, week.size); assertEquals(today, week.last().first)
        assertEquals(2_400_000L, week.last().second); assertEquals(3_600_000L, week[5].second)
        assertEquals(listOf("game:a" to 5_400_000L, "game:b" to 600_000L), pl.topThisWeek(log, today))
    }

    @Test fun networkChecksHaveTheirPermission() {
        // Without this permission Android refuses to say whether there's a connection, and every
        // "online?" check quietly answers no (no box art, no backup cores).
        val usesNetworkCheck = File("src/main/java").walkTopDown().filter { it.extension == "kt" }.any { it.readText().contains("getNetworkCapabilities") }
        val manifest = File("src/main/AndroidManifest.xml").readText()
        if (usesNetworkCheck) assertTrue(manifest.contains("android.permission.ACCESS_NETWORK_STATE"))
    }

    @Test fun saveStatePicksThisGamesNewestSlotZero() {
        val ss = io.github.emotionalleaves.lumen.games.SaveStates
        val g = Game("/x/gba/Pokemon Unbound (World).gba", "gba", "Pokemon Unbound", "World", "Pokemon Unbound (World).gba", 0)
        assertEquals("Pokemon Unbound (World).state", ss.fileName(g))
        val f = ss.newest(g, listOf(
            "/x/gba/mGBA/Pokemon Unbound (World).state" to 100L,
            "/data/media/0/RetroArch/states/mGBA/Pokemon Unbound (World).state" to 200L,
            "/x/gba/mGBA/Pokemon Unbound (World).state1" to 999L,   // another slot: not what Continue loads
            "/x/gba/mGBA/Other Game.state" to 500L,
        ))
        assertEquals(200L, f?.time)
        assertNull(ss.newest(g, emptyList()))
    }

    @Test fun wifiOutputParsing() {
        val scan = """    BSSID              Frequency      RSSI           Age(sec)     SSID                                 Flags
  aa:bb:cc:dd:ee:01       5180        -48            1.2         My Home WiFi                         [WPA2-PSK-CCMP][RSN-PSK-CCMP][ESS]
  aa:bb:cc:dd:ee:02       2437        -80            3.4         CoffeeShop                           [ESS]
  aa:bb:cc:dd:ee:03       2437        -70            3.4         My Home WiFi                         [WPA2-PSK-CCMP][ESS]
"""
        val nets = io.github.emotionalleaves.lumen.data.SystemControls.parseScan(scan)
        assertEquals(2, nets.size)
        val home = nets.first { it.ssid == "My Home WiFi" }
        assertEquals("wpa2", home.security); assertEquals(100, home.signal)
        assertEquals("open", nets.first { it.ssid == "CoffeeShop" }.security)
        assertEquals("My Home WiFi", io.github.emotionalleaves.lumen.data.SystemControls.parseConnected("Wifi is enabled\nWifi is connected to \"My Home WiFi\"\n"))
    }

    @Test fun libretroThumbnailUrls() {
        val g = Game("/r/snes/x.sfc", "snes", "Super Mario World", "USA", "Super Mario World (USA) [!].sfc", 0)
        assertEquals(listOf("Super Mario World (USA) [!]", "Super Mario World (USA)"), ArtStore.libretroNames(g))
        assertEquals(
            "https://thumbnails.libretro.com/Nintendo%20-%20Super%20Nintendo%20Entertainment%20System/Named_Boxarts/Super%20Mario%20World%20%28USA%29.png",
            ArtStore.libretroUrl("Nintendo - Super Nintendo Entertainment System", ArtKind.Box, "Super Mario World (USA)"),
        )
        assertEquals("Q_A", ArtStore.libretroSafe("Q&A"))
        assertEquals(
            "https://raw.githubusercontent.com/libretro-thumbnails/Sega_-_Mega_Drive_-_Genesis/master/Named_Boxarts/Sonic%20The%20Hedgehog%20%28USA%2C%20Europe%29.png",
            ArtStore.githubUrl("Sega - Mega Drive - Genesis", ArtKind.Box, "Sonic The Hedgehog (USA, Europe)"),
        )
    }

    @Test fun saveStateThumbnailBesideTheStateIsUsedInPlace() {
        val dir = kotlin.io.path.createTempDirectory("states").toFile()
        val state = java.io.File(dir, "Golden Sun.state").apply { writeText("x") }
        val found = io.github.emotionalleaves.lumen.games.SaveStates.Found(state.path, state.lastModified())
        val cache = kotlin.io.path.createTempDirectory("cache").toFile()
        val before = io.github.emotionalleaves.lumen.root.Root.su
        io.github.emotionalleaves.lumen.root.Root.su = "/nonexistent-su"
        try { org.junit.Assert.assertNull(io.github.emotionalleaves.lumen.games.SaveStates.thumbnail(found, cache)) }
        finally { io.github.emotionalleaves.lumen.root.Root.su = before }
        java.io.File(dir, "Golden Sun.state.png").writeText("png")
        org.junit.Assert.assertEquals(state.path + ".png", io.github.emotionalleaves.lumen.games.SaveStates.thumbnail(found, cache))
    }

    @Test fun retroArchSavesAPictureWithEachState() {
        org.junit.Assert.assertEquals("true", io.github.emotionalleaves.lumen.games.EmulatorSetup.FORCED["savestate_thumbnail_enable"])
    }
}
