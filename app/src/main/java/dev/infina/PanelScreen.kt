package dev.infina

import android.os.Build
import android.view.WindowInsets
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal class Confirm(val title: String, val detail: String, val note: String, val button: String, val danger: Boolean, val action: () -> Unit)

@Composable
fun PanelScreen(activity: MainActivity, app: InfinaApp, panel: Panel) {
    var confirm by remember(panel) { mutableStateOf<Confirm?>(null) }
    val view = LocalView.current
    // The terminal's keyboard would cover half the panel, and nothing here takes typing.
    LaunchedEffect(panel) { if (panel != Panel.Menu) view.windowInsetsController?.hide(WindowInsets.Type.ime()) }
    BackHandler { app.ui.panel = if (panel.isSub) Panel.System else null }
    val sub = panel.isSub
    Column(Modifier.fillMaxSize().background(Palette.background)) {
        Row(Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            GlyphButton(Icon.Back, stringResource(R.string.back)) { app.ui.panel = if (sub) Panel.System else null }
            Label(stringResource(panel.title), Palette.text, 20, Modifier.padding(start = 4.dp).semantics { heading() }, bold = true)
        }
        val c = confirm
        Box(Modifier.weight(1f).fillMaxWidth()) {
            // The screen stays alive under the question. Replacing it would lose its place and cancel
            // the work the question is about.
            Box(Modifier.fillMaxSize().then(if (c == null) Modifier else Modifier.clearAndSetSemantics {})) {
                when (panel) {
                    Panel.Projects -> ProjectsView(activity, app)
                    Panel.Agents -> AgentsView(activity, app)
                    Panel.Files -> FilesView(activity, app) { confirm = it }
                    Panel.Look -> LookView(app)
                    Panel.Menu -> MenuView(activity)
                    Panel.Keys -> KeysView()
                    Panel.Clips -> ClipView(activity)
                    Panel.Reminders -> RemindView(activity)
                    Panel.Clean -> CleanView(activity, app) { confirm = it }
                    Panel.Tools -> ToolsView(activity, app) { confirm = it }
                    Panel.System -> SystemView(activity, app) { confirm = it }
                }
            }
            if (c != null) {
                BackHandler { confirm = null }
                ConfirmView(c) { confirm = null }
            }
        }
        NavBar(panel) { app.ui.panel = it }
    }
}

private val Panel.isSub get() = this in setOf(Panel.Clean, Panel.Look, Panel.Keys, Panel.Clips, Panel.Reminders)
internal val Panel.icon get() = when (this) {
    Panel.Projects -> Icon.Projects
    Panel.Agents -> Icon.Agents
    Panel.Files -> Icon.Files
    Panel.Tools -> Icon.Tools
    Panel.System, Panel.Menu -> Icon.System
    Panel.Clean -> Icon.Refresh
    Panel.Look -> Icon.Look
    Panel.Keys -> Icon.Keys
    Panel.Clips -> Icon.Clip
    Panel.Reminders -> Icon.Bell
}
internal val Panel.title get() = when (this) {
    Panel.Projects -> R.string.projects
    Panel.Agents -> R.string.agents
    Panel.Files -> R.string.files
    Panel.Tools -> R.string.tools
    Panel.System -> R.string.system
    Panel.Clean -> R.string.clean_up
    Panel.Look -> R.string.look
    Panel.Menu -> R.string.menu
    Panel.Keys -> R.string.shortcuts
    Panel.Clips -> R.string.clipboard
    Panel.Reminders -> R.string.reminders
}

/** At the bottom, within reach of a thumb. */
@Composable
private fun NavBar(panel: Panel, onGo: (Panel) -> Unit) {
    val shown = if (panel.isSub) Panel.System else panel
    Row(Modifier.fillMaxWidth().background(Palette.bar).padding(horizontal = 4.dp, vertical = 6.dp)) {
        for ((p, icon) in listOf(Panel.Projects to Icon.Projects, Panel.Agents to Icon.Agents, Panel.Files to Icon.Files, Panel.Tools to Icon.Tools, Panel.System to Icon.System)) {
            val on = p == shown
            Column(
                Modifier.weight(1f).heightIn(min = 52.dp).clip(ButtonShape).selectable(on, role = Role.Tab) { onGo(p) }.padding(vertical = 4.dp),
                Arrangement.spacedBy(3.dp, Alignment.CenterVertically), Alignment.CenterHorizontally,
            ) {
                Box(Modifier.clip(CircleShape).background(if (on) Palette.key else Color.Transparent).padding(horizontal = 16.dp, vertical = 4.dp)) { Glyph(icon, if (on) Palette.accent else Palette.dim) }
                Label(stringResource(p.title), if (on) Palette.text else Palette.dim, 11, bold = on)
            }
        }
    }
}

@Composable
private fun ConfirmView(c: Confirm, onCancel: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Palette.background).pointerInput(Unit) { detectTapGestures {} } // no taps through to the screen below
            .verticalScroll(rememberScrollState()).padding(20.dp),
        Arrangement.spacedBy(16.dp),
    ) {
        Label(c.title, Palette.text, 20, lines = 3, bold = true)
        Note(c.detail, Palette.text, lines = 20)
        if (c.note.isNotEmpty()) Note(c.note, Palette.warning, lines = 8)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(stringResource(R.string.cancel), Palette.text, onCancel)
            if (c.danger) TextButton(c.button, Palette.danger) { onCancel(); c.action() } else MainButton(c.button) { onCancel(); c.action() }
        }
    }
}

