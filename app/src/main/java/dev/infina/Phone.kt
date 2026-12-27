package dev.infina

import android.app.SearchManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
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
    /** Infina may not read contacts, so the user picks the person. */
    class Contact(val name: String) : PhoneAction
    object Clock : PhoneAction
    /** Opens it written out. The user presses send. */
    class Email(val to: String, val subject: String, val text: String) : PhoneAction
    class Sms(val number: String, val text: String) : PhoneAction
    class WhatsApp(val number: String, val text: String) : PhoneAction
}

private const val SPAN = """(\d{1,4}\s*(?:hours?|hrs?|h|minutes?|mins?|m|seconds?|secs?|s)(?:\s*(?:and\s*)?\d{1,2}\s*(?:minutes?|mins?|m|seconds?|secs?|s))?)"""
private const val CLOCK = """(\d{1,2}(?::\d{2})?\s*(?:am|pm)?)"""
private val ADDRESS = Regex("""(?:https?://)?(?:localhost|(?:[a-z0-9-]+\.)+[a-z]{2,})(?::\d{1,5})?(?:/\S*)?""", RegexOption.IGNORE_CASE)
val SETTINGS_PAGES = mapOf(
    "wifi" to Settings.ACTION_WIFI_SETTINGS, "bluetooth" to Settings.ACTION_BLUETOOTH_SETTINGS, "battery" to Intent.ACTION_POWER_USAGE_SUMMARY,
    "display" to Settings.ACTION_DISPLAY_SETTINGS, "sound" to Settings.ACTION_SOUND_SETTINGS, "storage" to Settings.ACTION_INTERNAL_STORAGE_SETTINGS, "phone" to Settings.ACTION_SETTINGS,
    "network" to Settings.ACTION_WIRELESS_SETTINGS, "airplane" to Settings.ACTION_AIRPLANE_MODE_SETTINGS, "notifications" to "android.settings.NOTIFICATION_SETTINGS", "apps" to Settings.ACTION_APPLICATION_SETTINGS,
    "location" to Settings.ACTION_LOCATION_SOURCE_SETTINGS, "security" to Settings.ACTION_SECURITY_SETTINGS, "accessibility" to Settings.ACTION_ACCESSIBILITY_SETTINGS,
    "language" to Settings.ACTION_LOCALE_SETTINGS, "date" to Settings.ACTION_DATE_SETTINGS, "keyboard" to Settings.ACTION_INPUT_METHOD_SETTINGS,
)

/** A web address, or null. Only http and https, so nothing else on the phone can be started with it. */
fun webAddress(text: String): String? {
    val t = text.trim().trimEnd('.', '?', '!')
    return if (!ADDRESS.matches(t)) null else if (t.startsWith("http", true)) t else if (t.startsWith("localhost", true)) "http://$t" else "https://$t"
}

private fun seconds(text: String) = parseWhen(plainTime(text).replace(Regex("\\band\\b"), " "), 0)?.let { (it / 1000).toInt() }?.takeIf { it in 1..86400 }
private fun clock(text: String): Pair<Int, Int>? {
    // A bare hour is read as on a 24-hour clock. What was set is always shown.
    val t = text.trim().let { if (Regex("\\d{1,2}").matches(it)) "$it:00" else it }
    if (':' !in t && !t.contains("m", true)) return null
    val at = parseWhen(t, System.currentTimeMillis()) ?: return null
    return Calendar.getInstance().apply { timeInMillis = at }.let { it.get(Calendar.HOUR_OF_DAY) to it.get(Calendar.MINUTE) }
}

/** Words that mean the request is about the user's work, so it belongs to the agent. */
private val WORK = Regex("""\b(code|repo|repository|project|files?|folder|branch|commit|pull request|pr|bug|tests?|function|class|readme|logs?|server|script|terminal)\b""", RegexOption.IGNORE_CASE)

/**
 * Plain requests that need no agent. Anything it is not sure of is left alone, for the agent:
 * a wrong guess is worse than none.
 */
