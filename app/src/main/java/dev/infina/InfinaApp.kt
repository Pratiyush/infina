package dev.infina

import android.app.Application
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
    val themes by lazy { Themes(this, File(filesDir, "home")) { sessions.recolour() } }
    val launcher by lazy { Launcher(this) }
    val sessions: SessionManager by lazy { 
        SessionManager(this, runtime, alerts, { ui.lastOpen = it }, { tmux.isRunning }, { ui.lastProject = it }) { command ->
            thread(name = "hidden") { linux.run(*command.toTypedArray()) }
        }
    }
    val tmux: TmuxHost by lazy { TmuxHost(runtime) { sessions.updateService() } }
    val files by lazy { HomeFiles(File(filesDir, "home")) }
    val ui by lazy { UiState(this) }
    val linux by lazy { LinuxSystem(filesDir, runtime) }

    override fun onCreate() {
        super.onCreate()
        themes.load()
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
        override fun petSay(text: String) = pet.hear(text)
        override fun petName(name: String) = pet.rename(name)
        override fun petShow(on: Boolean) = pet.enable(on)
        override fun startTmux() = tmux.ensure()
    }
}

/** Runs a command with the user's login environment, passing each argument through untouched. */
fun loginCommand(command: List<String>) = listOf("/bin/bash", "-lc", "\"\$@\"", "infina") + command
