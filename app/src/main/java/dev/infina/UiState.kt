package dev.infina

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Panel { Projects, Agents, Files, Tools, System, Clean, Look }

/** Screen state that both the interface and the `infina` command can change. Main thread only. */
class UiState(context: Context) {
    private val prefs = context.getSharedPreferences("terminal", Context.MODE_PRIVATE)
    /** The open panel, or null while the terminal is showing. */
    /** A project the home screen asked for. The terminal opens it once Linux is ready. */
    var pendingProject by mutableStateOf<String?>(null)
    /** The home screen asked for the default agent. */
    var pendingAgent = false
    var panel by mutableStateOf<Panel?>(null)
    /** Where one tap starts an agent: the last project opened, or a scratch folder. */
    var lastProject: String
        get() = prefs.getString("project", null) ?: "scratch"
        set(v) = prefs.edit().putString("project", v).apply()
    /** Projects open when the app last stopped, so they can be offered again. */
    var lastOpen: Set<String>
        get() = prefs.getStringSet("open", emptySet()).orEmpty().toSet()
        set(v) = prefs.edit().putStringSet("open", v).apply()
    var fontSize by mutableIntStateOf(FontSize.clamp(prefs.getInt("fontSize", FontSize.DEFAULT)))
        private set

    fun changeFont(sp: Int) {
        fontSize = FontSize.clamp(sp)
        prefs.edit().putInt("fontSize", fontSize).apply()
    }
}
