package dev.infina

import org.junit.Assert.assertEquals
import org.junit.Test

class StartTest {
    @Test fun namesComeFromTheTask() {
        val first = { l: List<String> -> l.first() }
        assertEquals("weather-app-kotlin", suggestFolder("Please build me a weather app in Kotlin", emptySet(), first))
        assertEquals("login-test", suggestFolder("fix the login test", emptySet(), first)); assertEquals("login-test-3", suggestFolder("fix the login test", setOf("login-test", "login-test-2"), first))
        assertEquals("amber-beacon", suggestFolder(null, emptySet(), first)); assertEquals("amber-beacon-2", suggestFolder("मेरी मदद करो", setOf("amber-beacon"), first))
    }
    @Test fun typedNamesAreMadeSafe() {
        assertEquals("My-new-app", folderName(" My new app ")); assertEquals("etcpasswd", folderName("../../etc/passwd")); assertEquals("", folderName("...")); assertEquals("rf", folderName("-rf")); assertEquals("v1.2_x", folderName("v1.2_x"))
    }
}
