package dev.infina

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.LinkOption

class Entry(val name: String, val isFolder: Boolean, val isLink: Boolean, val bytes: Long)

/** The home folder as the file browser sees it. Nothing outside it can be named, listed or changed. */
class HomeFiles(private val home: File) {
    /** [path] is relative to home, "" for home itself. Links are refused, because they can point anywhere. */
    fun resolve(path: String): File {
        var f = home
        for (part in path.split('/').filter { it.isNotEmpty() }) {
            if (part == "." || part == ".." || '\u0000' in part) throw IOException("Not allowed")
            f = File(f, part)
            if (Files.isSymbolicLink(f.toPath())) throw IOException("Links cannot be opened here")
        }
        return f
    }

    fun list(path: String, hidden: Boolean): List<Entry> {
        val files = resolve(path).listFiles() ?: throw IOException("This folder cannot be read")
        return files.filter { hidden || !it.name.startsWith(".") }.map {
            val link = Files.isSymbolicLink(it.toPath())
            Entry(it.name, !link && it.isDirectory, link, if (link) 0 else it.length())
        }.sortedWith(compareBy({ !it.isFolder }, { it.name.lowercase() }))
    }

    /** Never overwrites: "notes.txt" becomes "notes (1).txt". */
    fun import(folder: String, name: String, data: InputStream): String {
        val safe = name.replace(Regex("[/\\u0000-\\u001f]"), "_").trim().trimStart('.').ifEmpty { "file" }.take(120)
        val dir = resolve(folder)
        val dot = safe.lastIndexOf('.').takeIf { it > 0 } ?: safe.length
        val target = generateSequence(0) { it + 1 }
            .map { File(dir, if (it == 0) safe else "${safe.take(dot)} ($it)${safe.drop(dot)}") }
            .first { !Files.exists(it.toPath(), LinkOption.NOFOLLOW_LINKS) }
        try { target.outputStream().use { data.copyTo(it) } } catch (e: IOException) { target.delete(); throw e }
        return target.name
    }

    /** Deletes a file, a link itself, or a folder with everything in it. Links inside are not followed. */
    fun delete(path: String) {
        val parent = path.trimEnd('/').substringBeforeLast('/', "")
        val name = path.trimEnd('/').substringAfterLast('/')
        if (name.isEmpty() || name == "." || name == "..") throw IOException("Not allowed")
        val target = File(resolve(parent), name).toPath()
        Files.walk(target).use { s -> s.sorted(Comparator.reverseOrder()).forEach(Files::delete) }
    }
}
