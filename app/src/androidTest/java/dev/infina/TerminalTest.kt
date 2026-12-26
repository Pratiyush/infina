package dev.infina

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.Build
import android.os.SystemClock
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowInsets
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Runs on a real phone against the real Debian. Needs the screen unlocked. */
@RunWith(AndroidJUnit4::class)
class TerminalTest {
    private val ins = InstrumentationRegistry.getInstrumentation()
    private val app get() = ins.targetContext.applicationContext as InfinaApp
    private lateinit var activity: MainActivity

    private fun <T> main(f: () -> T): T {
        var r: Result<T>? = null
        ins.runOnMainSync { r = runCatching(f) }
        return r!!.getOrThrow()
    }

    private fun until(what: String, seconds: Int = 15, f: () -> Boolean) {
        val end = System.currentTimeMillis() + seconds * 1000
        while (System.currentTimeMillis() < end) { if (main(f)) return; Thread.sleep(50) }
        fail("Timed out waiting for: $what\n--- screen\n${main { screen() }}")
    }

    private fun screen() = app.sessions.current?.session?.emulator?.screen?.transcriptText.orEmpty()
    private fun type(s: String) = main { app.sessions.current!!.session.write(s) }
    private fun prompt() = until("a prompt") { screen().trimEnd().let { it.endsWith("#") || it.endsWith(">") } }

