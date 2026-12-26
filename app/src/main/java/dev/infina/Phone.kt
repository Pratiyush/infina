package dev.infina

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import java.util.Calendar

/**
 * Something the phone can do when asked. Only things Android lets any app start, and nothing that acts
 * for the user without being seen: a number is put in the dialler but never called, and text is offered
 * to share but never sent.
 */
sealed interface PhoneAction {
    class Timer(val seconds: Int, val label: String) : PhoneAction
    class Alarm(val hour: Int, val minute: Int, val label: String) : PhoneAction
    class Web(val url: String) : PhoneAction
    class App(val name: String) : PhoneAction
    class Search(val text: String) : PhoneAction
    class Map(val place: String) : PhoneAction
    class Dial(val number: String) : PhoneAction
    class Event(val title: String) : PhoneAction
    class Share(val text: String) : PhoneAction
    class Page(val name: String) : PhoneAction
}

private const val SPAN = """(\d{1,4}\s*(?:hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)(?:\s*(?:and\s*)?\d{1,2}\s*(?:minutes?|mins?|m|seconds?|secs?|s))?)"""
private val ADDRESS = Regex("""(?:https?://)?(?:localhost|(?:[a-z0-9-]+\.)+[a-z]{2,})(?::\d{1,5})?(?:/\S*)?""", RegexOption.IGNORE_CASE)
val SETTINGS_PAGES = mapOf(
    "wifi" to Settings.ACTION_WIFI_SETTINGS, "bluetooth" to Settings.ACTION_BLUETOOTH_SETTINGS, "battery" to Intent.ACTION_POWER_USAGE_SUMMARY,
    "display" to Settings.ACTION_DISPLAY_SETTINGS, "sound" to Settings.ACTION_SOUND_SETTINGS, "storage" to Settings.ACTION_INTERNAL_STORAGE_SETTINGS, "phone" to Settings.ACTION_SETTINGS,
)

/** A web address, or null. Only http and https, so nothing else on the phone can be started with it. */
fun webAddress(text: String): String? {
    val t = text.trim().trimEnd('.', '?', '!')
    return if (!ADDRESS.matches(t)) null else if (t.startsWith("http", true)) t else if (t.startsWith("localhost", true)) "http://$t" else "https://$t"
}

private fun seconds(text: String) = parseWhen(text.replace(Regex("\\band\\b"), " "), 0)?.let { (it / 1000).toInt() }?.takeIf { it in 1..86400 }
private fun clock(text: String): Pair<Int, Int>? {
    val t = Regex("""^(\d{1,2})\s*(am|pm)$""", RegexOption.IGNORE_CASE).replace(text.trim()) { "${it.groupValues[1]}:00 ${it.groupValues[2]}" }
    if (':' !in t) return null
    val at = parseWhen(t, System.currentTimeMillis()) ?: return null
    return Calendar.getInstance().apply { timeInMillis = at }.let { it.get(Calendar.HOUR_OF_DAY) to it.get(Calendar.MINUTE) }
}

/** Plain requests that need no agent. Anything it is not sure of is left alone, for the agent. */
fun parsePhone(text: String): PhoneAction? {
    val t = text.trim().trimEnd('.', '!', '?').replace(Regex("^(?:hey |ok )?(?:mithu,? )?(?:please |can you |could you )?", RegexOption.IGNORE_CASE), "")
    fun m(p: String) = Regex("^$p$", RegexOption.IGNORE_CASE).find(t)?.groupValues
    m("(?:set|start)(?: a| an)? timer (?:for |of )?$SPAN(?: (?:for|to|called) (.+))?")?.let { g -> seconds(g[1])?.let { return PhoneAction.Timer(it, g[2]) } }
    m("(?:set|start)(?: a| an)? $SPAN timer(?: (?:for|to|called) (.+))?")?.let { g -> seconds(g[1])?.let { return PhoneAction.Timer(it, g[2]) } }
    m("""(?:set(?: an?)? alarm|wake me(?: up)?)(?: for| at)? (\d{1,2}(?::\d{2})?\s*(?:am|pm)?)(?: (?:for|to|called) (.+))?""")?.let { g -> clock(g[1])?.let { return PhoneAction.Alarm(it.first, it.second, g[2]) } }
    m("""(?:open|go to|visit)(?: up)? (\S+)(?: in (?:the |my )?browser)?""")?.let { g -> webAddress(g[1])?.let { return PhoneAction.Web(it) } }
    m("(?:search(?: the web| google)?(?: for)?|google) (.+)")?.let { return PhoneAction.Search(it[1]) }
    m("(?:navigate|directions|take me|show me the way) to (.+)")?.let { return PhoneAction.Map(it[1]) }
    m("""(?:call|dial) ([+\d][\d\s()/-]{2,20})""")?.let { return PhoneAction.Dial(it[1]) }
    m("(?:open|show)(?: the)? (\\w+) settings")?.let { g -> if (g[1].lowercase() in SETTINGS_PAGES) return PhoneAction.Page(g[1].lowercase()) }
    m("(?:open|launch|start) (.+)")?.let { return PhoneAction.App(it[1]) }
    return null
}

