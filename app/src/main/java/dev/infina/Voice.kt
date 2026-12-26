package dev.infina

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.util.Log

/**
 * The parrot's voice, from the text-to-speech engine already on the phone. Silent when the phone is on
 * silent or vibrate, or while a call or music is playing. Main thread only.
 */
class Voice(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var waiting: String? = null
    private val audio = context.getSystemService(AudioManager::class.java)

    private fun mayTalk() = audio.ringerMode == AudioManager.RINGER_MODE_NORMAL && audio.mode == AudioManager.MODE_NORMAL && !audio.isMusicActive

    fun say(text: String) {
        if (!mayTalk()) return
        val t = tts
        if (t == null) {
            waiting = text
            tts = TextToSpeech(context) { status -> start(status == TextToSpeech.SUCCESS) }
        } else if (ready) t.speak(text, TextToSpeech.QUEUE_FLUSH, null, "parrot") else waiting = text
    }

    private fun start(works: Boolean) {
        val t = tts ?: return
        if (!works) { Log.i("Infina", "no text-to-speech engine"); return }
        t.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        // The words are in the app's language, which can differ from the phone's.
        val locale = context.resources.configuration.locales[0]
        if (t.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE) t.language = locale
        t.setPitch(1.75f)
        t.setSpeechRate(1.12f)
        ready = true
        waiting?.let(::say)
        waiting = null
    }

    fun hush() { tts?.stop() }
    /** Lets go of the engine while the home screen is not showing. */
    fun close() { tts?.shutdown(); tts = null; ready = false; waiting = null }
}

/** Grumbles when woken, but not on every single visit. */
fun grumbles(asleep: Boolean, visit: Int) = asleep && visit % 3 == 1
