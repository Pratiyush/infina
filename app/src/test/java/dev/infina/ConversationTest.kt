package dev.infina

import org.junit.Assert.assertEquals
import org.junit.Test

class ConversationTest {
    @Test fun readsTheList() {
        val c = parseConversations("site\tclaude\tab12-cd\t1798300000\tFix the login\nsite\tagy\tx-1234567\t1798200000\t-\nbroken line\nsite\tcodex\tid\tnotatime\tx\n")
        assertEquals(listOf("claude", "agy"), c.map { it.agent })
        assertEquals("Fix the login", c[0].title)
        assertEquals("a conversation without a known name", "", c[1].title)
    }
}
