package dev.infina

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReachTest {
    @get:Rule val dir = TemporaryFolder()
    private fun p(s: String, vararg known: String) = parseReach(s, known.toSet())?.let { "${if (it.question == null) "call" else "ask"} ${it.who}${it.question?.takeIf(String::isNotEmpty)?.let { q -> " [$q]" + if (it.plain) "!" else "" }.orEmpty()}" } ?: "-"

    @Test fun whatPeopleSay() {
        val wanted = mapOf(
            "call my wife" to "call wife", "Call mom" to "call mom", "please call Anna Schmidt" to "call Anna Schmidt", "call 0211 123456" to "call 0211 123456", "call +49 151 2345678." to "call +49 151 2345678",
            "ask my wife where she is" to "ask wife", "Ask my wife where is she?" to "ask wife", "where is my wife?" to "ask wife", "where's my wife right now" to "ask wife", "ask Tom where he is now" to "ask Tom",
            "ask my wife: do we need milk?" to "ask wife [do we need milk]", "message my wife I am late" to "ask wife [I am late]!", "tell my mom that dinner was great" to "ask mom [Dinner was great]!", "text my wife: home at 7" to "ask wife [Home at 7]!", "call my Wi-Fi" to "call wife", "ask my wifi where she is" to "ask wife",
        )
        for ((said, want) in wanted) assertEquals(said, want, p(said))
        assertEquals("a name used before", "ask anna", p("where is anna", "anna")); assertEquals("ask anna schmidt [I am here]!", p("message anna schmidt I am here", "anna", "anna schmidt"))
    }
    @Test fun everythingElseIsLeftAlone() {
        for (s in listOf("where is the config file", "where is my phone", "where is my wifi password", "where is Berlin", "call the api", "call this function", "ask claude where it is", "ask my wife if she wants pizza", "call my wife and ask when she is home", "tell my wife to buy milk", "message Bob I am late", "tell me a joke", "write a test", "calling my wife", "")) assertEquals(s, "-", p(s))
    }
    @Test fun remembersPeople() {
        val people = People(dir.root); assertNull(people.number("wife"))
        people.remember("Wife", "+49 151 0000001"); people.remember("mom", "030 1234567"); people.remember("wife", "+49 151 0000002")
        assertEquals("+49 151 0000002", people.number("WIFE")); assertEquals("030 1234567", people.number("mom")); assertEquals(2, people.all().size)
        assertEquals("0211 123", people.number("0211 123")); people.remember("x=y\nz", "030 1"); assertEquals(3, people.all().size)
    }
    @Test fun onlyAnswersFromPeopleWhoWereAsked() {
        val now = 100_000_000L; val list = listOf(Asked("wife", "0151 23456789", "Where?", now - 1000), Asked("tom", "030 7654321", "When?", now - 90_000_000))
        assertEquals("At home", answered(list, "+4915123456789", "At\u0007 home\n", now)!![0].reply)
        assertNull("a stranger", answered(list, "+4917011112222", "Your code is 1234", now)); assertNull("too old", answered(list, "0307654321", "x", now))
        assertNull("a bank name", answered(list, "BANK", "Your code is 1234", now)); assertNull("answered already", answered(answered(list, "015123456789", "a", now)!!, "015123456789", "b", now))
    }
}
