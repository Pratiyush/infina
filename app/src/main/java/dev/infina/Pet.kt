package dev.infina

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** What is going on right now. All of it is read on the phone, and none of it is sent anywhere. */
class Situation(
    val hour: Int, val freeMb: Long, val processes: Int,
    /** Project name to the agents and commands working in it. */
    val running: List<Pair<String, List<String>>>,
    val stopped: List<String>,
)

/** The parrot's words, as string resources so they can be translated. */
interface PetWords {
    fun low(freeMb: Long): String
    fun crowded(processes: Int): String
    fun working(project: String, programs: String): String
    fun idle(project: String): String
    fun stopped(projects: String): String
    fun quiet(): String
    fun greeting(hour: Int): String
    val tips: List<String>
    val woken: List<String>
}

fun isPetAsleep(hour: Int) = hour >= 23 || hour < 6

/** Everything worth knowing, most urgent first. */
fun briefing(s: Situation, words: PetWords): List<String> = buildList {
    if (s.freeMb < 700) add(words.low(s.freeMb))
    if (s.processes >= 24) add(words.crowded(s.processes))
    if (s.stopped.isNotEmpty()) add(words.stopped(s.stopped.joinToString(", ")))
    for ((project, programs) in s.running) add(if (programs.isEmpty()) words.idle(project) else words.working(project, programs.joinToString(" + ")))
    if (isEmpty()) add(words.quiet())
}

/** Reads `infina running --tsv`: project and program, one line per tmux pane. Plain shells mean idle. */
fun parseRunning(tsv: String): List<Pair<String, List<String>>> = tsv.lineSequence().map { it.split('\t') }.filter { it.size == 2 && it[0].isNotEmpty() }
    .groupBy({ it[0] }, { it[1] }).map { (project, programs) -> project to programs.filter { it !in SHELLS && it.isNotBlank() }.distinct() }
private val SHELLS = setOf("bash", "sh", "zsh", "tmux", "infina")

/**
 * What the parrot has been told and is waiting to pass on. Messages stay until the user taps through
 * them, and the last one can be repeated. Main thread only.
 */
class Pet(context: Context) {
    private val prefs = context.getSharedPreferences("pet", Context.MODE_PRIVATE)
    var enabled by mutableStateOf(prefs.getBoolean("enabled", true))
        private set
    /** Whether it says things out loud. */
    var talks by mutableStateOf(prefs.getBoolean("talks", true))
        private set
    fun letTalk(on: Boolean) { talks = on; prefs.edit().putBoolean("talks", on).apply() }
    var name by mutableStateOf(prefs.getString("name", null) ?: "Mithu")
        private set
    val queue = mutableStateListOf<String>().apply { addAll(prefs.getString("queue", "").orEmpty().split('\n').filter { it.isNotEmpty() }) }
    var last by mutableStateOf<String?>(null)
        private set

    fun enable(on: Boolean) { enabled = on; prefs.edit().putBoolean("enabled", on).apply() }
    fun rename(to: String) {
        name = clean(to, 20) ?: return
        prefs.edit().putString("name", name).apply()
    }

    fun hear(text: String) {
        val t = clean(text, 140) ?: return
        queue.remove(t) // the same news twice is told once, as the newest
        queue += t
        while (queue.size > MAX) queue.removeAt(0)
        save()
    }

    /** Takes the next message off the queue. */
    fun next(): String? = queue.firstOrNull()?.also { queue.removeAt(0); last = it; save() }

    /** Survives Android closing the app. */
    private fun save() = prefs.edit().putString("queue", queue.joinToString("\n")).apply()
    private fun clean(text: String, max: Int) = text.filter { !it.isISOControl() }.trim().take(max).ifEmpty { null }
    private companion object { const val MAX = 20 }
}
