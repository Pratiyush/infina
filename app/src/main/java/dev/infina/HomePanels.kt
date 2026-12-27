package dev.infina

import android.text.format.DateUtils
import android.app.ActivityManager
import android.content.Context
import android.os.BatteryManager
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.termux.terminal.TerminalSession
import com.termux.view.TerminalView
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

val FrameShape = RoundedCornerShape(10.dp)

/** A see-through window with a border, as tiled windows look in Omarchy. */
@Composable
internal fun Frame(modifier: Modifier = Modifier, strong: Boolean = false, content: @Composable BoxScope.() -> Unit) =
    Box(modifier.clip(FrameShape).background(Palette.background.copy(alpha = 0.9f)).border(2.dp, if (strong) Palette.accent else Palette.edge, FrameShape), content = content)

/** The front page: the day, the phone, and the terminal in use, live. */
@Composable
internal fun FrontPage(activity: HomeActivity, onDeck: () -> Unit) {
    val app = activity.app
    Column(Modifier.fillMaxSize(), Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
            DayPanel(activity, onDeck, Modifier.weight(1f).fillMaxHeight())
            PhonePanel(app, activity.visits, Modifier.weight(1f).fillMaxHeight())
        }
        val tab = app.sessions.current
        if (tab != null) LiveTerminal(activity, tab, Modifier.weight(1f).fillMaxWidth())
        else Frame(Modifier.weight(1f).fillMaxWidth().clickable(role = Role.Button) { activity.inTerminal() }) {
            Column(Modifier.align(Alignment.Center).padding(20.dp), Arrangement.spacedBy(14.dp), Alignment.CenterHorizontally) {
                Glyph(Icon.Terminal, Palette.accent, 36.dp)
                Label(stringResource(R.string.no_sessions), Palette.text, 16)
                Note(stringResource(R.string.terminal_widget_hint), Palette.dim, 14)
            }
        }
    }
}

@Composable
private fun DayPanel(activity: HomeActivity, onDeck: () -> Unit, modifier: Modifier) {
    val app = activity.app
    val context = LocalContext.current
    var now by remember { mutableStateOf(Date()) }
    // Restarted on each visit, so it is right at once after the phone has slept.
    LaunchedEffect(activity.visits) { while (true) { now = Date(); delay(60_000 - System.currentTimeMillis() % 60_000) } }
    Frame(modifier) {
        Column(Modifier.padding(14.dp), Arrangement.spacedBy(4.dp)) {
            Label(DateFormat.getTimeFormat(context).format(now), Palette.text, 34, bold = true)
            Label(DateFormat.format(DateFormat.getBestDateTimePattern(LocalConfiguration.current.locales[0], "EEEEdMMMM"), now).toString(), Palette.accent, 13, lines = 2)
            Box(Modifier.padding(vertical = 6.dp).fillMaxWidth().height(1.dp).background(Palette.edge))
            val open = app.running.size
            Label(if (open == 0) stringResource(R.string.no_projects_open) else pluralStringResource(R.plurals.projects_open, open, open), if (open == 0) Palette.dim else Palette.good, 13, lines = 2)
            app.reminders.next?.let { r -> Label("${DateFormat.getTimeFormat(context).format(Date(r.at))} ${r.text}", Palette.warning, 13, lines = 2) }
            Row(Modifier.heightIn(min = 40.dp).clip(ButtonShape).clickable(role = Role.Button, onClick = onDeck), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                Glyph(Icon.Agents, Palette.accent, 18.dp); Label(stringResource(R.string.agents), Palette.accent, 14)
            }
        }
    }
}

@Composable
private fun PhonePanel(app: InfinaApp, visits: Int, modifier: Modifier) {
    val context = LocalContext.current
    var facts by remember { mutableStateOf<List<Pair<Int, String>>>(emptyList()) }
    LaunchedEffect(visits) {
        while (true) {
            facts = withContext(Dispatchers.IO) {
                val memory = ActivityManager.MemoryInfo().also { context.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }
                val battery = context.getSystemService(BatteryManager::class.java)
                val gb = { b: Long -> "%.1f".format(b / 1e9) }
                listOf(
                    R.string.fact_battery to "${battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)}%" + if (battery.isCharging) " +" else "",
                    R.string.fact_memory to "${gb(memory.totalMem - memory.availMem)} / ${gb(memory.totalMem)} GB",
                    R.string.fact_free to "${gb(app.linux.freeMb() shl 20)} GB",
                    R.string.fact_tasks to "${app.linux.processes()} / ${LinuxSystem.PROCESS_LIMIT}",
                )
            }
            delay(30_000)
        }
    }
    Frame(modifier) {
        Column(Modifier.padding(14.dp), Arrangement.spacedBy(7.dp)) {
            Label("infina", Palette.accent, 16, bold = true)
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (c in listOf(Palette.danger, Palette.good, Palette.warning, Palette.accent, Palette.dim)) Box(Modifier.size(16.dp, 8.dp).background(c))
            }
            for ((name, value) in facts + (R.string.fact_theme to Palette.theme.name)) Row {
                Label(stringResource(name), Palette.accent, 12, Modifier.width(58.dp)); Label(value, Palette.text, 12)
            }
        }
    }
}

