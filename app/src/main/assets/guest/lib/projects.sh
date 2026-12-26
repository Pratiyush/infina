# A project is a folder in ~/projects. Its tmux session has the same name.
PROJECTS="$HOME/projects"
TMUX_REAL=/usr/bin/tmux

die() { echo "infina: $*" >&2; exit 1; }
need() { [ -x "/usr/bin/$1" ] || die "$1 is not installed. Run: infina install $1"; }
session_of() { tr '.: ' '___' <<<"$1"; }
valid_name() { case "$1" in ''|.*|-*|*[!A-Za-z0-9._-]*) return 1 ;; esac; }
running() { $TMUX_REAL has-session -t "=$(session_of "$1")" 2>/dev/null; }

projects_list() {
  mkdir -p "$PROJECTS"; local tsv= d n branch changes on
  [ "$1" = --tsv ] && tsv=1
  for d in "$PROJECTS"/*/; do
    [ -d "$d" ] || continue; n=$(basename "$d"); branch= changes=0 on=0
    if [ -e "$d/.git" ] && [ -x /usr/bin/git ]; then
      branch=$(git -C "$d" branch --show-current 2>/dev/null)
      changes=$(timeout 5 git -C "$d" status --porcelain 2>/dev/null | wc -l)
    fi
    [ -x $TMUX_REAL ] && running "$n" && on=1
    if [ -n "$tsv" ]; then printf '%s\t%s\t%s\t%s\n' "$n" "$branch" "$changes" "$on"
    else printf '%s %-24s %s%s\n' "$([ $on = 1 ] && echo "${G}●${N}" || echo "${D}○${N}")" "$n" "${branch:-no git}" "$([ "$changes" -gt 0 ] && echo ", $changes changed")"; fi
  done
}

project_new() {
  [ -n "$1" ] || die "usage: infina new NAME|GIT-ADDRESS"
  local name="$1" url=
  case "$1" in *://*|*@*:*) url="$1"; name=$(basename "$1" .git) ;; esac
  valid_name "$name" || die "use letters, numbers, dots, dashes and underscores for the name"
  mkdir -p "$PROJECTS"; [ -e "$PROJECTS/$name" ] && die "$name already exists. Open it with: infina open $name"
  if [ -n "$url" ]; then need git; git clone -- "$url" "$PROJECTS/$name" || exit
  else mkdir "$PROJECTS/$name"; [ -x /usr/bin/git ] && git -C "$PROJECTS/$name" init -q -b main; fi
  project_open "$name"
}

# Editor, agent(s) and shell in one window, like Omarchy's tdl. tmux.conf shows them one at a time
# on a narrow screen.
layout() {
  local dir="$1" target="$2" editor agent second; shift 2
  editor=$($TMUX_REAL display -p -t "$target" '#{pane_id}')
  $TMUX_REAL split-window -v -l 25% -t "$editor" -c "$dir"
  agent=$($TMUX_REAL split-window -h -l 45% -t "$editor" -c "$dir" -P -F '#{pane_id}' )
  if [ -n "$2" ]; then
    second=$($TMUX_REAL split-window -v -t "$agent" -c "$dir" -P -F '#{pane_id}')
    $TMUX_REAL send-keys -t "$second" "$2" Enter
  fi
  $TMUX_REAL send-keys -t "$agent" "$1" Enter
  if [ -n "$EDITOR" ]; then $TMUX_REAL send-keys -t "$editor" "$EDITOR ." Enter
  elif [ -x /usr/bin/nvim ]; then $TMUX_REAL send-keys -t "$editor" "nvim ." Enter; fi
  $TMUX_REAL select-pane -t "$agent"
}
check_agents() {
  local a; [ $# -le 2 ] || die "two agents at most: Android limits Infina to 32 processes"
  for a in "$@"; do
    case "$a" in claude|codex) [ -e "/usr/local/bin/$a" ] || die "$a is not installed. Run: infina install $a" ;; *) die "unknown agent '$a'. Use claude or codex" ;; esac
  done
}
layout_here() {
  [ -n "$TMUX" ] || die "open a project first: infina open NAME"
  [ $# -gt 0 ] || die "usage: infina layout claude|codex [claude|codex]"
  check_agents "$@"; layout "$PWD" "$TMUX_PANE" "$@"
}

project_open() {
  local name="$1" s dir; shift; valid_name "$name" && [ -d "$PROJECTS/$name" ] || die "no project called '$name'. See: infina projects"
  need tmux; check_agents "$@"; s=$(session_of "$name"); dir="$PROJECTS/$name"
  if ! running "$name"; then
    tmux new-session -d -s "$s" -c "$dir" -x "$(tput cols 2>/dev/null || echo 80)" -y "$(tput lines 2>/dev/null || echo 24)" || die "tmux did not start"
    [ $# -gt 0 ] && layout "$dir" "=$s:" "$@"
  elif [ $# -gt 0 ]; then echo "$name is already running, so its layout was left alone."; fi
  if [ -n "$TMUX" ]; then $TMUX_REAL switch-client -t "=$s"
  elif [ -t 0 ]; then exec $TMUX_REAL attach -t "=$s"; fi
}
project_stop() { valid_name "$1" && running "$1" || die "$1 is not running"; $TMUX_REAL kill-session -t "=$(session_of "$1")"; }

main_tree() { git worktree list --porcelain 2>/dev/null | sed -n '1s/^worktree //p'; }
worktree() {
  need git; local top path b sub="$1"; shift
  top=$(main_tree); [ -n "$top" ] || die "run this inside a Git project"
  case "$sub" in
    add)
      b="$1"; git check-ref-format --branch "$b" >/dev/null 2>&1 || die "usage: infina worktree add BRANCH"
      git rev-parse -q --verify HEAD >/dev/null || die "make a first commit before adding a worktree"
      path="$(dirname "$top")/$(basename "$top")--${b//\//-}"
      if git show-ref -q --verify "refs/heads/$b"; then git worktree add "$path" "$b"; else git worktree add -b "$b" "$path"; fi >&2 || exit
      echo "$path" ;;
    list) git worktree list ;;
    remove)
      path="${1:-$(git rev-parse --show-toplevel)}"; [ -d "$path" ] || path="$(dirname "$top")/$(basename "$top")--${1//\//-}"
      [ -d "$path" ] || die "no worktree for '$1'"; path=$(realpath "$path")
      [ "$path" != "$top" ] || die "this is the project itself, not a worktree"
      remove_worktree "$top" "$path" && echo "$top" ;;
    *) die "usage: infina worktree add|list|remove [BRANCH]" ;;
  esac
}
# Ignored files other than well-known build output.
private_files() {
  git -C "$1" status --porcelain --ignored | sed -n 's/^!! //p' |
    grep -qvE '(^|/)(node_modules|dist|build|target|\.next|\.venv|__pycache__|\.gradle|\.cache)/$|\.(log|pyc)$|(^|/)\.DS_Store$'
}

# Git itself refuses to remove unsaved work (no --force) or delete an unmerged branch (-d, not -D).
remove_worktree() {
  if private_files "$2"; then
    echo "infina: kept $(basename "$2"): it has ignored files that Git cannot restore, such as .env. Move or delete them first." >&2; return 1
  fi
  local b; b=$(git -C "$2" branch --show-current)
  git -C "$1" worktree remove -- "$2" >&2 || return
  [ -z "$b" ] || git -C "$1" branch -d -- "$b" >&2 || echo "The branch $b was kept because it is not merged." >&2
}
