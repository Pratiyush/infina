package dev.infina

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import android.text.format.DateFormat
import java.io.File
import java.util.Calendar
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The optional home screen. It never starts or waits for Linux, so a broken Linux cannot take the
 * phone's home screen with it.
 */
class HomeActivity : ComponentActivity() {
    private val app get() = application as InfinaApp
    var query by mutableStateOf("")
    /** Raised each time the user returns home, to refresh what may have changed. */
    var visits by mutableIntStateOf(0)
        private set
    internal val focus = FocusRequester()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LaunchedEffect(Palette.theme.isLight) { styleBars() }
            CompositionLocalProvider(LocalMotion provides (visits >= 0 && ValueAnimator.areAnimatorsEnabled())) { HomeScreen(this, app) }
        }
    }

    override fun onStart() { super.onStart(); visits++ }
    /** The Home button while already home. */
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); query = ""; visits++ }

    fun openTerminal(project: String? = null) {
        query = ""
        app.ui.panel = null
        if (project != null) app.ui.pendingProject = project
        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    /** With a physical keyboard, typing on the home screen starts a search. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        val c = event.unicodeChar
        if (c > 32 && !event.isCtrlPressed && !event.isAltPressed && !event.isMetaPressed) {
            query += String(Character.toChars(c))
            runCatching { focus.requestFocus() }
            return true
        }
        return super.onKeyDown(keyCode, event)
    }
}

@Composable
private fun HomeScreen(activity: HomeActivity, app: InfinaApp) {
    val launcher = app.launcher
    var apps by remember { mutableStateOf<List<AppEntry>>(emptyList()) }
    var projects by remember { mutableStateOf<List<String>>(emptyList()) }
    var pinned by remember { mutableStateOf(launcher.pinned) }
    var menu by remember { mutableStateOf<String?>(null) }
    var changes by remember { mutableIntStateOf(0) }
    val focusManager = LocalFocusManager.current
    val list = rememberLazyListState()

    DisposableEffect(Unit) { val stop = launcher.watch { changes++ }; onDispose { stop() } }
    LaunchedEffect(changes) { apps = withContext(Dispatchers.IO) { launcher.load() } }
    LaunchedEffect(activity.visits) { focusManager.clearFocus() } // coming home should not open the keyboard
    LaunchedEffect(activity.visits) { projects = withContext(Dispatchers.IO) { app.projectFolders() } }
    // Also after pinning: the list would otherwise stay put, with the pinned app just above the edge.
    LaunchedEffect(activity.query, pinned) { menu = null; list.scrollToItem(0) }
    // Home is the bottom of the stack: Back only clears a search.
    BackHandler { activity.query = ""; menu = null; focusManager.clearFocus() }

    val query = activity.query
    val foundApps = remember(apps, pinned, query) {
        if (query.isBlank()) apps.sortedBy { a -> pinned.indexOf(a.key).let { if (it < 0) Int.MAX_VALUE else it } } else search(apps, query) { it.label }
    }
    val foundProjects = remember(projects, query) { search(projects, query) { it } }
    val launch = { a: AppEntry -> focusManager.clearFocus(); activity.query = ""; if (!launcher.start(a)) changes++ }

    Column(
        Modifier.fillMaxSize().background(Palette.background).safeDrawingPadding().pointerInput(Unit) {
            var moved = 0f
            detectHorizontalDragGestures(onDragStart = { moved = 0f }, onDragEnd = { if (moved < -120.dp.toPx()) activity.openTerminal() }) { _, dx -> moved += dx }
        }.padding(horizontal = 20.dp),
    ) {
        Clock(activity.visits, Modifier)
        PetCorner(app, activity)
        Search(activity, onGo = { foundApps.firstOrNull()?.let(launch) ?: foundProjects.firstOrNull()?.let { activity.openTerminal(it) } })
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 14.dp), Arrangement.spacedBy(8.dp)) {
            MainButton(stringResource(R.string.terminal)) { activity.openTerminal() }
            TextButton(stringResource(R.string.agent)) { app.ui.pendingAgent = true; activity.openTerminal() }
            for (p in foundProjects) TextButton(p, if (app.sessions.tabs.any { it.project == p }) Palette.good else Palette.text) { activity.openTerminal(p) }
        }
        if (apps.isNotEmpty() && foundApps.isEmpty()) Label(stringResource(R.string.no_match), Palette.dim, modifier = Modifier.padding(vertical = 12.dp))
        LazyColumn(Modifier.weight(1f), state = list) {
            items(foundApps, key = { it.key }) { a ->
                AppRow(launcher, a, a.key in pinned, { launch(a) }) { menu = if (menu == a.key) null else a.key }
                if (menu == a.key) Row(Modifier.padding(start = 54.dp, bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
                    TextButton(stringResource(if (a.key in pinned) R.string.unpin else R.string.pin)) {
                        pinned = if (a.key in pinned) pinned - a.key else pinned + a.key
                        launcher.pinned = pinned
                        menu = null
                    }
                    TextButton(stringResource(R.string.app_info), Palette.dim) { menu = null; launcher.details(a) }
                }
            }
        }
    }
}

@Composable
private fun Clock(visits: Int, modifier: Modifier) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(Date()) }
    // Restarted on each visit, so it is right at once after the phone has slept.
    LaunchedEffect(visits) { while (true) { now = Date(); delay(60_000 - System.currentTimeMillis() % 60_000) } }
    Column(modifier.padding(top = 24.dp, bottom = 8.dp), Arrangement.spacedBy(2.dp)) {
        Label(DateFormat.getTimeFormat(context).format(now), Palette.text, 52, bold = true)
        Label(DateFormat.format(DateFormat.getBestDateTimePattern(LocalConfiguration.current.locales[0], "EEEEdMMMM"), now).toString(), Palette.dim, 15)
    }
}

/**
 * The parrot and what it has to say. It passes on waiting messages by itself, and keeps the last one up
 * until tapped. A tap goes to the next message, then through what is running. Holding it repeats.
 */
@Composable
private fun PetCorner(app: InfinaApp, activity: HomeActivity) {
    val pet = app.pet
    if (!pet.enabled) return Spacer(Modifier.height(12.dp))
    val context = LocalContext.current
    val words = remember(context, pet.name) { ResourceWords(context, pet.name) }
    val scope = rememberCoroutineScope()
    var line by remember { mutableStateOf<String?>(null) }
    var excite by remember { mutableIntStateOf(0) }
    var tip by remember { mutableIntStateOf(0) }
    val plan = remember { mutableStateListOf<String>() }
    val hour = remember(activity.visits) { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }

    fun say(text: String) { line = text; excite++ }
    fun tellNext() {
        val message = pet.next()
        when {
            message != null -> say(message)
            plan.isNotEmpty() -> say(plan.removeAt(0))
            line == null -> scope.launch { plan += withContext(Dispatchers.IO) { briefing(app.situation(hour), words) }; say(plan.removeAt(0)) }
            else -> { say(if (tip == 0) words.greeting(hour) else words.tips[(tip - 1) % words.tips.size]); tip++ }
        }
    }
    LaunchedEffect(activity.visits) { plan.clear(); if (pet.queue.isEmpty()) line = null }
    LaunchedEffect(activity.visits, pet.queue.size) { if (pet.queue.isNotEmpty()) { if (line != null) delay(7000) else delay(500); tellNext() } }
    // Small talk and briefings fade. A message stays until it is tapped away.
    LaunchedEffect(line) { if (line != null && line != pet.last) { delay(12_000); line = null; plan.clear() } }

    val small = activity.query.isNotEmpty() || LocalConfiguration.current.screenHeightDp < 480
    // Drawn over the search box, so the tail can hang in front of it.
    Column(Modifier.fillMaxWidth().zIndex(1f), horizontalAlignment = Alignment.End) {
        // The space is always kept, so nothing below jumps when the parrot starts or stops talking.
        Box(Modifier.fillMaxWidth().heightIn(min = if (small) 0.dp else 56.dp), Alignment.BottomEnd) {
            line?.let { SpeechBubble(it, pet.queue.size + plan.size, Modifier.padding(start = 24.dp, bottom = 4.dp, end = if (small) 0.dp else 40.dp)) }
        }
        LivingParrot(
            pet.name, isPetAsleep(hour) && line == null, line != null, excite, if (small) 44.dp else 96.dp,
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
    override val tips get() = c.resources.getStringArray(R.array.pet_tips).toList()
}

@Composable
private fun Search(activity: HomeActivity, onGo: () -> Unit) {
    val hint = stringResource(R.string.search_hint)
    BasicTextField(
        activity.query, { activity.query = it },
        Modifier.fillMaxWidth().heightIn(min = 52.dp).focusRequester(activity.focus).clip(CardShape).background(Palette.bar).padding(horizontal = 14.dp, vertical = 14.dp)
            .semantics { contentDescription = hint },
        textStyle = TextStyle(Palette.text, 16.sp, fontFamily = Mono), singleLine = true, cursorBrush = SolidColor(Palette.accent),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onGo() }),
        decorationBox = { field ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Glyph(Icon.Search, Palette.dim, 20.dp)
                Box(Modifier.weight(1f)) { if (activity.query.isEmpty()) Label(hint, Palette.dim, 16); field() }
            }
        },
    )
}

@Composable
private fun AppRow(launcher: Launcher, a: AppEntry, pinned: Boolean, onOpen: () -> Unit, onMenu: () -> Unit) {
    val icon by produceState<ImageBitmap?>(null, a) { value = withContext(Dispatchers.IO) { launcher.icon(a)?.toBitmap(96, 96)?.asImageBitmap() } }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).clip(ButtonShape).combinedClickable(role = Role.Button, onLongClick = onMenu, onClick = onOpen),
        Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
    ) {
        Box(Modifier.size(38.dp)) { icon?.let { Image(it, null, Modifier.fillMaxSize()) } }
        Label(a.label, if (pinned) Palette.accent else Palette.text, 16, Modifier.weight(1f))
        if (a.isWork) Label(stringResource(R.string.work), Palette.dim, 12)
    }
}

/** Read straight from disk, without starting Linux. */
private fun InfinaApp.projectFolders() = File(filesDir, "home/projects").listFiles { f -> f.isDirectory }.orEmpty()
    .sortedByDescending { it.lastModified() }.map { it.name }.filter { !it.startsWith(".") }.take(20)
