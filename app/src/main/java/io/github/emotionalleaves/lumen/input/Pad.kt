package io.github.emotionalleaves.lumen.input

import android.view.KeyEvent

/** Everything the launcher reacts to, whatever button or key produced it. */
enum class Pad { Up, Down, Left, Right, Confirm, Back, Menu, Options, Alt, L1, R1, Home, Search, L2, R2 }

object PadMapper {
    /**
     * Maps an Android key code to a launcher action.
     * [nintendoLayout] swaps the face buttons, so the right-hand button confirms (as on Nintendo-style handhelds).
     * The system Back key always means Back.
     */
    fun fromKey(keyCode: Int, nintendoLayout: Boolean): Pad? = when (keyCode) {
        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_W -> Pad.Up
        KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_S -> Pad.Down
        KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_A -> Pad.Left
        KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_D -> Pad.Right
        KeyEvent.KEYCODE_BUTTON_A -> if (nintendoLayout) Pad.Back else Pad.Confirm
        KeyEvent.KEYCODE_BUTTON_B -> if (nintendoLayout) Pad.Confirm else Pad.Back
        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER,
        KeyEvent.KEYCODE_SPACE -> Pad.Confirm
        KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE, KeyEvent.KEYCODE_DEL -> Pad.Back
        KeyEvent.KEYCODE_BUTTON_X, KeyEvent.KEYCODE_TAB -> Pad.Options
        // Y opens Search from Lumen's main screens (it means Options everywhere else).
        KeyEvent.KEYCODE_BUTTON_Y, KeyEvent.KEYCODE_SEARCH, KeyEvent.KEYCODE_SLASH -> Pad.Search
        KeyEvent.KEYCODE_BUTTON_SELECT -> Pad.Alt
        KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_M -> Pad.Menu
        KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_PAGE_UP, KeyEvent.KEYCODE_Q -> Pad.L1
        KeyEvent.KEYCODE_BUTTON_R1, KeyEvent.KEYCODE_PAGE_DOWN, KeyEvent.KEYCODE_E -> Pad.R1
        // L2 / R2 jump by letter in the Library (and act like L1 / R1 everywhere else).
        KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_MOVE_HOME -> Pad.L2
        KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_MOVE_END -> Pad.R2
        KeyEvent.KEYCODE_BUTTON_MODE -> Pad.Home
        else -> null
    }

    /** Directions repeat while held; buttons fire once per press. */
    fun repeats(p: Pad) = p == Pad.Up || p == Pad.Down || p == Pad.Left || p == Pad.Right
}

/**
 * Turns analog stick and hat positions into direction presses, with a delay before held
 * directions start repeating. Pure logic so it can be unit-tested; the activity feeds it values.
 */
class StickState(private val threshold: Float = 0.55f) {
    private var heldX = 0
    private var heldY = 0

    /** Returns the new directions pressed by this motion sample (at most one per axis). */
    fun update(x: Float, y: Float): List<Pad> {
        val nx = if (x > threshold) 1 else if (x < -threshold) -1 else 0
        val ny = if (y > threshold) 1 else if (y < -threshold) -1 else 0
        val out = ArrayList<Pad>(2)
        if (nx != heldX) { heldX = nx; if (nx != 0) out += if (nx > 0) Pad.Right else Pad.Left }
        if (ny != heldY) { heldY = ny; if (ny != 0) out += if (ny > 0) Pad.Down else Pad.Up }
        return out
    }

    /** The direction currently held, for auto-repeat, or null. */
    fun held(): Pad? = when {
        heldY < 0 -> Pad.Up
        heldY > 0 -> Pad.Down
        heldX < 0 -> Pad.Left
        heldX > 0 -> Pad.Right
        else -> null
    }
}
