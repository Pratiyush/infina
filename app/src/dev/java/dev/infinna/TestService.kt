package dev.infinna

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.util.Base64
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.thread

/** Runs a base64 command inside Debian as the app itself, or types it into the visible terminal. */
class TestService : Service() {
    private val active = AtomicInteger()
    override fun onBind(i: Intent?) = null

    override fun onStartCommand(i: Intent, flags: Int, startId: Int): Int {
        getSystemService(NotificationManager::class.java)
            .createNotificationChannel(NotificationChannel("test", "Tests", NotificationManager.IMPORTANCE_LOW))
        startForeground(2, Notification.Builder(this, "test").setSmallIcon(R.drawable.ic_prompt).build(), ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        val app = application as InfinnaApp
        val cmd = String(Base64.decode(i.getStringExtra("cmd").orEmpty(), Base64.DEFAULT))
        if (i.getBooleanExtra("type", false)) { app.sessions.current?.session?.write(cmd); stopSelf(startId); return START_NOT_STICKY }
        val id = i.getStringExtra("id").orEmpty().filter { it.isLetterOrDigit() || it == '-' }
        active.incrementAndGet()
        thread {
            val out = File(filesDir, "out").apply { mkdirs() }
            val t = System.nanoTime()
            val rc = runCatching {
                if (cmd == "#reset") { app.runtime.reset(); app.runtime.install(); return@runCatching 0 }
                app.runtime.install()
                val spec = app.runtime.launch(listOf("/bin/bash", "-lc", cmd))
                val p = ProcessBuilder(spec.argv).directory(spec.cwd).redirectErrorStream(true)
                    .redirectOutput(File(out, "$id.log")).redirectInput(File("/dev/null"))
                p.environment().clear(); p.environment().putAll(spec.env)
                p.start().waitFor()
            }.getOrElse { File(out, "$id.log").writeText(it.toString()); -1 }
            File(out, "$id.rc").writeText("$rc ${(System.nanoTime() - t) / 1_000_000}ms\n")
            if (active.decrementAndGet() == 0) stopSelf()
        }
        return START_NOT_STICKY
    }
}
