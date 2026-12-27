package dev.infina

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import java.io.File

/** An agent about to start, waiting for a folder. [agent] null is the default one, [prompt] its first task if there is one. */
class AgentStart(val agent: String?, val prompt: String? = null)

private val SMALL = ("a an the and or to of in on at for with from my me i we you it is are be do does can could please make build create write add fix help want need would like new some this that how what why " +
    "let us lets start using use into about so just").split(" ").toSet()
private val FIRST = "amber brisk calm clever cosmic crisp early gentle golden green happy lively lunar mango mellow neat quick quiet silver sunny swift tidy violet warm".split(" ")
private val SECOND = "beacon canyon comet feather forest garden harbor island lagoon lantern maple meadow orbit parrot pebble perch prairie river rocket sail spark studio summit workshop".split(" ")

/** A folder name for a task: its main words, or two pleasant ones. Never one that is [taken]. */
fun suggestFolder(prompt: String?, taken: Set<String>, pick: (List<String>) -> String = { it.random() }): String {
    val words = prompt.orEmpty().lowercase().split(Regex("[^a-z0-9]+")).filter { it.length > 1 && it !in SMALL }.distinct().take(3)
    val base = if (words.isNotEmpty()) words.joinToString("-").take(32).trim('-') else pick(FIRST) + "-" + pick(SECOND)
    return if (base !in taken) base else generateSequence(2) { it + 1 }.map { "$base-$it" }.first { it !in taken }
}

/** What was typed as a folder name the rest of Infina accepts, or empty. */
fun folderName(typed: String) = typed.trim().replace(Regex("\\s+"), "-").filter { it in 'a'..'z' || it in 'A'..'Z' || it in '0'..'9' || it in "._-" }.trimStart('.', '-').take(60)

internal fun agentOptions(s: AgentStart) = (listOfNotNull(s.agent).flatMap { listOf("--agent", it) } + listOfNotNull(s.prompt).flatMap { listOf("--prompt", it) }).toTypedArray()

/** Asks where a new agent should work. Suggests a new folder, which can be changed, and offers the existing ones. */
@Composable
internal fun StartDialog(app: InfinaApp, start: (AgentStart, String) -> Unit) {
    val s = app.ui.starting ?: return
    val existing = remember(s) { app.projectFolders().let { all -> all.filter { it == app.ui.lastProject } + all.filter { it != app.ui.lastProject } } }
    var text by remember(s) { mutableStateOf(suggestFolder(s.prompt, existing.toSet())) }
    val name = folderName(text)
    val go = {
        if (name.isNotEmpty()) {
            app.ui.starting = null
            File(app.filesDir, "home/projects/$name").mkdirs()
            start(s, name)
        }
    }
    Dialog({ app.ui.starting = null }) {
        Column(Modifier.fillMaxWidth().clip(CardShape).background(Palette.bar).padding(20.dp), Arrangement.spacedBy(14.dp)) {
            Note(stringResource(R.string.start_where, s.agent ?: stringResource(R.string.start_agent)), Palette.text, 18, lines = 2)
            val hint = stringResource(R.string.start_folder)
            BasicTextField(
                text, { text = it }, Modifier.fillMaxWidth().heightIn(min = 48.dp).clip(ButtonShape).background(Palette.key).padding(horizontal = 14.dp, vertical = 14.dp).semantics { contentDescription = hint },
                textStyle = TextStyle(Palette.text, 16.sp, fontFamily = Mono), singleLine = true, cursorBrush = SolidColor(Palette.accent),
                keyboardOptions = KeyboardOptions(KeyboardCapitalization.None, autoCorrectEnabled = false, keyboardType = KeyboardType.Uri, imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { go() }),
            )
            Note(if (name.isEmpty()) stringResource(R.string.start_empty) else stringResource(if (name in existing) R.string.start_existing else R.string.start_new, "~/projects/$name"), Palette.dim, 13, lines = 3)
            if (existing.isNotEmpty()) {
                Label(stringResource(R.string.start_or), Palette.dim, 13)
                FlowRow(Modifier.fillMaxWidth().heightIn(max = 170.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp), Arrangement.spacedBy(8.dp)) {
                    for (p in existing) TextButton(p, if (p == name) Palette.good else Palette.accent) { text = p }
                }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp, Alignment.End)) {
                TextButton(stringResource(R.string.cancel), Palette.dim) { app.ui.starting = null }
                MainButton(stringResource(R.string.start), go)
            }
        }
    }
}
