package dev.infina

import android.os.Handler
import android.os.Looper
import dev.infina.runtime.LinuxRuntime
import java.io.File
import kotlin.concurrent.thread

/**
 * Runs the tmux server in a PRoot of its own. Each tab has its own PRoot, which ends everything
 * inside it when the tab closes, so a server started from a tab would die with that tab.
 */
class TmuxHost(private val runtime: LinuxRuntime, private val onChange: () -> Unit) {
    @Volatile private var process: Process? = null
    val isRunning get() = process?.isAlive == true

    /** Blocking. Returns once clients can connect. */
    @Synchronized fun ensure(): Boolean {
        if (isRunning) return true
        val spec = runtime.launch(listOf("/bin/bash", "-lc", "exec /usr/bin/tmux -D -f /opt/infina/tmux/tmux.conf"))
        val b = ProcessBuilder(spec.argv).directory(spec.cwd).redirectErrorStream(true)
            .redirectOutput(File("/dev/null")).redirectInput(File("/dev/null"))
        b.environment().apply { clear(); putAll(spec.env) }
        val p = b.start()
        process = p
        val main = Handler(Looper.getMainLooper())
        main.post(onChange)
        thread(name = "tmux-host", isDaemon = true) { p.waitFor(); main.post(onChange) }
        repeat(50) {
            if (!p.isAlive) return false
            if (probe()) return true
            Thread.sleep(100)
        }
        return false
    }

    private fun probe(): Boolean {
        val spec = runtime.launch(listOf("/usr/bin/tmux", "show-options", "-g", "prefix"))
        val b = ProcessBuilder(spec.argv).directory(spec.cwd).redirectErrorStream(true).redirectOutput(File("/dev/null"))
        b.environment().apply { clear(); putAll(spec.env) }
        return b.start().waitFor() == 0
    }

    fun stop() { process?.destroyForcibly() }
}
