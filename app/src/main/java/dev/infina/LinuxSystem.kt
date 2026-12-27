package dev.infina

import android.os.StatFs
import android.os.SystemClock
import dev.infina.runtime.LinuxRuntime
import java.io.File
import java.nio.file.Files
import java.nio.file.LinkOption
import java.util.concurrent.TimeUnit

class Tool(
    val id: String, val name: String, val installed: Boolean, val version: String,
    val sizeMb: Int, val source: String, val about: String, val note: String,
)

/** Reads the output of `infina tools --tsv`. Lines it does not understand are skipped. */
fun parseTools(tsv: String) = tsv.lineSequence().mapNotNull { line ->
    val f = line.split('\t')
    if (f.size < 8) null else Tool(f[0], f[1], f[2] == "installed", f[3], f[4].toIntOrNull() ?: 0, f[5], f[6], f[7])
}.toList()

/** [resumable] lists agents whose last conversation here can be continued. */
class Project(val name: String, val branch: String, val changes: Int, val running: Boolean, val resumable: List<String>)

/** Reads `infina projects --tsv`. */
fun parseProjects(tsv: String) = tsv.lineSequence().map { it.split('\t') }.filter { it.size == 5 }
    .map { Project(it[0], it[1], it[2].trim().toIntOrNull() ?: 0, it[3] == "1", it[4].split(',').filter(String::isNotEmpty)) }.toList()

/** An earlier conversation with an agent. [time] is in Unix seconds, [title] the first message or empty. */
class Conversation(val project: String, val agent: String, val id: String, val time: Long, val title: String)

/** Reads `infina agent conversations --tsv`, newest first. */
fun parseConversations(tsv: String) = tsv.lineSequence().map { it.split('\t') }.filter { it.size == 5 && it[3].toLongOrNull() != null }
    .map { Conversation(it[0], it[1], it[2], it[3].toLong(), if (it[4] == "-") "" else it[4]) }.toList()

class Agent(val id: String, val installed: Boolean, val isDefault: Boolean)

/** Reads `infina agent list --tsv`. */
fun parseAgents(tsv: String) = tsv.lineSequence().map { it.split('\t') }.filter { it.size == 3 }
    .map { Agent(it[0], it[1] == "1", it[2] == "1") }.toList()

/** One plan limit. Times are Unix seconds, 0 when unknown. */
class Usage(val agent: String, val period: String, val usedPercent: Int, val resetsAt: Long, val readAt: Long) {
    /** The period has ended since the reading, so the number no longer means anything. */
    fun isOver(now: Long) = resetsAt in 1..now
    val leftPercent get() = (100 - usedPercent).coerceIn(0, 100)
}

/** Reads `infina agent usage --tsv`. */
fun parseUsage(tsv: String) = tsv.lineSequence().map { it.split('\t') }.filter { it.size == 5 }.mapNotNull {
    Usage(it[0], it[1], it[2].toIntOrNull() ?: return@mapNotNull null, it[3].toLongOrNull() ?: 0, it[4].toLongOrNull() ?: 0)
}.toList()

class CleanItem(val id: String, val kind: String, val kb: Long, val title: String, val why: String)

/** Reads `infina clean --tsv`. Anything not clearly removable is treated as kept. */
fun parseClean(tsv: String) = tsv.lineSequence().map { it.split('\t') }.filter { it.size == 5 }
    .map { CleanItem(it[0], if (it[1] == "safe" || it[1] == "ask") it[1] else "keep", it[2].toLongOrNull() ?: 0, it[3], it[4]) }.toList()

class Storage(val usedMb: Long, val freeMb: Long)

/** Facts about the Linux environment. Everything here blocks, so call it off the main thread. */
class LinuxSystem(private val filesDir: File, private val runtime: LinuxRuntime) {
    fun freeMb() = StatFs(filesDir.path).availableBytes shr 20

    fun storage(): Storage {
        val p = ProcessBuilder("/system/bin/du", "-sk", filesDir.path).redirectError(File("/dev/null")).start()
        val kb = p.inputStream.bufferedReader().readText().substringBefore('\t').toLongOrNull() ?: 0
        p.waitFor()
        return Storage(kb / 1024, freeMb())
    }

    /** Android only shows an app its own processes. The app itself is not counted against the limit. */
    fun processes() = File("/proc").list().orEmpty().count { it[0].isDigit() } - 1

    /** Whether tmux and at least one agent are installed. Reads the disk only, so it is quick. */
    fun agentReady() = File(filesDir, "debian/usr/bin/tmux").exists() &&
        AGENT_IDS.any { Files.exists(File(filesDir, "debian/usr/local/bin/$it").toPath(), LinkOption.NOFOLLOW_LINKS) }

    fun existingProject(name: String) = if (File(filesDir, "home/projects/$name").isDirectory) name else "scratch"

    /** Runs a command without a terminal. Null means Linux could not run it. */
    fun run(vararg command: String, seconds: Long = 30): String? = runCatching {
        val spec = runtime.launch(command.toList())
        val b = ProcessBuilder(spec.argv).directory(spec.cwd).redirectError(File("/dev/null")).redirectInput(File("/dev/null"))
        b.environment().apply { clear(); putAll(spec.env) }
        val p = b.start()
        val killer = Thread { if (!p.waitFor(seconds, TimeUnit.SECONDS)) p.destroyForcibly() }.apply { isDaemon = true; start() }
        val text = p.inputStream.bufferedReader().readText()
        killer.join()
        text.takeIf { p.exitValue() == 0 }
    }.getOrNull()

    /** Waits for closed terminals to finish dying, so a reset never deletes files under a live program. */
    fun awaitQuiet(ms: Long = 5000): Boolean {
        val end = SystemClock.elapsedRealtime() + ms
        while (processes() > 0) { if (SystemClock.elapsedRealtime() > end) return false; Thread.sleep(100) }
        return true
    }

    companion object { const val PROCESS_LIMIT = 32 }
}
