package dev.infina

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient
import dev.infina.runtime.LinuxRuntime

/** The same rule as project_new in lib/projects.sh. */
fun projectName(nameOrAddress: String) = nameOrAddress.trimEnd('/').substringAfterLast('/').substringAfterLast(':').removeSuffix(".git")

class Tab(val number: Int, val session: TerminalSession, val label: String, val project: String?) {
    var title by mutableStateOf<String?>(null)
}

/** Owns every open terminal. Main thread only. Lives as long as the process, so it outlasts the activity. */
class SessionManager(
    private val context: Context,
    private val runtime: LinuxRuntime,
    private val alerts: Alerts,
    private val saveOpen: (Set<String>) -> Unit,
    /** Projects can keep running with no terminal open, and need the service just as much. */
    private val projectsRunning: () -> Boolean,
    private val lastProject: (String) -> Unit,
    private val runHidden: (List<String>) -> Unit,
) : TerminalSessionClient {
    val tabs = mutableStateListOf<Tab>()
    var current by mutableStateOf<Tab?>(null)
        private set
    /** The agent that slides down over any screen. Not one of the tabs. */
    var quake by mutableStateOf<Tab?>(null)
        private set
    private val watchers = LinkedHashSet<(TerminalSession) -> Unit>()
    /** Screens showing a terminal are told when it changes. */
    fun watch(f: (TerminalSession) -> Unit) { watchers += f }
    fun unwatch(f: (TerminalSession) -> Unit) { watchers -= f }
    private fun redraw(s: TerminalSession) = watchers.toList().forEach { it(s) }

    fun open(command: List<String> = LinuxRuntime.LOGIN_SHELL, label: String = "bash", project: String? = null): Tab {
        val spec = runtime.launch(command)
        val session = TerminalSession(
            spec.argv[0], spec.cwd.path, spec.argv.toTypedArray(),
            spec.env.map { "${it.key}=${it.value}" }.toTypedArray(), SCROLLBACK, this,
        )
        val number = generateSequence(1) { it + 1 }.first { n -> tabs.none { it.number == n } }
        return Tab(number, session, label, project).also { tabs += it; current = it; updateService() }
    }

    fun openQuake(): Tab = quake ?: open(listOf("/bin/bash", "-lc", "exec infina agent --project scratch"), "agent").also { t ->
        tabs -= t; current = tabs.lastOrNull(); quake = t; updateService()
    }

    fun select(tab: Tab) { if (tab in tabs) current = tab }

    fun step(by: Int) {
        if (tabs.isNotEmpty()) current = tabs[(tabs.indexOf(current) + by).mod(tabs.size)]
    }

    fun close(tab: Tab) {
        val i = tabs.indexOf(tab)
        if (i < 0) return
        tabs.removeAt(i)
        // The pid is 0 until the terminal is first drawn, and kill(0) would kill this app.
        if (tab.session.pid > 0) tab.session.finishIfRunning()
        if (current === tab) current = tabs.getOrNull(i) ?: tabs.lastOrNull()
        updateService()
    }

    /** Opens a project in a terminal, or goes to the one already showing it. */
    fun openProject(name: String, vararg options: String) {
        lastProject(name)
        val tab = tabs.firstOrNull { it.project == name }
        if (tab != null) select(tab) else openInProject(name, "open", name, *options)
    }

    /**
     * Goes to an agent in a project, starting it if needed. If the project is already on screen, the
     * command runs beside it and tmux switches that screen to the agent.
     */
    fun openAgent(project: String, vararg options: String) {
        lastProject(project)
        val command = arrayOf("agent", "--project", project, *options)
        val tab = tabs.firstOrNull { it.project == project }
        if (tab == null) openInProject(project, *command) else { select(tab); runHidden(listOf("infina") + command) }
    }

    private fun openInProject(project: String, vararg command: String) {
        open(listOf("/bin/bash", "-lc", "exec infina \"\$@\"", "infina") + command, project, project)
    }

    /** Makes or clones a project. If that fails, the tab stays open with the reason. */
    fun newProject(nameOrAddress: String) {
        val name = projectName(nameOrAddress)
        lastProject(name)
        open(listOf("/bin/bash", "-lc", "exec infina new \"\$1\"", "infina", nameOrAddress), name, name)
    }

    /** Gives open terminals the new theme's colours. */
    fun recolour() = (tabs + listOfNotNull(quake)).forEach { t -> t.session.emulator?.let { it.mColors.reset(); redraw(t.session) } }

    fun updateService() {
        saveOpen(tabs.mapNotNull { it.project }.toSet())
        SessionService.update(context, tabs.isNotEmpty() || quake != null || projectsRunning())
    }

    private fun tabOf(s: TerminalSession) = tabs.firstOrNull { it.session === s }

    override fun onTextChanged(s: TerminalSession) = redraw(s)
    override fun onTitleChanged(s: TerminalSession) { tabOf(s)?.title = s.title?.takeIf { it.isNotBlank() } }

    /** A clean exit closes the tab. A failure stays on screen so the user can read why. */
    override fun onSessionFinished(s: TerminalSession) { if (quake?.session === s) { quake = null; updateService() } else if (s.exitStatus == 0) tabOf(s)?.let(::close) }

    override fun onCopyTextToClipboard(s: TerminalSession, text: String?) = copy(text)
    override fun onPasteTextFromClipboard(s: TerminalSession?) { s?.let(::paste) }
    /** Programs ring the bell when they want attention. */
    override fun onBell(s: TerminalSession) { tabOf(s)?.let { alerts.post(context.getString(R.string.bell, it.title ?: it.label)) } }
    override fun onColorsChanged(s: TerminalSession) = redraw(s)
    override fun onTerminalCursorStateChange(state: Boolean) {}

    fun copy(text: String?) {
        if (!text.isNullOrEmpty()) clipboard.setPrimaryClip(ClipData.newPlainText("terminal", text))
    }

    fun paste(s: TerminalSession) {
        val text = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)
        if (!text.isNullOrEmpty() && s.isRunning) s.emulator?.paste(text.toString())
    }

    private val clipboard get() = context.getSystemService(ClipboardManager::class.java)

    private companion object { const val SCROLLBACK = 5000 }
}
