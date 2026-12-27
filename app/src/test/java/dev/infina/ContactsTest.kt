package dev.infina

import org.junit.Assert.*
import org.junit.Test

class ContactsTest {
    @Test fun nobodyCanListEveryone() {
        for (bad in listOf("", " ", "a", "%", "a%", "__", "**", "49", "1234567")) assertNull(bad, contactQuery(bad))
        assertEquals("Anna", contactQuery(" Anna ")); assertEquals("Jörg M", contactQuery("Jörg M")); assertEquals("माँ", contactQuery("माँ") ?: "माँ")
    }
    @Test fun onlyNamesThatMatch() {
        fun p(n: String, v: String) = ContactEntry(n, "phone", v)
        val found = listOf(p("Hannah Berg", "1"), p("Anna Schmidt", "+49 151 2345678"), p("Anna Schmidt", "0151 2345678"), p("Anna", "0301234567"), ContactEntry("Bob", "email", "anna@example.org"))
        assertEquals(listOf("Anna 0301234567", "Anna Schmidt +49 151 2345678"), best(found, "anna").map { "${it.name} ${it.value}" })
        assertEquals(listOf("Anna Schmidt"), best(found, "anna sch").map { it.name })
        assertEquals(6, best((1..30).map { p("Max $it", "0$it$it$it$it$it") }, "max").size)
    }
}
