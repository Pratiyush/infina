package dev.infina

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchTest {
    private val apps = listOf("Calendar", "Camera", "Google Maps", "Maps Go", "Play Store", "Roadmap", "नोट्स")
    private fun s(q: String) = search(apps, q) { it }

    @Test fun emptyKeepsOrder() { assertEquals(apps, s("")); assertEquals(apps, s("  ")) }
    @Test fun bestMatchFirst() = assertEquals(listOf("Maps Go", "Google Maps", "Roadmap"), s("map"))
    @Test fun initials() = assertEquals("Play Store", s("ps").first())
    @Test fun ignoresCaseAndSpaces() = assertEquals(listOf("Calendar", "Camera"), s(" CA"))
    @Test fun otherScripts() = assertEquals(listOf("नोट्स"), s("नो"))
    @Test fun nothing() = assertEquals(emptyList<String>(), s("zzz"))
}
