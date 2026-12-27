package dev.infina

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.util.Log
import java.util.Locale

/** One voice of the phone's speech engine. */
class VoiceChoice(val name: String, val language: String, val country: String, val quality: Int, val online: Boolean, val installed: Boolean)

/**
 * The voices to offer for a language, best first. Online voices are left out: they would send what the
 * parrot says, which can name projects, to a company.
 */
fun voicesFor(all: List<VoiceChoice>, language: String, country: String) = all.filter { it.language == language && !it.online && it.installed }
    .sortedWith(compareByDescending<VoiceChoice> { it.quality }.thenByDescending { it.country == country }.thenBy { it.name })

/**
 * The parrot's voice, from the text-to-speech engine already on the phone. Silent when the phone is on
 * silent or vibrate, or while a call or music is playing. Main thread only.
 */
class Voice(private val context: Context) {
    private var tts: TextToSpeech? = null
    private var ready = false
    private var waiting: (() -> Unit)? = null
    private val audio = context.getSystemService(AudioManager::class.java)
    private val prefs = context.getSharedPreferences("voice", Context.MODE_PRIVATE)
    // The words are in the app's language, which can differ from the phone's.
    private val locale: Locale get() = context.resources.configuration.locales[0]

    private fun mayTalk() = audio.ringerMode == AudioManager.RINGER_MODE_NORMAL && audio.mode == AudioManager.MODE_NORMAL && !audio.isMusicActive

    fun say(text: String) { if (mayTalk()) whenReady { speak(text) } }

    /** Switches to the next voice and lets it introduce itself. Heard on silent too, as it was just asked for. [done] gets its place, or 0 of 0. */
    fun next(sample: String, done: (Int, Int) -> Unit) {
        if (audio.mode != AudioManager.MODE_NORMAL) return
        whenReady {
            val list = choices()
            val at = if (list.isEmpty()) -1 else (list.indexOfFirst { it.name == chosen(list)?.name } + 1) % list.size
            if (at >= 0) { prefs.edit().putString(locale.language, list[at].name).apply(); use(list[at]) }
            speak(sample)
            done(at + 1, list.size)
        }
    }

    private fun speak(text: String) { tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "parrot") }

    private fun whenReady(then: () -> Unit) {
        if (ready) return then()
        waiting = then
        if (tts == null) {
            // Google's engine sounds more natural than most makers' own. Without it, the phone's default is used.
            val google = runCatching { context.packageManager.getPackageInfo(GOOGLE, 0) }.isSuccess
            tts = TextToSpeech(context, { status -> start(status == TextToSpeech.SUCCESS) }, if (google) GOOGLE else null)
        }
    }

    private fun choices() = voicesFor(
        runCatching { tts?.voices }.getOrNull().orEmpty().map {
            VoiceChoice(it.name, it.locale.language, it.locale.country, it.quality, it.isNetworkConnectionRequired, TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED !in it.features.orEmpty())
        }, locale.language, locale.country,
    )
    private fun chosen(list: List<VoiceChoice>) = prefs.getString(locale.language, null).let { saved -> list.firstOrNull { it.name == saved } } ?: list.firstOrNull()
    private fun use(v: VoiceChoice) { tts?.let { t -> t.voices?.firstOrNull { it.name == v.name }?.let(t::setVoice) } }

    private fun start(works: Boolean) {
        val t = tts ?: return
        if (!works) { Log.i("Infina", "no text-to-speech engine"); return }
        t.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ASSISTANT).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
        if (t.isLanguageAvailable(locale) >= TextToSpeech.LANG_AVAILABLE) t.language = locale
        chosen(choices())?.let(::use)
        // A little higher than a person. Much more than this distorts a natural voice.
        t.setPitch(1.2f)
        t.setSpeechRate(1.0f)
        ready = true
        waiting?.invoke()
        waiting = null
    }

    fun hush() { tts?.stop() }
    /** Lets go of the engine while the home screen is not showing. */
    fun close() { tts?.shutdown(); tts = null; ready = false; waiting = null }

    private companion object { const val GOOGLE = "com.google.android.tts" }
}

/** Grumbles when woken, but not on every single visit. */
fun grumbles(asleep: Boolean, visit: Int) = asleep && visit % 3 == 1
