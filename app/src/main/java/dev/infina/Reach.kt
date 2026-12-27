package dev.infina

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Telephony
import android.telecom.TelecomManager
import android.telephony.SmsManager
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import java.io.File

/** Calling or texting someone. [who] is a name or a number as said, [question] null for a call and "" for "where are you". [plain] sends the words as they are, without saying that an assistant asks. */
class Reach(val who: String, val question: String?, val plain: Boolean = false)

private const val FAMILY = "wife|husband|mom|mum|mother|mummy|mama|dad|father|papa|brother|sister|son|daughter|partner|girlfriend|boyfriend|friend|boss|doctor"
private val NOT_PEOPLE = Regex("""\b(code|repo|project|file|branch|commit|bug|test|tests|function|class|server|script|agent|claude|codex|api|method|it|this|that)\b""", RegexOption.IGNORE_CASE)

/** "call my wife", "where is my wife", "ask Anna where she is". [known] are names used before. Null for anything else. */
fun parseReach(text: String, known: Set<String> = emptySet()): Reach? {
    val t = text.trim().trimEnd('.', '!', '?').replace(POLITE, "").replace(Regex(",? please$", RegexOption.IGNORE_CASE), "").trim()
    fun m(p: String) = Regex("^$p$", RegexOption.IGNORE_CASE).find(t)?.groupValues
    // Speech recognition often writes "Wi-Fi" for "wife".
    fun who(s: String) = s.trim().removePrefix("my ").removePrefix("My ").let { if (Regex("wi-?\\s?fi", RegexOption.IGNORE_CASE).matches(it)) "wife" else it }
    fun person(s: String) = !NOT_PEOPLE.containsMatchIn(s) && !s.startsWith("the ", true) && !s.startsWith("a ", true)
    val name = """((?:my )?[\p{L}'-]+(?: [\p{L}'-]+)??)"""
    m("""(?:call|phone|ring|dial) ([+\d][\d\s()/-]{2,20})""")?.let { return Reach(it[1].trim(), null) }
    m("(?:call|phone|ring) $name")?.let { if (person(it[1])) return Reach(who(it[1]), null) }
    m("ask $name where (?:(?:he|she|they|he's|she's)(?: is| are)?|are you|is he|is she)(?: right now| now| at)?")?.let { if (person(it[1])) return Reach(who(it[1]), "") }
    m("ask $name[,:] (.{2,300})")?.let { if (person(it[1])) return Reach(who(it[1]), it[2]) }
    // Without a comma it is unclear where a name ends, so only for family words and names used before.
    val sure = (known.map(Regex::escape) + "my (?:$FAMILY|wi-?fi)").sortedByDescending { it.length }.joinToString("|")
    m("(?:message|text|sms|tell|write|write to|send a (?:message|text) to) ($sure)[,:]? (?:that |saying )?(.{2,300})")?.let { if (!Regex("^(?:to|about|if|whether|when|what|where|how)\\b", RegexOption.IGNORE_CASE).containsMatchIn(it[2])) return Reach(who(it[1]), it[2].replaceFirstChar(Char::uppercase), plain = true) }
    // "Where is ..." is asked about many things, so only for family words and people known already.
    m("where(?:'s| is| are) $name(?: right now| now| at)?")?.let { g ->
        val w = who(g[1]); if (Regex(FAMILY, RegexOption.IGNORE_CASE).matches(w) && (g[1].startsWith("my ", true) || w.lowercase() in known) || w.lowercase() in known) return Reach(w, "")
    }
    return null
}

/** Digits that tell numbers apart, whatever the country code looks like. */
fun sameNumber(a: String, b: String): Boolean { val x = a.filter(Char::isDigit).takeLast(9); return x.length >= 7 && x == b.filter(Char::isDigit).takeLast(9) }

/** Who "wife" is: `wife = +49...` in ~/.config/infina/people, a plain file the user can edit. */
class People(home: File) {
    private val file = File(home, ".config/infina/people")
    fun all(): Map<String, String> = runCatching { file.readLines() }.getOrDefault(emptyList()).mapNotNull { l ->
        l.substringBefore('#').split('=', limit = 2).takeIf { it.size == 2 && it[0].isNotBlank() && it[1].isNotBlank() }?.let { it[0].trim().lowercase() to it[1].trim() } }.toMap()
    fun number(who: String): String? = who.takeIf(::isNumber) ?: all()[who.lowercase()]?.takeIf(::isNumber)
    fun remember(who: String, number: String) {
        file.parentFile!!.mkdirs()
        val word = who.lowercase().filter { it != '=' && !it.isISOControl() }; val old = runCatching { file.readLines() }.getOrDefault(emptyList()).filter { it.substringBefore('=').trim().lowercase() != word }
        file.writeText((old + "$word = $number").joinToString("\n") + "\n")
    }
    companion object { fun isNumber(s: String) = Regex("""[+\d][\d\s()/-]{2,20}""").matches(s.trim()) }
}

/** A question sent to someone, and their answer once it is here. */
class Asked(val who: String, val number: String, val text: String, val at: Long, val reply: String? = null, val repliedAt: Long = 0)

/** Marks the question a text message answers. Null when the message is not from someone who was asked in the last day. */
fun answered(list: List<Asked>, from: String, body: String, now: Long): List<Asked>? {
    val i = list.indexOfLast { it.reply == null && now - it.at in 0..86_400_000L && sameNumber(it.number, from) }
    return if (i < 0) null else list.toMutableList().also { it[i] = Asked(list[i].who, list[i].number, list[i].text, list[i].at, body.filter { c -> !c.isISOControl() }.trim().take(500), now) }
}

