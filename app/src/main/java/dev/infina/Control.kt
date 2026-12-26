package dev.infina

private val PANELS = Panel.entries.associateBy { it.name.lowercase() }

class Reply(val code: Int, val text: String)

/** What the `infina` command may ask the app to do. Called on the main thread, except where noted. */
interface ControlTarget {
    fun status(): String
    /** Number, title, and whether it is the visible one. */
    fun tabs(): List<Triple<Int, String, Boolean>>
    fun openTab(command: List<String>): Int
    fun selectTab(number: Int): Boolean
    fun closeTab(number: Int): Boolean
    var fontSize: Int
    fun copy(text: String)
    fun show(panel: Panel)
    fun notify(text: String)
    /** Blocking, called off the main thread. */
    fun startTmux(): Boolean
}

/** Parses requests from inside Linux. Destructive actions are deliberately absent: they need a tap. */
fun control(args: List<String>, target: ControlTarget): Reply {
    fun ok(text: String = "") = Reply(0, if (text.isEmpty()) "" else text.trimEnd() + "\n")
    fun bad(text: String) = Reply(2, "$text\n")
    val rest = args.drop(1)
    return when (args.firstOrNull()) {
        "status" -> ok(target.status())
        "tab" -> when (rest.firstOrNull()) {
            "new" -> ok("Opened terminal ${target.openTab(rest.drop(1))}")
            "list" -> ok(target.tabs().joinToString("\n") { (n, title, on) -> "${if (on) "*" else " "} $n  $title" })
            "switch", "close" -> {
                val n = rest.getOrNull(1)?.toIntOrNull() ?: return bad("usage: infina tab ${rest[0]} NUMBER")
                val done = if (rest[0] == "switch") target.selectTab(n) else target.closeTab(n)
                if (done) ok() else Reply(1, "There is no terminal $n\n")
            }
            else -> bad("usage: infina tab new|list|switch|close")
        }
        "font" -> {
            target.fontSize = when (val v = rest.firstOrNull()) {
                "+" -> target.fontSize + 1
                "-" -> target.fontSize - 1
                "reset" -> FontSize.DEFAULT
                else -> v?.toIntOrNull() ?: return bad("usage: infina font SIZE|+|-|reset")
            }
            ok("Text size ${target.fontSize}")
        }
        "copy" -> rest.firstOrNull()?.takeIf { it.isNotEmpty() }?.let { target.copy(it); ok() } ?: bad("Nothing to copy")
        "tmux-host" -> if (target.startTmux()) ok() else Reply(1, "tmux did not start\n")
        "notify" -> rest.joinToString(" ").takeIf { it.isNotBlank() }?.let { target.notify(it); ok() } ?: bad("usage: infina notify TEXT")
        "show" -> when (rest.firstOrNull()) {
            in PANELS -> { target.show(PANELS.getValue(rest[0])); ok() }
            else -> bad("usage: infina show ${PANELS.keys.joinToString("|")}")
        }
        else -> bad("Unknown request")
    }
}
