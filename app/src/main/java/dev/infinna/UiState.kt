package dev.infinna

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Panel { Tools, System }

/** Screen state that both the interface and the `infinna` command can change. Main thread only. */
class UiState(context: Context) {
    private val prefs = context.getSharedPreferences("terminal", Context.MODE_PRIVATE)
    /** The open panel, or null while the terminal is showing. */
    var panel by mutableStateOf<Panel?>(null)
    var fontSize by mutableIntStateOf(FontSize.clamp(prefs.getInt("fontSize", FontSize.DEFAULT)))
        private set

    fun changeFont(sp: Int) {
        fontSize = FontSize.clamp(sp)
        prefs.edit().putInt("fontSize", fontSize).apply()
    }
}
