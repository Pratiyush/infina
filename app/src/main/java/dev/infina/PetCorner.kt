package dev.infina

import android.content.Context
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.io.File
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The parrot and what it has to say. It passes on waiting messages by itself, and keeps the last one up
 * until tapped. A tap goes to the next message, then through what is running. Holding it repeats.
 */
@Composable
internal fun PetCorner(activity: HomeActivity, modifier: Modifier) {
    val app = activity.app
    val pet = app.pet
    if (!pet.enabled) return
    val context = LocalContext.current
    val words = remember(context, pet.name) { ResourceWords(context, pet.name) }
    val scope = rememberCoroutineScope()
    var line by remember { mutableStateOf<String?>(null) }
    var excite by remember { mutableIntStateOf(0) }
    var tip by remember { mutableIntStateOf(0) }
    val plan = remember { mutableStateListOf<String>() }
    val hour = remember(activity.visits) { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }

    /** [aloud] is only for things the user caused or is waiting for, never for idle chatter. */
    fun say(text: String, aloud: Boolean = true) { line = text; excite++; if (aloud && pet.talks) app.voice.say(text) }
    val asleep = isPetAsleep(hour)
    fun tellNext() {
        // Poked awake at night: complain first, help on the next tap.
        if (asleep && line == null && pet.queue.isEmpty()) return say(words.woken.random())
        val message = pet.next()
        when {
            message != null -> say(message)
            plan.isNotEmpty() -> say(plan.removeAt(0))
            line == null -> scope.launch { plan += withContext(Dispatchers.IO) { briefing(app.situation(hour), words) }; say(plan.removeAt(0)) }
            else -> { say(if (tip == 0) words.greeting(hour) else words.tips[(tip - 1) % words.tips.size]); tip++ }
        }
    }
    LaunchedEffect(activity.visits) {
        plan.clear()
        if (pet.queue.isEmpty()) line = null
        if (pet.queue.isEmpty() && grumbles(asleep, activity.visits)) { delay(900); say(words.woken.random()) }
    }
    DisposableEffect(line == null) { onDispose { if (line == null) app.voice.hush() } }
    LaunchedEffect(activity.visits, pet.queue.size) { if (pet.queue.isNotEmpty()) { if (line != null) delay(7000) else delay(500); tellNext() } }
    // Small talk and briefings fade. A message stays until it is tapped away.
    LaunchedEffect(line) { if (line != null && line != pet.last) { delay(12_000); line = null; plan.clear() } }

    // Walks along the top edge of the dock, over whatever page is showing.
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
        line?.let { SpeechBubble(it, pet.queue.size + plan.size, Modifier.padding(start = 24.dp, bottom = 4.dp, end = 34.dp)) }
        LivingParrot(
            pet.name, isPetAsleep(hour) && line == null, line != null, excite, 66.dp,
            onTap = { if (line != null && line == pet.last && pet.queue.isEmpty() && plan.isEmpty()) line = null else tellNext() },
            onHold = { say(pet.last ?: line ?: words.greeting(hour)) },
        )
    }
}

/** Blocking. */
private fun InfinaApp.situation(hour: Int): Situation {
    val running = if (tmux.isRunning) parseRunning(linux.run("infina", "running", "--tsv", seconds = 5).orEmpty()) else emptyList()
    val stopped = if (tmux.isRunning) emptyList() else ui.lastOpen.filter { File(filesDir, "home/projects/$it").isDirectory }
    return Situation(hour, linux.freeMb(), linux.processes(), running, stopped)
}

private class ResourceWords(private val c: Context, private val name: String) : PetWords {
    override fun low(freeMb: Long) = c.getString(R.string.pet_low, freeMb)
    override fun crowded(processes: Int) = c.getString(R.string.pet_crowded, processes)
    override fun working(project: String, programs: String) = c.getString(R.string.pet_working, programs, project)
    override fun idle(project: String) = c.getString(R.string.pet_idle, project)
    override fun stopped(projects: String) = c.getString(R.string.pet_stopped, projects)
    override fun quiet() = c.getString(R.string.pet_quiet)
    override fun greeting(hour: Int) = c.getString(when { isPetAsleep(hour) -> R.string.pet_night; hour < 12 -> R.string.pet_morning; hour < 18 -> R.string.pet_day; else -> R.string.pet_evening }, name)
    override val woken get() = c.resources.getStringArray(R.array.pet_woken).toList()
    override val tips get() = c.resources.getStringArray(R.array.pet_tips).toList()
}

