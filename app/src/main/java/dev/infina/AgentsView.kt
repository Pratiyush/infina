package dev.infina

import android.text.format.DateUtils
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private class AgentsData(val agents: List<Agent>, val usage: List<Usage>, val tools: Map<String, Tool>, val project: String)

@Composable
internal fun AgentsView(activity: MainActivity, app: InfinaApp) {
    var data by remember { mutableStateOf<AgentsData?>(null) }
    var pick by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(pick) {
        data = withContext(Dispatchers.IO) {
            pick?.let { app.linux.run("infina", "default", "agent", it) }
            AgentsData(
                parseAgents(app.linux.run("infina", "agent", "list", "--tsv").orEmpty()),
                parseUsage(app.linux.run("infina", "agent", "usage", "--tsv").orEmpty()),
                parseTools(app.linux.run("infina", "tools", "--tsv").orEmpty()).associateBy { it.id },
                app.linux.existingProject(app.ui.lastProject),
            )
        }
    }
    val d = data ?: return Box(Modifier.padding(20.dp)) { Label(stringResource(R.string.loading), Palette.dim) }
    if (d.agents.isEmpty()) return Box(Modifier.padding(20.dp)) { Note(stringResource(R.string.linux_not_answering), Palette.warning, lines = 4) }
    val hasTmux = d.tools["tmux"]?.installed == true
    val start = { id: String, more: Array<String> ->
        app.ui.panel = null
        app.sessions.openAgent(d.project, "--agent", id, *more)
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), Arrangement.spacedBy(12.dp)) {
        if (d.agents.none { it.installed }) Note(stringResource(R.string.agents_none), Palette.text, lines = 5)
        else Note(stringResource(R.string.agent_where, d.project), Palette.dim, 13, lines = 4)
        for (a in d.agents) {
            val tool = d.tools[a.id]
            Card {
                Label(tool?.name ?: a.id, Palette.text, 18, bold = true)
                if (a.isDefault) Label(stringResource(R.string.agent_default), Palette.accent, 13)
                tool?.note?.takeIf { it.isNotEmpty() }?.let { Note(it, Palette.warning, 12, lines = 4) }
                if (!a.installed || !hasTmux) {
                    TextButton("${stringResource(R.string.install)}, ${stringResource(R.string.size_mb, tool?.sizeMb ?: 0)}") {
                        activity.runInTab(a.id, "install", "--yes", "tmux", a.id)
                    }
                } else {
                    UsageLines(d.usage.filter { it.agent == a.id })
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MainButton(stringResource(R.string.start)) { app.running.firstOrNull { a.id in it.second }?.let { app.ui.panel = null; app.sessions.openAgent(it.first, "--agent", a.id) } ?: run { app.ui.starting = AgentStart(a.id) } }
                        TextButton(stringResource(R.string.continue_last)) { start(a.id, arrayOf("--continue")) }
                        if (!a.isDefault) TextButton(stringResource(R.string.make_default), Palette.dim) { pick = a.id }
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageLines(usage: List<Usage>) {
    if (usage.isEmpty()) return Note(stringResource(R.string.usage_none), Palette.dim, 12, lines = 3)
    val context = LocalContext.current
    val now = System.currentTimeMillis() / 1000
    for (u in usage) {
        if (u.isOver(now)) { Label(stringResource(R.string.usage_over, u.period), Palette.dim, 13, lines = 2); continue }
        val color = when { u.leftPercent <= 10 -> Palette.danger; u.leftPercent <= 30 -> Palette.warning; else -> Palette.good }
        Label(stringResource(R.string.usage_left, u.leftPercent, u.period), color, 14)
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Palette.key)) { Box(Modifier.fillMaxWidth(u.leftPercent / 100f).fillMaxHeight().clip(CircleShape).background(color)) }
        if (u.resetsAt > 0) Label(
            stringResource(R.string.usage_resets, u.period, DateUtils.formatDateTime(context, u.resetsAt * 1000, DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_WEEKDAY)),
            Palette.dim, 12,
        )
    }
    // Agents report their limits only when they answer, so say how old the numbers are.
    val read = usage.maxOf { it.readAt }
    if (read > 0) Label(stringResource(R.string.usage_read, DateUtils.getRelativeTimeSpanString(read * 1000)), Palette.dim, 12)
}
