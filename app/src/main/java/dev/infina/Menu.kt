package dev.infina

import android.content.Context
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import android.text.format.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Every action in Infina, for the menu and for the bar on the home screen. */
@Composable
internal fun rememberMenu(app: InfinaApp, context: Context, inTerminal: ((MainActivity) -> Unit) -> Unit): List<MenuItem> {
    val themes by produceState(emptyList<Theme>(), Palette.theme.id) { value = withContext(Dispatchers.IO) { app.themes.list() } }
    return remember(themes, app.fonts.name, app.wallpaper.choice, app.pet.enabled) {
        fun s(id: Int, vararg a: Any) = context.getString(id, *a)
        buildList {
            fun go(title: Int, icon: Icon, run: (MainActivity) -> Unit) = add(MenuItem(s(title), icon) { inTerminal(run) })
            go(R.string.new_terminal, Icon.Terminal) { it.run(Action.NewTab) }
            go(R.string.default_agent_start, Icon.Agents) { it.startAgent() }
            go(R.string.pull_down, Icon.Agents) { it.toggleQuake(true) }
            for (p in Panel.entries.filter { it != Panel.Menu }) go(p.title, p.icon) { it.app.ui.panel = p }
            go(R.string.update_all, Icon.Refresh) { it.runInTab("update", "update") }
            go(R.string.health_check, Icon.System) { it.runInTab("doctor", "doctor") }
            go(R.string.repair, Icon.System) { it.runInTab("repair", "doctor", "--fix") }
            for (t in themes) add(MenuItem(s(R.string.theme_named, t.name), Icon.Look) { app.themes.set(t.id) })
            for (f in app.fonts.list()) add(MenuItem(s(R.string.font_named, f), Icon.Look) { app.fonts.set(f) })
            for ((w, name) in WALLPAPERS) add(MenuItem(s(R.string.wallpaper_named, s(name)), Icon.Look) { app.wallpaper.set(w) })
            add(MenuItem(s(R.string.text_bigger), Icon.Plus) { app.ui.changeFont(app.ui.fontSize + 1) })
            add(MenuItem(s(R.string.text_smaller), Icon.Look) { app.ui.changeFont(app.ui.fontSize - 1) })
            add(MenuItem(s(if (app.pet.enabled) R.string.pet_hide else R.string.pet_show), Icon.Look) { app.pet.enable(!app.pet.enabled) })
        }
    }
}

val WALLPAPERS = linkedMapOf("launch" to R.string.wall_launch, "jungle" to R.string.wall_jungle, "theme" to R.string.wall_theme, "system" to R.string.wall_system, "plain" to R.string.wall_plain)

@Composable
internal fun SearchField(text: String, hint: String, focus: FocusRequester? = null, onGo: () -> Unit = {}, onChange: (String) -> Unit) = BasicTextField(
    text, onChange,
    Modifier.fillMaxWidth().then(if (focus != null) Modifier.focusRequester(focus) else Modifier).clip(CardShape).background(Palette.bar).padding(horizontal = 16.dp, vertical = 15.dp).semantics { contentDescription = hint },
    textStyle = TextStyle(Palette.text, 16.sp, fontFamily = Mono), singleLine = true, cursorBrush = SolidColor(Palette.accent),
    keyboardOptions = KeyboardOptions(autoCorrectEnabled = false, imeAction = ImeAction.Go), keyboardActions = KeyboardActions(onGo = { onGo() }),
    decorationBox = { field ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(Icon.Search, Palette.dim, 20.dp); Box(Modifier.weight(1f)) { if (text.isEmpty()) Label(hint, Palette.dim, 15); field() }
        }
    },
)

@Composable
internal fun MenuView(activity: MainActivity) {
    val app = activity.app
    var query by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    val menu = rememberMenu(app, activity) { it(activity) }
    val found = remember(query, menu) { search(menu, query) { it.title } }
    LaunchedEffect(Unit) { focus.requestFocus() }
    fun pick(m: MenuItem) { app.ui.panel = null; m.run() }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), Arrangement.spacedBy(10.dp)) {
        SearchField(query, stringResource(R.string.menu_hint), focus, { found.firstOrNull()?.let(::pick) }) { query = it }
        LazyColumn { items(found, key = { it.title }) { m -> Line(m.icon, m.title, Palette.text) { pick(m) } } }
    }
}

/** Every key, from resources laid out as "keys|what they do", with "#" starting a heading. */
@Composable
internal fun KeysView() {
    var query by remember { mutableStateOf("") }
    val rows = stringArrayResource(R.array.keys).toList()
    val found = if (query.isBlank()) rows else rows.filter { !it.startsWith("#") && it.contains(query.trim(), ignoreCase = true) }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp), Arrangement.spacedBy(10.dp)) {
        SearchField(query, stringResource(R.string.keys_hint)) { query = it }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            items(found) { r ->
                if (r.startsWith("#")) Heading(r.drop(1))
                else Row(Modifier.fillMaxWidth().padding(vertical = 8.dp, horizontal = 4.dp), Arrangement.spacedBy(12.dp)) {
                    Label(r.substringBefore('|'), Palette.accent, 13, Modifier.width(150.dp), lines = 2); Note(r.substringAfter('|'), Palette.text, 14)
                }
            }
        }
    }
}

@Composable
internal fun ClipView(activity: MainActivity) {
    val clips = activity.app.clips.items
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { Note(stringResource(if (clips.isEmpty()) R.string.clip_empty else R.string.clip_note), Palette.dim, 13) }
        items(clips) { text ->
            Column(Modifier.fillMaxWidth().clip(CardShape).background(Palette.bar).clickable(role = Role.Button) {
                activity.app.sessions.copy(text); activity.app.ui.panel = null; activity.run(Action.Paste)
            }.padding(16.dp)) { Label(text, Palette.text, 14, lines = 4) }
        }
        if (clips.isNotEmpty()) item { TextButton(stringResource(R.string.clear), Palette.danger) { clips.clear() } }
    }
}

@Composable
internal fun RemindView(activity: MainActivity) {
    val reminders = activity.app.reminders
    val context = LocalContext.current
    var text by remember { mutableStateOf("") }
    var wrong by remember { mutableStateOf(false) }
    val add = {
        val full = if (text.trim().startsWith("remind", true)) text else "remind me $text"
        val r = parseReminder(full, System.currentTimeMillis())
        if (r == null) wrong = true else { reminders.add(r); text = ""; wrong = false; activity.askForAlerts() }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { SearchField(text, stringResource(R.string.remind_hint), null, add) { text = it; wrong = false } }
        item { MainButton(stringResource(R.string.remind_add), add) }
        item { Note(stringResource(if (wrong) R.string.remind_wrong else R.string.remind_note), if (wrong) Palette.warning else Palette.dim, 13) }
        items(reminders.list.sortedBy { it.at }) { r ->
            Card { Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Label(r.text, Palette.text, 16, lines = 3)
                    Label(DateUtils.formatDateTime(context, r.at, DateUtils.FORMAT_SHOW_TIME or DateUtils.FORMAT_SHOW_WEEKDAY or DateUtils.FORMAT_ABBREV_ALL), Palette.accent, 13)
                }
                GlyphButton(Icon.Close, stringResource(R.string.delete), Palette.dim) { reminders.remove(r) }
            } }
        }
    }
}
