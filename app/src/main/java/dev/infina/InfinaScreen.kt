package dev.infina

import android.graphics.Typeface
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.doOnAttach
import com.termux.view.TerminalView
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun InfinaScreen(activity: MainActivity, app: InfinaApp) {
    Box(Modifier.fillMaxSize().background(Palette.bar).safeDrawingPadding()) {
        when (val s = activity.setup) {
            Setup.Working -> Message(stringResource(R.string.installing))
            is Setup.Failed -> Message(stringResource(R.string.install_failed), s.reason, stringResource(R.string.retry), activity::prepare)
            Setup.Ready -> {
                val panel = app.ui.panel
                if (panel == null) TerminalScreen(activity, app.sessions, app.ui) else PanelScreen(activity, app, panel)
            }
        }
    }
}

@Composable
private fun Message(title: String, detail: String? = null, button: String? = null, onClick: () -> Unit = {}) {
    Column(Modifier.fillMaxSize().background(Palette.background).padding(24.dp), Arrangement.Center, Alignment.CenterHorizontally) {
        Label(title, Palette.text, 18)
        if (detail != null) { Spacer(Modifier.height(12.dp)); Label(detail, Palette.dim, 14, lines = 8) }
        if (button != null) {
            Spacer(Modifier.height(20.dp))
            TextButton(button, onClick = onClick)
        }
    }
}

@Composable
internal fun TextButton(text: String, color: Color = Palette.accent, onClick: () -> Unit) {
    Box(Modifier.heightIn(min = 48.dp).background(Palette.key).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 16.dp), Alignment.Center) {
        Label(text, color, 15)
    }
}

@Composable
internal fun Label(text: String, color: Color, size: Int = 14, modifier: Modifier = Modifier, lines: Int = 1) =
    BasicText(text, modifier, TextStyle(color, size.sp, fontFamily = FontFamily.Monospace), maxLines = lines, overflow = TextOverflow.Ellipsis)

@Composable
private fun TerminalScreen(activity: MainActivity, sessions: SessionManager, ui: UiState) {
    val client = remember { TerminalInput(ui, sessions) }
    val tab = sessions.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
    // Landscape with the keyboard open: give the terminal the room.
    val tight = maxHeight < 260.dp
    Column(Modifier.fillMaxSize()) {
        if (!tight || tab == null) TabBar(sessions, { ui.panel = Panel.Projects }) { activity.run(Action.NewTab) }
        if (tab == null) {
            Message(stringResource(R.string.no_sessions), button = stringResource(R.string.new_terminal)) { activity.run(Action.NewTab) }
            return@Column
        }
        val px = with(LocalDensity.current) { ui.fontSize.sp.roundToPx() }
        AndroidView(
            modifier = Modifier.weight(1f).fillMaxWidth().background(Palette.background).padding(horizontal = 4.dp),
            factory = { c ->
                TerminalView(c, null).apply {
                    setTerminalViewClient(client)
                    setTextSize(px)
                    setTypeface(Typeface.MONOSPACE)
                    isFocusable = true
                    isFocusableInTouchMode = true
                    defaultFocusHighlightEnabled = false
                    client.view = this
                    activity.terminal = this
                    // Focus only sticks once attached. Without it Android swallows the first Enter or arrow
                    // key after a touch, before the app sees it.
                    doOnAttach { post { requestFocus() } }
                    sessions.onRedraw = { if (it === mTermSession) onScreenUpdated() }
                }
            },
            update = { v ->
                if (v.isSelectingText && v.mTermSession !== tab.session) v.stopTextSelectionMode()
                if (v.tag != px) { v.setTextSize(px); v.tag = px }
                if (v.attachSession(tab.session)) { v.onScreenUpdated(); v.requestFocus() }
            },
            onRelease = {
                client.view = null
                activity.terminal = null
                sessions.onRedraw = null
            },
        )
        KeyRow(client, if (tight) 40.dp else 48.dp, tab.project != null)
    }
    }
}

