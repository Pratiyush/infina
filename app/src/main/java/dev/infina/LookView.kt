package dev.infina

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** One tap changes the app, the terminal, tmux and the prompt together. */
@Composable
internal fun LookView(app: InfinaApp) {
    var themes by remember { mutableStateOf<List<Theme>>(emptyList()) }
    LaunchedEffect(Unit) { themes = withContext(Dispatchers.IO) { app.themes.list() } }
    LazyVerticalGrid(
        GridCells.Adaptive(150.dp), Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Card {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (app.pet.enabled) { StillParrot(60.dp); Spacer(Modifier.width(14.dp)) }
                    Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
                        Label(app.pet.name, Palette.text, 17, bold = true)
                        TextButton(stringResource(if (app.pet.enabled) R.string.pet_hide else R.string.pet_show)) { app.pet.enable(!app.pet.enabled) }
                        if (app.pet.enabled) TextButton(stringResource(if (app.pet.talks) R.string.pet_mute else R.string.pet_talk)) { app.pet.letTalk(!app.pet.talks) }
                        if (app.pet.enabled && app.pet.talks) {
                            val sample = stringResource(R.string.voice_sample, app.pet.name)
                            var place by remember { mutableStateOf<Pair<Int, Int>?>(null) }
                            DisposableEffect(Unit) { onDispose { app.voice.close() } }
                            TextButton(stringResource(R.string.voice_next)) { app.voice.next(sample) { at, of -> place = at to of } }
                            place?.let { (at, of) -> Label(if (of == 0) stringResource(R.string.voice_none) else stringResource(R.string.voice_place, at, of), Palette.dim, 12) }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Label(stringResource(R.string.text_size, app.ui.fontSize), Palette.text, 14, Modifier.weight(1f))
                    TextButton("A-") { app.ui.changeFont(app.ui.fontSize - 1) }
                    TextButton("A+") { app.ui.changeFont(app.ui.fontSize + 1) }
                }
            }
        }
        item(span = { GridItemSpan(maxLineSpan) }) { Wallpapers(app) }
        item(span = { GridItemSpan(maxLineSpan) }) {
            Card {
                Label(stringResource(R.string.font), Palette.dim, 13)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (f in app.fonts.list()) Choice(f, f == app.fonts.name) { app.fonts.set(f) }
                }
            }
        }
        items(themes, key = { it.id }) { t -> Swatch(t, t.id == Palette.theme.id) { app.themes.set(t.id) } }
    }
}

/** A small terminal drawn in the theme's own colours. */
@Composable
private fun Swatch(t: Theme, chosen: Boolean, onPick: () -> Unit) {
    fun of(c: Int) = Color(0xFF000000 or c.toLong())
    Column(
        Modifier.fillMaxWidth().clip(CardShape).background(of(t.background))
            .border(if (chosen) 2.dp else 1.dp, if (chosen) Palette.accent else Palette.key, CardShape)
            .selectable(chosen, role = Role.RadioButton, onClick = onPick).padding(14.dp),
        Arrangement.spacedBy(8.dp),
    ) {
        Row { Label("~ ", of(t.accent), 13); Label("infina", of(t.text), 13) }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (c in listOf(t.danger, t.warning, t.good, t.accent)) Box(Modifier.size(14.dp).clip(CircleShape).background(of(c)))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Label(t.name, of(t.text), 13, Modifier.weight(1f), bold = chosen)
            if (chosen) Glyph(Icon.Check, of(t.accent), 18.dp)
        }
    }
}

@Composable
private fun Choice(text: String, on: Boolean, onClick: () -> Unit) = if (on) MainButton(text, onClick) else TextButton(text, onClick = onClick)

@Composable
private fun Wallpapers(app: InfinaApp) {
    val scope = rememberCoroutineScope()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { if (withContext(Dispatchers.IO) { runCatching { app.wallpaper.import(uri) }.isSuccess }) app.wallpaper.useOwn() }
    }
    Card {
        Label(stringResource(R.string.wallpaper), Palette.dim, 13)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((id, name) in WALLPAPERS) Choice(stringResource(name), app.wallpaper.choice == id) { app.wallpaper.set(id) }
            Choice(stringResource(R.string.wall_own), app.wallpaper.choice == "own") { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        }
    }
}
