package dev.infinna.runtime

import java.io.File

/** What to execute, with a complete environment (nothing is inherited from the app). */
class LaunchSpec(val argv: List<String>, val env: Map<String, String>, val cwd: File)

/** A Linux user space the app can install and start commands in. */
interface LinuxRuntime {
    val isInstalled: Boolean

    /** Blocking. Safe to call again after an interrupted or failed attempt. */
    fun install()

    /** Blocking. Removes the Linux system and keeps the user's home folder. */
    fun reset()

    fun launch(command: List<String> = LOGIN_SHELL): LaunchSpec

    companion object { val LOGIN_SHELL = listOf("/bin/bash", "-l") }
}
