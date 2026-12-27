<img src="docs/img/icon.png" width="96" alt="">

# Infina

**A developer home screen for Android, with real Linux inside.** Debian, live terminals, projects and coding agents on a normal phone. No root, no server, no ads.

[Website](https://pratiyush.github.io/infina/) · [Download the beta](https://github.com/Pratiyush/infina/releases) · [Changelog](CHANGELOG.md) · [Roadmap](ROADMAP.md) · [Guide](docs/guide.md) · [Privacy](PRIVACY.md) · [Security](SECURITY.md)

<img src="docs/img/home.png" width="240" alt="Home screen with a live terminal"> <img src="docs/img/agents.png" width="240" alt="Agent deck"> <img src="docs/img/tools.png" width="240" alt="Tools with sizes">

## What it does

- **Linux:** Debian 13 with `apt`, Bash, Zsh, tmux, Git, Python, Node, Neovim and more.
- **Agents:** Claude Code, Codex, OpenCode and Antigravity in their own real interface. Start them in a folder you choose, stop them, and resume any earlier conversation.
- **Home screen:** your apps, projects and running terminals in one place. Optional.
- **Say it:** "set a timer for ten minutes", "open google.com". Harder requests go to your agent.
- **Reach people:** "call my wife", "where is my wife?", "message my wife I am late". You tap yes before anything goes out. Agents can prepare the same.
- **Skills:** one folder, `~/.skills`, for all agents.
- **Themes:** eleven, in [Omarchy](https://github.com/omacom/omarchy)'s format, across app and terminals.
- **Mithu:** a parrot who tells you when work is done.

## Install

Needs Android 11 or newer and a 64-bit ARM phone. The app is 36 MB. Linux unpacks to about 110 MB, and each agent adds several hundred.

1. Download the APK from [Releases](https://github.com/Pratiyush/infina/releases) and open it. Android asks you to allow installs from your browser.
2. Open Infina. Linux is set up in seconds, without a download.
3. In the menu, open **Tools** to add Git, an agent and so on.

> **This is a beta.** It is signed with a test key, so the final release will need a reinstall. Copy your projects out first.

## Limits, honestly

- Linux runs through [PRoot](https://github.com/termux/proot). It is **not** a security wall: agents and programs can read everything in Infina's home folder.
- No Docker, systemd or real root.
- Android allows about 32 background processes and can close the app. Infina saves what it can and offers to resume.
- Tested on one phone, a Galaxy S23 Ultra with Android 17, and an emulator.
- Calls and texts need Android's permission, asked for the first time you use them. If Android refuses, open Infina in the phone settings, tap the three dots, then **Allow restricted settings**.
- Answers to your questions are only seen when they come as plain SMS, not as RCS chat or WhatsApp.
- An agent cannot speak in a phone call. Android does not allow it.
- "Set a timer" and similar requests are understood in English only.

## Build it

You need JDK 17 or newer, the Android SDK, NDK 28.2 and Python 3.

```bash
native/build.sh
python3 rootfs/fetch-debian.py layer.tgz
python3 rootfs/build-image.py layer.tgz app/src/main/assets/debian.tgz
./gradlew assembleDebug
```

`rootfs/debian.lock.json` records the exact Debian image used for releases.

## Help

Fix a translation, add a parrot line, share a theme. Start with [CONTRIBUTING.md](CONTRIBUTING.md). Working with a coding agent? Give it the prompt in [HANDOVER.md](HANDOVER.md).

**All documents:** [guide](docs/guide.md) · [commands](docs/commands.md) · [skills](docs/skills.md) · [features](docs/features.md) · [architecture](docs/architecture.md) · [to do](do.md) · [roadmap](ROADMAP.md) · [changelog](CHANGELOG.md)

## Licence

[GPL-3.0](LICENSE). Other people's work is listed in [third_party](third_party/README.md). Infina is not affiliated with Omarchy, Debian, Termux, Anthropic, OpenAI or Google.
