package dev.infina

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Columns of res/drawable-nodpi/parrot.png, in the order tools/parrot/sprites.py writes them. */
private enum class Pose { Stand, Blink, Talk, Fly, Glide }

/** Where the standing bird is within a cell, as printed by sprites.py. The rest is room for wings and tail. */
private const val HEAD = 0.201f
private const val FEET = 0.716f
private const val SIDE = 0.256f

/** One pose, with hard pixel edges at any size. Takes up only the standing bird, from head to feet; wings and tail reach beyond. */
@Composable
private fun Sprite(pose: Pose, cell: Dp, modifier: Modifier = Modifier) {
    val sheet = ImageBitmap.imageResource(R.drawable.parrot)
    Canvas(modifier.size(cell * (1 - 2 * SIDE), cell * (FEET - HEAD))) {
        val from = sheet.height
        val to = cell.roundToPx()
        drawImage(
            sheet, IntOffset(pose.ordinal * from, 0), IntSize(from, from),
            IntOffset(-(to * SIDE).toInt(), -(to * HEAD).toInt()), IntSize(to, to), filterQuality = FilterQuality.None,
        )
    }
}

/** A parrot that stays where it is, for quiet screens. */
@Composable
fun StillParrot(height: Dp) = Box(Modifier.padding(bottom = height * 0.4f)) { Sprite(Pose.Stand, height / (FEET - HEAD)) }

/**
 * The parrot on its strip of the home screen. It wanders and blinks every few seconds and is still in
 * between, so it does not drain the battery, and it stops when the screen is not showing. Android's
 * "remove animations" setting is respected. [excite] going up makes it fly a lap.
 */
@Composable
fun LivingParrot(name: String, asleep: Boolean, talking: Boolean, excite: Int, height: Dp, onTap: () -> Unit, onHold: () -> Unit) {
    var pose by remember { mutableStateOf(Pose.Stand) }
    var left by remember { mutableStateOf(true) } // looks at the speech bubble
    val cell = height / (FEET - HEAD)
    val size = cell * (1 - 2 * SIDE)
    BoxWithConstraints(Modifier.fillMaxWidth().height(height)) {
        val room = with(LocalDensity.current) { (maxWidth - size).toPx().coerceAtLeast(0f) }
        val step = with(LocalDensity.current) { 14.dp.toPx() }
        val x = remember(room) { Animatable(room) }
        val y = remember { Animatable(0f) }
        val lean = remember { Animatable(0f) }
        val moving = LocalMotion.current

        /** Parrots waddle: lean, step, lean the other way. */
        suspend fun walkTo(goal: Float) {
            left = goal < x.value
            pose = Pose.Stand
            var side = 1f
            while (abs(goal - x.value) > 1f) {
                val next = if (abs(goal - x.value) < step) goal else x.value + if (left) -step else step
                kotlinx.coroutines.coroutineScope { launch { lean.animateTo(7f * side, tween(150)) }; x.animateTo(next, tween(170, easing = LinearEasing)) }
                side = -side
            }
            lean.animateTo(0f, tween(120))
        }
        suspend fun flyTo(goal: Float) {
            left = goal < x.value
            val path = kotlinx.coroutines.coroutineScope {
                val wings = launch { while (true) { pose = Pose.Fly; delay(110); pose = Pose.Glide; delay(110) } }
                launch { y.animateTo(-size.value * 0.5f, tween(450, easing = FastOutSlowInEasing)); y.animateTo(0f, tween(550, easing = FastOutSlowInEasing)) }
                x.animateTo(goal, tween(1000, easing = FastOutSlowInEasing))
                delay(60)
                wings.cancel()
            }
            pose = Pose.Stand
            return path
        }

        LaunchedEffect(asleep, talking, room, moving) {
            if (!moving) { pose = if (asleep) Pose.Blink else Pose.Stand; return@LaunchedEffect }
            if (talking) { // come back to the bubble, then speak
                if (room - x.value > 1f) if (room - x.value > size.value * 2) flyTo(room) else walkTo(room)
                left = true
                repeat(6) { pose = Pose.Talk; delay(130); pose = Pose.Stand; delay(110) }
            }
            lean.snapTo(0f)
            if (asleep) { pose = Pose.Blink; return@LaunchedEffect }
            while (true) {
                delay(Random.nextLong(2500, 6000))
                when (if (talking) 0 else Random.nextInt(6)) {
                    in 0..2 -> { pose = Pose.Blink; delay(140); pose = Pose.Stand }
                    3, 4 -> walkTo(Random.nextFloat() * room)
                    else -> if (Random.nextInt(3) == 0) flyTo(Random.nextFloat() * room) else left = !left
                }
            }
        }
        LaunchedEffect(excite) {
            if (excite == 0 || !moving) return@LaunchedEffect
            repeat(2) { y.animateTo(-14f, tween(110)); y.animateTo(0f, tween(130)) }
        }
        Sprite(
            pose, cell,
            Modifier.graphicsLayer {
                translationX = x.value
                translationY = y.value * density
                scaleX = if (left) -1f else 1f
                rotationZ = lean.value
                transformOrigin = TransformOrigin(0.5f, 1f)
            }
                .combinedClickable(remember { MutableInteractionSource() }, null, role = Role.Button, onLongClick = onHold, onClick = onTap)
                .semantics { contentDescription = name },
        )
    }
}

/** False when the user has turned animations off in Android. */
val LocalMotion = staticCompositionLocalOf { true }

@Composable
fun SpeechBubble(text: String, waiting: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)).background(Palette.key).padding(horizontal = 16.dp, vertical = 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
        Arrangement.spacedBy(10.dp), Alignment.CenterVertically,
    ) {
        Note(text, Palette.text, 15, Modifier.weight(1f, fill = false), lines = 4)
        if (waiting > 0) Label("+$waiting", Palette.accent, 13, bold = true)
    }
}
