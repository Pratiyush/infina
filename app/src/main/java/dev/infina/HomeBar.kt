package dev.infina

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

val AGENT_IDS = setOf("claude", "codex", "opencode", "agy")

/** One row of the menu: something Infina can do, found by its name. */
class MenuItem(val title: String, val icon: Icon, val run: () -> Unit)

/**
 * What Enter does with the text in the bar. A short text that names something opens it. A sentence, or
 * text nothing matches, goes to the agent.
 */
fun isForAgent(text: String, matches: Int): Boolean = text.isNotBlank() && (matches == 0 || text.trim().split(Regex("\\s+")).size > 3)

@Composable
internal fun AppIcon(launcher: Launcher, a: AppEntry, size: Dp) {
    val icon by produceState<ImageBitmap?>(null, a) { value = withContext(Dispatchers.IO) { launcher.icon(a)?.toBitmap(128, 128)?.asImageBitmap() } }
    Box(Modifier.size(size)) { icon?.let { Image(it, null, Modifier.fillMaxSize()) } }
}

/** The apps used most, always at hand. Hold one to move or remove it. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun Dock(activity: HomeActivity, apps: List<AppEntry>) {
    val launcher = activity.app.launcher
    val docked = launcher.dock.mapNotNull { key -> apps.firstOrNull { it.key == key } }
    var chosen by remember { mutableStateOf<AppEntry?>(null) }
    if (docked.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        chosen?.let { a ->
            Frame(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Label(a.label, Palette.text, 15, Modifier.weight(1f), bold = true)
                        GlyphButton(Icon.Close, stringResource(R.string.done), Palette.dim) { chosen = null }
                    }
                    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                        TextButton("←") { launcher.moveInDock(a.key, -1) }
                        TextButton("→") { launcher.moveInDock(a.key, 1) }
                        TextButton(stringResource(R.string.remove_dock), Palette.danger) { launcher.unpin(a.key); chosen = null }
                        TextButton(stringResource(R.string.app_info), Palette.dim) { launcher.details(a); chosen = null }
                    }
                }
            }
        }
        Frame(Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 6.dp, vertical = 8.dp), if (docked.size <= 6) Arrangement.SpaceEvenly else Arrangement.spacedBy(8.dp)) {
                for (a in docked) Box(
                    Modifier.clip(ButtonShape).combinedClickable(role = Role.Button, onLongClick = { chosen = a }, onClick = { chosen = null; launcher.start(a) })
                        .semantics { contentDescription = a.label }.padding(4.dp),
                ) { AppIcon(launcher, a, 48.dp) }
            }
        }
    }
}

/** One bar for everything: type an app, a project, an action, or a question for your agent. */
@Composable
internal fun AskBar(activity: HomeActivity, apps: List<AppEntry>) {
    val app = activity.app
    var agents by remember { mutableStateOf<List<Agent>>(emptyList()) }
    var loaded by remember { mutableStateOf(false) }
    var turn by remember { mutableIntStateOf(0) }
    LaunchedEffect(activity.visits, turn) {
        if (app.runtime.isInstalled) agents = withContext(Dispatchers.IO) { parseAgents(app.linux.run("infina", "agent", "list", "--tsv").orEmpty()) }.filter { it.installed }
        loaded = true
    }
    val agent = agents.firstOrNull { it.isDefault }?.id
    val hint = if (agent == null) stringResource(R.string.search_hint) else stringResource(R.string.ask_hint, agent)
    val items = rememberResults(activity, apps, agent)
    // What was spoken goes the same way as what is typed, without a second tap.
    LaunchedEffect(activity.spoken, loaded) {
        if (activity.spoken && activity.query.isNotBlank() && loaded) { activity.spoken = false; items.go() }
    }
    Frame(Modifier.fillMaxWidth(), strong = activity.drawer) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 14.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            if (agent != null) {
                val change = stringResource(R.string.change_agent)
                Box(
                    Modifier.heightIn(min = 44.dp).clip(ButtonShape).clickable(enabled = agents.size > 1, role = Role.Button) {
                        val next = agents[(agents.indexOfFirst { it.isDefault } + 1) % agents.size].id
                        app.runHidden("infina", "default", "agent", next) { turn++ }
                    }.semantics { contentDescription = "$agent. $change" },
                    Alignment.Center,
                ) { Label(if (agents.size > 1) "$agent ▾" else agent, Palette.accent, 15, bold = true) }
            } else Glyph(Icon.Search, Palette.dim, 20.dp)
            BasicTextField(
                activity.query, { activity.query = it; activity.drawer = true },
                Modifier.weight(1f).focusRequester(activity.focus).onFocusChanged { if (it.isFocused) activity.drawer = true }
                    // A physical Enter sends too. Without this it would add a line, as the field can wrap.
                    .onPreviewKeyEvent { e -> (e.key == Key.Enter || e.key == Key.NumPadEnter).also { if (it && e.type == KeyEventType.KeyDown) items.go() } }.padding(vertical = 14.dp).semantics { contentDescription = hint },
                textStyle = TextStyle(Palette.text, 16.sp, fontFamily = Mono), maxLines = 4, cursorBrush = SolidColor(Palette.accent),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { items.go() }),
                decorationBox = { field -> if (activity.query.isEmpty()) Label(hint, Palette.dim, 15); field() },
            )
            if (activity.query.isEmpty()) GlyphButton(Icon.Mic, stringResource(R.string.speak), Palette.dim) { activity.listen() }
            else GlyphButton(Icon.Send, stringResource(R.string.send)) { items.go() }
        }
    }
}

