package dev.infina

import android.app.NotificationManager
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.os.Build
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import org.junit.After
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/** Needs tmux in the dev app: tools/guest.sh x 90 'infina install --yes tmux' */
@RunWith(AndroidJUnit4::class)
class ProjectTest {
    private val ins = InstrumentationRegistry.getInstrumentation()
    private val app get() = ins.targetContext.applicationContext as InfinaApp
    private lateinit var activity: MainActivity

    private fun <T> main(f: () -> T): T { var r: Result<T>? = null; ins.runOnMainSync { r = runCatching(f) }; return r!!.getOrThrow() }
    private fun until(what: String, seconds: Int = 20, f: () -> Boolean) {
        val end = System.currentTimeMillis() + seconds * 1000
        while (System.currentTimeMillis() < end) { if (main(f)) return; Thread.sleep(50) }
        fail("Timed out waiting for: $what\n--- screen\n${main { screen() }}")
    }
    private fun screen() = app.sessions.current?.session?.emulator?.screen?.transcriptText.orEmpty()
    private fun type(s: String) = main { app.sessions.current!!.session.write(s) }
    private fun shot(name: String) { File(app.filesDir, "out").mkdirs(); File(app.filesDir, "out/$name.png").outputStream().use { ins.uiAutomation.takeScreenshot().compress(Bitmap.CompressFormat.PNG, 90, it) } }
    private fun tmux(vararg a: String) = app.linux.run("/usr/bin/tmux", *a).orEmpty().trim()

    @Before fun start() {
        assumeTrue("tmux is not installed", File(app.filesDir, "debian/usr/bin/tmux").exists())
        File(app.filesDir, "home/projects/zz-test").mkdirs()
        activity = ins.startActivitySync(Intent(ins.targetContext, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as MainActivity
        until("setup", 60) { activity.setup == Setup.Ready }
        main { app.sessions.tabs.toList().forEach(app.sessions::close); app.ui.panel = null; app.sessions.openProject("zz-test") }
        until("project prompt") { "projects/zz-test" in screen() }
    }

    @After fun stop() {
        if (!::activity.isInitialized) return
        tmux("kill-server")
        main { app.sessions.tabs.toList().forEach(app.sessions::close); app.ui.lastOpen = emptySet(); app.alerts.enable(false); activity.finish() }
        File(app.filesDir, "home/projects/zz-test").deleteRecursively()
    }

    @Test fun projectSurvivesClosingItsTab() {
        type("echo still-\$((40+2)); sleep 77777 &\r"); until("output") { "still-42" in screen() }
        main { app.sessions.close(app.sessions.current!!) }
        Thread.sleep(1500)
        assertTrue(main { app.sessions.tabs.isEmpty() }); assertTrue(app.tmux.isRunning)
        assertTrue("service must stay up", app.getSystemService(NotificationManager::class.java).activeNotifications.any { it.id == 1 } || Build.VERSION.SDK_INT >= 33)
        main { app.sessions.openProject("zz-test") }
        until("the same session") { "still-42" in screen() }
        main { app.sessions.openProject("zz-test") }
        assertEquals(1, main { app.sessions.tabs.size })
    }

    @Test fun lastSessionStopsTheServer() {
        type("exit\r")
        until("tab to close") { app.sessions.tabs.isEmpty() }
        until("server to stop") { !app.tmux.isRunning }
    }

    @Test fun portraitShowsOnePaneAndLandscapeTheSplit() {
        fun turn(o: Int) { main { activity.requestedOrientation = o }; Thread.sleep(2500) }
        turn(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
        type("tmux split-window -h; tmux split-window -v; tmux resize-pane -Z\r"); Thread.sleep(1500)
        val zoom = { tmux("display", "-p", "-t", "=zz-test:", "#{window_zoomed_flag} #{pane_index} #{window_panes}") }
        val before = zoom(); assertTrue(before, before.startsWith("1 ") && before.endsWith(" 3"))
        main { app.sessions.current!!.session.write("\u0000o") }; Thread.sleep(700)
        val next = zoom(); assertTrue("$before then $next", next.startsWith("1 ") && next != before)
        shot("panes-portrait")
        turn(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE); assertTrue(zoom(), zoom().startsWith("0 ")); shot("panes-landscape")
        turn(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT); assertTrue(zoom(), zoom().startsWith("1 "))
        main { activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
    }

    @Test fun alertsOnlyWhileAway() {
        if (Build.VERSION.SDK_INT >= 33) ins.uiAutomation.grantRuntimePermission(app.packageName, android.Manifest.permission.POST_NOTIFICATIONS)
        val shown = { app.getSystemService(NotificationManager::class.java).activeNotifications.any { it.id == 3 } }
        main { app.alerts.enable(true) }; assertTrue(main { app.alerts.enabled })
        assertFalse("on screen", main { app.alerts.post("x") })
        main { app.alerts.appVisible = false }
        type("sleep 21; false\r"); Thread.sleep(24000)
        assertTrue("long command", shown())
        val n = app.getSystemService(NotificationManager::class.java).activeNotifications.first { it.id == 3 }.notification
        val title = n.extras.getString("android.title").orEmpty()
        assertTrue(title, Regex("sleep failed after 0m 2[1-4]s").matches(title)) // a busy phone may take a second longer
        main { app.alerts.enable(false) }; Thread.sleep(300); assertFalse("cleared", shown())
        assertFalse("off", main { app.alerts.post("y") })
    }

    /** A message must never be typed where it could answer a question, such as "Do you want to proceed?". */
    @Test fun messagesNeverAnswerQuestions() {
        fun ready(agent: String, screen: String) = app.linux.run("/bin/bash", "-c", ". /opt/infina/lib/agents.sh; printf '%b' \"\$1\" | message_box \"\$2\" && echo yes || echo no", "x", screen, agent).orEmpty().trim()
        assertEquals("yes", ready("claude", "● Done\\n────\\n❯ \\n────\\n  auto mode on"))
        assertEquals("no", ready("claude", " Do you want to proceed?\\n ❯ 1. Yes\\n   2. No\\n esc to cancel"))
        assertEquals("half a message is there", "no", ready("claude", "────\\n❯ rm the\\n────"))
        assertEquals("yes", ready("codex", "• Done\\n› Ask Codex to do anything\\n  m default"))
        assertEquals("no", ready("codex", "Would you like to run this?\\n› 1. Yes, proceed\\n  2. No"))
        assertEquals("yes", ready("opencode", "  ┃\\n  ┃  Build · m mock\\n  tab agents  ctrl+p commands"))
        assertEquals("no", ready("opencode", "  ┃  Permission required\\n  ┃  Build · m mock\\n  ctrl+p commands"))
        val line = "─".repeat(20)
        assertEquals("yes", ready("agy", "Done\\n$line\\n> \\n$line\\n? for shortcuts      Gemini"))
        assertEquals("no", ready("agy", "Allow this command?\\n> 1. Yes\\n  2. No\\n$line\\n? for shortcuts"))
        assertEquals("half a message is there", "no", ready("agy", "$line\\n> rm\\n$line\\n? for shortcuts"))
        assertEquals("an agent we do not know", "no", ready("other", "❯ "))
    }

    @Test fun stoppedProjectsAreOfferedAgain() {
        assertEquals(setOf("zz-test"), main { app.ui.lastOpen })
        for (p in listOf(Panel.Projects, Panel.Agents, Panel.Files, Panel.System, Panel.Clean)) { main { app.ui.panel = p }; Thread.sleep(5000); shot("m3-$p") }
        main { app.ui.panel = null }
    }
}
