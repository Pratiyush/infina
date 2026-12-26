package dev.infinna

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build

/** Runs only while terminals are open. Android may still kill the app; this makes that less likely. */
class SessionService : Service() {
    override fun onBind(i: Intent?) = null

    override fun onStartCommand(i: Intent?, flags: Int, id: Int): Int {
        val count = (application as InfinnaApp).sessions.tabs.size
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.channel_sessions), NotificationManager.IMPORTANCE_LOW),
        )
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(this, CHANNEL).setSmallIcon(R.drawable.ic_prompt)
            .setContentTitle(resources.getQuantityString(R.plurals.sessions_running, count, count))
            .setContentIntent(open).setOngoing(true).build()
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)
        if (pending > 0) pending--
        // With the id, this does nothing if a newer start is on its way.
        if (count == 0) stopSelf(id)
        return START_NOT_STICKY
    }

    companion object {
        private const val CHANNEL = "sessions"

        /** Starts Android has accepted but not delivered yet. Main thread only. */
        private var pending = 0

        /**
         * Android crashes an app that stops a service between startForegroundService and
         * startForeground. While a start is pending we leave it: the service finds no tabs and stops itself.
         */
        fun update(context: Context, needed: Boolean) {
            val i = Intent(context, SessionService::class.java)
            if (needed) { context.startForegroundService(i); pending++ } else if (pending == 0) context.stopService(i)
        }
    }
}
