package dev.infina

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
import androidx.compose.runtime.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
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
    Column(Modifier.fillMaxSize().background(Palette.background).padding(24.dp), Arrangement.spacedBy(16.dp, Alignment.CenterVertically), Alignment.CenterHorizontally) {
        StillParrot(90.dp)
        Label(title, Palette.text, 18, bold = true)
        if (detail != null) Note(detail, Palette.dim, 14, lines = 8)
        if (button != null) MainButton(button, onClick)
    }
}

@Composable
private fun TerminalScreen(activity: MainActivity, sessions: SessionManager, ui: UiState) {
    val client = remember { TerminalInput(ui, sessions) }
    val tab = sessions.current
    BoxWithConstraints(Modifier.fillMaxSize()) {
    // Landscape with the keyboard open: give the terminal the room.
    val tight = maxHeight < 260.dp
    Column(Modifier.fillMaxSize()) {
        if (!tight || tab == null) TabBar(activity, sessions, { ui.panel = Panel.Projects }) { activity.run(Action.NewTab) }
        if (tab == null) {
            Message(stringResource(R.string.no_sessions), button = stringResource(R.string.new_terminal)) { activity.run(Action.NewTab) }
            return@Column
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            TerminalPane(activity.app, tab, client, ui.fontSize, Modifier.fillMaxSize().background(Palette.background).padding(horizontal = 4.dp)) { v ->
                activity.terminal = v
                // Focus only sticks once attached. Without it Android swallows the first Enter or arrow
                // key after a touch, before the app sees it.
                v.doOnAttach { v.post { v.requestFocus() } }
            }
            val quake = sessions.quake
            if (activity.quakeShown && quake != null) Column(Modifier.fillMaxWidth().fillMaxHeight(0.7f).background(Palette.background)) {
                val slid = remember { TerminalInput(ui, sessions).also { activity.quakeInput = it } }
                val under = activity.terminal
                TerminalPane(activity.app, quake, slid, ui.fontSize, Modifier.weight(1f).fillMaxWidth().padding(horizontal = 4.dp)) { v -> activity.terminal = v; v.doOnAttach { v.post { v.requestFocus() } } }
                DisposableEffect(Unit) { onDispose { activity.terminal = under; under?.requestFocus() } }
                Box(Modifier.fillMaxWidth().height(3.dp).background(Palette.accent))
            }
        }
        LaunchedEffect(tab) { activity.terminal?.requestFocus() }
        KeyRow(if (activity.quakeShown && sessions.quake != null) activity.quakeInput ?: client else client, if (tight) 40.dp else 48.dp, tab.project != null)
    }
    }
}

@Composable
private fun TabBar(activity: MainActivity, sessions: SessionManager, onMenu: () -> Unit, onNew: () -> Unit) {
    Row(Modifier.fillMaxWidth().height(52.dp).background(Palette.bar).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        GlyphButton(Icon.Menu, stringResource(R.string.tools_and_system), onClick = onMenu)
        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), Arrangement.spacedBy(4.dp)) {
            sessions.tabs.forEach { tab ->
                val on = tab === sessions.current
                val name = stringResource(R.string.terminal_tab, tab.number)
                Row(Modifier.height(44.dp).clip(ButtonShape).background(if (on) Palette.key else Color.Transparent), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        Modifier.fillMaxHeight().widthIn(min = 56.dp, max = 180.dp).selectable(on, role = Role.Tab) { sessions.select(tab) }
                            .semantics { contentDescription = name }.padding(start = 14.dp, end = if (on) 0.dp else 14.dp),
                        Arrangement.spacedBy(8.dp), Alignment.CenterVertically,
                    ) {
                        Label("${tab.number}", if (on) Palette.accent else Palette.dim, 13, bold = on)
                        Label(tab.title ?: tab.label, if (on) Palette.text else Palette.dim)
                    }
                    if (on) GlyphButton(Icon.Close, stringResource(R.string.close_terminal, tab.number), Palette.dim) { sessions.close(tab) }
                }
            }
        }
        GlyphButton(Icon.Agents, stringResource(R.string.pull_down), if (activity.quakeShown) Palette.accent else Palette.dim) { activity.toggleQuake() }
        GlyphButton(Icon.Plus, stringResource(R.string.new_terminal), onClick = onNew)
    }
}

/** The same key row, on the home screen. */
@Composable
internal fun HomeKeys(app: InfinaApp) { app.homeInput?.let { Box(Modifier.clip(FrameShape)) { KeyRow(it, 48.dp, it.tab?.project != null) } } }

/**
 * The keys a phone keyboard lacks, in two rows that always fit. The arrows sit together as on a real
 * keyboard, under the right thumb. Short of height, everything goes on one row that scrolls.
 */
