package dev.infina

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.io.File
import java.io.IOException
import java.io.InputStream

/** Whether dark text reads better than white on these colours. The two are equal at a luminance of 0.18. */
fun isLight(pixels: IntArray): Boolean {
    fun part(v: Int): Double { val c = (v and 0xFF) / 255.0; return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4) }
    return pixels.isNotEmpty() && pixels.sumOf { 0.2126 * part(it shr 16) + 0.7152 * part(it shr 8) + 0.0722 * part(it) } / pixels.size > 0.18
}

/** The part of a picture that shows when it fills a screen and is cut to fit: left, top, width, height. */
fun shownPart(width: Int, height: Int, screenWidth: Int, screenHeight: Int): IntArray {
    val scale = maxOf(screenWidth.toDouble() / width, screenHeight.toDouble() / height)
    val w = (screenWidth / scale).toInt().coerceIn(1, width); val h = (screenHeight / scale).toInt().coerceIn(1, height)
    return intArrayOf((width - w) / 2, (height - h) / 2, w, h)
}

/** What is behind the home screen. "theme" uses a picture that came with the current theme, if it has one. */
class Wallpaper(private val context: Context, private val home: File) {
    private val prefs = context.getSharedPreferences("look", Context.MODE_PRIVATE)
    private val own = File(context.filesDir, "wallpaper")
    var choice by mutableStateOf(prefs.getString("wallpaper", null) ?: "launch")
        private set
    /** Goes up when the picture changes while the choice stays the same. */
    var version by mutableIntStateOf(0)
        private set

    fun set(to: String): Boolean {
        if (to !in CHOICES) return false
        choice = to
        prefs.edit().putString("wallpaper", to).apply()
        return true
    }

    /** Blocking. Keeps a copy sized for the screen, so the original can be deleted. */
    fun import(uri: Uri) {
        val picture = decode { context.contentResolver.openInputStream(uri) } ?: throw IOException("This picture cannot be read")
        own.outputStream().use { picture.compress(Bitmap.CompressFormat.JPEG, 90, it) }
    }
    fun useOwn() { set("own"); version++ }

    /** Blocking. Null means a plain background. */
    fun load(theme: String): Bitmap? = when (choice) {
        "launch" -> decode { context.resources.openRawResource(R.raw.wall_launch) }
        "jungle" -> decode { context.resources.openRawResource(R.raw.wall_jungle) }
        "own" -> decode { own.takeIf { it.isFile }?.inputStream() }
        "theme" -> File(home, ".config/infina/themes/$theme/backgrounds").listFiles().orEmpty().sorted()
            .firstOrNull { it.isFile && it.extension.lowercase() in PICTURES }?.let { f -> decode { f.inputStream() } }
        else -> null
    }

    /** Whether it is light behind the clock at the top and the buttons at the bottom. Null when that is the theme's own colour. */
    fun behindBars(picture: Bitmap?, screenWidth: Int, screenHeight: Int): Pair<Boolean, Boolean>? {
        if (picture == null) return null
        val (x, y, w, h) = shownPart(picture.width, picture.height, screenWidth, screenHeight)
        val strip = (h / 24).coerceAtLeast(1)
        fun light(top: Int) = isLight(IntArray(w * strip).also { picture.getPixels(it, 0, w, x, top, w, strip) })
        return light(y) to light(y + h - strip)
    }

    private fun decode(open: () -> InputStream?): Bitmap? = try {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open()?.use { BitmapFactory.decodeStream(it, null, size) }
        val need = context.resources.displayMetrics.heightPixels
        val options = BitmapFactory.Options().apply { inSampleSize = Integer.highestOneBit((size.outHeight / need).coerceAtLeast(1)) }
        if (size.outWidth <= 0) null else open()?.use { BitmapFactory.decodeStream(it, null, options) }
    } catch (e: IOException) { null }

    companion object {
        /** "system" shows the wallpaper set in Android. */
        val CHOICES = listOf("launch", "jungle", "theme", "own", "system", "plain")
        val PICTURES = setOf("png", "jpg", "jpeg", "webp")
    }
}
