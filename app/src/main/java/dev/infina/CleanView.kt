package dev.infina

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Safe items start ticked, "you decide" items do not, and kept items cannot be ticked at all. */
@Composable
internal fun CleanView(activity: MainActivity, app: InfinaApp, ask: (Confirm) -> Unit) {
    var items by remember { mutableStateOf<List<CleanItem>?>(null) }
    var ticked by remember { mutableStateOf(emptySet<String>()) }
    var failed by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        val out = withContext(Dispatchers.IO) { app.linux.run("infina", "clean", "--tsv", seconds = 90) }
        failed = out == null
        val found = parseClean(out.orEmpty())
        ticked = found.filter { it.kind == "safe" }.map { it.id }.toSet()
        items = found
    }
    val list = items ?: return Box(Modifier.padding(20.dp)) { Label(stringResource(R.string.loading), Palette.dim) }
    if (list.isEmpty()) return Box(Modifier.padding(20.dp)) { Note(stringResource(if (failed) R.string.linux_not_answering else R.string.clean_none), Palette.text, lines = 3) }
    val chosen = list.filter { it.id in ticked }
    val size = stringResource(R.string.size_mb, (chosen.sumOf { it.kb } / 1024).toInt())
    val confirm = Confirm(
        stringResource(R.string.clean_title, chosen.size), chosen.joinToString("\n") { it.title }, "", stringResource(R.string.remove), true,
    ) { activity.runInTab("clean", "clean", *chosen.map { it.id }.toTypedArray()) }
    Column(Modifier.fillMaxSize()) {
        LazyColumn(Modifier.weight(1f)) {
            items(list, key = { it.id }) { i ->
                val fixed = i.kind == "keep"
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(i.id in ticked, enabled = !fixed, role = Role.Checkbox) {
                        ticked = if (it) ticked + i.id else ticked - i.id
                    }.padding(horizontal = 16.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier.size(24.dp).clip(RoundedCornerShape(7.dp)).background(if (i.id in ticked) Palette.accent else if (fixed) Palette.background else Palette.key),
                        Alignment.Center,
                    ) { if (i.id in ticked) Glyph(Icon.Check, Palette.onAccent, 18.dp) }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Label(i.title, if (fixed) Palette.dim else Palette.text, 15, lines = 2)
                        val kind = stringResource(when (i.kind) { "safe" -> R.string.kind_safe; "ask" -> R.string.kind_ask; else -> R.string.kind_keep })
                        Note("$kind. ${i.why}", if (i.kind == "ask") Palette.warning else Palette.dim, 12, lines = 3)
                    }
                    Label(stringResource(R.string.size_mb, (i.kb / 1024).toInt()), Palette.dim, 13)
                }
            }
        }
        if (chosen.isNotEmpty()) Box(Modifier.padding(16.dp)) { TextButton(stringResource(R.string.clean_remove, size), Palette.danger) { ask(confirm) } }
    }
}
