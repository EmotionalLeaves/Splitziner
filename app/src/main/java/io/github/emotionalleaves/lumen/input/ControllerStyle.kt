package io.github.emotionalleaves.lumen.input

import android.view.KeyEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * The Retroid Pocket's "Controller style" switch (Settings > Handheld settings > Input).
 *
 * The face buttons are printed Nintendo-style (A on the right, B at the bottom, X on top, Y on the left).
 * - **Retro**: each button sends the key it's printed with (the right button sends BUTTON_A).
 * - **Xbox**: buttons send keys by position like an Xbox pad (the bottom button sends BUTTON_A,
 *   the right one BUTTON_B, the left one BUTTON_X, the top one BUTTON_Y).
 * - **Other**: any other controller; its keys are taken at face value.
 *
 * Facts from RetroArch's official Pocket 5 profiles (retroarch-joypad-autoconfig, android/Retroid_Pocket_5*.cfg):
 * vendor 8226, product 12289 "Retroid Pocket Controller" in Retro mode, product 12290
 * "Xbox Wireless Controller" in Xbox mode. Retroid's firmware also stores the switch as
 * `temp_abxy_layout_mode` (0 = Xbox, 1 = Retro).
 */
enum class ControllerStyle(val label: String) {
    Retro("Retro"), Xbox("Xbox"), Other("Standard");

    companion object {
        const val RETROID_VENDOR = 8226
        const val RETRO_PRODUCT = 12289
        const val XBOX_PRODUCT = 12290

        /** The style of one input device, or null when it isn't a Retroid built-in controller. */
        fun of(vendor: Int, product: Int, name: String?): ControllerStyle? = when {
            vendor == RETROID_VENDOR && product == RETRO_PRODUCT -> Retro
            vendor == RETROID_VENDOR && product == XBOX_PRODUCT -> Xbox
            name.equals("Retroid Pocket Controller", ignoreCase = true) -> Retro
            vendor == RETROID_VENDOR && name.equals("Xbox Wireless Controller", ignoreCase = true) -> Xbox
            else -> null
        }

        /** Reads Retroid's own setting value (as printed by `settings get`); null when missing or unknown. */
        fun fromSetting(value: String?): ControllerStyle? = when (value?.trim()) {
            "0" -> Xbox
            "1" -> Retro
            else -> null
        }
    }
}

/** What each face button is called on the device right now, so on-screen hints match the printed letters. */
object ButtonLabels {
    /** The controller style currently in use; Compose state so hints redraw when you flip the switch. */
    var style by mutableStateOf(ControllerStyle.Other)

    /** The letter printed on the button that sends [keyCode] in [style]. */
    fun printed(keyCode: Int, style: ControllerStyle = this.style): String {
        val xbox = style == ControllerStyle.Xbox
        return when (keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> if (xbox) "B" else "A"
            KeyEvent.KEYCODE_BUTTON_B -> if (xbox) "A" else "B"
            KeyEvent.KEYCODE_BUTTON_X -> if (xbox) "Y" else "X"
            KeyEvent.KEYCODE_BUTTON_Y -> if (xbox) "X" else "Y"
            else -> KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_BUTTON_")
        }
    }

    /** Which key confirms in Lumen: BUTTON_A, unless the "swap confirm and back" setting is on. */
    fun confirmKey(swap: Boolean) = if (swap) KeyEvent.KEYCODE_BUTTON_B else KeyEvent.KEYCODE_BUTTON_A
    fun backKey(swap: Boolean) = if (swap) KeyEvent.KEYCODE_BUTTON_A else KeyEvent.KEYCODE_BUTTON_B

    /**
     * Whether RetroArch's menu should swap OK and Cancel so it confirms with the same physical button as Lumen.
     * With the right Pocket 5 profile, RetroArch's "A" is always the right-hand button, and unswapped it confirms
     * with A. Lumen confirms with the button sending BUTTON_A: the right one in Retro mode, the bottom one in Xbox mode.
     */
    fun retroArchSwapOk(style: ControllerStyle, swap: Boolean): Boolean {
        val lumenConfirmsBottom = (style == ControllerStyle.Xbox || style == ControllerStyle.Other) != swap
        return lumenConfirmsBottom
    }
}
