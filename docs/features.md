# What Infina can do today

Version 0.9.2. "Phone" means tried on a real Galaxy S23 Ultra, "emulator" on an Android emulator, "tests" by automatic tests only.

## Linux and terminals

| Feature | Checked |
|---|---|
| Debian 13 without root, ready in seconds, works without a download | Phone |
| Tabs, touch key rows with **Enter beside the arrows**, sticky Ctrl and Alt, copy, paste, pinch to zoom | Emulator, tests |
| 18 installable tools with sizes, update and remove; one command updates all | Emulator |
| Health check, repair, reset that keeps your files, cleanup that spares unsaved work | Emulator, tests |
| The `infina` command: everything the app can do, from a terminal or an agent | Tests |

## Projects and agents

| Feature | Checked |
|---|---|
| Projects that outlive their tab, one pane in portrait and a split in landscape, Git worktrees | Emulator, tests |
| Claude Code, Codex, OpenCode, Antigravity, unchanged from their makers | Emulator. Antigravity also on the phone |
| **Asks for the folder when an agent starts**, suggests a name from the task | Emulator |
| Earlier conversations: open the list, tap one, carry on exactly there | Emulator, with stand-in AI replies |
| Messages from the home screen carry on with the default agent, never typed into a question | Emulator, tests |
| Stop from the home screen, finished alerts, plan usage, several accounts | Emulator |
| One skills folder `~/.skills` for all agents, seven starter skills | Emulator |

Starter skills: `infina`, `phone`, `ask-someone`, `message`, `contact-grab`, `settings`, `make-skill`. More under [do.md](../do.md).

## Phone actions

| You say or type | What happens | Checked |
|---|---|---|
| "Set a timer for ten minutes", "wake me at 7" | Set at once | Emulator |
| "Remind me in half an hour to stretch" | The parrot tells you | Emulator |
| "Open google dot com", "open WhatsApp", "take me home" | Opens it | Emulator |
| "Call my wife" | After your yes, calls on loudspeaker | Emulator |
| "Where is my wife?", "ask my wife where she is" | After your yes, asks by text and tells you the answer | Phone: the question was sent. The answer came as an RCS chat, which Infina cannot see yet |
| "Message my wife I am late" | After your yes, sends the text | Emulator |
| Agents: contact lookup, WhatsApp and email drafts | After your yes. You press send | Emulator |

## Home screen and looks

| Feature | Checked |
|---|---|
| Optional home screen: clock, phone status, live terminals, dock, app list, one bar for everything | Phone |
| 11 themes in Omarchy's format across app, terminals and tmux; themes from a Git address | Emulator |
| Wallpapers, fonts, icons at the top that stay readable | Phone |
| Mithu the parrot: says what runs and what finished, natural voice with a choice of voices | Phone |
| English, German, Spanish, French, Hindi, Portuguese, Chinese | Emulator |

## Beta test only, needs a computer

`tools/call`: an AI that calls over the phone's own SIM. Hearing the other side works on a real call with Wi-Fi Calling off. **Speaking is not proven.** It says it is an AI, asks before recording, and saves nothing without a clear yes.

## Not possible for a normal app on Android

Speaking in a phone call, switching Wi-Fi or Bluetooth, tapping inside other apps. All three need Android's debugging access; see [do.md](../do.md).