/**
 * Calls and text messages. Nothing leaves the phone without a yes on screen. Of incoming messages, only answers
 * from people who were just asked are looked at; all others are dropped at once and never stored.
 */
class Reacher(private val app: InfinaApp) {
    private val prefs = app.getSharedPreferences("reach", Context.MODE_PRIVATE)
    val people = People(File(app.filesDir, "home"))
    val asked = mutableStateListOf<Asked>()
    /** Whether agents may prepare calls and texts too, once Android's permission is there. Each one still needs a yes. */
    var forAgents by mutableStateOf(prefs.getBoolean("agents", true)); private set

    init {
        prefs.getString("asked", "").orEmpty().lineSequence().map { it.split('\t') }.filter { it.size == 6 }.forEach { asked += Asked(it[0], it[1], it[2], it[3].toLongOrNull() ?: 0, it[4].ifEmpty { null }, it[5].toLongOrNull() ?: 0) }
    }
    private fun save() = prefs.edit().putString("asked", asked.takeLast(20).joinToString("\n") { a -> listOf(a.who, a.number, a.text, "${a.at}", a.reply.orEmpty(), "${a.repliedAt}").joinToString("\t") { it.replace(Regex("[\\t\\n\\r]"), " ") } }).apply()
    val agentsReady get() = forAgents && (missing(Reach("", null)) + missing(Reach("", ""))).isEmpty()
    fun allowAgents(on: Boolean) { forAgents = on; prefs.edit().putBoolean("agents", on).apply() }
    fun missing(r: Reach) = (if (r.question == null) listOf(Manifest.permission.CALL_PHONE) else TEXTS).filter { app.checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }

    fun fullText(r: Reach) = if (r.plain) r.question.orEmpty() else app.getString(R.string.reach_text, r.question.orEmpty().ifBlank { app.getString(R.string.reach_where) })
    /** Asks on screen, then does it. Blocking, off the main thread. Null when the user said no. */
    fun confirmAndDo(r: Reach, number: String): String? {
        val label = if (r.who == number) number else "${r.who}\n$number"
        val ok = if (r.question == null) app.asker.ask(app.getString(R.string.reach_call), label) else app.asker.ask(app.getString(if (r.plain) R.string.reach_message else R.string.reach_ask), "$label\n\n${fullText(r)}")
        return if (!ok) null else if (r.question == null) call(r.who, number) else send(r, number)
    }

    private fun call(who: String, number: String): String = try {
        val extras = android.os.Bundle().apply { putBoolean(TelecomManager.EXTRA_START_CALL_WITH_SPEAKERPHONE, true) }
        app.getSystemService(TelecomManager::class.java).placeCall(Uri.fromParts("tel", number, null), extras)
        app.getString(R.string.reach_calling, who)
    } catch (e: SecurityException) { app.getString(R.string.reach_failed) }

    private fun send(r: Reach, number: String): String = try {
        val sms = app.getSystemService(SmsManager::class.java)
        val parts = sms.divideMessage(fullText(r))
        val id = SENT + System.nanoTime()
        ContextCompat.registerReceiver(app, object : BroadcastReceiver() {
            private var told = false
            override fun onReceive(c: Context, i: Intent) { if (resultCode != android.app.Activity.RESULT_OK && !told) { told = true; tell(app.getString(R.string.reach_not_sent, r.who)) } }
        }, IntentFilter(id), ContextCompat.RECEIVER_NOT_EXPORTED)
        val sent = PendingIntent.getBroadcast(app, 0, Intent(id).setPackage(app.packageName), PendingIntent.FLAG_IMMUTABLE)
        sms.sendMultipartTextMessage(number, null, parts, ArrayList(parts.map { sent }), null)
        android.os.Handler(android.os.Looper.getMainLooper()).post { asked += Asked(r.who, number, fullText(r), System.currentTimeMillis()); save() }
        app.getString(if (r.plain) R.string.reach_messaged else R.string.reach_asked, r.who)
    } catch (e: RuntimeException) { app.getString(R.string.reach_failed) }

    /** Main thread. */
    fun received(from: String, body: String) {
        val now = System.currentTimeMillis()
        val next = answered(asked, from, body, now) ?: return
        asked.clear(); asked += next; save()
        next.last { it.repliedAt == now }.let { tell(app.getString(R.string.reach_says, it.who, it.reply)) }
    }
    /** An answer from the last quarter of an hour, so nobody is asked twice in a row. */
    fun recent(who: String) = asked.lastOrNull { it.who.equals(who, true) && it.reply != null && System.currentTimeMillis() - it.repliedAt < 900_000 }

    private fun tell(text: String) { app.pet.hear(text); app.alerts.answer(text) }

    companion object {
        val TEXTS = listOf(Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS)
        private const val SENT = "dev.infina.SENT."
    }
}

/** Only Android itself can send this: the manifest asks for its permission. */
class TextReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val parts = Telephony.Sms.Intents.getMessagesFromIntent(intent).orEmpty().filterNotNull()
        val from = parts.firstOrNull()?.originatingAddress ?: return
        (context.applicationContext as InfinaApp).reacher.received(from, parts.joinToString("") { it.messageBody.orEmpty() })
    }
}
