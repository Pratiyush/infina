package dev.infina

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceTest {
    private fun v(name: String, lang: String = "de", country: String = "DE", quality: Int = 300, online: Boolean = false, installed: Boolean = true) = VoiceChoice(name, lang, country, quality, online, installed)
    @Test fun bestVoiceOnThePhoneComesFirst() {
        val all = listOf(v("plain"), v("good", quality = 400), v("austria", country = "AT", quality = 400), v("cloud", quality = 500, online = true), v("missing", quality = 500, installed = false), v("hindi", lang = "hi", country = "IN"))
        assertEquals(listOf("good", "austria", "plain"), voicesFor(all, "de", "DE").map { it.name })
        assertEquals(listOf("hindi"), voicesFor(all, "hi", "IN").map { it.name })
        assertEquals(emptyList<String>(), voicesFor(all, "fr", "FR").map { it.name })
    }
}
