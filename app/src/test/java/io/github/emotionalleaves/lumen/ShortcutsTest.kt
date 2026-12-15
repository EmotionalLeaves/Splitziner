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
