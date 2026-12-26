package dev.infina

import org.junit.Assert.*
import org.junit.Test

class PhoneTest {
    private fun p(s: String) = parsePhone(s)?.let { a -> when (a) {
        is PhoneAction.Timer -> "timer ${a.seconds} ${a.label}".trim(); is PhoneAction.Alarm -> "alarm %d:%02d %s".format(a.hour, a.minute, a.label).trim()
        is PhoneAction.Web -> "web ${a.url}"; is PhoneAction.App -> "app ${a.name}"; is PhoneAction.Search -> "search ${a.text}"; is PhoneAction.Map -> "map ${a.place}"
        is PhoneAction.Dial -> "dial ${a.number}"; is PhoneAction.Page -> "page ${a.name}"; is PhoneAction.Event -> "event"; is PhoneAction.Share -> "share"
    } }

    @Test fun plainRequests() {
        assertEquals("timer 600", p("Set a timer for 10 minutes")); assertEquals("timer 5400 pasta", p("set a 1 hour and 30 minutes timer for pasta")); assertEquals("timer 30", p("start timer 30 seconds."))
        assertEquals("alarm 7:30", p("Set an alarm for 7:30")); assertEquals("alarm 19:00", p("wake me up at 7 pm")); assertEquals("alarm 6:15 gym", p("set alarm for 6:15 am for gym"))
        assertEquals("web https://google.com", p("open google.com in browser")); assertEquals("web http://localhost:3000", p("go to localhost:3000")); assertEquals("web https://example.org/c?d", p("Mithu, please open https://example.org/c?d"))
        assertEquals("app WhatsApp", p("open WhatsApp")); assertEquals("search best pizza", p("search for best pizza")); assertEquals("map the airport", p("take me to the airport"))
        assertEquals("dial +49 211 123", p("call +49 211 123")); assertEquals("page wifi", p("open wifi settings"))
    }

    @Test fun restGoesToTheAgent() { for (s in listOf("fix the login test", "call mom", "what is a timer", "set a timer", "remind me in 5 min to eat", "alarm", "")) assertNull(s, p(s)) }

    @Test fun onlyWebAddressesOpen() {
        for (bad in listOf("javascript:alert(1)", "intent://x", "file:///etc", "tel:123", "content://x", "hello", "a b.com")) assertNull(bad, webAddress(bad))
        assertEquals("https://x.dev", webAddress("x.dev")); assertEquals("http://x.dev/a", webAddress("http://x.dev/a"))
    }

    @Test fun commands() {
        fun c(vararg a: String) = parsePhoneCommand(a.toList())
        assertEquals(600, (c("timer", "10m", "tea") as PhoneAction.Timer).seconds); assertEquals(7, (c("alarm", "07:30") as PhoneAction.Alarm).hour)
        assertTrue(c("open", "google.com") is PhoneAction.Web); assertTrue(c("open", "Google", "Maps") is PhoneAction.App)
        for (bad in listOf(arrayOf("dial", "abc"), arrayOf("timer", "soon"), arrayOf("settings", "root"), arrayOf("fly", "x"), arrayOf("open"))) assertNull(bad.joinToString(), c(*bad))
    }
}
