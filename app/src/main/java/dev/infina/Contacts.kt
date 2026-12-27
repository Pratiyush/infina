package dev.infina

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Email
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** One way to reach someone. [kind] is "phone" or "email". */
class ContactEntry(val name: String, val kind: String, val value: String)

/** A name to look up, or null. Two letters at least, so nobody can page through the whole address book. */
fun contactQuery(text: String): String? = text.trim().take(60).takeIf { t -> t.count { it.isLetter() } >= 2 && t.none { it in "%_*?" } }

/**
 * Looks up people by name. Off until the user turns it on in System, because what an agent finds goes to the
 * company behind that agent. There is no way to list everyone.
 */
class Contacts(private val context: Context) {
    private val prefs = context.getSharedPreferences("contacts", Context.MODE_PRIVATE)
    private var wanted by mutableStateOf(prefs.getBoolean("on", false))
    fun allowed() = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
    val enabled get() = wanted && allowed()
    fun enable(on: Boolean) { wanted = on; prefs.edit().putBoolean("on", on).apply() }

    /** Blocking. Null when it is off. At most [MAX] results, the best match first. */
    fun find(name: String): List<ContactEntry>? {
        if (!enabled) return null
        val q = contactQuery(name) ?: return emptyList()
        fun read(uri: Uri, kind: String, who: String, value: String) = context.contentResolver.query(Uri.withAppendedPath(uri, Uri.encode(q)), arrayOf(who, value), null, null, null)?.use { c ->
            buildList { while (c.moveToNext() && size < 40) add(ContactEntry(c.getString(0).orEmpty(), kind, c.getString(1).orEmpty())) }
        }.orEmpty()
        return best(read(Phone.CONTENT_FILTER_URI, "phone", Phone.DISPLAY_NAME, Phone.NUMBER) + read(Email.CONTENT_FILTER_URI, "email", Email.DISPLAY_NAME, Email.ADDRESS), q)
    }
}

private const val MAX = 6

/** Only people whose name really matches: Android also finds numbers and addresses that contain the text. */
fun best(found: List<ContactEntry>, query: String): List<ContactEntry> {
    val q = query.lowercase()
    return found.filter { e -> q.split(' ').all { w -> e.name.lowercase().split(' ', '-', ',').any { it.startsWith(w) } } && e.value.isNotBlank() }
        .distinctBy { e -> e.name + e.kind + if (e.kind == "phone") e.value.filter(Char::isDigit).takeLast(9) else e.value.lowercase() }
        .sortedBy { if (it.name.lowercase() == q) 0 else 1 }.take(MAX)
}
