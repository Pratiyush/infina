# Working on Infina

For any coding agent: Claude Code, Codex, Antigravity, OpenCode. `CLAUDE.md` only points here.

Infina is an Android home screen for developers with real Linux inside: Debian under PRoot, live terminals, projects, coding agents, and phone actions that agents can prepare. GPL-3.0. Kotlin and Compose, plus Bash for the Linux side.

## Read first

| File | What is in it |
|---|---|
| [do.md](do.md) | Everything still to do, in order. **Update it whenever something is asked for, finished or dropped** |
| [docs/features.md](docs/features.md) | Everything that works today and how it was checked |
| [docs/architecture.md](docs/architecture.md) | How the parts fit together |
| [CHANGELOG.md](CHANGELOG.md) | What each version brought |
| [docs/guide.md](docs/guide.md), [docs/commands.md](docs/commands.md), [docs/skills.md](docs/skills.md) | For users: how to use it, all commands, skills |
| [SECURITY.md](SECURITY.md), [PRIVACY.md](PRIVACY.md) | What protects the user, and what does not |
| [HANDOVER.md](HANDOVER.md) | The prompt that starts a new agent on this project |
| `private/STATUS.md` | Where work stopped last. Only on the owner's devices, never in Git |

## Rules

1. **Nothing reaches a person without the user's tap.** Calls, messages, emails and contact lookups go through `Asker` in `Ask.kt`. Never add a way around it.
2. **Never commit** signing keys (test ones too), sign-ins, phone numbers, email addresses, or anything in `private/`.
3. **Pushing, releasing or changing the website needs the owner's OK each time.** Commit locally, one commit per finished piece.
4. Say plainly what was tested, how, and what was not. An emulator is not a phone, and a stand-in is not a signed-in agent.
5. Follow Omarchy's names and ideas where they fit a phone. Do not use its name or logo as branding.
6. Short, simple words in the app. No jargon in anything a user reads.
7. New rules for spoken requests start as a line in `PhoneTest.kt` or `ReachTest.kt`. When unsure, a request goes to the agent.
8. `docs/commands.md` mirrors `infina help`. Change both together.
9. No ads, no tracking, no server. A new permission needs a reason in `PRIVACY.md` and must be asked for only when used.

## Where things are

| Part | Place |
|---|---|
| Home screen, bar, agent deck | `HomeActivity.kt`, `HomePanels.kt`, `HomeBar.kt` |
| Terminal screen and key rows | `InfinaScreen.kt`, `MainActivity.kt`, `SessionManager.kt` |
| Folder question for a new agent | `StartDialog.kt` |
| Phone requests, calling and asking people | `Phone.kt`, `Reach.kt`, `Contacts.kt`, `Ask.kt` |
| Commands from Linux to the app | `Control.kt`, `ControlServer.kt` |
| The `infina` command | `app/src/main/assets/guest/bin/infina` and `guest/lib/*.sh` |
| Skills shared by all agents | `app/src/main/assets/guest/agents/skills/` |
| Installable tools | `app/src/main/assets/guest/tools/` |
| Languages | `app/src/main/res/values*/`, `tools/i18n/` |

Kotlin files are in `app/src/main/java/dev/infina/`.

## Build and test (on a computer)

```bash
native/build.sh                                   # once: PRoot from pinned source
python3 rootfs/fetch-debian.py layer.tgz          # once: Debian image
python3 rootfs/build-image.py layer.tgz app/src/main/assets/debian.tgz
./gradlew assembleDev assembleDevAndroidTest assembleRelease :app:testDevUnitTest :runtime:testDebugUnitTest :app:lintDebug
tools/device-test.sh                              # on-screen tests, in a separate "Infina Dev" app
```

Needs JDK 17 or newer, Android SDK 36, NDK 28.2 and Python 3. `ProjectTest` needs tmux in the dev app: `tools/guest.sh x 90 'infina install --yes tmux'`. `tools/guest.sh ID SECONDS 'command'` runs a command in the dev app's Linux.

## On a phone, inside Infina

- Reading, planning, writing docs, shell scripts, skills, translations and Kotlin edits all work.
- **The app cannot be built there.** Google ships no Android build tools for Linux on ARM. Commit the change, write in `private/STATUS.md` that it is not built or tested, and let the computer do that.
- Check shell scripts with `bash -n FILE`, scripts for Node with `node --check FILE`.
- Android allows about 32 processes. Use one worker, and stop what you start.
- `infina help` lists what the app can do for you.

## Known traps

- PRoot has no hard links, systemd, Docker or real root, and is not a security wall.
- Update Claude Code only with `infina install claude`. Its own updater breaks here.
- An app that is not on screen cannot open things. `infina phone` then says so.
- Android does not let a normal app speak or listen in a phone call.
- `StatusBar` icons on the home screen follow the wallpaper, not the theme (`Wallpaper.behindBars`).
- Compose text such as `it's` in `values.xml` needs care: an apostrophe must be escaped or avoided.
- After changing English text, run `tools/i18n/translate.py` with a local model, then `tools/i18n/hi.py`.
