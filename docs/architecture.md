# How Infina is built

```
app/                Compose interface, home screen, agents, projects, alerts
app/src/main/assets/guest/   The infina command, tool recipes, themes, tmux and shell setup
runtime/            Installs, repairs and starts Debian
terminal-emulator/  Termux's terminal engine
terminal-view/      Termux's terminal renderer
native/             Builds PRoot from pinned source
rootfs/             Fetches and prepares the Debian image
tools/              Tests on a device, translations, parrot sprites, call test
```

- **Linux:** a Debian arm64 image ships in the APK and is unpacked on first start. PRoot ships as a native library, because Android runs only programs that came with the app.
- **PRoot is not a container.** Android's app sandbox is the only wall.
- **Home is outside the system folder,** so a repair or reset never touches projects.
- **One command for everything:** `infina` talks to the app over a private Unix socket. Buttons and commands share the same code.
- **Projects** live in a tmux server with its own PRoot, so they outlive their tab.
- **Agents** are the makers' unmodified programs in a terminal. Plan usage comes from what they report, never from sign-in tokens.
- **Phone requests** use fixed rules in `Phone.kt`. Each phrase is a line in `PhoneTest.kt`: add the phrase there first when one goes wrong. An unsure request goes to the agent.
- **Skills** live once in `~/.agents/skills` (`~/.skills` for short), where Codex and OpenCode look by themselves. `skills_link` in `lib/skills.sh` links each one for Claude Code and Antigravity, whenever an agent starts or is installed.
- **Messages from the home screen** are typed into a running agent only when its empty message box is on screen (`message_box` in `lib/agents.sh`).
- **Reaching people:** `Reach.kt` understands "call my wife" and does it, `Phone.kt` handles everything else on the phone. Both the home screen and `infina phone`, `ask` and `message` end in `Asker`, which shows who and what and waits for a tap. No answer means no.
- **Answers:** `TextReceiver` compares each incoming SMS with the people asked in the last day and drops all others at once.
- **Who "my wife" is** stands in `~/.config/infina/people`, a plain file. The number comes from Android's own contact picker, which hands over only what was tapped.
- **A new agent** gets its folder from `StartDialog.kt`, which suggests a name from the task.

```
You ──► bar or microphone ──► a rule fits?  ──yes──► Infina does it (people: only after your yes)
                                   │
                                   no
                                   ▼
                              your agent ──► infina command ──► the same app code, the same question to you
```
