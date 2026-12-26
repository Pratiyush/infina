package dev.infina

import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherActivityInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import android.graphics.drawable.Drawable
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager

class AppEntry(val key: String, val label: String, val isWork: Boolean, val info: LauncherActivityInfo?)

/**
 * Best matches first: name starts with the text, then a word does, then the initials do, then it
 * appears anywhere. An empty search returns everything in the given order.
 */
fun <T> search(items: List<T>, query: String, label: (T) -> String): List<T> {
    val q = query.trim().lowercase()
    if (q.isEmpty()) return items
    fun rank(name: String): Int {
        val n = name.lowercase()
        val words = n.split(' ', '-', '_', '.').filter { it.isNotEmpty() }
        return when {
            n.startsWith(q) -> 0
            words.any { it.startsWith(q) } -> 1
            words.joinToString("") { it.take(1) }.startsWith(q) -> 2
            q in n -> 3
            else -> 4
        }
    }
    return items.map { it to rank(label(it)) }.filter { it.second < 4 }.sortedBy { it.second }.map { it.first }
}

/** Installed apps, and whether Infina is the home screen. Needs no special permission. */
class Launcher(private val context: Context) {
    private val apps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val prefs = context.getSharedPreferences("launcher", Context.MODE_PRIVATE)
    private val home = ComponentName(context, HomeActivity::class.java)

    /** The last list loaded, for opening an app by name. */
    @Volatile var known: List<AppEntry> = emptyList()
        private set

    /** Blocking: asks Android for every app's name. */
    fun load(): List<AppEntry> = users.userProfiles.flatMap { user ->
        // A paused work profile throws here on some phones. The personal apps must still show.
        runCatching { apps.getActivityList(null, user) }.getOrDefault(emptyList()).map {
            AppEntry("${it.componentName.flattenToShortString()}#${users.getSerialNumberForUser(user)}", it.label.toString(), user != Process.myUserHandle(), it)
        }
    }.filter { it.info?.componentName?.packageName != context.packageName }.sortedBy { it.label.lowercase() }.also { known = it }

    fun icon(app: AppEntry): Drawable? = runCatching { app.info?.getBadgedIcon(0) }.getOrNull()

    /** False when the app was removed or its profile is paused. */
    fun start(app: AppEntry): Boolean = app.info != null &&
        runCatching { apps.startMainActivity(app.info.componentName, app.info.user, null, null) }.isSuccess

    fun details(app: AppEntry) { app.info?.let { runCatching { apps.startAppDetailsActivity(it.componentName, it.user, null, null) } } }

    /** Returns a function that stops watching. */
    fun watch(onChange: () -> Unit): () -> Unit {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(p: String, u: UserHandle) = onChange()
            override fun onPackageAdded(p: String, u: UserHandle) = onChange()
            override fun onPackageChanged(p: String, u: UserHandle) = onChange()
            override fun onPackagesAvailable(p: Array<out String>, u: UserHandle, replacing: Boolean) = onChange()
            override fun onPackagesUnavailable(p: Array<out String>, u: UserHandle, replacing: Boolean) = onChange()
        }
        apps.registerCallback(callback, Handler(Looper.getMainLooper()))
        return { apps.unregisterCallback(callback) }
    }

    /** Keys of the apps in the dock, in order. Null in storage until the first defaults are chosen. */
    var dock by mutableStateOf(prefs.getString("dock", null)?.split('\n')?.filter { it.isNotEmpty() }.orEmpty())
        private set
    @Volatile private var defaults: List<String>? = null

    /** Blocking. The first dock: phone, messages, camera, browser and WhatsApp, as far as the phone has them. */
    fun fillDock(apps: List<AppEntry>) {
        if (prefs.contains("dock")) return
        val wanted = listOf(
            Intent(Intent.ACTION_DIAL), Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING),
            Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA), Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE),
        ).map { context.packageManager.resolveActivity(it, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName ?: context.packageManager.resolveActivity(it, 0)?.activityInfo?.packageName } + "com.whatsapp"
        val own = apps.filter { !it.isWork }
        defaults = wanted.mapNotNull { p -> own.firstOrNull { it.info?.componentName?.packageName == p }?.key }.distinct()
    }
    fun refreshDock() { defaults?.let { save(it); defaults = null } }

    private fun save(keys: List<String>) { dock = keys; prefs.edit().putString("dock", keys.joinToString("\n")).apply() }
    fun pin(key: String) = save((dock + key).distinct())
    fun unpin(key: String) = save(dock - key)
    fun moveInDock(key: String, by: Int) {
        val from = dock.indexOf(key); val to = from + by
        if (from >= 0 && to in dock.indices) save(dock.toMutableList().apply { add(to, removeAt(from)) })
    }

    val isHome get() = context.getSystemService(RoleManager::class.java).isRoleHeld(RoleManager.ROLE_HOME)

    /** Off by default, so Android never offers Infina as a home screen until the user asks for it. */
    fun setAvailable(on: Boolean) = context.packageManager.setComponentEnabledSetting(
        home, if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP,
    )

    /** Android's own dialog. Only the user can pick a home screen. */
    fun request(): Intent = context.getSystemService(RoleManager::class.java).createRequestRoleIntent(RoleManager.ROLE_HOME)
}
