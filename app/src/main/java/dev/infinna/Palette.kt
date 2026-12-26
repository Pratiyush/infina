package dev.infinna

import androidx.compose.ui.graphics.Color
import java.util.Properties

/** Tokyo Night, as defined by Omarchy (MIT). The app and the terminal share these values. */
object Palette {
    val background = Color(0xFF1A1B26)
    val bar = Color(0xFF13141C)
    val key = Color(0xFF24283B)
    val text = Color(0xFFC0CAF5)
    val dim = Color(0xFF8089B3)
    val accent = Color(0xFF7AA2F7)
    val good = Color(0xFF9ECE6A)
    val warning = Color(0xFFE0AF68)
    val danger = Color(0xFFF7768E)

    fun terminal() = Properties().apply {
        this["background"] = "#1a1b26"; this["foreground"] = "#c0caf5"; this["cursor"] = "#7aa2f7"
        listOf(
            "#414868", "#f7768e", "#9ece6a", "#e0af68", "#7aa2f7", "#ad8ee6", "#449dab", "#a9b1d6",
            "#565f89", "#ff7a93", "#b9f27c", "#ff9e64", "#7da6ff", "#bb9af7", "#0db9d7", "#c0caf5",
        ).forEachIndexed { i, c -> this["color$i"] = c }
    }
}
