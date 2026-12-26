package dev.infina

import java.io.File
import org.junit.Assert.*
import org.junit.Test

class ThemeTest {
    private val shipped = File("src/main/assets/guest/themes").listFiles()!!.map { Theme.parse(it.name, File(it, "colors.toml").readText())!! }

    @Test fun everyShippedThemeIsReadable() {
        assertTrue(shipped.size >= 10)
        for (t in shipped) for (g in t.grounds) {
            assertTrue("${t.id} text", contrast(t.text, g) >= 7.0 || t.text == 0xFFFFFF || t.text == 0)
            for ((n, c) in mapOf("dim" to t.dim, "accent" to t.accent, "good" to t.good, "warning" to t.warning, "danger" to t.danger))
                assertTrue("${t.id} $n ${contrast(c, g)}", contrast(c, g) >= 4.5)
        }
        for (t in shipped) assertTrue("${t.id} button", contrast(t.onAccent, t.accent) >= 4.5)
    }

    @Test fun terminalGetsEveryColourUnchanged() {
        val p = shipped.first { it.id == "tokyo-night" }.terminal()
        assertEquals("#1a1b26", p["background"]); assertEquals("#f7768e", p["color1"]); assertEquals("#c0caf5", p["color15"])
        for (t in shipped) for (i in 0..15) assertTrue(Regex("#[0-9a-f]{6}").matches(t.terminal()["color$i"] as String))
    }

    @Test fun lightAndDark() {
        assertTrue(shipped.first { it.id == "catppuccin-latte" }.isLight); assertFalse(shipped.first { it.id == "nord" }.isLight)
        assertTrue(Theme.parse("x", "background = \"#ffffff\"\nforeground = \"#000000\"")!!.isLight)
    }

    @Test fun rejectsWhatIsNotATheme() {
        for (bad in listOf("", "hello", "background = \"red\"\nforeground = \"#000000\"", "background = \"#fff\"")) assertNull(bad, Theme.parse("x", bad))
        val t = Theme.parse("my_cool-theme", "background = \"#000000\" # c\nforeground = \"#ffffff\"\nevil = \"\$(rm -rf /)\"")!!
        assertEquals("My Cool Theme", t.name)
    }

    @Test fun contrastMatchesTheStandard() { assertEquals(21.0, contrast(0, 0xFFFFFF), 0.01); assertEquals(1.0, contrast(0x777777, 0x777777), 0.001) }

    private val words = object : PetWords {
        override fun low(freeMb: Long) = "low"; override fun crowded(processes: Int) = "crowded"; override fun working(project: String, programs: String) = "$project:$programs"
        override fun idle(project: String) = "$project idle"; override fun stopped(projects: String) = "stopped $projects"; override fun quiet() = "quiet"
        override fun greeting(hour: Int) = "hi"; override val tips = listOf("a"); override val woken = listOf("ouch")
    }

    @Test fun parrotBriefsMostUrgentFirst() {
        val running = parseRunning("site\tclaude\nsite\tbash\nsite\tnode\nnotes\tbash\n\nbroken")
        assertEquals(listOf("site" to listOf("claude", "node"), "notes" to emptyList()), running)
        assertEquals(listOf("low", "crowded", "stopped x, y", "site:claude + node", "notes idle"), briefing(Situation(10, 300, 25, running, listOf("x", "y")), words))
        assertEquals(listOf("quiet"), briefing(Situation(10, 9000, 3, emptyList(), emptyList()), words))
        assertEquals(listOf(true, false, false, true), (1..4).map { grumbles(true, it) }); assertFalse(grumbles(false, 1))
        assertTrue(isPetAsleep(23) && isPetAsleep(2)); assertFalse(isPetAsleep(6) || isPetAsleep(22))
    }
}
