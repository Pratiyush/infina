package dev.infinna

import android.os.StatFs
import android.os.SystemClock
import dev.infinna.runtime.LinuxRuntime
import java.io.File
import java.util.concurrent.TimeUnit

class Tool(
    val id: String, val name: String, val installed: Boolean, val version: String,
    val sizeMb: Int, val source: String, val about: String, val note: String,
)

/** Reads the output of `infinna tools --tsv`. Lines it does not understand are skipped. */
fun parseTools(tsv: String) = tsv.lineSequence().mapNotNull { line ->
    val f = line.split('\t')
    if (f.size < 8) null else Tool(f[0], f[1], f[2] == "installed", f[3], f[4].toIntOrNull() ?: 0, f[5], f[6], f[7])
}.toList()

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
