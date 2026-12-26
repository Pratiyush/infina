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
