package dev.infinna

class Reply(val code: Int, val text: String)

/** What the `infinna` command may ask the app to do. Called on the main thread, except [status]. */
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
                val n = rest.getOrNull(1)?.toIntOrNull() ?: return bad("usage: infinna tab ${rest[0]} NUMBER")
                val done = if (rest[0] == "switch") target.selectTab(n) else target.closeTab(n)
                if (done) ok() else Reply(1, "There is no terminal $n\n")
            }
            else -> bad("usage: infinna tab new|list|switch|close")
        }
        "font" -> {
            target.fontSize = when (val v = rest.firstOrNull()) {
                "+" -> target.fontSize + 1
                "-" -> target.fontSize - 1
                "reset" -> FontSize.DEFAULT
                else -> v?.toIntOrNull() ?: return bad("usage: infinna font SIZE|+|-|reset")
            }
            ok("Text size ${target.fontSize}")
        }
        "copy" -> rest.firstOrNull()?.takeIf { it.isNotEmpty() }?.let { target.copy(it); ok() } ?: bad("Nothing to copy")
        "show" -> when (rest.firstOrNull()) {
            "tools" -> { target.show(Panel.Tools); ok() }
            "system" -> { target.show(Panel.System); ok() }
            else -> bad("usage: infinna show tools|system")
        }
        else -> bad("Unknown request")
    }
}