fun parsePhone(text: String, now: Long = System.currentTimeMillis()): PhoneAction? {
    val t = plainTime(text.trim().trimEnd('.', '!', '?')).replace(POLITE, "").replace(Regex(",? please$", RegexOption.IGNORE_CASE), "").trim()
    fun m(p: String) = Regex("^$p$", RegexOption.IGNORE_CASE).find(t)?.groupValues
    val named = """(?:\s+(?:for|to|called|named) (.+))?"""
    (m("""(?:(?:set|start)\s+)?(?:an? |the |my )?timer\s+(?:for |of |to )?$SPAN$named""") ?: m("""(?:(?:set|start)\s+)?(?:an? )?$SPAN timer$named"""))
        ?.let { g -> seconds(g[1])?.let { return PhoneAction.Timer(it, g[2]) } }
    m("""(?:(?:set\s+)?(?:an? |the |my )?alarm|wake me(?: up)?)(?:\s+(?:for|at|to))?(?: (tomorrow)(?: at)?)? $CLOCK(?: (tomorrow))?$named""")?.let { g ->
        clock(g[2])?.let { (h, min) ->
            // The clock app rings at the next such time. That is today when it is still to come, so "tomorrow" is left to the user.
            val next = parseWhen("%d:%02d".format(java.util.Locale.ROOT, h, min), now)
            return if ((g[1] + g[3]).isNotEmpty() && next != null && sameDay(next, now)) PhoneAction.Clock else PhoneAction.Alarm(h, min, g[4])
        }
    }
    m("(?:show|open|see)(?: me)?(?: my| the)? (?:alarms|timers)")?.let { return PhoneAction.Clock }
    m("""(?:open|go to|visit|show me)(?: up)? (\S+(?:\s+dot\s+\w+)*(?:\s+slash\s+\S+)*)(?: (?:in|on|with) (?:the |my )?(?:\w+ )?browser)?""")
        ?.let { g -> webAddress(g[1].replace(Regex("\\s+dot\\s+", RegexOption.IGNORE_CASE), ".").replace(Regex("\\s+slash\\s+", RegexOption.IGNORE_CASE), "/"))?.let { return PhoneAction.Web(it) } }
    m("(?:search|play|find)? ?(?:on )?youtube (?:for )?(.+)")?.let { return PhoneAction.Web(YOUTUBE + java.net.URLEncoder.encode(it[1], "UTF-8")) }
    m("(?:search|look) (?:for )?(.+?) on youtube")?.let { return PhoneAction.Web(YOUTUBE + java.net.URLEncoder.encode(it[1], "UTF-8")) }
    m("google (?!maps|play|drive|photos|docs)(.+)")?.let { return PhoneAction.Search(it[1]) }
    m("search (?:the (?:web|internet)|google|online)(?: for)? (.+)")?.let { return PhoneAction.Search(it[1]) }
    m("search(?: for)? (.+)")?.let { if (!WORK.containsMatchIn(it[1])) return PhoneAction.Search(it[1]) }
    m("(?:navigate|directions|take me|show me the way|drive|how do i get)(?: to)? (.+)")?.let { g -> if (!WORK.containsMatchIn(g[1])) return PhoneAction.Map(g[1].replace(Regex("^the ", RegexOption.IGNORE_CASE), "")) }
    m("""(?:call|dial|phone) ([+\d][\d\s()/-]{2,20})""")?.let { return PhoneAction.Dial(it[1]) }
    m("""(?:call|phone) ((?:my )?[\p{L}'-]+(?: [\p{L}'-]+)?)""")?.let { g -> if (!WORK.containsMatchIn(g[1]) && !g[1].startsWith("the ", true)) return PhoneAction.Contact(g[1]) }
    m("(?:open|show|go to)(?: me)?(?: the| my)? (wi-?fi|\\w+) settings")?.let { g -> g[1].lowercase().replace("-", "").let { if (it in SETTINGS_PAGES) return PhoneAction.Page(it) } }
    m("(?:open|launch|start) (?:the |my )?(.+?)(?: app| browser)?")?.let { g ->
        val name = g[1]
        if (name.split(' ').size <= 4 && !WORK.containsMatchIn(name) && !Regex("^(?:an?|new|this|that|it|working|with) ?|\\b(?:and|then|for|on|in)\\b", RegexOption.IGNORE_CASE).containsMatchIn(name)) return PhoneAction.App(name)
    }
    return null
}
private const val YOUTUBE = "https://www.youtube.com/results?search_query="

/** The app someone means by a name: the exact one, or one with a word that starts so. Never a loose match, as it opens at once. */
fun <T> named(items: List<T>, name: String, label: (T) -> String): T? {
    val n = name.trim().lowercase()
    if (n.isEmpty()) return null
    return items.firstOrNull { label(it).lowercase() == n } ?: items.filter { label(it).lowercase().let { l -> l.startsWith("$n ") || l.endsWith(" $n") } }.minByOrNull { label(it).length }
        ?: if (n.length >= 3) items.filter { label(it).lowercase().startsWith(n) || label(it).lowercase().replace(" ", "") == n.replace(" ", "") }.minByOrNull { label(it).length } else null
}

