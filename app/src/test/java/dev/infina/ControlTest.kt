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
        override fun themes() = listOf("nord", "gruvbox")
        override var theme = "nord"
        override fun setTheme(id: String) = (id in themes()).also { if (it) theme = id }
        override fun fonts() = listOf("a", "b")
        override var font = "a"
        override fun setFont(name: String) = (name in fonts()).also { if (it) font = name }
        override fun setWallpaper(name: String) = name in Wallpaper.CHOICES
        val asked = mutableListOf<Pair<Long, String>>()
        override fun remind(at: Long, text: String) { asked += at to text }
        override fun reminders() = asked
        override fun reloadWebApps() {}
        var yes = true; var asked2 = 0
        override fun ask(action: PhoneAction): Boolean { asked2++; return yes }
        override fun askContact(name: String): Boolean { asked2++; return yes }
        var reached: Reach? = null
        override fun reach(r: Reach): Reply { reached = r; return Reply(0, "ok\n") }
        override fun asked() = listOf(Asked("wife", "+491510000000", "Where are you?", 0, "At home", 5))
        override var contactsAllowed = false
        override fun contacts(name: String): List<ContactEntry>? = listOf(ContactEntry("Anna", "phone", "0151 2345678"))
        var did: PhoneAction? = null; override var onScreen = true
        override fun phone(action: PhoneAction): String? { did = action; return "done" }
        var said = ""; var called = ""; var visible = true
        override fun petSay(text: String) { said = text }
        override fun petName(name: String) { called = name }
        override fun petShow(on: Boolean) { visible = on }
        var talks = true
        override fun petTalk(on: Boolean) { talks = on }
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

    @Test fun themeAndPet() {
        assertEquals("nord\n", run("theme").text); assertEquals("* nord\n  gruvbox\n", run("theme", "list").text)
        assertEquals("gruvbox\n", run("theme", "next").text); assertEquals("nord\n", run("theme", "next").text)
        assertEquals(1, run("theme", "set", "../x").code); assertEquals(0, run("theme", "set", "gruvbox").code); assertEquals("gruvbox", f.theme)
        run("pet", "say", "hello", "there"); assertEquals("hello there", f.said)
        run("pet", "name", "Kiwi"); assertEquals("Kiwi", f.called); run("pet", "hide"); assertFalse(f.visible); run("pet", "mute"); assertFalse(f.talks); assertEquals(2, run("pet", "fly").code)
    }

    @Test fun fontWallpaperRemind() {
        assertEquals("* a\n  b\n", run("font", "list").text); assertEquals(0, run("font", "set", "b").code); assertEquals("b", f.font); assertEquals(1, run("font", "set", "zz").code)
        assertEquals(0, run("wallpaper", "jungle").code); assertEquals(2, run("wallpaper", "../x").code)
        assertEquals("No reminders\n", run("remind").text); assertEquals(0, run("remind", "20m", "drink", "tea").code); assertEquals("drink tea", f.asked[0].second)
        assertEquals(2, run("remind", "soon", "x").code); assertEquals(2, run("remind", "20m").code)
    }

    @Test fun projectNames() {
        for (a in listOf("app", "https://github.com/x/app.git", "https://h/x/app/", "git@h:app.git", "git@h:x/app")) assertEquals(a, "app", projectName(a))
    }

    @Test fun parsesUsageAndKnowsWhenItIsOutdated() {
        val u = parseUsage("claude\t5 hours\t24\t2000\t1000\nclaude\t7 days\t104\t0\t1000\nbad\tx\ty\tz\tw\nshort\n")
        assertEquals(2, u.size); assertEquals(76, u[0].leftPercent); assertEquals(0, u[1].leftPercent)
        assertFalse(u[0].isOver(1999)); assertTrue(u[0].isOver(2000)); assertFalse(u[1].isOver(9999))
    }

    @Test fun parsesAgents() {
        val a = parseAgents("claude\t1\t1\ncodex\t0\t0\n")
        assertTrue(a[0].installed && a[0].isDefault); assertFalse(a[1].installed || a[1].isDefault)
    }

    @Test fun parsesProjects() {
        val p = parseProjects("site\tmain\t3\t1\t\nnotes\t\t0\t0\tclaude,codex\n")
        assertEquals(3, p[0].changes); assertTrue(p[0].running); assertEquals("", p[1].branch); assertFalse(p[1].running)
        assertEquals(emptyList<String>(), p[0].resumable); assertEquals(listOf("claude", "codex"), p[1].resumable)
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

    /** An agent may prepare a call or message, but only the user's own tap lets it through. */
    @Test fun nothingReachesAPersonWithoutAYes() {
        for (c in listOf(listOf("dial", "030 1234567"), listOf("sms", "0151 2345678", "hi"), listOf("whatsapp", "0151 2345678", "hi"), listOf("email", "a@b.cc", "s", "t"), listOf("share", "x"), listOf("event", "x"))) {
            val t = Fake().apply { yes = false }
            assertEquals(c.toString(), 1, control(listOf("phone") + c, t).code); assertNull(c.toString(), t.did); assertEquals(1, t.asked2)
            t.yes = true; assertEquals(0, control(listOf("phone") + c, t).code); assertNotNull(t.did)
        }
        val t = Fake(); control(listOf("phone", "timer", "5m"), t); assertEquals("a timer needs no question", 0, t.asked2)
    }
    @Test fun contactsNeedTheSwitchAndAYes() {
        val t = Fake(); assertEquals(1, control(listOf("contacts", "find", "Anna"), t).code); assertEquals("off means no question either", 0, t.asked2)
        t.contactsAllowed = true; t.yes = false; assertEquals(1, control(listOf("contacts", "find", "Anna"), t).code)
        t.yes = true; assertTrue(control(listOf("contacts", "find", "Anna"), t).text.contains("0151")); assertEquals(2, control(listOf("contacts", "list"), t).code); assertEquals(2, control(listOf("contacts", "find", "%"), t).code)
    }
}
