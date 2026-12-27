---
name: infina
description: How this environment works and what it cannot do. Use before installing software, starting servers or long-running jobs, using Docker, sudo, systemd or a browser, copying to the clipboard, opening terminals or projects, making Git worktrees, freeing space, or when a command fails in a way that seems specific to this machine.
---

# Working inside Infina

You are in Debian (arm64) on an Android phone, inside the Infina app. It runs through PRoot, not a virtual machine or container.

## What does not work

- No Docker, systemd, kernel modules, `mount`, or real root. You appear as root, but only inside this environment, so `sudo` is neither needed nor installed.
- No hard links. Tools that need them may fail or leave broken links.
- No graphical browser or desktop apps. For a web page, start its server and give the user the `http://localhost:PORT` address to open on the phone.
- Ports below 1024 cannot be used.
- `/proc` figures such as load, uptime and CPU are placeholders. Do not draw conclusions from them.

## Limits to respect

- Android allows 32 background processes for everything together, and may end some beyond that. Prefer one worker (`--maxWorkers=1`, `-j2`), avoid watchers you do not need, and stop servers when done.
- Storage is small. Run `infina status` before a large install, and tell the user the size.
- Android can close the whole app at any time. Save work to files and commit often.
- Nothing here isolates programs from each other. Everything in `/root`, including SSH keys, is readable by anything you run. Do not run untrusted code without asking the user.

## Commands

| Need | Command |
|---|---|
| Storage, processes, terminals | `infina status` |
| Something is broken | `infina doctor`, then `infina doctor --fix` |
| Tools with sizes, install one | `infina tools`, `infina install NAME` |
| Any other package | `apt-get install NAME` |
| Projects | `infina projects`, `infina new NAME` |
| Second branch at once | `infina worktree add BRANCH` |
| Copy text for the user | `some-command \| infina copy` |
| Remind the user later | `infina remind 20m "text"` |
| Tell the user something finished | `infina notify "text"` |
| Change the look | `infina theme list`, `infina theme set NAME` |
| Open another terminal | `infina tab new COMMAND` |
| Another agent on a task | `infina agent codex --project NAME --prompt "task"` |
| Earlier conversations | `infina agent conversations` |
| Find space to free | `infina clean` (lists only) |

Projects live in `~/projects`. Update Claude Code or Codex only with `infina install claude` or `infina install codex`: their own updaters leave a broken install here.

## Making a theme

Write `~/.config/infina/themes/NAME/colors.toml`. Every value is a six-digit hex colour in double quotes, except `mode`, which is "dark" or "light":

`mode`, `accent`, `selection`, `muted`, `background`, `dark_background`, `darker_background`, `lighter_background`, `foreground`, `dark_foreground`, `light_foreground`, `bright_foreground`, `red`, `yellow`, `orange`, `green`, `cyan`, `blue`, `magenta`, `brown`, and `bright_red`, `bright_yellow`, `bright_green`, `bright_cyan`, `bright_blue`, `bright_magenta`.

Use `/opt/infina/themes/tokyo-night/colors.toml` as the model. Keep `foreground` on `background` at a contrast of 7 to 1 or more, and the colours at 4.5 to 1. Then run `infina theme set NAME`.

## Ask the user first

Before `infina remove`, `infina clean` with items or `--safe`, `infina stop`, and `infina ssh forward`, which lets other apps on the phone reach the port. Resetting Linux can only be done by the user, in the app.
