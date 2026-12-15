package io.github.emotionalleaves.lumen

import io.github.emotionalleaves.lumen.data.Combo
import io.github.emotionalleaves.lumen.data.Settings
import org.junit.Assert.assertEquals
import org.junit.Test

class ShortcutsTest {
    @Test fun listsOnlyTheShortcutsThatWork() {
        val all = inGameShortcuts(Settings(combo = Combo.SelectStart, captureButton = true, gameMenu = true), root = true, retroArch = true).map { it.first }
        assertEquals(listOf("L3 + R3", "Select + Start", "Select + R1", "Select + L1", "Start + Select"), all)
        assertEquals(listOf("Start + Select"), inGameShortcuts(Settings(combo = Combo.SelectStart), root = false, retroArch = true).map { it.first })
        assertEquals(listOf("L3 + R3", "Home"), inGameShortcuts(Settings(combo = Combo.HomeButton, captureButton = false), root = true, retroArch = false).map { it.first })
    }
}

class FolderSummaryTest {
    @Test fun sharedParentsAreSaidOnce() {
        assertEquals("Download/EmuDeck/roms: snes, gba; ROMs/psx",
            io.github.emotionalleaves.lumen.ui.folderSummary(listOf("Download/EmuDeck/roms/snes", "Download/EmuDeck/roms/gba", "ROMs/psx")))
        assertEquals("1 h", io.github.emotionalleaves.lumen.ui.hours(3600_000L))
        assertEquals("1 h 20 min", io.github.emotionalleaves.lumen.ui.hours(80 * 60_000L))
    }
}
