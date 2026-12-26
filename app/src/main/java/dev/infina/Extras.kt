package dev.infina

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.ClipDescription
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.util.Calendar

// ---- Reminders

class Reminder(val at: Long, val text: String)

private val UNITS = mapOf("s" to 1L, "m" to 60L, "h" to 3600L, "d" to 86400L)

private val NUMBERS = ("one two three four five six seven eight nine ten eleven twelve thirteen fourteen fifteen sixteen seventeen eighteen nineteen").split(" ").withIndex().associate { it.value to it.index + 1 }
private val TENS = ("twenty thirty forty fifty sixty ninety").split(" ").zip(listOf(20, 30, 40, 50, 60, 90)).toMap()
private const val UNIT = """(?=\s*-?\s*(?:hours?|hrs?|minutes?|mins?|seconds?|secs?|days?|am|pm|a\.m|p\.m)\b)"""

/** Times the way people say them, as the parsers below read them: "half an hour" is "30 minutes", "ten minutes" is "10 minutes", "7 p.m." is "7 pm". */
fun plainTime(text: String): String {
    fun String.sub(p: String, by: (MatchResult) -> String) = Regex(p, RegexOption.IGNORE_CASE).replace(this, by)
    val tens = TENS.keys.joinToString("|"); val ones = NUMBERS.keys.joinToString("|")
    return text
        .sub("""\b(a|p)\.\s?m\b\.?""") { it.groupValues[1].lowercase() + "m" }
        .sub("""\b($tens)(?:[\s-]($ones))?$UNIT""") { "${TENS.getValue(it.groupValues[1].lowercase()) + (NUMBERS[it.groupValues[2].lowercase()] ?: 0)}" }
        .sub("""\b($ones)$UNIT""") { "${NUMBERS.getValue(it.groupValues[1].lowercase())}" }
        .sub("""\b(?:an|1) hour and a half\b""") { "90 minutes" }.sub("""\b(\d{1,2}) and a half hours\b""") { "${it.groupValues[1].toInt() * 60 + 30} minutes" }
        .sub("""\bhalf an hour\b|\bhalf hour\b""") { "30 minutes" }.sub("""\b(?:a )?quarter of an hour\b""") { "15 minutes" }
        .sub("""\b(?:a|an) (hour|minute)\b""") { "1 ${it.groupValues[1]}" }
        .sub("""\b(\d{1,4})-(hour|minute|second|min|sec)""") { "${it.groupValues[1]} ${it.groupValues[2]}" }
}