/** The same, from `infina phone`. Null when it is not understood. */
fun parsePhoneCommand(args: List<String>): PhoneAction? {
    val rest = args.drop(1); val all = rest.joinToString(" ").trim()
    val first = rest.firstOrNull().orEmpty(); val label = rest.drop(1).joinToString(" ").take(100)
    if (all.isEmpty()) return null
    return when (args.first()) {
        "timer" -> seconds(first)?.let { PhoneAction.Timer(it, label) }
        "alarm" -> clock(first)?.let { PhoneAction.Alarm(it.first, it.second, label) }
        "open" -> webAddress(all)?.let { PhoneAction.Web(it) } ?: PhoneAction.App(all)
        "search" -> PhoneAction.Search(all)
        "map" -> PhoneAction.Map(all)
        "dial" -> if (Regex("""[+\d][\d\s()/-]{2,20}""").matches(all)) PhoneAction.Dial(all) else null
        "event" -> PhoneAction.Event(all.take(200))
        "share" -> PhoneAction.Share(all)
        "settings" -> if (first in SETTINGS_PAGES) PhoneAction.Page(first) else null
        else -> null
    }
}

/** Does it, and says what happened. Null when the phone has nothing that can. Must be called while Infina is on screen. */
fun PhoneAction.run(app: InfinaApp, context: Context): String? {
    fun s(id: Int, vararg a: Any) = context.getString(id, *a)
    fun view(uri: Uri) = Intent(Intent.ACTION_VIEW, uri)
    val (intent, done) = when (this) {
        is PhoneAction.Timer -> Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, seconds).putExtra(AlarmClock.EXTRA_MESSAGE, label).putExtra(AlarmClock.EXTRA_SKIP_UI, true) to s(R.string.did_timer, android.text.format.DateUtils.formatElapsedTime(seconds.toLong()))
        is PhoneAction.Alarm -> Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, hour).putExtra(AlarmClock.EXTRA_MINUTES, minute).putExtra(AlarmClock.EXTRA_MESSAGE, label).putExtra(AlarmClock.EXTRA_SKIP_UI, true) to s(R.string.did_alarm, "%d:%02d".format(hour, minute))
        is PhoneAction.Web -> view(Uri.parse(url)) to s(R.string.did_open, url)
        is PhoneAction.Search -> Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, text) to s(R.string.did_search, text)
        is PhoneAction.Map -> view(Uri.parse("geo:0,0?q=" + Uri.encode(place))) to s(R.string.did_open, place)
        is PhoneAction.Dial -> Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)) to s(R.string.did_dial, number)
        is PhoneAction.Event -> Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.Events.TITLE, title) to s(R.string.did_event)
        is PhoneAction.Share -> Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null) to s(R.string.did_share)
        is PhoneAction.Page -> Intent(SETTINGS_PAGES.getValue(name)) to s(R.string.did_open, name)
        is PhoneAction.App -> {
            val entry = search(app.launcher.known, name) { it.label }.firstOrNull() ?: return null
            return if (app.launcher.start(entry)) s(R.string.did_open, entry.label) else null
        }
    }
    return try { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); done } catch (e: ActivityNotFoundException) { null } catch (e: SecurityException) { null }
}
