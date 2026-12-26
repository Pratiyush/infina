package dev.infina

import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowInsets
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.termux.terminal.TerminalSession
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient

/** Turns touch, key-row and keyboard input into terminal input. */
class TerminalInput(private val ui: UiState, private val sessions: SessionManager) : TerminalViewClient {
    var view: TerminalView? = null
    /** The terminal this input belongs to. */
    var tab: Tab? = null
    var ctrl by mutableStateOf(Sticky.Off)
    var alt by mutableStateOf(Sticky.Off)

    /** The view reads the sticky modifiers itself through [readControlKey] and [readAltKey]. */
    fun send(keyCode: Int) {
        val v = view ?: return
        v.onKeyDown(keyCode, KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
        v.onKeyUp(keyCode, KeyEvent(KeyEvent.ACTION_UP, keyCode))
        consume()
    }

    fun type(text: String) { view?.inputCodePoint(TerminalView.KEY_EVENT_SOURCE_SOFT_KEYBOARD, text.codePointAt(0), false, false) }
    fun write(s: String) { (tab ?: sessions.current)?.session?.write(s) }
    fun paste() { (tab ?: sessions.current)?.let { sessions.paste(it.session) } }

    fun toggleKeyboard() {
        val v = view ?: return
        if (v.rootWindowInsets?.isVisible(WindowInsets.Type.ime()) == true) v.windowInsetsController?.hide(WindowInsets.Type.ime())
        else v.showKeyboard()
    }

    private fun consume() { ctrl = ctrl.used(); alt = alt.used() }

    /** "Press Enter" on a finished terminal closes it. */
    private fun closeIfFinished(s: TerminalSession?): Boolean {
        if (s == null || s.isRunning || s.pid == 0) return false
        sessions.tabs.firstOrNull { it.session === s }?.let(sessions::close)
        return true
    }

    override fun onKeyDown(keyCode: Int, e: KeyEvent, s: TerminalSession?) =
        (keyCode == KeyEvent.KEYCODE_ENTER || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER) && closeIfFinished(s)

    override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, s: TerminalSession?): Boolean {
        // Runs after the view has read the modifiers for this key, so they can be released now.
        consume()
        return (codePoint == 13 || codePoint == 10) && closeIfFinished(s)
    }

    override fun onScale(scale: Float): Float {
        ui.changeFont(FontSize.pinch(ui.fontSize, scale) ?: return scale)
        return 1f
    }

    override fun onSingleTapUp(e: MotionEvent?) { view?.showKeyboard() }
    override fun readControlKey() = ctrl != Sticky.Off
    override fun readAltKey() = alt != Sticky.Off
    override fun readShiftKey() = false
    override fun readFnKey() = false
    override fun shouldBackButtonBeMappedToEscape() = false
    /** Stops keyboards from holding back text for suggestions, which breaks shells. */
    override fun shouldEnforceCharBasedInput() = true
    override fun isTerminalViewSelected() = true
    override fun copyModeChanged(copyMode: Boolean) {}
    override fun onKeyUp(keyCode: Int, e: KeyEvent?) = false
    override fun onLongPress(e: MotionEvent?) = false
}
