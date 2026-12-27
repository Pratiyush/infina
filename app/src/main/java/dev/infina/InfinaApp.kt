package dev.infina

import android.app.Application
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.util.Log
import dev.infina.runtime.LinuxRuntime
import dev.infina.runtime.ProotDebianRuntime
import java.io.File
import java.io.IOException
import kotlin.concurrent.thread

class InfinaApp : Application() {
    private val guest by lazy { File(filesDir, "guest") }
    private val run by lazy { File(filesDir, "run") }
    val runtime: LinuxRuntime by lazy {
        ProotDebianRuntime(
            filesDir, cacheDir, File(applicationInfo.nativeLibraryDir),
            binds = mapOf(guest to "/opt/infina", run to "/run/infina"),
            profile = "/opt/infina/shell/profile.sh",
            procFiles = File(guest, "proc"),
        ) { assets.open("debian.tgz") }
    }
    val alerts by lazy { Alerts(this) }
    val pet by lazy { Pet(this) }
    val voice by lazy { Voice(this) }
    val contacts by lazy { Contacts(this) }
    val asker = Asker()
    val reacher by lazy { Reacher(this) }
    val themes by lazy { Themes(this, File(filesDir, "home")) { sessions.recolour(); if (started) runHidden("infina", "hook", "theme-set", Palette.theme.id) } }
    val fonts by lazy { Fonts(this, File(filesDir, "home")) { runHidden("infina", "hook", "font-set", it) } }
    val wallpaper by lazy { Wallpaper(this, File(filesDir, "home")) }
    val reminders by lazy {
        Reminders(this) { due -> for (r in due) { alerts.remind(r.text); pet.hear(getString(R.string.pet_reminds, r.text)) } }
    }
    val clips by lazy { ClipHistory(this) }
    val webApps by lazy { WebApps(File(filesDir, "home/.config/infina/webapps.tsv")).also { it.reload() } }
    /** Projects and what works in them, kept fresh while the home screen shows. */
    var running by mutableStateOf<List<Pair<String, List<String>>>>(emptyList())

    /** Reads it again at once, after something was stopped. */
    fun refreshRunning() {
        thread(name = "running") {
            val now = if (tmux.isRunning) parseRunning(linux.run("infina", "running", "--tsv").orEmpty()) else emptyList()
            Handler(Looper.getMainLooper()).post { running = now }
        }
    }

    /** The key row on the home screen types into this. */
    var homeInput: TerminalInput? by mutableStateOf(null)

    /** Runs something in Linux without a terminal, if Linux is installed. [then] is called on the main thread. */
    fun runHidden(vararg command: String, then: () -> Unit = {}) {
        if (!runtime.isInstalled) return
        thread(name = "hidden") { linux.run(*command); Handler(Looper.getMainLooper()).post(then) }
    }
    val launcher by lazy { Launcher(this) }
    val sessions: SessionManager by lazy { 
        SessionManager(this, runtime, alerts, { ui.lastOpen = it }, { tmux.isRunning }, { ui.lastProject = it }) { runHidden(*it.toTypedArray()) }
    }
    val tmux: TmuxHost by lazy { TmuxHost(runtime) { sessions.updateService() } }
    val files by lazy { HomeFiles(File(filesDir, "home")) }
    val ui by lazy { UiState(this) }
    val linux by lazy { LinuxSystem(filesDir, runtime) }

    private var started = false
    override fun onCreate() {
        super.onCreate()
        themes.load()
        started = true
        clips // starts watching
        reminders
        try {
            // Rewritten on every start, so app updates arrive and accidental edits are undone.
            copyAssets("guest", guest)
            ControlServer(File(run, "app.sock"), Target()).start()
        } catch (e: IOException) {
            // The terminal still works without the infina command, and infina doctor reports it.
            Log.e("Infina", "infina command unavailable", e)
        }
    }

    private fun copyAssets(path: String, to: File) {
        val children = assets.list(path).orEmpty()
        if (children.isEmpty()) {
            assets.open(path).use { i -> to.outputStream().use { i.copyTo(it) } }
            to.setExecutable(true)
        } else {
            to.mkdirs()
            to.list().orEmpty().filter { it !in children }.forEach { File(to, it).deleteRecursively() }
            children.forEach { copyAssets("$path/$it", File(to, it)) }
        }
    }