/** What the text in the bar matches, shared by the bar and the drawer. */
internal class Results(
    val actions: List<MenuItem>, val projects: List<String>, val web: List<WebApp>, val apps: List<AppEntry>,
    private val query: String, private val agent: String?, private val activity: HomeActivity,
) {
    private val count get() = actions.size + projects.size + web.size + apps.size
    fun go() {
        val app = activity.app
        val reminder = parseReminder(query, System.currentTimeMillis())
        // Requests such as "set a timer for 10 minutes" need no agent. An app that is not found goes on below.
        val reach = if (reminder == null) parseReach(query, app.reacher.people.all().keys) else null
        if (reach != null) return activity.reach(reach)
        val done = if (reminder == null) parsePhone(query)?.run(app, activity) else null
        when {
            reminder != null -> { app.reminders.add(reminder); app.pet.hear(activity.getString(R.string.pet_will_remind, reminder.text)); activity.closeDrawer() }
            done != null -> { app.pet.hear(done); activity.closeDrawer() }
            agent != null && isForAgent(query, count) -> ask()
            query.isBlank() -> {}
            apps.isNotEmpty() && (apps[0].label.startsWith(query.trim(), true) || actions.isEmpty()) -> open(apps[0])
            projects.isNotEmpty() -> activity.inTerminal { it.app.sessions.openProject(projects[0]) }
            web.isNotEmpty() -> web[0].open(activity)
            actions.isNotEmpty() -> actions[0].run()
        }
    }
    /** Carries on with the default agent where the user last worked, or starts a new conversation in a folder the user chooses. */
    fun ask(new: Boolean = false) {
        val text = query.trim()
        if (new) { activity.closeDrawer(); activity.app.ui.starting = AgentStart(null, text) }
        else activity.inTerminal { it.app.sessions.openAgent(it.app.linux.existingProject(it.app.ui.lastProject), "--send", text) }
    }
    fun open(a: AppEntry) { activity.closeDrawer(); activity.app.launcher.start(a) }
}

@Composable
internal fun rememberResults(activity: HomeActivity, apps: List<AppEntry>, agent: String?): Results {
    val app = activity.app
    val projects by produceState(emptyList<String>(), activity.visits, activity.drawer) { value = withContext(Dispatchers.IO) { app.projectFolders() } }
    val menu = rememberMenu(app, activity) { open -> activity.inTerminal(open) }
    val q = activity.query
    return remember(q, apps, projects, menu, agent, app.webApps.list.size) {
        Results(if (q.isBlank()) emptyList() else search(menu, q) { it.title }.take(5), search(projects, q) { it }, search(app.webApps.list, q) { it.name }, search(apps, q) { it.label }, q, agent, activity)
    }
}

