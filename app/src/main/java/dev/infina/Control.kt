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
    fun themes(): List<String>
    val theme: String
    fun setTheme(id: String): Boolean
    fun fonts(): List<String>
    val font: String
    fun setFont(name: String): Boolean
    fun setWallpaper(name: String): Boolean
    fun remind(at: Long, text: String)
    fun reminders(): List<Pair<Long, String>>
    fun reloadWebApps()
    /** Shows the user what an agent wants to do, and waits for their tap. Blocking, off the main thread. */
    fun ask(action: PhoneAction): Boolean
    fun askContact(name: String): Boolean
    /** What was done, or null when the phone cannot. */
    fun phone(action: PhoneAction): String?
    /** Calls or texts someone after the user's yes. Blocking, off the main thread. */
    fun reach(r: Reach): Reply
    fun asked(): List<Asked>
    val contactsAllowed: Boolean
    /** People with that name, or null when the user has not allowed looking them up. */
    fun contacts(name: String): List<ContactEntry>?
    /** Android only lets an app that is on screen open things. */
    val onScreen: Boolean
    fun petSay(text: String)
    fun petName(name: String)
    fun petShow(on: Boolean)
    fun petTalk(on: Boolean)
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
        "font" -> if (rest.firstOrNull() == "list") ok(target.fonts().joinToString("\n") { if (it == target.font) "* $it" else "  $it" })
        else if (rest.firstOrNull() == "set") { val n = rest.getOrNull(1).orEmpty(); if (target.setFont(n)) ok(n) else Reply(1, "There is no font called '$n'. See: infina font list\n") }
        else {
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
        "wallpaper" -> if (target.setWallpaper(rest.firstOrNull().orEmpty())) ok() else bad("usage: infina wallpaper ${Wallpaper.CHOICES.joinToString("|")}")
        "ask" -> {
            val who = rest.firstOrNull().orEmpty(); val text = rest.drop(1).joinToString(" ").trim()
            if (who == "replies") ok(target.asked().takeLast(10).joinToString("\n") { a -> "%tF %<tR\t%s\t%s\t%s".format(a.at, a.who, a.text, a.reply ?: "(no answer yet)") }.ifEmpty { "Nobody was asked yet" })
            else if (who.isEmpty() || text.isEmpty() || text.length > 300) bad("usage: infina ask WHO|NUMBER \"QUESTION\" (up to 300 letters), infina ask replies")
            else if (!target.onScreen) Reply(1, "Infina is not on screen, so the user cannot be asked. Use infina notify to tell them.\n")
            else target.reach(Reach(who, text))
        }
        "message" -> {
            val who = rest.firstOrNull().orEmpty(); val text = rest.drop(1).joinToString(" ").trim()
            if (who.isEmpty() || text.isEmpty() || text.length > 300) bad("usage: infina message WHO|NUMBER \"TEXT\" (up to 300 letters)")
            else if (!target.onScreen) Reply(1, "Infina is not on screen, so the user cannot be asked. Use infina notify to tell them.\n")
            else target.reach(Reach(who, text, plain = true))
        }
        "phone" -> if (rest.firstOrNull() == "call") {
            val who = rest.drop(1).joinToString(" ").trim()
            if (who.isEmpty()) bad("usage: infina phone call WHO|NUMBER") else if (!target.onScreen) Reply(1, "Infina is not on screen, so the user cannot be asked.\n") else target.reach(Reach(who, null))
        } else {
            val action = parsePhoneCommand(rest)
            if (action == null) bad("usage: infina phone timer 10m|alarm 07:30|open ADDRESS or APP|search TEXT|map PLACE|dial NUMBER|event TITLE|share TEXT|email ADDRESS SUBJECT TEXT|sms NUMBER TEXT|whatsapp NUMBER TEXT|settings ${SETTINGS_PAGES.keys.joinToString("|")}")
            else if (!target.onScreen) Reply(1, "Infina is not on screen, and Android only lets apps on screen open things. Use infina notify to tell the user.\n")
            else if (action.reachesSomeone() && !target.ask(action)) Reply(1, REFUSED)
            else target.phone(action)?.let { ok(it) } ?: Reply(1, "The phone has nothing that can do that\n")
        }
        "contacts" -> {
            val name = rest.drop(1).joinToString(" ")
            if (rest.firstOrNull() != "find" || contactQuery(name) == null) bad("usage: infina contacts find NAME (two letters or more)")
            else if (!target.contactsAllowed) Reply(1, "Looking up contacts is off. The user can turn it on in Infina: menu, System, \"Contacts for agents\".\n")
            else if (!target.onScreen) Reply(1, "Infina is not on screen, so the user cannot be asked. Use infina notify to tell them.\n")
            else if (!target.askContact(name)) Reply(1, REFUSED)
            else target.contacts(name)?.let { found -> if (found.isEmpty()) Reply(1, "Nobody called \"$name\"\n") else ok(found.joinToString("\n") { "${it.name}\t${it.kind}\t${it.value}" }) }
                ?: Reply(1, "Looking up contacts is off\n")
        }
        "webapps" -> { target.reloadWebApps(); ok() }
        "remind" -> if (rest.isEmpty() || rest[0] == "list") ok(target.reminders().joinToString("\n") { (at, text) -> "%tF %<tR  %s".format(at, text) }.ifEmpty { "No reminders" })
        else {
            val at = parseWhen(rest[0], System.currentTimeMillis()); val text = rest.drop(1).joinToString(" ").take(140)
            if (at == null || text.isBlank()) bad("usage: infina remind 20m|1h30m|18:30 TEXT") else { target.remind(at, text); ok("I will remind you at %tR".format(at)) }
        }
        "theme" -> when (rest.firstOrNull() ?: "current") {
            "current" -> ok(target.theme)
            "list" -> ok(target.themes().joinToString("\n") { if (it == target.theme) "* $it" else "  $it" })
            "next" -> { val all = target.themes(); target.setTheme(all[(all.indexOf(target.theme) + 1) % all.size]); ok(target.theme) }
            "set" -> {
                val id = rest.getOrNull(1).orEmpty()
                if (target.setTheme(id)) ok(id) else Reply(1, "There is no theme called '$id'. See: infina theme list\n")
            }
            else -> bad("usage: infina theme list|current|next|set NAME")
        }
        "pet" -> {
            val text = rest.drop(1).joinToString(" ")
            when (rest.firstOrNull()) {
                "say" -> { target.petSay(text); ok() }
                "name" -> { target.petName(text); ok() }
                "show", "hide" -> { target.petShow(rest[0] == "show"); ok() }
                "talk", "mute" -> { target.petTalk(rest[0] == "talk"); ok() }
                else -> bad("usage: infina pet say TEXT|name NAME|show|hide|talk|mute")
            }
        }
        "show" -> when (rest.firstOrNull()) {
            in PANELS -> { target.show(PANELS.getValue(rest[0])); ok() }
            else -> bad("usage: infina show ${PANELS.keys.joinToString("|")}")
        }
        else -> bad("Unknown request")
    }
}

internal const val REFUSED = "The user said no, or did not answer. Do not try again or find another way. Ask what they would like instead.\n"
