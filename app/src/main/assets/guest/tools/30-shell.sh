id=shell name='Shell tools' bin=/usr/bin/zoxide size=24 source=Debian apt='zoxide fzf eza fd-find bat tealdeer' docs=https://github.com/ajeetdsouza/zoxide
about='fzf, zoxide, eza, fd, bat and tldr, with short aliases'
note='Open a new terminal afterwards to use the aliases.'
tool_install() { apt_install $apt && ln -sf /usr/bin/batcat /usr/local/bin/bat && ln -sf /usr/bin/fdfind /usr/local/bin/fd; }
tool_remove() { apt_remove $apt && rm -f /usr/local/bin/bat /usr/local/bin/fd; }