@Composable
private fun ToolsView(activity: MainActivity, app: InfinaApp, ask: (Confirm) -> Unit) {
    var tools by remember { mutableStateOf<List<Tool>?>(null) }
    var free by remember { mutableLongStateOf(0L) }
    LaunchedEffect(Unit) {
        withContext(Dispatchers.IO) { app.linux.freeMb() to parseTools(app.linux.run("infina", "tools", "--tsv").orEmpty()) }
            .let { free = it.first; tools = it.second }
    }
    val list = tools ?: return Box(Modifier.padding(20.dp)) { Label(stringResource(R.string.loading), Palette.dim) }
    if (list.isEmpty()) return Box(Modifier.padding(20.dp)) { Note(stringResource(R.string.linux_not_answering), Palette.warning, lines = 4) }
    var opened by remember { mutableStateOf<String?>(null) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(list, key = { it.id }) { t ->
            val install = stringResource(if (t.installed) R.string.update else R.string.install)
            val remove = stringResource(R.string.remove)
            val askInstall = Confirm(
                if (t.installed) "$install ${t.name}?" else stringResource(R.string.install_title, t.name),
                stringResource(R.string.install_detail, t.sizeMb, t.source, free), t.note, install, false,
            ) { activity.runInTab(t.id, "install", "--yes", t.id) }
            val askRemove = Confirm(stringResource(R.string.remove_title, t.name), stringResource(R.string.remove_detail), "", remove, true) {
                activity.runInTab(t.id, "remove", t.id)
            }
            Column(
                Modifier.fillMaxWidth().clip(CardShape).background(Palette.bar)
                    .clickable(enabled = t.installed, role = Role.Button) { opened = if (opened == t.id) null else t.id }.padding(16.dp),
                Arrangement.spacedBy(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                        Label(t.name, Palette.text, 16, bold = true)
                        Note(t.about, Palette.dim, 13, lines = 2)
                        Label(if (t.installed) t.version.ifEmpty { stringResource(R.string.installed) } else stringResource(R.string.size_mb, t.sizeMb), if (t.installed) Palette.good else Palette.dim, 12)
                    }
                    Spacer(Modifier.width(10.dp))
                    if (t.installed) Glyph(Icon.Check, Palette.good) else TextButton(install) { ask(askInstall) }
                }
                if (opened == t.id) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(install) { ask(askInstall) }
                    TextButton(remove, Palette.danger) { ask(askRemove) }
                }
            }
        }
    }
}

@Composable
private fun SystemView(activity: MainActivity, app: InfinaApp, ask: (Confirm) -> Unit) {
    val wait = stringResource(R.string.loading)
    var storage by remember { mutableStateOf<Storage?>(null) }
    var debian by remember { mutableStateOf(wait) }
    val broken = stringResource(R.string.linux_not_answering)
    var processes by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { debian = withContext(Dispatchers.IO) { app.linux.run("cat", "/etc/debian_version", seconds = 10)?.trim() } ?: broken }
    LaunchedEffect(Unit) { storage = withContext(Dispatchers.IO) { app.linux.storage() } }
    LaunchedEffect(Unit) { while (true) { processes = withContext(Dispatchers.IO) { app.linux.processes() }; delay(3000) } }
    val reset = Confirm(stringResource(R.string.reset_title), stringResource(R.string.reset_detail), "", stringResource(R.string.reset_confirm), true, activity::resetLinux)
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp)) {
        Card {
            Fact(R.string.status_debian, debian)
            Fact(R.string.status_cpu, Build.SUPPORTED_ABIS.first())
            Fact(R.string.status_storage, storage?.let { stringResource(R.string.size_mb, it.usedMb) } ?: wait)
            Fact(R.string.status_free, storage?.let { stringResource(R.string.size_mb, it.freeMb) } ?: wait)
            Fact(R.string.status_processes, stringResource(R.string.of_limit, processes, LinuxSystem.PROCESS_LIMIT))
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MainButton(stringResource(R.string.update_all)) { activity.runInTab("update", "update") }
            for (p in listOf(Panel.Look, Panel.Reminders, Panel.Keys, Panel.Clips)) TextButton(stringResource(p.title)) { app.ui.panel = p }
            if (Build.VERSION.SDK_INT >= 33) TextButton(stringResource(R.string.language)) { activity.chooseLanguage() }
            TextButton(stringResource(R.string.clean_up)) { app.ui.panel = Panel.Clean }
            TextButton(stringResource(R.string.health_check)) { activity.runInTab("doctor", "doctor") }
            TextButton(stringResource(R.string.repair)) { activity.runInTab("repair", "doctor", "--fix") }
        }
        Card {
            TextButton(stringResource(if (activity.isHome) R.string.home_on else R.string.home_off)) { activity.toggleHome() }
            Note(stringResource(R.string.home_detail), Palette.dim, 13)
            TextButton(stringResource(if (app.reacher.agentsReady) R.string.reach_on else R.string.reach_off)) { activity.toggleReach() }
            Note(stringResource(R.string.reach_note), Palette.dim, 13)
            TextButton(stringResource(if (app.contacts.enabled) R.string.contacts_on else R.string.contacts_off)) { activity.toggleContacts() }
            Note(stringResource(R.string.contacts_note), Palette.dim, 13)
            TextButton(stringResource(if (app.alerts.enabled) R.string.alerts_on else R.string.alerts_off)) { activity.toggleAlerts() }
            Note(stringResource(R.string.alerts_detail), Palette.dim, 13)
        }
        Card {
            Note(stringResource(R.string.boundary), Palette.dim, 13)
            TextButton(stringResource(R.string.reset), Palette.danger) { ask(reset) }
        }
    }
}

@Composable
private fun Fact(name: Int, value: String) = Row(Modifier.fillMaxWidth()) {
    Label(stringResource(name), Palette.dim, modifier = Modifier.width(140.dp))
    Note(value, Palette.text, lines = 3)
}
