. /opt/infina/lib/projects.sh
STATE="$HOME/.local/state/infina"
DEFAULT_FILE="$HOME/.config/infina/agent"

agent_ready() { is_agent "$1" && [ -e "/usr/local/bin/$1" ]; }
agent_default() {
  local a; a=$(cat "$DEFAULT_FILE" 2>/dev/null)
  agent_ready "$a" && { echo "$a"; return; }
  for a in $AGENTS; do agent_ready "$a" && { echo "$a"; return; }; done; return 1
}

agents_list() {
  local a def; def=$(agent_default)
  for a in $AGENTS; do
    if [ "$1" = --tsv ]; then printf '%s\t%s\t%s\n' "$a" "$(agent_ready "$a" && echo 1 || echo 0)" "$([ "$a" = "$def" ] && echo 1 || echo 0)"
    else echo "$([ "$a" = "$def" ] && echo "${G}★${N}" || echo " ") $a$(agent_ready "$a" || echo "  not installed")"; fi
  done
}

# Agent, period, percent used, reset time, time of reading. The last two are Unix seconds.
usage_rows() {
  [ -x /usr/local/bin/node ] || return 0
  cat "$STATE/usage/claude" 2>/dev/null; node /opt/infina/agents/codex-usage.js 2>/dev/null
}
usage() {
  local rows now a w used reset when; rows=$(usage_rows)
  if [ "$1" = --tsv ]; then [ -z "$rows" ] || echo "$rows"; return; fi
  [ -n "$rows" ] || { echo "Nothing yet. Limits appear after an agent on a subscription has answered once."; return; }
  now=$(date +%s)
  while IFS=$'\t' read -r a w used reset when; do
    if [ "$reset" -gt 0 ] && [ "$reset" -le "$now" ]; then echo "$a  $w: reset since the last reading"
    else echo "$a  $w: $((100 - used))% left$([ "$reset" -gt 0 ] && date -d "@$reset" '+, resets %a %H:%M')  ${D}as of $(date -d "@$when" '+%a %H:%M')${N}"; fi
  done <<<"$rows"
}

# Opens an agent in a project: goes to it if it is already there, else starts it in its own window.
agent_start() {
  local a= p= cont= prompt= s dir pane cmd
  while [ $# -gt 0 ]; do case "$1" in
    --continue) cont=1 ;; --project) p="$2"; shift ;; --agent) a="$2"; shift ;; --prompt) prompt="$2"; shift ;;
    -*) die "usage: infina agent [claude|codex] [--project NAME] [--continue]" ;; *) a="$1" ;; esac; shift; done
  [ -n "$a" ] || a=$(agent_default) || die "no agent is installed. Run: infina install claude"
  check_agents "$a"; need tmux
  if [ -z "$p" ]; then case "$PWD/" in "$PROJECTS"/?*) p=${PWD#"$PROJECTS"/}; p=${p%%/*} ;; *) p=scratch ;; esac; fi
  valid_name "$p" || die "'$p' is not a project name"
  [ -d "$PROJECTS/$p" ] || { [ "$p" = scratch ] || die "no project called '$p'"; mkdir -p "$PROJECTS/scratch"; }
  s=$(session_of "$p"); dir="$PROJECTS/$p"; cmd=$(agent_command "$a" "$dir" "$cont")
  [ -z "$prompt" ] || case "$a" in opencode) cmd="opencode --prompt $(printf %q "$prompt")" ;; agy) cmd="agy -i $(printf %q "$prompt")" ;; *) cmd="$a $(printf %q "$prompt")" ;; esac
  if running "$p"; then
    pane=$($TMUX_REAL list-panes -s -t "=$s" -F '#{pane_current_command} #{pane_id}' | awk -v a="$a" '$1==a{print $2; exit}')
    if [ -n "$pane" ] && [ -z "$prompt" ]; then $TMUX_REAL select-window -t "$pane"; $TMUX_REAL select-pane -Z -t "$pane"
    else pane=$($TMUX_REAL new-window -t "=$s:" -n "$a" -c "$dir" -P -F '#{pane_id}'); $TMUX_REAL send-keys -t "$pane" "$cmd" Enter; fi
  else new_session "$p"; $TMUX_REAL rename-window -t "=$s:" "$a"; $TMUX_REAL send-keys -t "=$s:" "$cmd" Enter; fi
  remember "$p" "$a"; go_to "$s"
}

