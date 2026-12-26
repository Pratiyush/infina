# Sourced by /etc/profile. Change anything here from your own ~/.bash_profile, which runs later.
case ":$PATH:" in *:/opt/infinna/bin:*) ;; *) PATH="/opt/infinna/bin:$HOME/.local/bin:$PATH" ;; esac
export PATH
# Claude Code's self-update breaks itself here (see npm_install in lib/tools.sh). Use: infinna install claude
export DISABLE_AUTOUPDATER=1
if [ -n "$BASH_VERSION" ] && [ -n "$PS1" ] && [ -x /usr/bin/zoxide ]; then
  # Aliases follow Omarchy's names, so desktop habits carry over.
  eval "$(zoxide init bash --cmd cd)"
  [ -r /usr/share/doc/fzf/examples/key-bindings.bash ] && . /usr/share/doc/fzf/examples/key-bindings.bash
  alias ls='eza --group-directories-first' ll='eza -lh --group-directories-first' lsa='eza -lah --group-directories-first'
  alias lt='eza --tree --level=2'
  alias ff="fzf --preview 'batcat --style=numbers --color=always {}'"
  alias ..='cd ..' ...='cd ../..'
fi