@Composable
private fun KeyRow(client: TerminalInput, height: Dp, inProject: Boolean) {
    val arrow = { k: Int -> { client.send(k) } }
    if (height < 48.dp) Row(Modifier.fillMaxWidth().height(height).background(Palette.bar).horizontalScroll(rememberScrollState())) {
        val m = Modifier.widthIn(min = 46.dp)
        if (inProject) Key("pane", stringResource(R.string.next_pane), m) { client.write("\u0000o") }
        Key("esc", "Escape", m) { client.send(KeyEvent.KEYCODE_ESCAPE) }
        Key("tab", "Tab", m) { client.send(KeyEvent.KEYCODE_TAB) }
        Key("ctrl", "Control", m, client.ctrl) { client.ctrl = client.ctrl.tapped() }
        Key("alt", "Alt", m, client.alt) { client.alt = client.alt.tapped() }
        Key("←", "Left", m, repeat = true, onPress = arrow(KeyEvent.KEYCODE_DPAD_LEFT))
        Key("↓", "Down", m, repeat = true, onPress = arrow(KeyEvent.KEYCODE_DPAD_DOWN))
        Key("↑", "Up", m, repeat = true, onPress = arrow(KeyEvent.KEYCODE_DPAD_UP))
        Key("→", "Right", m, repeat = true, onPress = arrow(KeyEvent.KEYCODE_DPAD_RIGHT))
        Key("⏎", "Enter", m) { client.send(KeyEvent.KEYCODE_ENTER) }
        for (c in listOf("/", "-", "|", "~")) Key(c, c, m) { client.type(c) }
        Key("paste", stringResource(R.string.paste), m) { client.paste() }
    } else Column(Modifier.fillMaxWidth().background(Palette.bar).padding(2.dp)) {
        Row(Modifier.fillMaxWidth().height(46.dp)) {
            val m = Modifier.weight(1f)
            Key("esc", "Escape", m) { client.send(KeyEvent.KEYCODE_ESCAPE) }
            if (inProject) Key("pane", stringResource(R.string.next_pane), m) { client.write("\u0000o") } else Key("~", "~", m) { client.type("~") }
            Key("/", "/", m) { client.type("/") }
            Key("|", "|", m) { client.type("|") }
            Key("home", "Home", m) { client.send(KeyEvent.KEYCODE_MOVE_HOME) }
            Key("end", "End", m) { client.send(KeyEvent.KEYCODE_MOVE_END) }
            Key("↑", "Up", m, repeat = true, onPress = arrow(KeyEvent.KEYCODE_DPAD_UP))
            // Right beside the arrows: agents ask to choose with the arrows and confirm.
            Key("⏎", "Enter", m) { client.send(KeyEvent.KEYCODE_ENTER) }
        }
        Row(Modifier.fillMaxWidth().height(46.dp)) {
            val m = Modifier.weight(1f)
            Key("tab", "Tab", m) { client.send(KeyEvent.KEYCODE_TAB) }
            Key("ctrl", "Control", m, client.ctrl) { client.ctrl = client.ctrl.tapped() }
            Key("alt", "Alt", m, client.alt) { client.alt = client.alt.tapped() }
            Key("paste", stringResource(R.string.paste), m) { client.paste() }
            Key("kbd", stringResource(R.string.keyboard), m) { client.toggleKeyboard() }
            Key("←", "Left", m, repeat = true, onPress = arrow(KeyEvent.KEYCODE_DPAD_LEFT))
            Key("↓", "Down", m, repeat = true, onPress = arrow(KeyEvent.KEYCODE_DPAD_DOWN))
            Key("→", "Right", m, repeat = true, onPress = arrow(KeyEvent.KEYCODE_DPAD_RIGHT))
        }
    }
}

@Composable
private fun Key(label: String, description: String, modifier: Modifier, sticky: Sticky? = null, repeat: Boolean = false, onPress: () -> Unit) {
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
        modifier.fillMaxHeight().padding(horizontal = 2.dp, vertical = 3.dp).clip(RoundedCornerShape(10.dp))
            .background(if (active) Palette.accent else Palette.key).then(gesture)
            .semantics {
                contentDescription = description
                role = Role.Button
                if (sticky != null) stateDescription = sticky.name
                onClick { press(); true }
            }.padding(horizontal = 1.dp),
        Alignment.Center,
    ) {
        Label(if (sticky == Sticky.Locked) "$label•" else label, if (active) Palette.onAccent else Palette.text, if (label.length > 1) 13 else 17)
    }
}

internal fun TerminalView.showKeyboard() {
    requestFocus()
    context.getSystemService(InputMethodManager::class.java).showSoftInput(this, 0)
}