/** A real terminal in a frame. Tap to type in it here, or open it full screen. */
@Composable
internal fun LiveTerminal(activity: HomeActivity, tab: Tab, modifier: Modifier) {
    val app = activity.app
    val client = remember { TerminalInput(app.ui, app.sessions) }
    Frame(modifier, strong = app.sessions.current === tab) {
        Column {
            Row(Modifier.fillMaxWidth().height(44.dp).padding(start = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Label(tab.title ?: tab.label, Palette.accent, 13, Modifier.weight(1f), bold = true)
                val small = stringResource(R.string.text_smaller); val big = stringResource(R.string.text_bigger)
                Box(Modifier.size(44.dp).clip(ButtonShape).clickable(role = Role.Button) { app.ui.changeFont(app.ui.fontSize - 1) }.semantics { contentDescription = small }, Alignment.Center) { Label("A", Palette.dim, 12) }
                Box(Modifier.size(44.dp).clip(ButtonShape).clickable(role = Role.Button) { app.ui.changeFont(app.ui.fontSize + 1) }.semantics { contentDescription = big }, Alignment.Center) { Label("A", Palette.dim, 19) }
                GlyphButton(Icon.Expand, stringResource(R.string.full_screen), Palette.dim) { app.sessions.select(tab); activity.inTerminal() }
            }
            TerminalPane(app, tab, client, (app.ui.fontSize - 2).coerceAtLeast(8), Modifier.weight(1f).fillMaxWidth().padding(start = 8.dp, end = 8.dp, bottom = 6.dp)) { app.homeInput = client }
        }
    }
}

/** The Android terminal view for a tab, kept up to date while it is on screen. */
@Composable
internal fun TerminalPane(app: InfinaApp, tab: Tab, client: TerminalInput, sizeSp: Int, modifier: Modifier, onReady: (TerminalView) -> Unit) {
    val px = with(LocalDensity.current) { sizeSp.sp.roundToPx() }
    val face = app.fonts.current
    val shown = remember { arrayOf<Any?>(face) }
    var redraw by remember { mutableStateOf<((TerminalSession) -> Unit)?>(null) }
    AndroidView(
        modifier = modifier,
        factory = { c ->
            TerminalView(c, null).apply {
                setTerminalViewClient(client)
                setTextSize(px); tag = px
                setTypeface(face)
                isFocusable = true
                isFocusableInTouchMode = true
                defaultFocusHighlightEnabled = false
                client.view = this
                val listener = { s: TerminalSession -> if (s === mTermSession) onScreenUpdated() }
                redraw = listener
                app.sessions.watch(listener)
                onReady(this)
            }
        },
        update = { v ->
            if (v.isSelectingText && v.mTermSession !== tab.session) v.stopTextSelectionMode()
            if (v.tag != px) { v.setTextSize(px); v.tag = px }
            if (shown[0] !== face) { v.setTypeface(face); shown[0] = face }
            if (v.attachSession(tab.session)) { client.tab = tab; v.onScreenUpdated() }
            client.tab = tab
        },
        onRelease = { redraw?.let(app.sessions::unwatch); client.view = null },
    )
}

/** Every agent, what it is doing, and what is running. */
@Composable
internal fun DeckPage(activity: HomeActivity) {
    val app = activity.app
    var agents by remember { mutableStateOf<List<Agent>?>(null) }
    var tools by remember { mutableStateOf<Map<String, Tool>>(emptyMap()) }
    val running = app.running
    var earlier by remember { mutableStateOf<List<Conversation>>(emptyList()) }
    var unfolded by rememberSaveable { mutableStateOf<String?>(null) }
    var turn by remember { mutableIntStateOf(0) }
    var sure by remember { mutableStateOf<String?>(null) }
    /** Stopping asks for a second tap. Then everything here is read again. */
    val stop = { key: String, command: Array<String> ->
        if (sure != key) sure = key
        else {
            sure = null
            app.runHidden(*command) { app.refreshRunning(); turn++ }
        }
    }
    LaunchedEffect(activity.visits, app.sessions.tabs.size, turn) {
        while (true) {
            if (app.runtime.isInstalled) withContext(Dispatchers.IO) {
                val a = parseAgents(app.linux.run("infina", "agent", "list", "--tsv").orEmpty())
                if (tools.isEmpty()) tools = parseTools(app.linux.run("infina", "tools", "--tsv").orEmpty()).associateBy { it.id }
                agents = a
            } else agents = emptyList()
            delay(15_000)
        }
    }
    // Read once per visit: it looks into many files.
    LaunchedEffect(activity.visits, turn) {
        if (app.runtime.isInstalled) earlier = withContext(Dispatchers.IO) { parseConversations(app.linux.run("infina", "agent", "conversations", "--tsv").orEmpty()) }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
        val list = agents
        val working = running.sumOf { (_, p) -> p.count { it in AGENT_IDS } }
        Frame(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), Arrangement.spacedBy(4.dp)) {
                Label(stringResource(R.string.agent_deck), Palette.text, 24, bold = true)
                Label(if (list == null) stringResource(R.string.loading) else if (working == 0) stringResource(R.string.no_agents_working) else pluralStringResource(R.plurals.agents_working, working, working), if (working > 0) Palette.good else Palette.dim, 13)
            }
        }
        if (running.isNotEmpty()) Frame(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
                Label(stringResource(R.string.project_running), Palette.dim, 13)
                for ((project, programs) in running) Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(ButtonShape).clickable(role = Role.Button) { activity.inTerminal { it.app.sessions.openProject(project) } },
                    Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                ) {
                    Glyph(Icon.Folder, Palette.good)
                    Column(Modifier.weight(1f)) { Label(project, Palette.text, 15); Label(programs.joinToString(" + ").ifEmpty { stringResource(R.string.ready) }, Palette.dim, 12) }
                    TextButton(stringResource(if (sure == project) R.string.stop_sure else R.string.stop), Palette.danger) { stop(project, arrayOf("infina", "stop", project)) }
                }
            }
        }
        if (earlier.isNotEmpty()) Frame(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), Arrangement.spacedBy(10.dp)) {
                Label(stringResource(R.string.earlier), Palette.dim, 13)
                for ((project, all) in earlier.groupBy { it.project }) {
                    val open = unfolded == project
                    val action = stringResource(if (open) R.string.conversations_hide else R.string.conversations_show)
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(ButtonShape).clickable(onClickLabel = action, role = Role.Button) { unfolded = if (open) null else project },
                        Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
                    ) {
                        Glyph(Icon.Folder, if (open) Palette.accent else Palette.dim)
                        Column(Modifier.weight(1f)) {
                            Label(project, Palette.text, 15)
                            Label(pluralStringResource(R.plurals.conversations, all.size, all.size) + " · " + ago(all[0].time), Palette.dim, 12)
                        }
                        Label(if (open) "▴" else "▾", Palette.accent, 16, Modifier.padding(horizontal = 12.dp))
                    }
                    if (open) for (c in all.take(12)) Column(
                        Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(ButtonShape)
                            .clickable(onClickLabel = stringResource(R.string.resume), role = Role.Button) { activity.inTerminal { it.app.sessions.openAgent(c.project, "--agent", c.agent, "--resume", c.id) } }
                            .padding(start = 36.dp, top = 6.dp, bottom = 6.dp, end = 8.dp),
                        Arrangement.spacedBy(2.dp),
                    ) {
                        Note(c.title.ifEmpty { stringResource(R.string.no_title) }, Palette.text, 14, lines = 2)
                        Label((tools[c.agent]?.name ?: c.agent) + " · " + ago(c.time), Palette.dim, 12)
                    }
                }
            }
        }
        Frame(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(16.dp), Arrangement.spacedBy(12.dp)) {
                val installed = list.orEmpty().filter { it.installed }
                if (list != null && installed.isEmpty()) Note(stringResource(R.string.agents_none), Palette.text)
                for (a in installed) {
                    val where = running.firstOrNull { a.id in it.second }?.first
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Label(tools[a.id]?.name ?: a.id, Palette.text, 16, bold = true)
                            Label(if (where != null) stringResource(R.string.working_in, where) else stringResource(R.string.ready), if (where != null) Palette.good else Palette.dim, 12)
                        }
                        if (where != null) TextButton(stringResource(if (sure == a.id) R.string.stop_sure else R.string.stop), Palette.danger) { stop(a.id, arrayOf("infina", "agent", "stop", a.id, where)) }
                        TextButton(stringResource(if (where != null) R.string.open else R.string.start)) {
                            if (where != null) activity.inTerminal { it.app.sessions.openAgent(where, "--agent", a.id) } else app.ui.starting = AgentStart(a.id)
                        }
                    }
                }
                TextButton(stringResource(R.string.manage_agents)) { activity.inTerminal { it.app.ui.panel = Panel.Agents } }
            }
        }
    }
}

private fun ago(seconds: Long) = DateUtils.getRelativeTimeSpanString(seconds * 1000, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS, DateUtils.FORMAT_ABBREV_RELATIVE).toString()
