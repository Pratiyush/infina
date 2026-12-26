# Third-party code

| Code | Source | Licence |
|---|---|---|
| `terminal-emulator/`, `terminal-view/` | https://github.com/termux-play-store/termux-apps at `dd9cbcd6a10d0d84906067f9fd16cf9872503b08` | See `termux-LICENSE.md` |
| PRoot (built by `native/build.sh`) | https://github.com/termux/proot at `1a33994c295631264d272c705bc60e81a58f272e` | GPL-2.0-or-later |
| talloc 2.6.0 (linked into PRoot) | https://www.samba.org/ftp/talloc/ | LGPL-3.0-or-later |
| Debian 13 arm64 slim image | `rootfs/debian.lock.json` | Per package, in `/usr/share/doc` |
| Tokyo Night palette values | https://github.com/omacom/omarchy | MIT |

Local changes to the Termux modules: build files, and `TerminalView.getActiveSelectedText()`.
