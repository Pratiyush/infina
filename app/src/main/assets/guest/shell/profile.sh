# Sourced by /etc/profile. Change anything here from your own ~/.bash_profile, which runs later.
case ":$PATH:" in *:/opt/infina/bin:*) ;; *) PATH="/opt/infina/bin:$HOME/.local/bin:$PATH" ;; esac
export PATH
# Claude Code's self-update breaks itself here (see npm_install in lib/tools.sh). Use: infina install claude
export DISABLE_AUTOUPDATER=1
if [ -n "$BASH_VERSION" ] && [ -n "$PS1" ] && [ -x /usr/bin/zoxide ]; then
  # bat then uses the colours of the current theme. Its own are unreadable on light ones.
  export BAT_THEME="${BAT_THEME:-ansi}"
  # Aliases follow Omarchy's names, so desktop habits carry over.
  eval "$(zoxide init bash --cmd cd)"
  [ -r /usr/share/doc/fzf/examples/key-bindings.bash ] && . /usr/share/doc/fzf/examples/key-bindings.bash
  alias ls='eza --group-directories-first' ll='eza -lh --group-directories-first' lsa='eza -lah --group-directories-first'
  alias lt='eza --tree --level=2'
  alias ff="fzf --preview 'batcat --style=numbers --color=always {}'"
  alias ..='cd ..' ...='cd ../..'
fi
if [ -n "$BASH_VERSION" ] && [ -n "$PS1" ]; then
  # Worktrees, named as in Omarchy: ga BRANCH makes one and goes there, gd removes it and comes back.
  ga() { local d; d=$(infina worktree add "$@") && cd "$d"; }
  gd() { local d; d=$(infina worktree remove) && cd "$d"; }
  tdl() { infina layout "$@"; }
  # Omarchy's short names. Unlike there, agents keep asking before they act: nothing sandboxes them here.
  alias a='infina agent' cx='claude' cy='codex' t='tmux attach || tmux new -s Work'

  # Phone alert when a command that took 20 seconds or more ends. The app shows it only while you
  # are elsewhere, and only the command's first word is sent.
  _infina_none= # must be set, or bash skips the expression
  PS0='${_infina_none:$((_infina_t0=SECONDS)):0}'
  _infina_done() {
    local rc=$? took cmd
    # Starship runs first and changes $?, but keeps the real result here.
    [ -z "$STARSHIP_CMD_STATUS" ] || rc=$STARSHIP_CMD_STATUS
    [ -n "$_infina_t0" ] || return $rc
    took=$((SECONDS - _infina_t0)); unset _infina_t0
    if [ $took -ge 20 ]; then
      cmd=$(HISTTIMEFORMAT= history 1 | awk '{print $2}'); cmd=${cmd##*/}
      (infina notify "$cmd $([ $rc = 0 ] && echo finished || echo failed) after $((took/60))m $((took%60))s" >/dev/null 2>&1 &)
    fi
    return $rc
  }
  PROMPT_COMMAND="_infina_done${PROMPT_COMMAND:+;$PROMPT_COMMAND}"
fi
if [ -n "$BASH_VERSION" ] && [ -n "$PS1" ] && [ -x /usr/bin/starship ]; then
  [ -f ~/.config/starship.toml ] || export STARSHIP_CONFIG=/opt/infina/shell/starship.toml
  eval "$(starship init bash)"
fi
