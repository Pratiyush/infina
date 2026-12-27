package dev.infina

import android.Manifest
import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.content.res.Configuration
import android.os.Bundle
import android.os.LocaleList
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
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
    val app get() = application as InfinaApp
    var setup by mutableStateOf<Setup>(Setup.Working)
        private set
    /** Projects that were open when Android closed the app. */
    var stoppedProjects by mutableStateOf<Set<String>>(emptySet())
    private var installing = false
    /** Set by the terminal screen while it is showing. */
    var terminal: TerminalView? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        shownLocales = resources.configuration.locales
        prepare()
        setContent {
            LaunchedEffect(Palette.theme.isLight) { styleBars() }
            InfinaScreen(this, app)
            AskDialog(app)
            StartDialog(app) { s, folder -> app.ui.panel = null; app.sessions.openAgent(folder, *agentOptions(s)) }
        }
    }

    fun prepare() {
        if (installing) return
        if (app.runtime.isInstalled) return ready()
        setup = Setup.Working
        installing = true
        thread(name = "install") {
            val result = runCatching { app.runtime.install() }
            result.exceptionOrNull()?.let { Log.e("Infina", "install failed", it) }
            runOnUiThread {
                installing = false
                if (isDestroyed) return@runOnUiThread
                result.fold({ ready() }, { setup = Setup.Failed(it.message ?: it.javaClass.simpleName) })
            }
        }
    }

    private fun ready() {
        setup = Setup.Ready
        if (openPending() || app.sessions.tabs.isNotEmpty()) return
        // Android may have closed the app with projects open. Offer them instead of an empty shell.
        val lost = if (app.tmux.isRunning) emptySet() else app.ui.lastOpen
        if (lost.isEmpty()) app.sessions.open() else { stoppedProjects = lost; app.ui.panel = Panel.Projects }
    }

    /** Android hands over a new language before the text in it is ready, so start the screen afresh. */
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        if (newConfig.locales != shownLocales) { shownLocales = newConfig.locales; window.decorView.post { recreate() } }
    }
    private var shownLocales: LocaleList? = null

    private fun openPending(): Boolean {
        val action = app.ui.pending ?: return false
        app.ui.pending = null
        action(this)
        return app.sessions.tabs.isNotEmpty()
    }

    override fun onStart() {
        super.onStart()
        app.alerts.appVisible = true
        app.alerts.clear()
        isHome = app.launcher.isHome
        if (setup == Setup.Ready) openPending()
    }

    /** Whether Infina is the phone's home screen. */
    var isHome by mutableStateOf(false)
        private set
    private val askHome = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        isHome = app.launcher.isHome
        if (!isHome) app.launcher.setAvailable(false)
    }
    fun toggleHome() {
        if (isHome) { app.launcher.setAvailable(false); isHome = false }
        else { app.launcher.setAvailable(true); askHome.launch(app.launcher.request()) }
    }
    override fun onStop() { app.alerts.appVisible = false; super.onStop() }

    private val askReach = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { got -> app.reacher.allowAgents(got.values.any { it }) }
    fun toggleReach() {
        val missing = (app.reacher.missing(Reach("", null)) + app.reacher.missing(Reach("", ""))).toTypedArray()
        if (app.reacher.agentsReady) app.reacher.allowAgents(false) else if (missing.isEmpty()) app.reacher.allowAgents(true) else askReach.launch(missing)
    }
    private val askContacts = registerForActivityResult(ActivityResultContracts.RequestPermission()) { app.contacts.enable(it) }
    fun toggleContacts() { if (app.contacts.enabled) app.contacts.enable(false) else if (app.contacts.allowed()) app.contacts.enable(true) else askContacts.launch(Manifest.permission.READ_CONTACTS) }
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { app.alerts.enable(it) }
    fun toggleAlerts() {
        if (app.alerts.enabled) app.alerts.enable(false)
        else if (app.alerts.allowed()) app.alerts.enable(true)
        else askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
    }

    /** Opens a terminal showing an infina command, and waits so the result can be read. */
    fun runInTab(label: String, vararg command: String) {
        app.ui.panel = null
        val script = "\"\$@\"; echo; read -rsp 'Press Enter to close' _"
        app.sessions.open(listOf("/bin/bash", "-lc", script, "infina", "infina") + command, label)
    }

    /** Deletes Linux and every installed tool, then sets it up again. The home folder is kept. */
    fun resetLinux() {
        app.ui.panel = null
        setup = Setup.Working
        app.sessions.tabs.toList().forEach(app.sessions::close)
        app.tmux.stop()
        thread(name = "reset") {
            val result = runCatching {
                check(app.linux.awaitQuiet()) { getString(R.string.still_running) }
                app.runtime.reset()
            }
            result.exceptionOrNull()?.let { Log.e("Infina", "reset failed", it) }
            runOnUiThread {
                result.fold({ prepare() }, { setup = Setup.Failed(it.message ?: it.javaClass.simpleName) })
            }
        }
    }

    /** The default agent, in the project used last. Without one installed, shows where to get one. */
    fun startAgent() {
        if (!app.linux.agentReady()) { app.ui.panel = Panel.Agents; return }
        app.ui.panel = null
        // One that is already open is shown. A new one needs a folder first.
        val open = app.running.firstOrNull { (_, programs) -> programs.any { it in AGENT_IDS } }?.first
        if (open != null) app.sessions.openAgent(open) else app.ui.starting = AgentStart(null)
    }

    /** The agent that slides down over whatever is open. */
    internal var quakeInput: TerminalInput? = null
    var quakeShown by mutableStateOf(false)
        private set
    fun toggleQuake(show: Boolean = !quakeShown) {
        if (show && !app.linux.agentReady()) { app.ui.panel = Panel.Agents; return }
        if (show) { app.ui.panel = null; if (app.sessions.tabs.isEmpty()) app.sessions.open(); app.sessions.openQuake() }
        quakeShown = show
    }

    /** Android's own page for choosing this app's language. */
    fun chooseLanguage() {
        if (Build.VERSION.SDK_INT >= 33) startActivity(Intent(Settings.ACTION_APP_LOCALE_SETTINGS, Uri.fromParts("package", packageName, null)))
    }

    /** Asks once, when the user first adds something that needs notifications. */
    fun askForAlerts() { if (!app.alerts.allowed()) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS) }

    fun run(action: Action) {
        val s = app.sessions
        when (action) {
            Action.NewTab -> if (setup == Setup.Ready) s.open()
            Action.CloseTab -> s.current?.let(s::close)
            Action.NextTab -> s.step(1)
            Action.PreviousTab -> s.step(-1)
            Action.Agent -> if (setup == Setup.Ready) startAgent()
            Action.Menu -> app.ui.panel = if (app.ui.panel == Panel.Menu) null else Panel.Menu
            Action.Quake -> if (setup == Setup.Ready) toggleQuake()
            Action.Clips -> app.ui.panel = Panel.Clips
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
