package dev.infina

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class ProjectsData(val projects: List<Project>, val servers: List<String>, val tools: Map<String, Tool>)

@Composable
internal fun ProjectsView(activity: MainActivity, app: InfinaApp) {
    var data by remember { mutableStateOf<ProjectsData?>(null) }
    var reload by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(reload) {
        data = withContext(Dispatchers.IO) {
            ProjectsData(
                parseProjects(app.linux.run("infina", "projects", "--tsv").orEmpty()),
                app.linux.run("infina", "ssh", "list").orEmpty().lines().filter { it.isNotBlank() },
                parseTools(app.linux.run("infina", "tools", "--tsv").orEmpty()).associateBy { it.id },
            )
        }
    }
    val d = data ?: return Box(Modifier.padding(20.dp)) { Label(stringResource(R.string.loading), Palette.dim) }
    if (d.tools["tmux"]?.installed != true) {
        Column(Modifier.padding(20.dp), Arrangement.spacedBy(16.dp)) {
            Label(stringResource(R.string.needs_tmux), Palette.text, lines = 4)
            TextButton(stringResource(R.string.install)) { activity.runInTab("tmux", "install", "--yes", "tmux") }
        }
        return
    }
    val open = { name: String, agents: List<String> ->
        app.ui.panel = null
        activity.stoppedProjects -= name
        app.sessions.openProject(name, *agents.toTypedArray())
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(4.dp)) {
        NewProject { app.ui.panel = null; app.sessions.newProject(it) }
        if (d.projects.isEmpty()) Label(stringResource(R.string.no_projects), Palette.dim, lines = 4, modifier = Modifier.padding(vertical = 12.dp))
        for (p in d.projects) {
            val git = if (p.branch.isEmpty()) stringResource(R.string.no_git) else if (p.changes > 0) stringResource(R.string.changed, p.branch, p.changes) else p.branch
            val state = when {
                p.running -> stringResource(R.string.project_running) + ", "
                p.name in activity.stoppedProjects -> stringResource(R.string.project_stopped) + ", "
                else -> ""
            }
            Column(
                Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable(role = Role.Button) {
                    if (p.running) open(p.name, emptyList()) else chosen = if (chosen == p.name) null else p.name
                }.padding(vertical = 6.dp),
                Arrangement.Center,
            ) {
                Label(p.name, if (p.running) Palette.good else Palette.text, 16)
                Label(state + git, Palette.dim, 12, lines = 2)
            }
            if (p.running) TextButton(stringResource(R.string.stop), Palette.dim) {
                app.sessions.tabs.firstOrNull { it.project == p.name }?.let(app.sessions::close)
                activity.runInTab("stop", "stop", p.name)
            }
            if (chosen == p.name) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (p.resumable.isNotEmpty()) TextButton(
                    stringResource(R.string.continue_with, p.resumable.joinToString(" + ") { d.tools[it]?.name ?: it }), Palette.good,
                ) { open(p.name, listOf("--continue")) }
                TextButton(stringResource(R.string.open_plain)) { open(p.name, emptyList()) }
                for (id in listOf("claude", "codex")) d.tools[id]?.takeIf { it.installed }?.let { t ->
                    TextButton(stringResource(R.string.open_with, t.name)) { open(p.name, listOf(id)) }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Label(stringResource(R.string.servers), Palette.dim, 13)
        if (d.servers.isEmpty()) Label(stringResource(R.string.servers_hint), Palette.dim, 12, lines = 3)
        for (s in d.servers) Box(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).clickable(role = Role.Button) { activity.runInTab(s, "ssh", s) }, Alignment.CenterStart,
        ) { Label(s, Palette.text, 16) }
    }
}

@Composable
private fun NewProject(onCreate: (String) -> Unit) {
    var text by remember { mutableStateOf("") }
    val hint = stringResource(R.string.project_hint)
    val go = { if (text.isNotBlank()) onCreate(text.trim()) }
    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        BasicTextField(
            text, { text = it }, Modifier.weight(1f).heightIn(min = 48.dp).background(Palette.bar).padding(horizontal = 12.dp, vertical = 14.dp)
                .semantics { contentDescription = hint },
            textStyle = TextStyle(Palette.text, 15.sp, fontFamily = FontFamily.Monospace), singleLine = true, cursorBrush = SolidColor(Palette.accent),
            keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go),
            keyboardActions = KeyboardActions(onGo = { go() }),
            decorationBox = { field -> if (text.isEmpty()) Label(hint, Palette.dim, 15); field() },
        )
        TextButton(stringResource(R.string.create), onClick = go)
    }
}
