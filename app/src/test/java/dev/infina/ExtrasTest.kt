package dev.infina

import java.util.Calendar
import org.junit.Assert.*
import org.junit.Test

class ExtrasTest {
    private val now = Calendar.getInstance().apply { set(2026, 11, 26, 14, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
    private fun minutes(t: Long?) = t?.let { (it - now) / 60000 }

    @Test fun times() {
        assertEquals(20L, minutes(parseWhen("20m", now))); assertEquals(90L, minutes(parseWhen("1h30m", now))); assertEquals(120L, minutes(parseWhen("2 hours", now)))
        assertEquals(270L, minutes(parseWhen("18:30", now))); assertEquals(270L, minutes(parseWhen("6:30 pm", now)))
        assertEquals("already past, so tomorrow", 23 * 60L, minutes(parseWhen("13:00", now)))
        for (bad in listOf("", "soon", "25:00", "0m", "9999d", "20", "10:75")) assertNull(bad, parseWhen(bad, now))
    }

    @Test fun reminders() {
        fun p(s: String) = parseReminder(s, now)?.let { minutes(it.at) to it.text }
        assertEquals(20L to "call home", p("remind me in 20 min to call home")); assertEquals(270L to "call home", p("Remind me to call home at 18:30"))
        assertEquals(5L to "tea", p("remind 5m tea")); assertEquals(60L to "push the branch", p("remind me to push the branch in 1 hour")); assertEquals(90L to "eat", p("remind me in 1h 30m to eat"))
        for (no in listOf("open maps", "remind me", "remind me to call home", "in 20 min")) assertNull(no, parseReminder(no, now))
    }

    @Test fun webAppsAreOnlyWebAddresses() {
        val a = parseWebApps("Docs\thttps://docs.x/y\nBad\tintent://evil\nJs\tjavascript:alert(1)\nTel\ttel:123\nDocs\thttps://other\nLocal\thttp://localhost:3000\nbroken\n")
        assertEquals(listOf("Docs", "Local"), a.map { it.name }); assertEquals("https://docs.x/y", a[0].url)
    }

    @Test fun barChoosesBetweenAppsAndAgent() {
        assertFalse(isForAgent("camera", 1)); assertFalse(isForAgent("google maps", 2)); assertFalse(isForAgent(" ", 0))
        assertTrue(isForAgent("fix the failing login test", 3)); assertTrue(isForAgent("zzz", 0))
    }

    @Test fun newShortcuts() {
        assertEquals(Action.Menu, shortcut(android.view.KeyEvent.KEYCODE_P, true, true, false)); assertEquals(Action.Quake, shortcut(android.view.KeyEvent.KEYCODE_GRAVE, true, false, false))
        assertNull(shortcut(android.view.KeyEvent.KEYCODE_P, true, false, false)); assertNull(shortcut(android.view.KeyEvent.KEYCODE_H, true, false, false))
    }
}
