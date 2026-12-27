package dev.infina

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The few pieces every screen is built from. */
val Mono = FontFamily(Font(R.font.jetbrains_mono_regular), Font(R.font.jetbrains_mono_bold, FontWeight.Bold))
val CardShape = RoundedCornerShape(18.dp)
val ButtonShape = RoundedCornerShape(12.dp)

/** Short text: names, numbers, buttons. */
@Composable
internal fun Label(text: String, color: Color, size: Int = 14, modifier: Modifier = Modifier, lines: Int = 1, bold: Boolean = false) =
    BasicText(
        text, modifier, TextStyle(color, size.sp, if (bold) FontWeight.Bold else FontWeight.Normal, fontFamily = Mono),
        maxLines = lines, overflow = TextOverflow.Ellipsis,
    )

/** Sentences, in the phone's own font because it reads better at length. */
@Composable
internal fun Note(text: String, color: Color, size: Int = 14, modifier: Modifier = Modifier, lines: Int = 20) =
    BasicText(text, modifier, TextStyle(color, size.coerceAtLeast(13).sp, lineHeight = (size.coerceAtLeast(13) * 1.45f).sp, fontFamily = FontFamily.SansSerif), maxLines = lines, overflow = TextOverflow.Ellipsis)

@Composable
internal fun TextButton(text: String, color: Color = Palette.accent, onClick: () -> Unit) = Pill(text, color, Palette.key, onClick)

/** The one main action of a card or screen. */
@Composable
internal fun MainButton(text: String, onClick: () -> Unit) = Pill(text, Palette.onAccent, Palette.accent, onClick)

@Composable
internal fun Pill(text: String, color: Color, fill: Color, onClick: () -> Unit) {
    Box(
        Modifier.heightIn(min = 48.dp).clip(ButtonShape).background(fill).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 18.dp, vertical = 8.dp),
        Alignment.Center,
    ) { Label(text, color, 15, lines = 2) }
}

@Composable
internal fun Card(modifier: Modifier = Modifier, space: Dp = 10.dp, content: @Composable ColumnScope.() -> Unit) =
    Column(modifier.fillMaxWidth().clip(CardShape).background(Palette.bar).padding(16.dp), Arrangement.spacedBy(space), content = content)

@Composable
internal fun Heading(text: String) = Label(text, Palette.dim, 13, Modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp))

/** Line icons on a 24 by 24 grid. */
enum class Icon(val path: String) {
    Projects("M3 8a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"),
    Agents("M12 3l2.4 6.1L20.5 11.500l-6.100 2.400L12 20l-2.400-6.100L3.500 11.500l6.100-2.400z"),
    Files("M7 3h7l4 4v14H7z M14 3v4h4 M10 12h5 M10 16h5"),
    Tools("M4 8l8-4 8 4v8l-8 4-8-4z M4 8l8 4 8-4 M12 12v8"),
    System("M4 7h9 M17 7h3 M15 5v4 M4 17h3 M11 17h9 M9 15v4 M4 12h12 M20 12h0"),
    Terminal("M5 7l5 5-5 5 M12 17h7"),
    Plus("M12 5v14 M5 12h14"),
    Menu("M4 7h16 M4 12h16 M4 17h16"),
    Close("M7 7l10 10 M17 7L7 17"),
    Back("M19 12H5 M11 6l-6 6 6 6"),
    Search("M11 4a7 7 0 1 0 0 14a7 7 0 0 0 0-14 M16 16l4 4"),
    Folder("M3 8a2 2 0 0 1 2-2h4l2 2h8a2 2 0 0 1 2 2v7a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z"),
    Expand("M9 4H4v5 M15 4h5v5 M9 20H4v-5 M15 20h5v-5"),
    Mic("M12 4a3 3 0 0 0-3 3v5a3 3 0 0 0 6 0V7a3 3 0 0 0-3-3 M6 11a6 6 0 0 0 12 0 M12 17v3"),
    Send("M5 12h13 M12 6l6 6-6 6"),
    Look("M12 4a8 8 0 1 0 0 16c1.500 0 2-1 1.500-2c-.600-1.300 .300-2.500 1.800-2.500H17a3 3 0 0 0 3-3C20 7.600 16.400 4 12 4 M8 12h0 M10 8h0 M14.500 8h0"),
    Keys("M3 7h18v10H3z M7 11h0 M11 11h0 M15 11h0 M8 14h8"),
    Bell("M6 16V11a6 6 0 0 1 12 0v5l1.500 2h-15z M10 20h4"),
    Clip("M8 5h8v3H8z M8 6H6v14h12V6h-2 M9 12h6 M9 16h4"),
    Refresh("M19 12a7 7 0 1 1-2-4.900 M19 4v4h-4"),
    Check("M5 12l5 5 9-10"),
}

@Composable
internal fun Glyph(icon: Icon, color: Color, size: Dp = 22.dp, modifier: Modifier = Modifier) {
    val path = remember(icon) { PathParser().parsePathString(icon.path).toPath() }
    Canvas(modifier.size(size)) {
        scale(this.size.width / 24f, Offset.Zero) { drawPath(path, color, style = Stroke(1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)) }
    }
}

@Composable
internal fun GlyphButton(icon: Icon, description: String, color: Color = Palette.accent, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(ButtonShape).clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = description },
        Alignment.Center,
    ) { Glyph(icon, color) }
}

/** Dark clock and icons where it is light behind them, light ones where it is dark. */
internal fun ComponentActivity.styleBars(lightTop: Boolean = Palette.theme.isLight, lightBottom: Boolean = lightTop) {
    val clear = android.graphics.Color.TRANSPARENT
    fun style(light: Boolean) = if (light) SystemBarStyle.light(clear, clear) else SystemBarStyle.dark(clear)
    enableEdgeToEdge(style(lightTop), style(lightBottom))
}
