package dev.infina.runtime

import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.TimeZone

/**
 * Debian under PRoot. PRoot emulates chroot with ptrace: it is not a container or a security
 * boundary. PRoot and its loader come from the APK's native library directory, the only place
 * Android lets an app execute files from.
 */
class ProotDebianRuntime(
    private val filesDir: File,
    private val cacheDir: File,
    private val nativeLibDir: File,
    private val tar: String = "/system/bin/tar",
    /** Extra folders to show inside Linux: host folder to guest path. */
    private val binds: Map<File, String> = emptyMap(),
    /** Script every login shell sources, as a guest path. */
    private val profile: String? = null,
    /** Folder of stand-ins for files under /proc. */
    private val procFiles: File? = null,
    private val openImage: () -> InputStream,
) : LinuxRuntime {
    val rootfs = File(filesDir, "debian")
    /** Outside the rootfs, so resetting Linux never touches the user's work. */
    val home = File(filesDir, "home")
    private val staging = File(filesDir, "debian.staging")
    private val marker = File(filesDir, "debian.ready")

    override val isInstalled get() = marker.exists() && rootfs.isDirectory

    /** The marker is written last, so a kill at any point leaves "not installed", never half-installed. */
    @Synchronized override fun install() {
        if (isInstalled) return
        remove(staging)
        remove(rootfs)
        if (!staging.mkdirs()) throw IOException("Could not create ${staging.name}. Is storage full?")
        val p = ProcessBuilder(tar, "xzf", "-", "-C", staging.path).redirectErrorStream(true).start()
        val copy = runCatching { openImage().use { i -> p.outputStream.use { i.copyTo(it) } } }
        val log = p.inputStream.bufferedReader().readText()
        if (p.waitFor() != 0 || copy.isFailure || !File(staging, "etc/debian_version").exists()) {
            remove(staging)
            throw IOException("Could not unpack Debian. ${log.trim().takeLast(300)}", copy.exceptionOrNull())
        }
        if (!staging.renameTo(rootfs)) throw IOException("Could not move Debian into place")
        marker.writeText("ok")
    }

    @Synchronized override fun reset() {
        marker.delete()
        remove(rootfs)
        remove(staging)
    }

    private fun remove(dir: File) {
        // File.deleteRecursively follows symlinks to directories, and this tree is full of them.
        if (!dir.exists()) return
        val p = ProcessBuilder("rm", "-rf", dir.path).redirectErrorStream(true).start()
        val log = p.inputStream.bufferedReader().readText()
        if (p.waitFor() != 0) throw IOException("Could not remove ${dir.name}. ${log.takeLast(300)}")
    }

    /** Android denies apps some /proc files, so they get static stand-ins. */
    private fun procBinds() = procFiles?.list().orEmpty().sorted().map {
        "--bind=$procFiles/$it:" + if (it == "cap_last_cap") "/proc/sys/kernel/$it" else "/proc/$it"
    }

    /** Checked on every launch, so it heals itself and reaches installs made by older versions. */
    private fun installProfile() {
        File(rootfs, "etc/profile.d/infinna.sh").delete() // left by versions before the rename
        val f = File(rootfs, "etc/profile.d/infina.sh")
        val text = profile?.let { ". $it\n" } ?: return
        if (f.parentFile!!.isDirectory && (!f.exists() || f.readText() != text)) f.writeText(text)
    }

    override fun launch(command: List<String>): LaunchSpec {
        val tmp = File(cacheDir, "proot").apply { mkdirs() }
        val shm = File(cacheDir, "shm").apply { mkdirs() }
        home.mkdirs()
        installProfile()
        val argv = listOf(
            "$nativeLibDir/libproot.so", "--kill-on-exit", "--link2symlink", "--sysvipc", "-L", "-0",
            "--kernel-release=6.1.0-infina", "--rootfs=$rootfs", "--cwd=/root",
            "--bind=/dev", "--bind=/dev/urandom:/dev/random", "--bind=$shm:/dev/shm",
            "--bind=/proc", "--bind=/proc/self/fd:/dev/fd", "--bind=/sys", "--bind=$home:/root",
        ) + binds.map { (host, guest) -> "--bind=$host:$guest" } + procBinds() + command
        val env = mapOf(
            "PROOT_LOADER" to "$nativeLibDir/libproot-loader.so", "PROOT_TMP_DIR" to tmp.path,
            "HOME" to "/root", "USER" to "root", "SHELL" to "/bin/bash", "LANG" to "C.UTF-8",
            "TERM" to "xterm-256color", "COLORTERM" to "truecolor", "TMPDIR" to "/tmp",
            "TZ" to TimeZone.getDefault().id, // the phone's own time zone
            "PATH" to "/opt/infina/bin:/root/.local/bin:/usr/local/sbin:/usr/local/bin:/usr/sbin:/usr/bin:/sbin:/bin",
        )
        return LaunchSpec(argv, env, filesDir)
    }
}
