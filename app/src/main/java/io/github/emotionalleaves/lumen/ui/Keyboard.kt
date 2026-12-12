package io.github.emotionalleaves.lumen.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.emotionalleaves.lumen.input.Pad

/** An on-screen keyboard driven by the d-pad. X deletes, Start finishes, Back cancels. */
class Keyboard {
    var text by mutableStateOf("")
    var row by mutableStateOf(1)
    var col by mutableStateOf(0)
    var shift by mutableStateOf(false)

    sealed interface Result { data object None : Result; data object Changed : Result; data object Done : Result; data object Cancel : Result; data object ExitRight : Result }

    fun reset(start: String = "") { text = start; row = 1; col = 0; shift = false }

    fun keyAt(r: Int, c: Int): String = if (r < ROWS.size) ROWS[r][c].toString().let { if (shift) it.uppercase() else it } else SPECIAL[c]

    fun handle(p: Pad): Result {
        when (p) {
            Pad.Up -> if (row > 0) { if (row == ROWS.size) col = (col * 10 / SPECIAL.size + 1).coerceAtMost(9); row-- }
            Pad.Down -> if (row < ROWS.size) { row++; if (row == ROWS.size) col = (col * SPECIAL.size / 10).coerceAtMost(SPECIAL.lastIndex) }
            Pad.Left -> if (col > 0) col--
            Pad.Right -> { val max = if (row == ROWS.size) SPECIAL.lastIndex else 9; if (col < max) col++ else return Result.ExitRight }
            Pad.Options -> { text = text.dropLast(1); return Result.Changed }
            Pad.L1 -> { text = text.dropLast(1); return Result.Changed }
            Pad.R1 -> { text += " "; return Result.Changed }
            Pad.Menu -> return Result.Done
            Pad.Back -> return Result.Cancel
            Pad.Confirm -> return press()
            else -> {}
        }
        return Result.None
    }

    private fun press(): Result {
        if (row < ROWS.size) { text += keyAt(row, col); if (shift) shift = false; return Result.Changed }
        return when (SPECIAL[col]) {
            SHIFT -> { shift = !shift; Result.None }
            SPACE -> { text += " "; Result.Changed }
            DELETE -> { text = text.dropLast(1); Result.Changed }
            else -> Result.Done
        }
    }

    companion object {
        val ROWS = listOf("1234567890", "qwertyuiop", "asdfghjkl'", "zxcvbnm,.-")
        const val SHIFT = "⇧"; const val SPACE = "Space"; const val DELETE = "⌫"; const val DONE = "Done"
        val SPECIAL = listOf(SHIFT, SPACE, DELETE, DONE)
    }
}
