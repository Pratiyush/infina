package dev.infina

import android.net.LocalServerSocket
import android.net.LocalSocket
import android.net.LocalSocketAddress
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.concurrent.FutureTask
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

/**
 * Listens for the `infina` command on a socket file in private storage. Android keeps other apps out
 * of that folder, and the caller's user id is checked as well.
 */
class ControlServer(private val socketFile: File, private val target: ControlTarget) {
    private val main = Handler(Looper.getMainLooper())

    fun start() {
        socketFile.parentFile!!.mkdirs()
        socketFile.delete()
        val bound = LocalSocket(LocalSocket.SOCKET_STREAM)
        bound.bind(LocalSocketAddress(socketFile.path, LocalSocketAddress.Namespace.FILESYSTEM))
        val server = LocalServerSocket(bound.fileDescriptor)
        thread(name = "control", isDaemon = true) {
            // Holding on to `bound` keeps its descriptor open for as long as we accept.
            bound.use { while (true) { val c = server.accept(); thread(isDaemon = true) { serve(c) } } }
        }
    }

    private fun serve(client: LocalSocket) {
        try {
            client.use {
                if (it.peerCredentials.uid != Process.myUid()) return
                it.soTimeout = 5000
                val args = read(it)
                reply(it, when {
                    args == null -> Reply(2, "Request is too large\n")
                    args.firstOrNull() in OFF_MAIN -> control(args, target)
                    else -> onMain { control(args, target) }
                })
            }
        } catch (e: Exception) {
            // One bad request must not take the app down. Contents are not logged: they may be private.
            Log.w("Infina", "control request failed: ${e.javaClass.simpleName}")
        }
    }

    private fun read(s: LocalSocket): List<String>? {
        val out = ByteArrayOutputStream(); val buf = ByteArray(8192)
        while (true) {
            val n = s.inputStream.read(buf)
            if (n < 0) return out.toString("UTF-8").split('\u0000')
            out.write(buf, 0, n)
            if (out.size() > MAX_REQUEST) return null
        }
    }

    private fun reply(s: LocalSocket, r: Reply) = s.outputStream.write("${r.code}\n${r.text}".toByteArray())

    private fun onMain(f: () -> Reply): Reply {
        val task = FutureTask(f)
        main.post(task)
        return task.get(5, TimeUnit.SECONDS)
    }

    private companion object {
        const val MAX_REQUEST = 1_100_000
        /** These block, so they must not hold up the interface. */
        val OFF_MAIN = setOf("status", "tmux-host", "phone", "contacts", "ask", "message")
    }
}
