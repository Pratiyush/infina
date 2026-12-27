package dev.infina

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Panel { Projects, Agents, Files, Tools, System, Clean, Look, Menu, Keys, Clips, Reminders }

/** Screen state that both the interface and the `infina` command can change. Main thread only. */
class UiState(context: Context) {
    private val prefs = context.getSharedPreferences("terminal", Context.MODE_PRIVATE)
    /** The open panel, or null while the terminal is showing. */
    /** What the home screen asked for. Done once the terminal screen is showing and Linux is ready. */
    var pending: ((MainActivity) -> Unit)? = null
    var panel by mutableStateOf<Panel?>(null)
    /** An agent waiting for the user to choose its folder. */
    var starting by mutableStateOf<AgentStart?>(null)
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
