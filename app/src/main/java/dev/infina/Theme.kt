package dev.infina

import java.util.Properties
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * A theme in Omarchy's `colors.toml` format. The terminal gets the colours exactly as written. Text in
 * the app is nudged where needed so it always stays readable.
 */
class Theme(val id: String, val isLight: Boolean, private val colors: Map<String, Int>) {
    val name = id.split('-', '_').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
    private fun c(key: String, or: Int) = colors[key] ?: or

    val background = colors.getValue("background")
    private val foreground = colors.getValue("foreground")
    /** Cards and bars. */
    val surface = c("dark_background", mix(background, 0x000000, 0.2f))
    /** Buttons and keys. */
    val raised = c("lighter_background", mix(background, foreground, 0.1f))
    val edge = mix(raised, foreground, 0.18f)
    val grounds = listOf(background, surface, raised)

    val text = readable(c("bright_foreground", foreground), 7.0)
    val dim = readable(mix(foreground, background, 0.3f), 4.5)
    val accent = readable(c("accent", foreground), 4.5)
    val good = readable(c("green", foreground), 4.5)
    val warning = readable(c("yellow", foreground), 4.5)
    val danger = readable(c("red", foreground), 4.5)
    /** Text on a button filled with [accent]. */
    val onAccent = if (contrast(0x101014, accent) >= contrast(0xFFFFFF, accent)) 0x101014 else 0xFFFFFF

    private fun readable(color: Int, ratio: Double) = readable(color, grounds, ratio)

    /** The same slots Omarchy gives its terminals. */
    fun terminal() = Properties().apply {
        fun put(key: String, value: Int) { this[key] = "#%06x".format(value) }
        put("background", background); put("foreground", foreground); put("cursor", c("bright_foreground", foreground))
        val names = listOf("background", "red", "green", "yellow", "blue", "magenta", "cyan", "foreground", "muted")
        (names + names.subList(1, 7).map { "bright_$it" } + "bright_foreground").forEachIndexed { i, n ->
            put("color$i", c(n, c(n.removePrefix("bright_"), foreground)))
        }
    }

    companion object {
        private val LINE = Regex("""^\s*(\w+)\s*=\s*"([^"]*)"\s*(#.*)?$""")
        private val HEX = Regex("#[0-9A-Fa-f]{6}")

        /** Null when the file is not a usable theme. */
        fun parse(id: String, toml: String): Theme? {
            val pairs = toml.lineSequence().mapNotNull { LINE.find(it) }.associate { it.groupValues[1] to it.groupValues[2] }
            val colors = pairs.filterValues { HEX.matches(it) }.mapValues { it.value.drop(1).toInt(16) }
            if ("background" !in colors || "foreground" !in colors) return null
            val light = pairs["mode"]?.let { it == "light" } ?: (luminance(colors.getValue("background")) > 0.4)
            return Theme(id, light, colors)
        }
    }
}

fun mix(a: Int, b: Int, part: Float): Int = listOf(16, 8, 0).fold(0) { acc, s ->
    val x = a shr s and 255; val y = b shr s and 255
    acc or ((x + (y - x) * part).toInt().coerceIn(0, 255) shl s)
}

fun luminance(c: Int): Double {
    fun channel(s: Int) = (c shr s and 255) / 255.0
    fun linear(v: Double) = if (v <= 0.03928) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    return 0.2126 * linear(channel(16)) + 0.7152 * linear(channel(8)) + 0.0722 * linear(channel(0))
}

/** WCAG contrast, from 1 to 21. */
fun contrast(a: Int, b: Int): Double {
    val x = luminance(a); val y = luminance(b)
    return (max(x, y) + 0.05) / (min(x, y) + 0.05)
}

/** Moves a colour towards black or white, only as far as needed to reach the contrast on every ground. */
fun readable(color: Int, grounds: List<Int>, ratio: Double): Int {
    val worst = { c: Int -> grounds.minOf { contrast(c, it) } }
    if (worst(color) >= ratio) return color
    val end = if (worst(0xFFFFFF) >= worst(0x000000)) 0xFFFFFF else 0x000000
    for (step in 1..20) mix(color, end, step / 20f).let { if (worst(it) >= ratio) return it }
    return end
}