/** "20m", "1h30m", "2 hours", "18:30" or "6 pm" as a time in the future. Null when it is none of those. */
fun parseWhen(text: String, now: Long): Long? {
    val t = text.trim().lowercase()
    Regex("""(\d{1,2})(?::(\d{2}))?\s*(am|pm)?""").matchEntire(t)?.let { m ->
        val (h, min, half) = m.destructured
        if (min.isEmpty() && half.isEmpty()) return null
        var hour = h.toInt(); val minute = min.ifEmpty { "0" }.toInt()
        if (min.isEmpty() && hour !in 1..12) return null
        if (half == "pm" && hour < 12) hour += 12
        if (half == "am" && hour == 12) hour = 0
        if (hour > 23 || minute > 59) return null
        val c = Calendar.getInstance().apply { timeInMillis = now; set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        if (c.timeInMillis <= now) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }
    val part = Regex("""(\d{1,4})\s*(d|h|m|s)[a-z]*\s*""")
    if (!Regex("(${part.pattern})+").matches(t)) return null
    val seconds = part.findAll(t).sumOf { it.groupValues[1].toLong() * UNITS.getValue(it.groupValues[2]) }
    return if (seconds in 1..366 * 86400L) now + seconds * 1000 else null
}

/** "remind me in 20 min to call home", "remind me to call home tomorrow at 6 pm", "remind 20m tea". A bare "tomorrow" is 9 in the morning. */
fun parseReminder(text: String, now: Long): Reminder? {
    val said = plainTime(text.trim().trimEnd('.', '!', '?')).replace(POLITE, "").replace(Regex(",? please$", RegexOption.IGNORE_CASE), "")
    val body = Regex("""^remind(?:\s+me)?\s+(.+)$""", RegexOption.IGNORE_CASE).find(said)?.groupValues?.get(1)?.trim() ?: return null
    val clock = """\d{1,2}(?::\d{2}(?:\s*(?:am|pm))?|\s*(?:am|pm))"""
    val span = """(?:\d{1,4}\s*(?:days?|d|hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)\b\s*(?:and\s+)?)+"""
    val time = """(?:tomorrow(?:\s+at\s+$clock)?|(?:at\s+)?$clock(?:\s+tomorrow)?|(?:in\s+)?$span)"""
    val first = Regex("""^($time)\s+(?:to\s+|about\s+|that\s+)?(.+)$""", RegexOption.IGNORE_CASE).find(body)
    val last = Regex("""^(?:to\s+|about\s+|that\s+)?(.+?)\s+(tomorrow(?:\s+at\s+$clock)?|at\s+$clock(?:\s+tomorrow)?|in\s+$span)$""", RegexOption.IGNORE_CASE).find(body)
    val (whenSaid, what) = when { first != null -> first.groupValues[1] to first.groupValues[2]; last != null -> last.groupValues[2] to last.groupValues[1]; else -> return null }
    val tomorrow = whenSaid.contains("tomorrow", true)
    val plain = whenSaid.replace(Regex("""\b(tomorrow|at|in|and)\b""", RegexOption.IGNORE_CASE), " ").replace(Regex("\\s+"), " ").trim()
    var at = parseWhen(plain.ifEmpty { "9:00" }, now) ?: return null
    if (tomorrow && sameDay(at, now)) at = Calendar.getInstance().apply { timeInMillis = at; add(Calendar.DAY_OF_YEAR, 1) }.timeInMillis
    return Reminder(at, what.trim().take(140))
}

/** Words in front of a request that carry no meaning. */
val POLITE = Regex("^(?:(?:hey|ok|okay|hi)\\s+)?(?:mithu[,!]?\\s+)?(?:(?:please|can you|could you|would you)\\s+)*", RegexOption.IGNORE_CASE)

fun sameDay(a: Long, b: Long): Boolean {
    fun day(t: Long) = Calendar.getInstance().apply { timeInMillis = t }.let { it.get(Calendar.YEAR) to it.get(Calendar.DAY_OF_YEAR) }
    return day(a) == day(b)
}

/**
 * Main thread only. Android groups alarms, which can make them ten minutes late, so the next one is also
 * timed here while the app runs. As the home screen that is nearly always. [tell] is given what is due.
 */
class Reminders(private val context: Context, private val tell: (List<Reminder>) -> Unit) {
    private val handler = Handler(Looper.getMainLooper())
    private val prefs = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)
    val list = mutableStateListOf<Reminder>()
    val next get() = list.minByOrNull { it.at }

    init {
        prefs.getString("list", "").orEmpty().lineSequence().mapNotNull { l -> l.split('\t', limit = 2).takeIf { it.size == 2 }?.let { p -> p[0].toLongOrNull()?.let { Reminder(it, p[1]) } } }.forEach(list::add)
        handler.post { check() }
    }

    /** Tells and removes everything that is due, and arranges the next one. */
    fun check(now: Long = System.currentTimeMillis()) {
        val due = list.filter { it.at <= now + 1000 }
        list.removeAll(due)
        save()
        if (due.isNotEmpty()) tell(due)
    }

    fun add(r: Reminder) { list += Reminder(r.at, r.text.replace(Regex("[\\t\\n\\r]"), " ")); while (list.size > 50) list.removeAt(0); save() }
    fun remove(r: Reminder) { list -= r; save() }

    private fun save() {
        prefs.edit().putString("list", list.joinToString("\n") { "${it.at}\t${it.text}" }).apply()
        val alarm = context.getSystemService(AlarmManager::class.java)
        val ring = PendingIntent.getBroadcast(context, 0, Intent(context, ReminderReceiver::class.java), PendingIntent.FLAG_IMMUTABLE)
        handler.removeCallbacksAndMessages(null)
        next?.let { handler.postDelayed({ check() }, (it.at - System.currentTimeMillis()).coerceAtLeast(0)) }
        next?.let { alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, it.at, ring) } ?: alarm.cancel(ring)
    }
}