default_agent() {
  [ $# -gt 0 ] || { agent_default || die "no agent is installed"; return; }
  check_agents "$1"; mkdir -p "$(dirname "$DEFAULT_FILE")"; echo "$1" > "$DEFAULT_FILE"; echo "$1 is now your default agent."
}

# Several sign-ins for one agent. "main" is the agent's own, which is never moved or deleted here.
account() {
  local sub="$1" a="$2" n="$3" x cur
  [ "$sub" = list ] || [ -z "$sub" ] || case "$a" in claude|codex) ;; *) die "accounts work for claude and codex" ;; esac
  case "$sub" in
    ''|list) for a in claude codex; do cur=$(account_of $a); echo "$a"; echo "  $([ -z "$cur" ] && echo '*' || echo ' ') main"
        for x in "$ACCOUNTS/$a"/*/; do [ -d "$x" ] && x=$(basename "$x") && echo "  $([ "$x" = "$cur" ] && echo '*' || echo ' ') $x"; done; done ;;
    add) valid_name "$n" && [ "$n" != main ] || die "usage: infina agent account add claude|codex NAME"
      mkdir -p "$ACCOUNTS/$a/$n"; chmod 700 "$ACCOUNTS" "$ACCOUNTS/$a" "$ACCOUNTS/$a/$n"; account use "$a" "$n"; echo "Start $a and sign in with the new account." ;;
    use) if [ "$n" = main ]; then rm -f "$ACCOUNTS/$a.active"; else valid_name "$n" && [ -d "$ACCOUNTS/$a/$n" ] || die "no $a account called '$n'"; echo "$n" > "$ACCOUNTS/$a.active"; fi
      echo "$a now uses $n. Agents already running keep their account." ;;
    remove) [ "$n" != main ] && valid_name "$n" && [ -d "$ACCOUNTS/$a/$n" ] || die "no $a account called '$n'"
      read -rp "Delete the $a account '$n' from this phone, with its sign-in and conversations? [y/N] " x; [[ "$x" == [yY]* ]] || { echo "Kept."; return 1; }
      [ "$(account_of "$a")" = "$n" ] && rm -f "$ACCOUNTS/$a.active"; rm -rf "${ACCOUNTS:?}/$a/$n"; echo "$n removed." ;;
    *) die "usage: infina agent account list|add|use|remove claude|codex NAME" ;;
  esac
}

# Ends one agent and leaves the rest of the project open. Agents save as they go, so it can be resumed.
agent_stop() {
  local a="$1" p="$2" pane; is_agent "$a" && valid_name "$p" || die "usage: infina agent stop AGENT PROJECT"
  pane=$($TMUX_REAL list-panes -s -t "=$(session_of "$p")" -F '#{pane_current_command} #{pane_id}' 2>/dev/null | awk -v a="$a" '$1==a{print $2; exit}')
  [ -n "$pane" ] || die "$a is not running in $p"
  $TMUX_REAL kill-pane -t "$pane" && echo "$a stopped in $p. Resume with: infina agent $a --project $p --continue"
}

agent_cmd() {
  case "$1" in
    list) shift; agents_list "$@" ;;
    default) shift; default_agent "$@" ;;
    prompt) shift; [ -n "$*" ] || die 'usage: infina agent prompt "TASK"'; agent_start --prompt "$*" ;;
    stop) shift; agent_stop "$@" ;;
    account) shift; account "$@" ;;
    usage) shift; usage "$@" ;;
    *) agent_start "$@" ;;
  esac
}
