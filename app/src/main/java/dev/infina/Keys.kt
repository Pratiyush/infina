package dev.infina

import android.view.KeyEvent

enum class Action { NewTab, CloseTab, NextTab, PreviousTab, Agent, Menu, Quake, Clips, Copy, Paste, FontUp, FontDown, FontReset }

/** App shortcuts for external keyboards. Everything else belongs to the program in the terminal. */
fun shortcut(keyCode: Int, ctrl: Boolean, shift: Boolean, alt: Boolean): Action? {
    if (!ctrl || alt) return null
    if (keyCode == KeyEvent.KEYCODE_TAB) return if (shift) Action.PreviousTab else Action.NextTab
    if (keyCode == KeyEvent.KEYCODE_GRAVE) return Action.Quake
    if (!shift) return null
    return when (keyCode) {
        KeyEvent.KEYCODE_T -> Action.NewTab
        KeyEvent.KEYCODE_W -> Action.CloseTab
        KeyEvent.KEYCODE_A -> Action.Agent
        KeyEvent.KEYCODE_P -> Action.Menu
        KeyEvent.KEYCODE_H -> Action.Clips
        KeyEvent.KEYCODE_C -> Action.Copy
        KeyEvent.KEYCODE_V -> Action.Paste
        KeyEvent.KEYCODE_EQUALS, KeyEvent.KEYCODE_PLUS -> Action.FontUp
        KeyEvent.KEYCODE_MINUS -> Action.FontDown
        KeyEvent.KEYCODE_0 -> Action.FontReset
        else -> null
    }
}

/** A key-row modifier: one tap applies to the next key, a second tap locks it, a third releases it. */
enum class Sticky {
    Off, Once, Locked;
    fun tapped() = when (this) { Off -> Once; Once -> Locked; Locked -> Off }
    fun used() = if (this == Once) Off else this
}

object FontSize {
    const val DEFAULT = 14
    fun clamp(sp: Int) = sp.coerceIn(8, 32)
    /** Pinch steps by one size each time the gesture passes 10%. Null means not yet. */
    fun pinch(sp: Int, scale: Float) = when { scale > 1.1f -> clamp(sp + 1); scale < 0.9f -> clamp(sp - 1); else -> null }
}
