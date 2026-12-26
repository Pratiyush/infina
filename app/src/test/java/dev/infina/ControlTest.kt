package dev.infina

import org.junit.Assert.*
import org.junit.Test

class ControlTest {
    private class Fake : ControlTarget {
        var opened: List<String>? = null; var copied: String? = null; var shown: Panel? = null; val closed = mutableListOf<Int>()
        override fun status() = "Infina: test"
        override fun tabs() = listOf(Triple(1, "bash", false), Triple(2, "claude", true))
        override fun openTab(command: List<String>): Int { opened = command; return 3 }
        override fun selectTab(number: Int) = number in 1..2
        override fun closeTab(number: Int) = (number in 1..2).also { if (it) closed += number }
        override var fontSize = 14
            set(v) { field = FontSize.clamp(v) }
        override fun copy(text: String) { copied = text }
        override fun show(panel: Panel) { shown = panel }
        var alert: String? = null; var tmux = true
        override fun notify(text: String) { alert = text }
        override fun startTmux() = tmux
    }
    private val f = Fake()
    private fun run(vararg a: String) = control(a.toList(), f)

    @Test fun tabs() {
        assertEquals("  1  bash\n* 2  claude\n", run("tab", "list").text)
        assertEquals("Opened terminal 3\n", run("tab", "new", "npm", "run", "a b").text)
        assertEquals(listOf("npm", "run", "a b"), f.opened)
        assertEquals(0, run("tab", "switch", "2").code)
        assertEquals(1, run("tab", "close", "9").code); assertTrue(f.closed.isEmpty())
        assertEquals(2, run("tab", "close").code); assertEquals(2, run("tab", "close", "x").code); assertEquals(2, run("tab").code)
    }

    @Test fun font() {
        assertEquals("Text size 15\n", run("font", "+").text)
        assertEquals("Text size 32\n", run("font", "500").text)
        assertEquals("Text size 14\n", run("font", "reset").text)
        assertEquals(2, run("font", "big").code); assertEquals(2, run("font").code)
    }

    @Test fun copyAndShow() {
        assertEquals(0, run("copy", "hi\nthere").code); assertEquals("hi\nthere", f.copied)
        assertEquals(2, run("copy", "").code)
        assertEquals(0, run("show", "system").code); assertEquals(Panel.System, f.shown)
        assertEquals(2, run("show", "x").code)
    }

    @Test fun notifyAndTmux() {
        assertEquals(0, run("notify", "npm", "finished").code); assertEquals("npm finished", f.alert)
        assertEquals(2, run("notify").code)
        assertEquals(0, run("tmux-host").code); f.tmux = false; assertEquals(1, run("tmux-host").code)
        for (p in Panel.entries) { assertEquals(0, run("show", p.name.lowercase()).code); assertEquals(p, f.shown) }
    }

    @Test fun cleanupTreatsAnythingUnclearAsKept() {
        val c = parseClean("apt\tsafe\t2048\tPackages\tagain\nx\tweird\t1\tX\ty\nbroken line\nw\task\t10\tW\tz\n")
        assertEquals(listOf("safe", "keep", "ask"), c.map { it.kind })
    }

    @Test fun projectNames() {
        for (a in listOf("app", "https://github.com/x/app.git", "https://h/x/app/", "git@h:app.git", "git@h:x/app")) assertEquals(a, "app", projectName(a))
    }

    @Test fun parsesProjects() {
        val p = parseProjects("site\tmain\t3\t1\nnotes\t\t0\t0\n")
        assertEquals(3, p[0].changes); assertTrue(p[0].running); assertEquals("", p[1].branch); assertFalse(p[1].running)
    }

    @Test fun nothingDestructiveIsReachable() {
        for (a in listOf("reset", "uninstall", "exec", "")) assertEquals(2, run(a).code)
        assertEquals(2, control(emptyList(), f).code)
    }

    @Test fun loginCommandPassesArgumentsUntouched() {
        assertEquals(listOf("/bin/bash", "-lc", "\"\$@\"", "infina", "echo", "a; rm b"), loginCommand(listOf("echo", "a; rm b")))
    }

    @Test fun parsesToolsAndSkipsNoise() {
        val t = parseTools("warning: x\ngit\tGit\tinstalled\t1:2.47\t50\tDebian\tVersion control\t\ncodex\tCodex\tabsent\t\t417\tnpm\tAgent\tCareful\n")
        assertEquals(listOf("git", "codex"), t.map { it.id })
        assertTrue(t[0].installed); assertEquals("1:2.47", t[0].version); assertFalse(t[1].installed)
        assertEquals(417, t[1].sizeMb); assertEquals("Careful", t[1].note)
    }
}