/** Everything that can be opened, in one list that narrows as you type. */
@Composable
internal fun Drawer(activity: HomeActivity, apps: List<AppEntry>) {
    val app = activity.app
    val r = rememberResults(activity, apps, null)
    var chosen by remember(activity.query) { mutableStateOf<AppEntry?>(null) }
    val grouped = remember(r) { r.apps.partition { !it.isWork } }
    Frame(Modifier.fillMaxSize()) {
        LazyVerticalGrid(GridCells.Adaptive(82.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (parsePhone(activity.query) != null || parseReach(activity.query, app.reacher.people.all().keys) != null) wide("phone") { Line(Icon.Send, stringResource(R.string.do_phone, activity.query.trim()), Palette.good) { r.go() } }
            if (activity.query.isNotBlank()) wide("ask") {
                Line(Icon.Agents, stringResource(R.string.ask_agent, activity.query.trim()), Palette.accent) { r.ask() }
            }
            if (activity.query.isNotBlank()) wide("new") { Line(Icon.Plus, stringResource(R.string.ask_new), Palette.dim) { r.ask(new = true) } }
            for (m in r.actions) wide("m-${m.title}") { Line(m.icon, m.title, Palette.text) { activity.closeDrawer(); m.run() } }
            if (activity.query.isBlank()) {
                title("infina", R.string.app_name)
                item(key = "terminal") { Tile(stringResource(R.string.terminal), { Glyph(Icon.Terminal, Palette.accent, 34.dp) }) { activity.inTerminal() } }
                for ((p, icon) in listOf(Panel.Projects to Icon.Projects, Panel.Agents to Icon.Agents, Panel.Files to Icon.Files, Panel.Tools to Icon.Tools, Panel.System to Icon.System, Panel.Look to Icon.Look, Panel.Keys to Icon.Keys))
                    item(key = "p-$p") { Tile(stringResource(p.title), { Glyph(icon, Palette.accent, 34.dp) }) { activity.inTerminal { it.app.ui.panel = p } } }
            }
            if (r.projects.isNotEmpty()) title("projects", R.string.projects)
            items(r.projects, key = { "j-$it" }) { p -> Tile(p, { Glyph(Icon.Folder, if (app.sessions.tabs.any { it.project == p }) Palette.good else Palette.accent, 34.dp) }) { activity.inTerminal { it.app.sessions.openProject(p) } } }
            if (r.web.isNotEmpty()) title("web", R.string.web_apps)
            items(r.web, key = { "w-${it.name}" }) { w -> Tile(w.name, { Letter(w.name) }) { activity.closeDrawer(); w.open(activity) } }
            for ((list, name) in listOf(grouped.first to R.string.apps, grouped.second to R.string.work)) {
                if (list.isNotEmpty()) title("t-$name", name)
                items(list, key = { it.key }) { a -> Tile(a.label, { AppIcon(app.launcher, a, 46.dp) }, { chosen = a }) { r.open(a) } }
            }
        }
        chosen?.let { a ->
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Palette.key).padding(14.dp), Arrangement.spacedBy(10.dp)) {
                Label(a.label, Palette.text, 16, bold = true)
                Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                    val pinned = a.key in app.launcher.dock
                    MainButton(stringResource(if (pinned) R.string.remove_dock else R.string.pin_dock)) { if (pinned) app.launcher.unpin(a.key) else app.launcher.pin(a.key); chosen = null }
                    Pill(stringResource(R.string.app_info), Palette.text, Palette.bar) { app.launcher.details(a); chosen = null }
                    Pill(stringResource(R.string.cancel), Palette.text, Palette.bar) { chosen = null }
                }
            }
        }
    }
}

private fun LazyGridScope.wide(key: String, content: @Composable () -> Unit) = item(key = key, span = { GridItemSpan(maxLineSpan) }) { content() }
private fun LazyGridScope.title(key: String, name: Int) = wide("h-$key") { Label(stringResource(name), Palette.dim, 13, Modifier.padding(start = 6.dp, top = 8.dp)) }

@Composable
internal fun Line(icon: Icon, text: String, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(ButtonShape).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 10.dp),
    Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
) { Glyph(icon, Palette.accent); Label(text, color, 15, lines = 2) }

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Tile(name: String, icon: @Composable () -> Unit, onHold: (() -> Unit)? = null, onClick: () -> Unit) = Column(
    Modifier.fillMaxWidth().clip(ButtonShape).combinedClickable(role = Role.Button, onLongClick = onHold, onClick = onClick).padding(vertical = 10.dp, horizontal = 2.dp),
    Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally,
) {
    Box(Modifier.size(50.dp), Alignment.Center) { icon() }
    androidx.compose.foundation.text.BasicText(name, style = TextStyle(Palette.text, 12.sp, fontFamily = Mono, textAlign = TextAlign.Center), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
}

@Composable
private fun Letter(name: String) = Box(Modifier.size(46.dp).clip(ButtonShape).background(Palette.accent), Alignment.Center) { Label(name.take(1).uppercase(), Palette.onAccent, 22, bold = true) }
