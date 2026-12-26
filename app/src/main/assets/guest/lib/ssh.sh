# Servers are ordinary entries in ~/.ssh/config, so plain ssh, git and rsync see them too.
. /opt/infina/lib/projects.sh
CONFIG="$HOME/.ssh/config"
hosts() { [ -f "$CONFIG" ] && awk 'tolower($1)=="host"{for(i=2;i<=NF;i++) if ($i !~ /[*?!]/) print $i}' "$CONFIG"; }
known() { hosts | grep -qxF -- "$1"; }

ssh_cmd() {
  local sub="$1"
  case "$sub" in
    ''|list) hosts ;;
    add) shift; ssh_add "$@" ;;
    key) ssh_key ;;
    forward) shift; ssh_forward "$@" ;;
    forwards) $TMUX_REAL list-windows -t '=ports' -F '#W' 2>/dev/null || echo "No ports are forwarded." ;;
    unforward) $TMUX_REAL kill-window -t "=ports:=$2" 2>/dev/null || die "'$2' is not forwarded. See: infina ssh forwards" ;;
    _tunnel) shift; ssh_tunnel "$@" ;;
    *) need_ssh; known "$sub" || die "no server called '$sub'. Add it: infina ssh add NAME USER@HOST [PORT]"; ssh_keep "$sub" ;;
  esac
}
need_ssh() { [ -x /usr/bin/ssh ] || die "OpenSSH is not installed. Run: infina install ssh"; }
ssh_add() {
  local name="$1" user="${2%@*}" host="${2##*@}" port="${3:-22}"
  valid_name "$name" && [[ "$2" == *@* && "$user" =~ ^[A-Za-z0-9._-]+$ && "$host" =~ ^[A-Za-z0-9.:_-]+$ && "$host" != -* && "$user" != -* && "$port" =~ ^[0-9]+$ ]] ||
    die "usage: infina ssh add NAME USER@HOST [PORT]"
  case "$name" in list|add|key|forward|forwards|unforward) die "'$name' is a command, so pick another name" ;; esac
  known "$name" && die "$name already exists in ~/.ssh/config"
  mkdir -p ~/.ssh; chmod 700 ~/.ssh; touch "$CONFIG"; chmod 600 "$CONFIG"
  printf '\nHost %s\n  HostName %s\n  User %s\n  Port %s\n' "$name" "$host" "$user" "$port" >> "$CONFIG"
  echo "Added. Connect with: infina ssh $name"
}
ssh_key() {
  need_ssh; local k="$HOME/.ssh/id_ed25519"
  [ -f "$k" ] || { echo "Making a key. A passphrase protects it if someone gets your files."; ssh-keygen -t ed25519 -C infina -f "$k" || exit; }
  echo; echo "Public key, safe to share. Add it to the server or to GitHub:"; echo; cat "$k.pub"
  app copy "$(cat "$k.pub")" >/dev/null && echo && echo "Copied to the clipboard."
}
# Reconnects only after a connection that had worked, so a wrong password or address does not loop.
ssh_keep() {
  local t rc wait=2 worked=
  trap 'echo; exit 130' INT
  while :; do
    t=$SECONDS; ssh -o ServerAliveInterval=15 -o ServerAliveCountMax=3 "$@"; rc=$?
    [ $rc = 255 ] || return $rc
    [ $((SECONDS - t)) -ge 10 ] && worked=1 wait=2
    [ -n "$worked" ] || return $rc
    printf '\e[0m\e[?1049l\e[?1000l\e[?1002l\e[?1006l\e[?2004l\e[?25h'
    echo "Connection lost. Trying again in $wait seconds. Ctrl+C stops."; sleep $wait; [ $wait -ge 30 ] || wait=$((wait*2))
  done
}
ssh_forward() {
  local host="$1" p; shift; need_ssh; need tmux
  known "$host" && [ $# -gt 0 ] || die "usage: infina ssh forward NAME PORT.."
  for p in "$@"; do [[ "$p" =~ ^[0-9]{2,5}$ ]] && [ "$p" -ge 1024 ] && [ "$p" -le 65535 ] || die "ports go from 1024 to 65535"; done
  for p in "$@"; do
    if running ports; then $TMUX_REAL list-windows -t '=ports' -F '#W' | grep -qx "$p" && { echo "$p is already forwarded."; continue; }
      $TMUX_REAL new-window -d -t '=ports:' -n "$p" "/opt/infina/bin/infina ssh _tunnel $host $p"
    else tmux new-session -d -s ports -n "$p" "/opt/infina/bin/infina ssh _tunnel $host $p"; fi
    echo "localhost:$p now reaches $host:$p. Stop it with: infina ssh unforward $p"
  done
  echo "If the server asks for a password, answer it in: tmux attach -t ports"
  echo "While forwarded, other apps on this phone can reach these ports too."
}
ssh_tunnel() { ssh_keep -N -o ExitOnForwardFailure=yes -L "127.0.0.1:$2:localhost:$2" "$1"; }
