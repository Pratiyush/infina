package dev.infina

import java.io.File
import java.io.IOException
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class HomeFilesTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var home: File
    private lateinit var outside: File
    private lateinit var files: HomeFiles

    @Before fun setUp() {
        home = tmp.newFolder("home"); outside = tmp.newFolder("outside"); File(outside, "secret").writeText("s")
        File(home, "a/b").mkdirs(); File(home, "a/b/f.txt").writeText("hi"); File(home, ".ssh").mkdir()
        Files.createSymbolicLink(File(home, "out").toPath(), outside.toPath())
        Files.createSymbolicLink(File(home, "a/link").toPath(), outside.toPath())
        files = HomeFiles(home)
    }

    @Test fun cannotLeaveHome() {
        for (p in listOf("..", "a/../..", "../outside/secret", "out", "out/secret", "a/link/secret", ".")) assertThrows(p, IOException::class.java) { files.resolve(p) }
        assertThrows(IOException::class.java) { files.list("out", true) }
        assertEquals(home, files.resolve("")); assertEquals(File(home, "a/b"), files.resolve("a//b/"))
        assertEquals(File(home, "etc"), files.resolve("/etc"))
    }

    @Test fun listsFoldersFirstAndHidesDotFiles() {
        File(home, "Zed").writeText("1")
        assertEquals(listOf("a", "out", "Zed"), files.list("", false).map { it.name })
        assertTrue(files.list("", true).any { it.name == ".ssh" })
        assertTrue(files.list("", false).first { it.name == "out" }.let { it.isLink && !it.isFolder })
    }

    @Test fun deleteNeverFollowsLinksOrTouchesHome() {
        files.delete("a"); assertFalse(File(home, "a").exists()); assertEquals("s", File(outside, "secret").readText())
        files.delete("out"); assertTrue(File(outside, "secret").exists()); assertFalse(Files.isSymbolicLink(File(home, "out").toPath()))
        for (p in listOf("", "/", ".", "..", ".ssh/..", "../outside")) assertThrows(p, IOException::class.java) { files.delete(p) }
        assertTrue(home.exists() && outside.exists())
    }

    @Test fun importNeverOverwritesOrEscapes() {
        assertEquals("n.txt", files.import("a", "n.txt", "1".byteInputStream()))
        assertEquals("n (1).txt", files.import("a", "n.txt", "2".byteInputStream()))
        assertEquals("1", File(home, "a/n.txt").readText())
        val odd = files.import("a", "../../evil", "x".byteInputStream()); assertFalse('/' in odd)
        assertEquals("x", File(home, "a/$odd").readText()); assertFalse(File(tmp.root, "evil").exists())
        assertThrows(IOException::class.java) { files.import("out", "x", "x".byteInputStream()) }
    }
}