    @Before fun start() {
        val i = Intent(ins.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity = ins.startActivitySync(i) as MainActivity
        until("setup", 60) { activity.setup == Setup.Ready }
        main { app.sessions.tabs.toList().forEach(app.sessions::close); app.sessions.open() }
        prompt()
    }

    @After fun stop() = main {
        app.sessions.tabs.toList().forEach(app.sessions::close)
        app.ui.panel = null
        app.ui.changeFont(FontSize.DEFAULT)
        activity.finish()
    }

    @Test fun runsDebianWithColourAndUnicode() {
        type("cat /etc/debian_version; echo \$((40+2)); printf 'नमस्ते 日本 ✓\\n'\r")
        until("output") { screen().let { "\n42" in it && "日本 ✓" in it.substringAfter("\n42") } }
    }

    @Test fun terminalFollowsFontSize() {
        val before = main { app.sessions.current!!.session.emulator.mColumns }
        main { app.ui.changeFont(24) }
        until("fewer columns") { app.sessions.current!!.session.emulator.mColumns < before }
        val e = main { app.sessions.current!!.session.emulator.let { "${it.mRows} ${it.mColumns}" } }
        type("stty size\r")
        until("shell to see $e") { "$e\n" in screen() }
    }

    @Test fun hardwareShortcutsManageTabs() {
        fun press(key: Int, meta: Int) = main {
            activity.dispatchKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, key, 0, meta))
        }
        val cs = KeyEvent.META_CTRL_ON or KeyEvent.META_SHIFT_ON
        press(KeyEvent.KEYCODE_T, cs)
        assertEquals(listOf(1, 2), main { app.sessions.tabs.map { it.number } }); assertEquals(2, main { app.sessions.current!!.number })
        press(KeyEvent.KEYCODE_TAB, KeyEvent.META_CTRL_ON)
        assertEquals(1, main { app.sessions.current!!.number })
        press(KeyEvent.KEYCODE_W, cs)
        assertEquals(listOf(2), main { app.sessions.tabs.map { it.number } })
    }

    @Test fun pasteReachesTheShellWithoutEscapeCodes() {
        main {
            app.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("t", "echo pas\u001Bted-ok"))
            activity.run(Action.Paste)
        }
        until("pasted text") { "echo pasted-ok" in screen() }
        assertFalse(main { "\npasted-ok" in screen() }) // nothing runs until the user presses Enter
        type("\r"); until("result") { "\npasted-ok" in screen() }
    }

    @Test fun exitClosesTabAndFailureStaysReadable() {
        main { app.sessions.open() }; prompt()
        type("exit\r"); until("tab to close") { app.sessions.tabs.size == 1 }
        type("exit 3\r"); until("exit message") { "code 3" in screen() }
        assertEquals(1, main { app.sessions.tabs.size })
    }

    @Test fun physicalKeyboardTypesWithoutTappingFirst() {
        ins.sendStringSync("echo key\$((1+1))s"); ins.sendKeyDownUpSync(KeyEvent.KEYCODE_ENTER)
        until("typed command") { "\nkey2s" in screen() }
    }

    @Test fun longPressThenCtrlShiftCCopies() {
        type("clear; echo SELECTME\r"); until("text") { screen().trimStart().startsWith("SELECTME") }
        main {
            val v = activity.terminal!!; val t = SystemClock.uptimeMillis()
            v.startTextSelectionMode(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, v.width * 0.05f, v.mRenderer.fontLineSpacing * 0.8f, 0))
        }
        val cs = KeyEvent.META_CTRL_ON or KeyEvent.META_SHIFT_ON
        main {
            activity.dispatchKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_CTRL_LEFT, 0, KeyEvent.META_CTRL_ON))
            activity.dispatchKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_SHIFT_LEFT, 0, cs))
            activity.dispatchKeyEvent(KeyEvent(0, 0, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_C, 0, cs))
        }
        assertEquals("SELECTME", main { app.getSystemService(ClipboardManager::class.java).primaryClip!!.getItemAt(0).text.toString() })
    }

    @Test fun infinaCommandControlsTheApp() {
        type("infina tab new echo 'a  b'; infina font 20\r")
        until("font") { app.ui.fontSize == 20 }
        until("quick command tab to close itself") { app.sessions.tabs.size == 1 }
        type("clear; infina tab list; infina show system\r")
        until("system screen") { app.ui.panel == Panel.System }
        main { activity.onBackPressedDispatcher.onBackPressed() }
        until("terminal again") { app.ui.panel == null && activity.terminal != null }
        until("tab list") { "* 1  " in screen() }
    }

    @Test fun themeRecoloursOpenTerminals() {
        val e = main { app.sessions.current!!.session.emulator }
        val before = main { Palette.theme.id }
        try {
            type("infina theme set nord\r"); until("app theme") { Palette.theme.id == "nord" }
            assertEquals(0xFF2E3440.toInt(), main { e.mColors.mCurrentColors[com.termux.terminal.TextStyle.COLOR_INDEX_BACKGROUND] })
        } finally { main { app.themes.set(before) } }
    }

    @Test fun healthCheckRunsInATabAndWaits() {
        main { activity.runInTab("doctor", "doctor") }
        until("result", 60) { "Press Enter to close" in screen() }
        assertTrue(main { screen() }, main { "App answers commands" in screen() && "Debian" in screen() })
        type("\r"); until("tab to close") { app.sessions.tabs.size == 1 }
    }

    @Test fun firstEnterAfterLeavingAPanelReachesTheTerminal() {
        ins.setInTouchMode(true)
        main { app.ui.panel = Panel.Tools }; Thread.sleep(1500)
        main { activity.runInTab("help", "help") }
        until("result") { "Press Enter to close" in screen() }
        ins.sendKeyDownUpSync(KeyEvent.KEYCODE_ENTER)
        until("tab to close", 4) { app.sessions.tabs.size == 1 }
    }

    @Test fun panelsShowRealData() {
        main { activity.terminal!!.showKeyboard() }; Thread.sleep(1000)
        for (p in Panel.entries) {
            main { app.ui.panel = p }
            Thread.sleep(6000)
            if (p != Panel.Menu) assertFalse("keyboard covers $p", main { activity.window.decorView.rootWindowInsets.isVisible(WindowInsets.Type.ime()) })
            File(app.filesDir, "out").apply { mkdirs() }.let { d ->
                File(d, "$p.png").outputStream().use { ins.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 90, it) }
            }
            val seen = mutableSetOf<String>()
            fun walk(n: android.view.accessibility.AccessibilityNodeInfo?) {
                n ?: return; n.text?.let { seen += it.toString() }; for (i in 0 until n.childCount) walk(n.getChild(i))
            }
            if (Build.VERSION.SDK_INT >= 34) ins.uiAutomation.clearCache()
            walk(ins.uiAutomation.rootInActiveWindow)
            val expected = when (p) {
                Panel.Projects -> if ("Create" in seen) listOf("Servers") else listOf("Install") // without tmux it offers to install it
                Panel.Agents -> listOf("Claude Code", "Codex")
                Panel.Files -> listOf("Terminal here", "Import")
                Panel.Tools -> listOf("Claude Code", "Install")
                Panel.System -> listOf("Update everything", "Health check", "arm64-v8a", "Clean up")
                Panel.Clean -> listOf("System")
                Panel.Look -> listOf("Wallpaper", "Font")
                Panel.Menu -> listOf("New terminal")
                Panel.Keys -> listOf("Ctrl+Shift+P")
                Panel.Clips -> listOf("Clipboard")
                Panel.Reminders -> listOf("Remind me")
            }
            assertTrue("$p showed $seen", seen.containsAll(expected))
        }
        main { app.ui.panel = null }
    }

    /** Only the dev app runs this, against its own Linux. */
    @Test fun resetKeepsHomeAndReturnsToAPrompt() {
        type("echo mine > /root/keep; touch /usr/local/marker\r"); prompt()
        until("files") { File(app.filesDir, "home/keep").exists() && File(app.filesDir, "debian/usr/local/marker").exists() }
        type("sleep 500\r"); Thread.sleep(300)
        main { activity.resetLinux() }
        until("reset", 60) { activity.setup == Setup.Ready && app.sessions.tabs.size == 1 }
        prompt()
        assertEquals("mine\n", File(app.filesDir, "home/keep").readText()); File(app.filesDir, "home/keep").delete()
        assertFalse(File(app.filesDir, "debian/usr/local/marker").exists())
    }

    @Test fun rotationKeepsTheSessionAndResizesIt() {
        val session = main { app.sessions.current!!.session }
        fun turn(to: Int, name: String): Int {
            main { activity.requestedOrientation = to }
            Thread.sleep(1500)
            type("clear; stty size; printf '\\e[3%dm###\\e[0m ' 1 2 3 4 5 6; echo\r")
            until("shell to see the new size") { session.emulator.let { "${it.mRows} ${it.mColumns}" in screen() } }
            Thread.sleep(300)
            File(app.filesDir, "out").apply { mkdirs() }.let { d ->
                File(d, "$name.png").outputStream().use { ins.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 90, it) }
            }
            assertSame(session, main { app.sessions.current!!.session })
            return main { session.emulator.mColumns }
        }
        val tall = turn(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT, "portrait")
        val wide = turn(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE, "landscape")
        assertTrue("$tall then $wide", wide > tall)
        assertTrue("landscape has too few rows", main { session.emulator.mRows } >= 4) // keyboard height varies by phone
        main { activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }

    @Test fun openingAndClosingAtOnceDoesNotKillTheApp() {
        main { repeat(5) { app.sessions.close(app.sessions.open()) } }
        main { app.sessions.tabs.toList().forEach(app.sessions::close); app.sessions.close(app.sessions.open()) }
        Thread.sleep(1500)
        main { app.sessions.open() }; prompt()
    }

    @Test fun closingATabLeavesNoProcesses() {
        type("sleep 98765 & sleep 98765\r"); Thread.sleep(700)
        fun sleepers() = File("/proc").listFiles { f -> f.name.all(Char::isDigit) }.orEmpty()
            .count { runCatching { "98765" in File(it, "cmdline").readText() }.getOrDefault(false) }
        assertTrue(sleepers() >= 2)
        main { app.sessions.close(app.sessions.current!!) }
        until("processes to end") { sleepers() == 0 }
    }
}
