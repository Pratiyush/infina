package dev.infina

import java.util.Calendar
import org.junit.Assert.*
import org.junit.Test

class PhoneTest {
    /** A Sunday at 14:00, so results do not depend on when the test runs. */
    private val now = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 27, 14, 0, 0); set(Calendar.MILLISECOND, 0) }.timeInMillis
    private fun p(s: String): String {
        parseReminder(s, now)?.let { return "remind ${(it.at - now) / 60000}m ${it.text}" }
        return when (val a = parsePhone(s, now)) {
            null -> "agent"
            is PhoneAction.Timer -> "timer ${a.seconds} ${a.label}".trim(); is PhoneAction.Alarm -> "alarm %d:%02d %s".format(a.hour, a.minute, a.label).trim()
            is PhoneAction.Web -> "web ${a.url}"; is PhoneAction.App -> "app ${a.name}"; is PhoneAction.Search -> "search ${a.text}"; is PhoneAction.Map -> "map ${a.place}"
            is PhoneAction.Dial -> "dial ${a.number}"; is PhoneAction.Page -> "page ${a.name}"; is PhoneAction.Contact -> "contact ${a.name}"; is PhoneAction.Clock -> "clock"
            is PhoneAction.Event -> "event"; is PhoneAction.Share -> "share"; is PhoneAction.Email -> "email"; is PhoneAction.Sms -> "sms"; is PhoneAction.WhatsApp -> "whatsapp"
        }
    }

    /** What people say, and what must happen. Add the phrase here first when one goes wrong. */
    private fun check(table: String) {
        val wrong = table.trimIndent().lines().filter { it.isNotBlank() }.mapNotNull { l ->
            val (said, want) = l.split("=>").map { it.trim() }
            p(said).takeIf { it != want }?.let { "\"$said\": wanted [$want], got [$it]" }
        }
        assertTrue(wrong.joinToString("\n", "\n"), wrong.isEmpty())
    }

    @Test fun timers() = check("""
        set timer 10 minutes => timer 600
        Set a timer for 10 minutes. => timer 600
        timer 5 min => timer 300
        5 minute timer => timer 300
        set a timer of 10 minutes => timer 600
        set a 5-minute timer => timer 300
        set a timer for ten minutes => timer 600
        set a timer for twenty five minutes => timer 1500
        set a timer for forty-five seconds => timer 45
        set a timer for half an hour => timer 1800
        set a timer for an hour => timer 3600
        set a timer for an hour and a half => timer 5400
        set timer for 1 minute 30 seconds => timer 90
        Set a timer for 1 hour and 15 minutes => timer 4500
        can you please set a timer for 3 minutes for tea => timer 180 tea
        hey Mithu, set a timer for 3 minutes please => timer 180
    """)

    @Test fun alarms() = check("""
        set an alarm for 7 => alarm 7:00
        set alarm at 7 am => alarm 7:00
        alarm 6:30 => alarm 6:30
        wake me at 6:30 => alarm 6:30
        wake me up at 7 a.m. => alarm 7:00
        wake me up at seven am => alarm 7:00
        set an alarm for 7:30 p.m. => alarm 19:30
        set alarm for 7:30 tomorrow => alarm 7:30
        wake me up tomorrow at 6 am => alarm 6:00
        set an alarm for 8 pm tomorrow => clock
        set alarm for 6:15 am for gym => alarm 6:15 gym
        show my alarms => clock
        set an alarm for 99 => agent
        set an alarm for 13 pm => agent
    """)

    @Test fun reminders() = check("""
        remind me in ten minutes to drink water => remind 10m drink water
        remind me to drink water in 10 minutes => remind 10m drink water
        remind me in half an hour to stretch => remind 30m stretch
        remind me at 7 pm to call mom => remind 300m call mom
        remind me to call mom at 7 pm => remind 300m call mom
        remind me to call mom at 18:30 => remind 270m call mom
        remind me tomorrow to pay rent => remind 1140m pay rent
        remind me to pay rent tomorrow => remind 1140m pay rent
        remind me tomorrow at 4 pm to pay rent => remind 1560m pay rent
        remind me to meet Sam in the park at 4 pm => remind 120m meet Sam in the park
        remind 20m tea => remind 20m tea
        remind me to breathe => agent
    """)

    @Test fun opening() = check("""
        open google => app google
        open google.com => web https://google.com
        open google dot com => web https://google.com
        open google.com in the browser please => web https://google.com
        open google.com in browser => web https://google.com
        go to github.com => web https://github.com
        open localhost:3000 => web http://localhost:3000
        open https://example.org/c?d => web https://example.org/c?d
        open youtube => app youtube
        open the camera => app camera
        open chrome browser => app chrome
        launch the WhatsApp app => app WhatsApp
        open settings => app settings
        open wifi settings => page wifi
        open Wi-Fi settings => page wifi
        open bluetooth settings => page bluetooth
    """)

    @Test fun findingAndCalling() = check("""
        search for best pizza near me => search best pizza near me
        google weather in berlin => search weather in berlin
        search the web for kotlin code style => search kotlin code style
        search youtube for lofi => web https://www.youtube.com/results?search_query=lofi
        search for lofi beats on youtube => web https://www.youtube.com/results?search_query=lofi+beats
        navigate to berlin => map berlin
        directions to the train station => map train station
        take me home => map home
        call 0211 123456 => dial 0211 123456
        call mom => contact mom
    """)

    /** A wrong guess is worse than none: these are work, for the agent. */
    @Test fun workGoesToTheAgent() = check("""
        fix the login test => agent
        start working on the login page => agent
        open a pull request for this branch => agent
        start the server => agent
        start the dev server => agent
        open the readme and fix the typo => agent
        launch a new agent => agent
        show me the logs => agent
        set the theme to nord => agent
        search the code for todo comments => agent
        search for unused functions in this project => agent
        call the api and print the result => agent
        call the function twice => agent
        write a timer app in kotlin => agent
        add an alarm feature => agent
        set a timer => agent
        what is a timer => agent
        find the bug => agent
        run the tests => agent
    """)

    @Test fun onlyWebAddressesOpen() {
        for (bad in listOf("javascript:alert(1)", "intent://x", "file:///etc", "tel:123", "content://x", "hello", "a b.com")) assertNull(bad, webAddress(bad))
        assertEquals("https://x.dev", webAddress("x.dev")); assertEquals("http://x.dev/a", webAddress("http://x.dev/a"))
    }

    @Test fun appsMatchClosely() {
        val apps = listOf("Google Play Store", "Google", "Chrome", "Samsung Notes", "WhatsApp Business", "WhatsApp", "My Files", "YouTube Music", "YouTube", "Home Server Pro")
        fun n(s: String) = named(apps, s) { it }
        assertEquals("Google", n("google")); assertEquals("WhatsApp", n("whats app")); assertEquals("YouTube", n("youtube")); assertEquals("Samsung Notes", n("notes"))
        assertEquals("My Files", n("my files")); assertNull(n("server")); assertNull(n("page")); assertNull(n("")); assertNull(n("hr"))
    }

    @Test fun commands() {
        fun c(vararg a: String) = parsePhoneCommand(a.toList())
        assertEquals(600, (c("timer", "10m", "tea") as PhoneAction.Timer).seconds); assertEquals(7, (c("alarm", "07:30") as PhoneAction.Alarm).hour)
        (c("email", "sam@example.org", "Hi there", "See", "you") as PhoneAction.Email).let { assertEquals("sam@example.org|Hi there|See you", "${it.to}|${it.subject}|${it.text}") }
        assertNull("no hidden receivers", c("email", "sam@example.org?bcc=x@y.zz", "s", "t")); assertNull(c("email", "a@b.cc,d@e.ff", "s", "t")); assertNull(c("sms", "mom", "hi"))
        assertEquals("hi you", (c("sms", "+49 151 1", "hi", "you") as PhoneAction.Sms).text)
        assertEquals("0151 2345678", (c("whatsapp", "0151 2345678", "Bin", "gleich", "da") as PhoneAction.WhatsApp).number); assertNull(c("whatsapp", "Anna", "hi"))
        assertTrue(c("open", "google.com") is PhoneAction.Web); assertTrue(c("open", "Google", "Maps") is PhoneAction.App)
        for (bad in listOf(arrayOf("dial", "abc"), arrayOf("timer", "soon"), arrayOf("settings", "root"), arrayOf("fly", "x"), arrayOf("open"))) assertNull(bad.joinToString(), c(*bad))
    }
}
