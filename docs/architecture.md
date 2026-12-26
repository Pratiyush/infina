# How Infina is built

```
app/                Compose interface, home screen, agents, projects, alerts
app/src/main/assets/guest/   The infina command, tool recipes, themes, tmux and shell setup
runtime/            Installs, repairs and starts Debian
terminal-emulator/  Termux's terminal engine
terminal-view/      Termux's terminal renderer
native/             Builds PRoot from pinned source
rootfs/             Fetches and prepares the Debian image
tools/              Tests on a device, translations, parrot sprites
```

- **Linux:** a Debian arm64 image ships in the APK and is unpacked on first start. PRoot ships as a native library, because Android runs only programs that came with the app.
- **PRoot is not a container.** Android's app sandbox is the only wall.
- **Home is outside the system folder,** so a repair or reset never touches projects.
- **One command for everything:** `infina` talks to the app over a private Unix socket. Buttons and commands share the same code.
- **Projects** live in a tmux server with its own PRoot, so they outlive their tab.
- **Agents** are the makers' unmodified programs in a terminal. Plan usage comes from what they report, never from sign-in tokens.
- **Phone requests** use fixed rules in `Phone.kt`. Each phrase is a line in `PhoneTest.kt`: add the phrase there first when one goes wrong. An unsure request goes to the agent.