    private inner class Target : ControlTarget {
        private fun tab(n: Int) = sessions.tabs.firstOrNull { it.number == n }
        override fun status(): String {
            val s = linux.storage()
            return "Infina: ${BuildConfig.VERSION_NAME}\nStorage: ${s.usedMb} MB used, ${s.freeMb} MB free\n" +
                "Processes: ${linux.processes()} of ${LinuxSystem.PROCESS_LIMIT}\nTerminals: ${sessions.tabs.size}"
        }
        override fun tabs() = sessions.tabs.map { Triple(it.number, it.title ?: it.label, it === sessions.current) }
        override fun openTab(command: List<String>) =
            (if (command.isEmpty()) sessions.open() else sessions.open(loginCommand(command), command[0].substringAfterLast('/').take(20))).number
        override fun selectTab(number: Int) = tab(number)?.let { sessions.select(it); ui.panel = null } != null
        override fun closeTab(number: Int) = tab(number)?.let(sessions::close) != null
        override var fontSize get() = ui.fontSize; set(v) = ui.changeFont(v)
        override fun copy(text: String) = sessions.copy(text)
        override fun show(panel: Panel) { ui.panel = panel }
        override fun notify(text: String) {
            alerts.post(text)
            if (!alerts.appVisible) pet.hear(text)
        }
        override fun themes() = this@InfinaApp.themes.list().map { it.id }
        override val theme get() = Palette.theme.id
        override fun setTheme(id: String) = this@InfinaApp.themes.set(id)
        override fun fonts() = this@InfinaApp.fonts.list()
        override val font get() = this@InfinaApp.fonts.name
        override fun setFont(name: String) = this@InfinaApp.fonts.set(name)
        override fun setWallpaper(name: String) = wallpaper.set(name)
        override fun remind(at: Long, text: String) = this@InfinaApp.reminders.add(Reminder(at, text))
        override fun reminders() = this@InfinaApp.reminders.list.sortedBy { it.at }.map { it.at to it.text }
        override fun phone(action: PhoneAction): String? {
            if (action is PhoneAction.App && launcher.known.isEmpty()) launcher.load()
            val task = java.util.concurrent.FutureTask { action.run(this@InfinaApp, this@InfinaApp) }
            Handler(Looper.getMainLooper()).post(task)
            return task.get(10, java.util.concurrent.TimeUnit.SECONDS)
        }
        override fun reach(r: Reach): Reply {
            val number = reacher.people.number(r.who) ?: return Reply(1, "Infina does not know who \"${r.who}\" is. The user can say \"call ${r.who}\" on the home screen once and pick the person, or give you the number.\n")
            if (!reacher.forAgents || reacher.missing(r).isNotEmpty()) return Reply(1, "Calls and texts by agents are off. The user can turn them on in Infina: menu, System, \"Calls and texts by agents\".\n")
            return reacher.confirmAndDo(r, number)?.let { Reply(0, it + "\n") } ?: Reply(1, REFUSED)
        }
        override fun asked() = reacher.asked.toList()
        override val contactsAllowed get() = this@InfinaApp.contacts.enabled
        override val onScreen get() = alerts.appVisible || alerts.homeVisible
        override fun ask(action: PhoneAction): Boolean = action.question(this@InfinaApp).let { (title, detail) -> asker.ask(title, detail) }
        override fun askContact(name: String): Boolean = asker.ask(getString(R.string.ask_contact), name)
        override fun contacts(name: String): List<ContactEntry>? = this@InfinaApp.contacts.find(name)
        override fun reloadWebApps() = webApps.reload()
        override fun petSay(text: String) = pet.hear(text)
        override fun petName(name: String) = pet.rename(name)
        override fun petShow(on: Boolean) = pet.enable(on)
        override fun petTalk(on: Boolean) = pet.letTalk(on)
        override fun startTmux() = tmux.ensure()
    }
}

/** Runs a command with the user's login environment, passing each argument through untouched. */
fun loginCommand(command: List<String>) = listOf("/bin/bash", "-lc", "\"\$@\"", "infina") + command