private val NUMBER = Regex("""[+\d][\d\s()/-]{2,20}""")
private val EMAIL = Regex("""[^\s@,;?&<>]+@[^\s@,;?&<>]+\.[^\s@,;?&<>]+""")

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
        "dial" -> if (NUMBER.matches(all)) PhoneAction.Dial(all) else null
        "email" -> if (first.isEmpty() || EMAIL.matches(first)) PhoneAction.Email(first, rest.getOrElse(1) { "" }.take(300), rest.drop(2).joinToString(" ")) else null
        "sms" -> if (NUMBER.matches(first)) PhoneAction.Sms(first, rest.drop(1).joinToString(" ")) else null
        "whatsapp" -> if (NUMBER.matches(first)) PhoneAction.WhatsApp(first, rest.drop(1).joinToString(" ")) else null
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
        is PhoneAction.Alarm -> Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, hour).putExtra(AlarmClock.EXTRA_MINUTES, minute).putExtra(AlarmClock.EXTRA_MESSAGE, label).putExtra(AlarmClock.EXTRA_SKIP_UI, true) to s(R.string.did_alarm, android.text.format.DateFormat.getTimeFormat(context).format(Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, hour); set(Calendar.MINUTE, minute) }.time))
        is PhoneAction.Web -> view(Uri.parse(url)) to s(R.string.did_open, url)
        is PhoneAction.Search -> Intent(Intent.ACTION_WEB_SEARCH).putExtra(SearchManager.QUERY, text) to s(R.string.did_search, text)
        is PhoneAction.Map -> view(Uri.parse("geo:0,0?q=" + Uri.encode(place))) to s(R.string.did_open, place)
        is PhoneAction.Dial -> Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)) to s(R.string.did_dial, number)
        is PhoneAction.Event -> Intent(Intent.ACTION_INSERT, CalendarContract.Events.CONTENT_URI).putExtra(CalendarContract.Events.TITLE, title) to s(R.string.did_event)
        is PhoneAction.Share -> Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), null) to s(R.string.did_share)
        is PhoneAction.Email -> Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:" + Uri.encode(to, "@"))).putExtra(Intent.EXTRA_SUBJECT, subject).putExtra(Intent.EXTRA_TEXT, text) to s(R.string.did_message)
        is PhoneAction.WhatsApp -> {
            // WhatsApp needs the country code. Without one, the number is not opened, so it cannot reach a stranger.
            val full = international(number, homeCountry(context)) ?: return null
            view(Uri.parse("https://wa.me/" + full.drop(1)).buildUpon().appendQueryParameter("text", text).build()) to s(R.string.did_message)
        }
        is PhoneAction.Sms -> Intent(Intent.ACTION_SENDTO, Uri.fromParts("smsto", international(number, homeCountry(context)) ?: number, null)).putExtra("sms_body", text) to s(R.string.did_message)
        is PhoneAction.Page -> Intent(SETTINGS_PAGES.getValue(name)) to s(R.string.did_open, name)
        is PhoneAction.Contact -> app.contacts.find(name.replace(Regex("^my ", RegexOption.IGNORE_CASE), ""))?.filter { it.kind == "phone" }?.takeIf { l -> l.map { it.name }.distinct().size == 1 }?.first()
            ?.let { Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", it.value, null)) to s(R.string.did_dial, it.name) }
            ?: if (app.contacts.enabled) Intent(Intent.ACTION_VIEW, android.provider.ContactsContract.Contacts.CONTENT_URI) to s(R.string.did_pick, name) else Intent(Intent.ACTION_VIEW, android.provider.ContactsContract.Contacts.CONTENT_URI) to s(R.string.did_contact, name)
        is PhoneAction.Clock -> Intent(AlarmClock.ACTION_SHOW_ALARMS) to s(R.string.did_clock)
        is PhoneAction.App -> {
            val entry = named(app.launcher.known, name) { it.label } ?: return null
            return if (app.launcher.start(entry)) s(R.string.did_open, entry.label) else null
        }
    }
    return try { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); done } catch (e: ActivityNotFoundException) { null } catch (e: SecurityException) { null }
}

/** The SIM card's country, or the network's, or the language's. Needs no permission. */
private fun homeCountry(context: Context): String {
    val t = context.getSystemService(TelephonyManager::class.java)
    return listOf(t?.simCountryIso, t?.networkCountryIso, context.resources.configuration.locales[0].country).firstOrNull { !it.isNullOrBlank() }.orEmpty().uppercase()
}

/** "0151 2345678" in Germany is "+491512345678". Null when it is not a complete number there. */
private fun international(number: String, country: String): String? = PhoneNumberUtils.formatNumberToE164(number, country)
