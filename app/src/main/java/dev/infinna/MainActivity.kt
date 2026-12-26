package dev.infinna

import android.annotation.SuppressLint
import android.os.Bundle
import android.util.Log
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.termux.view.TerminalView
import kotlin.concurrent.thread

sealed interface Setup {
    data object Working : Setup
    data object Ready : Setup
    class Failed(val reason: String) : Setup
}

class MainActivity : ComponentActivity() {
    private val app get() = application as InfinnaApp
    var setup by mutableStateOf<Setup>(Setup.Working)
        private set
    private var installing = false
    /** Set by the terminal screen while it is showing. */
    var terminal: TerminalView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        prepare()
        setContent { InfinnaScreen(this, app) }
    }

    fun prepare() {
        if (installing) return
        if (app.runtime.isInstalled) return ready()
        setup = Setup.Working
        installing = true
        thread(name = "install") {
            val result = runCatching { app.runtime.install() }
            result.exceptionOrNull()?.let { Log.e("Infinna", "install failed", it) }
            runOnUiThread {
                installing = false
                if (isDestroyed) return@runOnUiThread
                result.fold({ ready() }, { setup = Setup.Failed(it.message ?: it.javaClass.simpleName) })
            }
        }
    }

    private fun ready() {
        setup = Setup.Ready
        if (app.sessions.tabs.isEmpty()) app.sessions.open()
    }

    /** Opens a terminal showing an infinna command, and waits so the result can be read. */
    fun runInTab(label: String, vararg command: String) {
        app.ui.panel = null
        val script = "\"\$@\"; echo; read -rsp 'Press Enter to close' _"
        app.sessions.open(listOf("/bin/bash", "-lc", script, "infinna", "infinna") + command, label)
    }

    /** Deletes Linux and every installed tool, then sets it up again. The home folder is kept. */
    fun resetLinux() {
        app.ui.panel = null
        setup = Setup.Working
        app.sessions.tabs.toList().forEach(app.sessions::close)
        thread(name = "reset") {
            val result = runCatching {
                check(app.linux.awaitQuiet()) { getString(R.string.still_running) }
                app.runtime.reset()
            }
            result.exceptionOrNull()?.let { Log.e("Infinna", "reset failed", it) }
            runOnUiThread {
                result.fold({ prepare() }, { setup = Setup.Failed(it.message ?: it.javaClass.simpleName) })
            }
        }
    }

    fun run(action: Action) {
        val s = app.sessions
        when (action) {
            Action.NewTab -> if (setup == Setup.Ready) s.open()
            Action.CloseTab -> s.current?.let(s::close)
            Action.NextTab -> s.step(1)
            Action.PreviousTab -> s.step(-1)
            Action.Copy -> s.copy(terminal?.activeSelectedText)
            Action.Paste -> s.current?.let { s.paste(it.session) }
            Action.FontUp -> app.ui.changeFont(app.ui.fontSize + 1)
            Action.FontDown -> app.ui.changeFont(app.ui.fontSize - 1)
            Action.FontReset -> app.ui.changeFont(FontSize.DEFAULT)
        }
    }

    /** Handled here because the terminal view drops its selection on any key before asking its client. */
    @SuppressLint("RestrictedApi") // Lint false positive: this overrides the public Activity method.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val action = shortcut(event.keyCode, event.isCtrlPressed, event.isShiftPressed, event.isAltPressed)
        if (action == null) {
            // The terminal drops its selection on any key, so pressing Ctrl would undo it before Ctrl+Shift+C.
            if (KeyEvent.isModifierKey(event.keyCode) && terminal?.isSelectingText == true) return true
            // Typing always goes to the terminal, even after a tab or key-row button took focus.
            terminal?.let { if (!it.hasFocus()) it.requestFocus() }
            return super.dispatchKeyEvent(event)
        }
        if (event.action == KeyEvent.ACTION_DOWN && (event.repeatCount == 0 || action == Action.FontUp || action == Action.FontDown)) run(action)
        return true
    }
}
