# Changelog

What each version brought, newest first. Versions before 0.8.0 were private builds.

## 0.9.2 - 2026-12-27 · Where to work

**New**
- Starting an agent asks which folder it should work in. Infina suggests a good name from your task, you can change it, or choose a folder you have.
- An Enter key right beside the arrow keys.

## 0.9.1 - 2026-12-27 · Reach people

**New**
- "Call my wife": after your yes, Infina calls directly on loudspeaker.
- "Where is my wife?" or "ask my wife where she is": after your yes, Infina asks by text message, and the parrot tells you the answer.
- "Message my wife I am late": sent after your yes, with nothing to open.
- The first time, you pick the person once from Android's own contact list. After that, Infina remembers.
- Your agent can do the same and picks the fitting way, with the new `ask-someone` skill.

**Good to know**
- Of your incoming messages, Infina only looks at answers from people it has just asked. All others are dropped at once.
- An app cannot speak in a phone call on Android, so questions go by text.

## 0.9.0 - 2026-12-27 · Pick up where you left off

**New**
- Earlier conversations open like a folder on the agent page. Tap one, and you are back in exactly that conversation.
- Messages from the home screen, typed or spoken, go to your default agent and carry on the current conversation. "In a new conversation" starts fresh.
- One skills folder, `~/.skills`, for all agents. A skill you add there works in Claude Code, Codex, OpenCode and Antigravity.
- Six starter skills: phone, message, contact-grab, settings, infina, and one that makes new skills.
- Agents can write an email, text or WhatsApp message for you, also to numbers without a country code. You press send.
- Agents can look up one contact by name, if you turn on "Contacts for agents" in System. It is off until you do.
- `infina agent conversations` and `infina skill`.
- The parrot uses the most natural voice on your phone, and you can try others under Appearance.

**Safe by design**
- Before an agent opens a call, message, email or contact, Infina shows you exactly who and what, and waits for your tap. Agents cannot press it.
- A message from the home screen is never typed into an agent that is asking a question, so it cannot approve anything by accident. It is copied for you instead.

**Fixed**
- "Continue" could be offered for Antigravity and OpenCode in projects where they were never used.

## 0.8.1 - 2026-12-27 · Readable at the top

**Fixed**
- The phone's clock and battery icons were hard to see on the home screen when a light theme met a dark wallpaper. They now follow the wallpaper.
- With Android's own wallpaper, old pictures could linger between the panels.

## 0.8.0 - 2026-12-27 · First public beta

**New**
- Permanent app ID, `dev.infina.app`.
- "Show my alarms", "search YouTube for lofi", "take me home" and "remind me tomorrow at 4 pm" are understood.
- Changelog, privacy page and website.

**Fixed**
- Everyday phrases that failed before: "ten minutes", "half an hour", "alarm 6:30", "7 p.m.", "open google dot com".
- Work requests such as "start the server" or "search the code" no longer open an app or the web. They go to your agent.
- An app opens only when its name matches closely.
- `bat` was unreadable on light themes.

**Know before you install**
- This beta is signed with a test key. The final release needs a reinstall, so copy your projects out first.

## 0.7.2 - 2026-12-27 · Say it

- Say or type a timer, alarm, web page, app, search, place or phone number, and it happens. No AI is involved.
- Agents can do the same with `infina phone`. Infina never places a call or sends a message for you.
- Stop an agent from the home screen, and resume earlier conversations.
- Text size buttons on every terminal.
- Hindi, German, Spanish, French, Brazilian Portuguese and Simplified Chinese.

## 0.7.0 - 2026-12-26 · A new home screen

- Wallpaper, dock, app list, and live terminals you swipe between.
- One bar for apps, actions and agents.
- Menu with every action, shortcut list, reminders, clipboard history, web apps.
- Pull-down agent over any terminal.
- Themes from a Git address, coding fonts, hooks, one command to update everything.
- OpenCode, Antigravity, GitHub CLI, Lazygit, btop and Starship as optional tools.
- The parrot can speak, using your phone's own voice.

## 0.6.0 - 2026-12-26 · Colour and a parrot

- Eleven themes that recolour the app, terminals and tmux together.
- Mithu, a pixel parrot who tells you what is running and what has finished.

## 0.5.0 - 2026-12-26 · Agents

- Choose a default agent and start it with one tap.
- Pick a conversation up again after Android closes the app.
- Agents learn Infina's commands and limits by themselves.
- See how much of your plan is left.

## 0.4.0 - 2026-12-26 · Home

- Optional home screen with search over apps and projects.

## 0.3.0 - 2026-12-26 · Projects

- Projects that keep running after you close their tab.
- Editor, agent and shell side by side, or one at a time in portrait.
- Git worktrees, saved SSH servers with reconnect, a file browser, and alerts when work finishes.
- A cleanup that never touches unsaved or unmerged work.

## 0.2.0 - 2026-12-26 · Tools

- Install, update and remove tools, with sizes shown first.
- Health check, one-tap repair, and a Linux reset that keeps your files.
- The `infina` command.

## 0.1.0 - 2026-12-26 · A terminal

- Debian 13 on a normal phone, without root.
- Tabs, a touch key row, copy and paste, pinch to zoom, physical keyboards.
