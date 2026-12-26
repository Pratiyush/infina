package dev.infina

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import android.text.format.DateFormat
import java.io.File
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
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
        val bars = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(bars, bars)
        setContent { HomeScreen(this, app) }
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
        Clock(activity.visits)
        Search(activity, onGo = { foundApps.firstOrNull()?.let(launch) ?: foundProjects.firstOrNull()?.let { activity.openTerminal(it) } })
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 12.dp), Arrangement.spacedBy(8.dp)) {
            TextButton(stringResource(R.string.terminal)) { activity.openTerminal() }
            TextButton(stringResource(R.string.agent)) { app.ui.pendingAgent = true; activity.openTerminal() }
            for (p in foundProjects) TextButton(p, if (app.sessions.tabs.any { it.project == p }) Palette.good else Palette.text) { activity.openTerminal(p) }
        }
        if (apps.isNotEmpty() && foundApps.isEmpty()) Label(stringResource(R.string.no_match), Palette.dim, modifier = Modifier.padding(vertical = 12.dp))
        LazyColumn(Modifier.weight(1f), state = list) {
            items(foundApps, key = { it.key }) { a ->
                AppRow(launcher, a, a.key in pinned, { launch(a) }) { menu = if (menu == a.key) null else a.key }
                if (menu == a.key) Row(Modifier.padding(start = 48.dp, bottom = 8.dp), Arrangement.spacedBy(8.dp)) {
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
private fun Clock(visits: Int) {
    val context = LocalContext.current
    var now by remember { mutableStateOf(Date()) }
    // Restarted on each visit, so it is right at once after the phone has slept.
    LaunchedEffect(visits) { while (true) { now = Date(); delay(60_000 - System.currentTimeMillis() % 60_000) } }
    Column(Modifier.padding(top = 28.dp, bottom = 16.dp)) {
        Label(DateFormat.getTimeFormat(context).format(now), Palette.text, 44)
        Label(DateFormat.format(DateFormat.getBestDateTimePattern(LocalConfiguration.current.locales[0], "EEEEdMMMM"), now).toString(), Palette.dim, 15)
    }
}

@Composable
private fun Search(activity: HomeActivity, onGo: () -> Unit) {
    val hint = stringResource(R.string.search_hint)
    BasicTextField(
        activity.query, { activity.query = it },
        Modifier.fillMaxWidth().heightIn(min = 48.dp).focusRequester(activity.focus).background(Palette.bar).padding(horizontal = 14.dp, vertical = 14.dp)
            .semantics { contentDescription = hint },
        textStyle = TextStyle(Palette.text, 16.sp, fontFamily = FontFamily.Monospace), singleLine = true, cursorBrush = SolidColor(Palette.accent),
        keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { onGo() }),
        decorationBox = { field -> if (activity.query.isEmpty()) Label(hint, Palette.dim, 16); field() },
    )
}

@Composable
private fun AppRow(launcher: Launcher, a: AppEntry, pinned: Boolean, onOpen: () -> Unit, onMenu: () -> Unit) {
    val icon by produceState<ImageBitmap?>(null, a) { value = withContext(Dispatchers.IO) { launcher.icon(a)?.toBitmap(96, 96)?.asImageBitmap() } }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp).combinedClickable(role = Role.Button, onLongClick = onMenu, onClick = onOpen),
        Arrangement.spacedBy(16.dp), Alignment.CenterVertically,
    ) {
        Box(Modifier.size(32.dp)) { icon?.let { Image(it, null, Modifier.fillMaxSize()) } }
        Label(a.label, if (pinned) Palette.accent else Palette.text, 16, Modifier.weight(1f))
        if (a.isWork) Label(stringResource(R.string.work), Palette.dim, 12)
    }
}

/** Read straight from disk, without starting Linux. */
private fun InfinaApp.projectFolders() = File(filesDir, "home/projects").listFiles { f -> f.isDirectory }.orEmpty()
    .sortedByDescending { it.lastModified() }.map { it.name }.filter { !it.startsWith(".") }.take(20)
