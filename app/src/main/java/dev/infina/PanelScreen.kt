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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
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
    LaunchedEffect(panel) { view.windowInsetsController?.hide(WindowInsets.Type.ime()) }
    BackHandler { app.ui.panel = null }
    Column(Modifier.fillMaxSize().background(Palette.background)) {
        Row(Modifier.fillMaxWidth().height(48.dp).background(Palette.bar), verticalAlignment = Alignment.CenterVertically) {
            val back = stringResource(R.string.back)
            Box(Modifier.size(48.dp).clickable(role = Role.Button) { app.ui.panel = null }.semantics { contentDescription = back }, Alignment.Center) {
                Label("←", Palette.accent, 20)
            }
            val shown = if (panel == Panel.Clean) Panel.System else panel
            Row(Modifier.horizontalScroll(rememberScrollState())) {
                for ((p, name) in listOf(Panel.Projects to R.string.projects, Panel.Agents to R.string.agents, Panel.Files to R.string.files, Panel.Tools to R.string.tools, Panel.System to R.string.system)) {
                    Box(
                        Modifier.fillMaxHeight().background(if (p == shown) Palette.background else Palette.bar)
                            .selectable(p == shown, role = Role.Tab) { app.ui.panel = p }.padding(horizontal = 12.dp),
                        Alignment.Center,
                    ) { Label(stringResource(name), if (p == shown) Palette.text else Palette.dim, 15) }
                }
            }
        }
        val c = confirm
        Box(Modifier.fillMaxSize()) {
            // The screen stays alive under the question. Replacing it would lose its place and cancel
            // the work the question is about.
            Box(Modifier.fillMaxSize().then(if (c == null) Modifier else Modifier.clearAndSetSemantics {})) {
                when (panel) {
                    Panel.Projects -> ProjectsView(activity, app)
                    Panel.Agents -> AgentsView(activity, app)
                    Panel.Files -> FilesView(activity, app) { confirm = it }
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
    }
}

@Composable
private fun ConfirmView(c: Confirm, onCancel: () -> Unit) {
    Column(
        Modifier.fillMaxSize().background(Palette.background).pointerInput(Unit) { detectTapGestures {} } // no taps through to the screen below
            .verticalScroll(rememberScrollState()).padding(20.dp),
        Arrangement.spacedBy(16.dp),
    ) {
        Label(c.title, Palette.text, 18, lines = 3)
        Label(c.detail, Palette.text, lines = 20)
        if (c.note.isNotEmpty()) Label(c.note, Palette.warning, lines = 8)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            TextButton(stringResource(R.string.cancel), Palette.text, onCancel)
            TextButton(c.button, if (c.danger) Palette.danger else Palette.accent) { onCancel(); c.action() }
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
    if (list.isEmpty()) return Box(Modifier.padding(20.dp)) { Label(stringResource(R.string.linux_not_answering), Palette.warning, lines = 4) }
    LazyColumn(Modifier.fillMaxSize()) {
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
            Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label(t.name, if (t.installed) Palette.good else Palette.text, 15)
                    Label(if (t.installed) t.version.ifEmpty { t.about } else "${stringResource(R.string.size_mb, t.sizeMb)}  ${t.about}", Palette.dim, 12, lines = 2)
                }
                Spacer(Modifier.width(8.dp))
                TextButton(install) { ask(askInstall) }
                if (t.installed) { Spacer(Modifier.width(6.dp)); TextButton(remove, Palette.dim) { ask(askRemove) } }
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
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(10.dp)) {
        Fact(R.string.status_debian, debian)
        Fact(R.string.status_cpu, Build.SUPPORTED_ABIS.first())
        Fact(R.string.status_storage, storage?.let { stringResource(R.string.size_mb, it.usedMb) } ?: wait)
        Fact(R.string.status_free, storage?.let { stringResource(R.string.size_mb, it.freeMb) } ?: wait)
        Fact(R.string.status_processes, stringResource(R.string.of_limit, processes, LinuxSystem.PROCESS_LIMIT))
        Row(Modifier.padding(top = 6.dp), Arrangement.spacedBy(12.dp)) {
            val check = stringResource(R.string.health_check)
            TextButton(check) { activity.runInTab("doctor", "doctor") }
            TextButton(stringResource(R.string.repair)) { activity.runInTab("repair", "doctor", "--fix") }
        }
        TextButton(stringResource(R.string.clean_up)) { app.ui.panel = Panel.Clean }
        TextButton(stringResource(if (app.alerts.enabled) R.string.alerts_on else R.string.alerts_off)) { activity.toggleAlerts() }
        Label(stringResource(R.string.alerts_detail), Palette.dim, 12, lines = 4)
        TextButton(stringResource(if (activity.isHome) R.string.home_on else R.string.home_off)) { activity.toggleHome() }
        Label(stringResource(R.string.home_detail), Palette.dim, 12, lines = 6)
        val reset = Confirm(
            stringResource(R.string.reset_title), stringResource(R.string.reset_detail), "", stringResource(R.string.reset_confirm), true, activity::resetLinux,
        )
        TextButton(stringResource(R.string.reset), Palette.danger) { ask(reset) }
        Label(stringResource(R.string.boundary), Palette.dim, 12, lines = 20)
    }
}

@Composable
private fun Fact(name: Int, value: String) = Row(Modifier.fillMaxWidth()) {
    Label(stringResource(name), Palette.dim, modifier = Modifier.width(140.dp))
    Label(value, Palette.text, lines = 3)
}
