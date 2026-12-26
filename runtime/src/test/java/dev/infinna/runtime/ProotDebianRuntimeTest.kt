package dev.infinna.runtime

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ProotDebianRuntimeTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun image(): ByteArray {
        val src = tmp.newFolder(); File(src, "etc").mkdir(); File(src, "etc/debian_version").writeText("13\n")
        val out = tmp.newFile()
        check(ProcessBuilder("/usr/bin/tar", "czf", out.path, "-C", src.path, "etc").start().waitFor() == 0)
        return out.readBytes()
    }

    private fun runtime(files: File, open: () -> InputStream) =
        ProotDebianRuntime(files, tmp.newFolder(), File("/lib"), "/usr/bin/tar", openImage = open)

    @Test fun installsOnce() {
        val img = image(); var opened = 0
        val r = runtime(tmp.newFolder()) { opened++; img.inputStream() }
        assertFalse(r.isInstalled)
        r.install(); r.install()
        assertTrue(r.isInstalled); assertEquals(1, opened)
        assertEquals("13\n", File(r.rootfs, "etc/debian_version").readText())
    }

    @Test fun recoversFromInterruptedInstall() {
        val files = tmp.newFolder(); val img = image()
        File(files, "debian/etc").mkdirs(); File(files, "debian/etc/junk").writeText("x")
        File(files, "debian.staging").mkdirs()
        val r = runtime(files) { img.inputStream() }
        assertFalse(r.isInstalled)
        r.install()
        assertTrue(r.isInstalled); assertFalse(File(r.rootfs, "etc/junk").exists())
    }

    @Test fun truncatedImageFailsAndCanBeRetried() {
        val img = image(); var bad = true
        val r = runtime(tmp.newFolder()) { if (bad) img.copyOf(img.size / 2).inputStream() else img.inputStream() }
        assertThrows(IOException::class.java) { r.install() }
        assertFalse(r.isInstalled)
        bad = false; r.install()
        assertTrue(r.isInstalled)
    }

    @Test fun resetKeepsHomeAndDoesNotFollowSymlinks() {
        val img = image(); val r = runtime(tmp.newFolder()) { img.inputStream() }
        r.install(); r.launch()
        val work = File(r.home, "project.txt").apply { writeText("mine") }
        Files.createSymbolicLink(File(r.rootfs, "link").toPath(), r.home.toPath())
        r.reset()
        assertFalse(r.isInstalled); assertFalse(r.rootfs.exists()); assertEquals("mine", work.readText())
        r.install(); assertTrue(r.isInstalled)
    }

    @Test fun profileIsInstalledAndHealsItself() {
        val img = image(); val files = tmp.newFolder(); val shared = tmp.newFolder()
        val r = ProotDebianRuntime(files, tmp.newFolder(), File("/lib"), "/usr/bin/tar", mapOf(shared to "/opt/x"), "/opt/x/p.sh") { img.inputStream() }
        r.install(); File(r.rootfs, "etc/profile.d").mkdir()
        val f = File(r.rootfs, "etc/profile.d/infinna.sh")
        assertTrue("--bind=$shared:/opt/x" in r.launch().argv); assertEquals(". /opt/x/p.sh\n", f.readText())
        f.writeText("broken"); r.launch(); assertEquals(". /opt/x/p.sh\n", f.readText())
    }

    @Test fun launchKeepsHomeOutsideRootfsAndCommandLast() {
        val img = image(); val r = runtime(tmp.newFolder()) { img.inputStream() }
        val s = r.launch(listOf("/bin/echo", "a b"))
        assertTrue("--bind=${r.home}:/root" in s.argv)
        assertFalse(r.home.path.startsWith(r.rootfs.path + "/"))
        assertEquals(listOf("/bin/echo", "a b"), s.argv.takeLast(2))
    }
}
