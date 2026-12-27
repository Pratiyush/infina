package dev.infina

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** "Finished" alerts. Off until the user turns them on, and silent while Infina is on screen. */
class Alerts(private val context: Context) {
    private val prefs = context.getSharedPreferences("alerts", Context.MODE_PRIVATE)
    private val manager = context.getSystemService(NotificationManager::class.java)
    private var last = 0L
    var appVisible = false
    var homeVisible = false
    var enabled by mutableStateOf(prefs.getBoolean("enabled", false) && allowed())
        private set

    fun allowed() = Build.VERSION.SDK_INT < 33 ||
        context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun enable(on: Boolean) {
        enabled = on && allowed()
        prefs.edit().putBoolean("enabled", enabled).apply()
        if (!on) manager.cancel(ID)
    }

    /** Main thread. Returns whether an alert was shown. */
    fun post(text: String): Boolean {
        val now = SystemClock.elapsedRealtime()
        if (!enabled || !allowed() || appVisible || homeVisible || now - last < MIN_GAP_MS) return false
        last = now
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL, context.getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_DEFAULT),
        )
        val open = PendingIntent.getActivity(context, 1, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val clean = text.filter { !it.isISOControl() }.take(120)
        manager.notify(ID, Notification.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_prompt)
            .setContentTitle(clean).setContentIntent(open).setAutoCancel(true)
            .setVisibility(Notification.VISIBILITY_PRIVATE).build())
        return true
    }

    /** Someone's answer to a question. Hidden on the lock screen, as it can say where they are. */
    fun answer(text: String) { if (!appVisible && !homeVisible) remind(text) }
    /** Reminders always show: the user asked for them. Without permission, the parrot still tells. */
    fun remind(text: String) {
        if (!allowed()) return
        manager.createNotificationChannel(NotificationChannel("reminders", context.getString(R.string.reminders), NotificationManager.IMPORTANCE_HIGH))
        val open = PendingIntent.getActivity(context, 2, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(text.hashCode(), Notification.Builder(context, "reminders").setSmallIcon(R.drawable.ic_prompt).setContentTitle(text)
            .setContentIntent(open).setAutoCancel(true).setCategory(Notification.CATEGORY_REMINDER).setVisibility(Notification.VISIBILITY_PRIVATE).build())
    }

    fun clear() = manager.cancel(ID)

    private companion object { const val CHANNEL = "alerts"; const val ID = 3; const val MIN_GAP_MS = 2000 }
}
