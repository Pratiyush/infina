package dev.infina

import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.termux.terminal.TerminalColors
import java.io.File
import java.io.IOException

/** Colours of the current theme. Reading one while drawing makes that piece follow theme changes. */
object Palette {
    var theme by mutableStateOf(Theme("plain", false, mapOf("background" to 0x1A1B26, "foreground" to 0xC0CAF5)))
    private fun of(c: Int) = Color(0xFF000000 or c.toLong())
    val background get() = of(theme.background)
    val bar get() = of(theme.surface)
    val key get() = of(theme.raised)
    /** Lines and borders. */
    val edge get() = of(theme.edge)
    val text get() = of(theme.text)
    val dim get() = of(theme.dim)
    val accent get() = of(theme.accent)
    val onAccent get() = of(theme.onAccent)
    val good get() = of(theme.good)
    val warning get() = of(theme.warning)
    val danger get() = of(theme.danger)
}

/** Omarchy's themes shipped with the app, plus the user's own in ~/.config/infina/themes/NAME/colors.toml. */
class Themes(private val context: Context, private val home: File, private val onChange: () -> Unit) {
    private val prefs = context.getSharedPreferences("look", Context.MODE_PRIVATE)

    fun list(): List<Theme> {
        val shipped = context.assets.list(SHIPPED).orEmpty().mapNotNull { id ->
            try { Theme.parse(id, context.assets.open("$SHIPPED/$id/colors.toml").use { it.reader().readText() }) } catch (e: IOException) { null }
        }
        val own = File(home, ".config/infina/themes").listFiles().orEmpty().mapNotNull { dir ->
            val file = File(dir, "colors.toml")
            if (!NAME.matches(dir.name) || !file.isFile || file.length() > 65536) return@mapNotNull null
            try { Theme.parse(dir.name, file.readText()) } catch (e: IOException) { null }
        }
        return (shipped.filter { s -> own.none { it.id == s.id } } + own).sortedWith(compareBy({ it.isLight }, { it.id != DEFAULT }, { it.id }))
    }

    fun load() = apply(list().let { all -> all.firstOrNull { it.id == prefs.getString("theme", DEFAULT) } ?: all.firstOrNull { it.id == DEFAULT } })

    fun set(id: String): Boolean {
        val theme = list().firstOrNull { it.id == id } ?: return false
        prefs.edit().putString("theme", id).apply()
        apply(theme)
        return true
    }

    private fun apply(theme: Theme?) {
        if (theme == null) { Log.e("Infina", "no theme could be read"); return }
        Palette.theme = theme
        TerminalColors.COLOR_SCHEME.updateWith(theme.terminal())
        onChange()
    }

    private companion object {
        const val SHIPPED = "guest/themes"
        const val DEFAULT = "tokyo-night"
        val NAME = Regex("[A-Za-z0-9_][A-Za-z0-9._+-]*")
    }
}