@Composable
private fun TabBar(sessions: SessionManager, onMenu: () -> Unit, onNew: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(44.dp).background(Palette.bar), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState())) {
            sessions.tabs.forEach { tab ->
                val on = tab === sessions.current
                val name = stringResource(R.string.terminal_tab, tab.number)
                val close = stringResource(R.string.close_terminal, tab.number)
                Row(Modifier.fillMaxHeight().background(if (on) Palette.background else Palette.bar), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.fillMaxHeight().widthIn(min = 56.dp, max = 180.dp)
                            .selectable(on, role = Role.Tab) { sessions.select(tab) }
                            .semantics { contentDescription = name }.padding(start = 14.dp),
                        Alignment.CenterStart,
                    ) { Label("${tab.number}  ${tab.title ?: tab.label}", if (on) Palette.text else Palette.dim) }
                    if (on) Box(
                        Modifier.fillMaxHeight().width(44.dp).clickable(role = Role.Button) { sessions.close(tab) }
                            .semantics { contentDescription = close },
                        Alignment.Center,
                    ) { Label("×", Palette.dim, 18) }
                }
            }
        }
        val menu = stringResource(R.string.tools_and_system)
        Box(
            Modifier.size(48.dp, 44.dp).clickable(role = Role.Button, onClick = onMenu).semantics { contentDescription = menu },
            Alignment.Center,
        ) { Label("≡", Palette.accent, 20) }
        val new = stringResource(R.string.new_terminal)
        Box(
            Modifier.size(48.dp, 44.dp).clickable(role = Role.Button, onClick = onNew).semantics { contentDescription = new },
            Alignment.Center,
        ) { Label("+", Palette.accent, 20) }
    }
}

@Composable
private fun KeyRow(client: TerminalInput, height: Dp, inProject: Boolean) {
    Row(Modifier.fillMaxWidth().height(height).background(Palette.bar).horizontalScroll(rememberScrollState())) {
        // tmux prefix, then the key our tmux.conf binds.
        if (inProject) Key("pane", stringResource(R.string.next_pane)) { client.write("\u0000o") }
        Key("esc", "Escape") { client.send(KeyEvent.KEYCODE_ESCAPE) }
        Key("tab", "Tab") { client.send(KeyEvent.KEYCODE_TAB) }
        Key("ctrl", "Control", client.ctrl) { client.ctrl = client.ctrl.tapped() }
        Key("alt", "Alt", client.alt) { client.alt = client.alt.tapped() }
        Key("←", "Left", repeat = true) { client.send(KeyEvent.KEYCODE_DPAD_LEFT) }
        Key("↓", "Down", repeat = true) { client.send(KeyEvent.KEYCODE_DPAD_DOWN) }
        Key("↑", "Up", repeat = true) { client.send(KeyEvent.KEYCODE_DPAD_UP) }
        Key("→", "Right", repeat = true) { client.send(KeyEvent.KEYCODE_DPAD_RIGHT) }
        for (c in listOf("/", "-", "|", "~")) Key(c, c) { client.type(c) }
        Key("paste", stringResource(R.string.paste)) { client.paste() }
        Key("home", "Home") { client.send(KeyEvent.KEYCODE_MOVE_HOME) }
        Key("end", "End") { client.send(KeyEvent.KEYCODE_MOVE_END) }
        Key("pgup", "Page up", repeat = true) { client.send(KeyEvent.KEYCODE_PAGE_UP) }
        Key("pgdn", "Page down", repeat = true) { client.send(KeyEvent.KEYCODE_PAGE_DOWN) }
        Key("kbd", "Keyboard") { client.toggleKeyboard() }
    }
}

@Composable
private fun Key(label: String, description: String, sticky: Sticky? = null, repeat: Boolean = false, onPress: () -> Unit) {
    val press by rememberUpdatedState(onPress)
    val view = LocalView.current
    val active = sticky != null && sticky != Sticky.Off
    val gesture = if (!repeat) Modifier.clickable { view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP); press() }
    else Modifier.pointerInput(Unit) {
        coroutineScope {
            awaitEachGesture {
                awaitFirstDown()
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                val job = launch { press(); delay(400); while (true) { press(); delay(50) } }
                waitForUpOrCancellation()
                job.cancel()
            }
        }
    }
    Box(
        Modifier.fillMaxHeight().widthIn(min = 44.dp).padding(horizontal = 2.dp, vertical = 4.dp)
            .background(if (active) Palette.accent else Palette.key).then(gesture)
            .semantics {
                contentDescription = description
                role = Role.Button
                if (sticky != null) stateDescription = sticky.name
                onClick { press(); true }
            }.padding(horizontal = 10.dp),
        Alignment.Center,
    ) {
        Label(if (sticky == Sticky.Locked) "$label•" else label, if (active) Palette.bar else Palette.text)
    }
}

internal fun TerminalView.showKeyboard() {
    requestFocus()
    context.getSystemService(InputMethodManager::class.java).showSoftInput(this, 0)
}
