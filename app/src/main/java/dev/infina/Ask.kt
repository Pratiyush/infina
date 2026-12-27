package dev.infina

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import java.util.concurrent.CompletableFuture
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.delay

/** Something an agent wants to do that only the user may allow. */
class Question(val title: String, val detail: String) { val answer = CompletableFuture<Boolean>() }

/** Asks the user on screen, one question at a time. Agents have no way to answer. No answer in time means no. */
class Asker {
    var current by mutableStateOf<Question?>(null)
        private set
    private val main = Handler(Looper.getMainLooper())

    /** Blocking, never on the main thread. */
    @Synchronized fun ask(title: String, detail: String, seconds: Long = 100): Boolean {
        val q = Question(title, detail)
        main.post { current = q }
        return try { q.answer.get(seconds, TimeUnit.SECONDS) } catch (e: Exception) { false } finally { main.post { if (current === q) current = null } }
    }
}

/** What reaches a person or uses an address book. Those are never done for an agent without the user's own tap. */
fun PhoneAction.reachesSomeone() = when (this) {
    is PhoneAction.Dial, is PhoneAction.Contact, is PhoneAction.Email, is PhoneAction.Sms, is PhoneAction.WhatsApp, is PhoneAction.Share, is PhoneAction.Event -> true
    is PhoneAction.Timer, is PhoneAction.Alarm, is PhoneAction.Web, is PhoneAction.App, is PhoneAction.Search, is PhoneAction.Map, is PhoneAction.Page, is PhoneAction.Clock -> false
}

/** Exactly what will happen, for the question. */
fun PhoneAction.question(context: Context): Pair<String, String> = when (this) {
    is PhoneAction.Dial -> context.getString(R.string.ask_dial) to number
    is PhoneAction.Contact -> context.getString(R.string.ask_dial) to name
    is PhoneAction.Email -> context.getString(R.string.ask_email) to listOf(to, subject, text).filter { it.isNotBlank() }.joinToString("\n\n")
    is PhoneAction.Sms -> context.getString(R.string.ask_sms) to "$number\n\n$text"
    is PhoneAction.WhatsApp -> context.getString(R.string.ask_whatsapp) to "$number\n\n$text"
    is PhoneAction.Share -> context.getString(R.string.ask_share) to text
    is PhoneAction.Event -> context.getString(R.string.ask_event) to title
    else -> "" to ""
}

@Composable
internal fun AskDialog(app: InfinaApp) {
    val q = app.asker.current ?: return
    // A tap meant for something else must not count, so the buttons wake up a moment later.
    var awake by remember(q) { mutableStateOf(false) }
    LaunchedEffect(q) { delay(700); awake = true }
    Dialog({ q.answer.complete(false) }) {
        Column(Modifier.fillMaxWidth().clip(CardShape).background(Palette.bar).padding(20.dp), Arrangement.spacedBy(14.dp)) {
            Note(q.title, Palette.text, 18, lines = 3)
            Column(Modifier.fillMaxWidth().heightIn(max = 280.dp).clip(ButtonShape).background(Palette.key).verticalScroll(rememberScrollState()).padding(14.dp)) { Note(q.detail, Palette.text, 15, lines = 200) }
            Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp, androidx.compose.ui.Alignment.End)) {
                TextButton(stringResource(R.string.ask_no), Palette.danger) { q.answer.complete(false) }
                MainButton(stringResource(R.string.ask_yes)) { if (awake) q.answer.complete(true) }
            }
        }
    }
}