/** Fires for a due reminder, and after the phone restarts, when Android has forgotten the alarms. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val app = context.applicationContext as InfinaApp
        app.reminders.check()
    }
}

// ---- Fonts

class Fonts(private val context: Context, private val home: File, private val onChange: (String) -> Unit) {
    private val prefs = context.getSharedPreferences("look", Context.MODE_PRIVATE)
    private val shipped = linkedMapOf("jetbrains-mono" to R.font.jetbrains_mono_regular, "fira-code" to R.font.fira_code, "ibm-plex-mono" to R.font.ibm_plex_mono)
    var name by mutableStateOf(prefs.getString("font", null) ?: "jetbrains-mono")
        private set
    var current: Typeface by mutableStateOf(load(name) ?: load("jetbrains-mono")!!)
        private set

    private fun own() = File(home, ".config/infina/fonts").listFiles().orEmpty().filter { it.isFile && it.extension.lowercase() in setOf("ttf", "otf") }
    fun list(): List<String> = shipped.keys.toList() + own().map { it.nameWithoutExtension }.sorted()

    private fun load(id: String): Typeface? = shipped[id]?.let { context.resources.getFont(it) }
        ?: own().firstOrNull { it.nameWithoutExtension == id }?.let { f ->
            // A broken font file throws or gives the default font back.
            runCatching { Typeface.Builder(f).build() }.getOrNull()
        }

    fun set(id: String): Boolean {
        current = load(id) ?: return false
        name = id
        prefs.edit().putString("font", id).apply()
        onChange(id)
        return true
    }
}

// ---- Web apps

class WebApp(val name: String, val url: String) {
    fun open(context: Context) {
        try { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: android.content.ActivityNotFoundException) { Log.w("Infina", "no browser") }
    }
}

/** Only plain web addresses, so a web app can never start something else on the phone. */
fun parseWebApps(text: String) = text.lineSequence().map { it.split('\t') }.filter { it.size == 2 && it[0].isNotBlank() && Regex("https?://[^\\s]+").matches(it[1]) }
    .map { WebApp(it[0].take(40), it[1]) }.distinctBy { it.name }.toList()

class WebApps(private val file: File) {
    var list by mutableStateOf<List<WebApp>>(emptyList())
        private set
    fun reload() { list = if (file.isFile && file.length() < 100_000) parseWebApps(file.readText()) else emptyList() }
}

// ---- Clipboard

/** Text copied while Infina was on screen. Kept in memory only, and never what Android marks as sensitive. */
class ClipHistory(context: Context) {
    private val clipboard = context.getSystemService(ClipboardManager::class.java)
    val items = mutableStateListOf<String>()

    init { clipboard.addPrimaryClipChangedListener { note() } }

    private fun note() {
        val clip = clipboard.primaryClip ?: return
        val secret = if (Build.VERSION.SDK_INT >= 33) ClipDescription.EXTRA_IS_SENSITIVE else "android.content.extra.IS_SENSITIVE"
        if (clip.description.extras?.getBoolean(secret) == true || clip.itemCount == 0) return
        val text = clip.getItemAt(0).text?.toString()?.takeIf { it.isNotBlank() && it.length <= 100_000 } ?: return
        items.remove(text); items.add(0, text)
        while (items.size > 30) items.removeAt(items.lastIndex)
    }
}
