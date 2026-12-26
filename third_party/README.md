# Third-party code

| Code | Source | Licence |
|---|---|---|
| `terminal-emulator/`, `terminal-view/` | https://github.com/termux-play-store/termux-apps at `dd9cbcd6a10d0d84906067f9fd16cf9872503b08` | See `termux-LICENSE.md` |
| PRoot (built by `native/build.sh`) | https://github.com/termux/proot at `1a33994c295631264d272c705bc60e81a58f272e` | GPL-2.0-or-later |
| talloc 2.6.0 (linked into PRoot) | https://www.samba.org/ftp/talloc/ | LGPL-3.0-or-later |
| Debian 13 arm64 slim image | `rootfs/debian.lock.json` | Per package, in `/usr/share/doc` inside the image. Source for every package: https://snapshot.debian.org |

Local changes to the Termux modules: build files, and `TerminalView.getActiveSelectedText()`.

| Asset | Source | Licence |
|---|---|---|
| Theme colours in `app/src/main/assets/guest/themes/` | https://github.com/omacom/omarchy at `9535cd2` | MIT, see `omarchy-LICENSE.txt` |
| tmux keys and shell aliases | Same | MIT |
| Fira Code | https://github.com/tonsky/FiraCode | OFL 1.1, see `FiraCode-OFL.txt` |
| IBM Plex Mono | https://github.com/IBM/plex | OFL 1.1, see `IBMPlexMono-OFL.txt` |
| JetBrains Mono 2.304 | https://github.com/JetBrains/JetBrainsMono | OFL 1.1, see `JetBrainsMono-OFL.txt` |
| Parrot sprites and both wallpapers | AI-generated for this project with FLUX 3 Image Klein, run locally by `tools/parrot/render.py`, then converted by `sprites.py` | FLUX Kommunity licence: commercial use of outputs under US$5M yearly revenue. Images must be reviewed by a person before release, and disclosed as AI-generated where the law requires it |

The complete source of the GPL and LGPL parts is this repository together with the pinned versions above. If you cannot get one of them, open an issue and it will be provided.
