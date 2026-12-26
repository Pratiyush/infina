# Finds things that can go. Kinds: safe (rebuilt automatically), ask (you decide), keep (shown with
# the reason, never deleted). Deleting looks everything up again, so only listed items can be removed.
. /opt/infina/lib/projects.sh
kb() { du -skx "$@" 2>/dev/null | awk '{s+=$1} END {print s+0}'; }
item() { printf '%s\t%s\t%s\t%s\t%s\n' "$1" "$2" "$3" "$4" "$5"; }
is_running() { grep -qx "$1" /proc/[0-9]*/comm 2>/dev/null; }

scan() {
  local n p top wt b why extra
  n=$(kb /var/cache/apt /var/lib/apt/lists); [ "$n" -gt 1024 ] && item apt safe "$n" "Package lists" "Downloaded again at the next install"
  n=$(kb ~/.npm/_cacache ~/.npm/_logs); [ "$n" -gt 1024 ] && item npm safe "$n" "npm cache" "Downloaded again when needed"
  n=$(kb ~/.cache/pip); [ "$n" -gt 1024 ] && item pip safe "$n" "pip cache" "Downloaded again when needed"
  n=$(kb ~/.codex/.tmp); if [ "$n" -gt 1024 ]; then
    if is_running codex; then item codex keep "$n" "Codex temporary files" "Codex is running"; else item codex safe "$n" "Codex temporary files" "Codex makes them again"; fi; fi
  n=$(old_tmp -print0 | xargs -0r du -skx 2>/dev/null | awk '{s+=$1} END {print s+0}')
  [ "$n" -gt 0 ] && item tmp safe "$n" "Old temporary files" "In /tmp, untouched for 3 days"
  for p in "$PROJECTS"/*/; do
    p=${p%/}; [ -d "$p" ] || continue
    if [ -f "$p/package.json" ] && [ -d "$p/node_modules" ] && [ ! -L "$p/node_modules" ]; then
      n=$(kb "$p/node_modules"); b="modules:$(basename "$p")"
      if running "$(basename "$p")"; then item "$b" keep "$n" "$(basename "$p"): node_modules" "The project is open"
      else item "$b" ask "$n" "$(basename "$p"): node_modules" "Run npm install to get it back"; fi
    fi
    [ -d "$p/.git" ] && [ -x /usr/bin/git ] && scan_worktrees "$p"
  done
}
old_tmp() { find /tmp -mindepth 1 -maxdepth 1 -mtime +2 ! -name 'tmux-*' ! -type s "$@" 2>/dev/null; }

scan_worktrees() {
  local top="$1" line wt= branch= locked= prunable=
  # The trailing blank line closes the last entry.
  while IFS= read -r line; do
    case "$line" in
      "worktree "*) wt=${line#worktree } ;; "branch "*) branch=${line#branch refs/heads/} ;;
      locked*) locked=1 ;; prunable*) prunable=1 ;;
      "") [ -n "$wt" ] && [ "$wt" != "$(realpath "$top")" ] && judge "$top" "$wt" "$branch" "$locked" "$prunable"; wt= branch= locked= prunable= ;;
    esac
  done < <(git -C "$top" worktree list --porcelain; echo)
}
judge() {
  local top="$1" wt="$2" b="$3" name n c; name="$(basename "$2")"
  if [ -n "$5" ]; then item "prune:$(basename "$top"):$name" safe 0 "$name: leftover record" "Its folder is already gone"; return; fi
  n=$(kb "$wt"); local id="worktree:$wt" title="$name: worktree"
  c=$(git -C "$wt" status --porcelain | wc -l)
  if [ -n "$4" ]; then item "$id" keep "$n" "$title" "Locked in Git"
  elif running "$name"; then item "$id" keep "$n" "$title" "The project is open"
  elif [ "$c" -gt 0 ]; then item "$id" keep "$n" "$title" "$c unsaved change(s)"
  elif [ -z "$b" ]; then item "$id" keep "$n" "$title" "Not on a branch, so commits could be lost"
  elif ! git -C "$top" merge-base --is-ancestor "$b" HEAD; then item "$id" keep "$n" "$title" "Branch $b is not merged into $(git -C "$top" branch --show-current)"
  elif private_files "$wt"; then item "$id" keep "$n" "$title" "Has ignored files that Git cannot restore, such as .env"
  else item "$id" ask "$n" "$title" "Branch $b has nothing that is not already merged"; fi
}
clean_one() {
  case "$1" in
    apt) apt-get clean; rm -rf /var/lib/apt/lists/* ;;
    npm) rm -rf ~/.npm/_cacache ~/.npm/_logs ;;
    pip) rm -rf ~/.cache/pip ;;
    codex) rm -rf ~/.codex/.tmp ;;
    tmp) old_tmp -exec rm -rf {} + ;;
    modules:*) rm -rf "${PROJECTS:?}/${1#modules:}/node_modules" ;;
    prune:*) local r=${1#prune:}; git -C "$PROJECTS/${r%%:*}" worktree prune ;;
    worktree:*) local wt=${1#worktree:} top; top=$(git -C "$wt" worktree list --porcelain | sed -n '1s/^worktree //p'); remove_worktree "$top" "$wt" ;;
  esac
}
mb() { awk -v k="$1" 'BEGIN {printf "%.0f MB", k/1024}'; }

clean() {
  local list id kind size title why ids=() total=0 failed=0; list=$(scan)
  if [ "$1" = --tsv ]; then [ -z "$list" ] || printf '%s\n' "$list"; return; fi
  if [ $# -eq 0 ]; then
    [ -n "$list" ] || { echo "Nothing to clean up."; return; }
    while IFS=$'\t' read -r id kind size title why; do
      case $kind in safe) kind="${G}safe${N}" ;; ask) kind="${Y}you decide${N}" ;; keep) kind="${D}kept${N}" ;; esac
      printf '%s  %s, %s\n    %s\n    %s\n' "$kind" "$title" "$(mb "$size")" "$why" "${D}$id${N}"
    done <<<"$list"
    echo; echo "Remove items with: infina clean ID..   or everything marked safe: infina clean --safe"; return
  fi
  if [ "$1" = --safe ]; then mapfile -t ids < <(awk -F'\t' '$2=="safe"{print $1}' <<<"$list"); else ids=("$@"); fi
  for id in "${ids[@]}"; do
    IFS=$'\t' read -r _ kind size title why < <(awk -F'\t' -v i="$id" '$1==i' <<<"$list")
    case "$kind" in
      safe|ask) if clean_one "$id"; then total=$((total+size)); echo "Removed $title"; else echo "${R}Could not remove $title${N}" >&2; failed=1; fi ;;
      keep) echo "${Y}Kept${N} $title: $why" >&2; failed=1 ;;
      *) echo "infina: '$id' is not on the cleanup list" >&2; failed=1 ;;
    esac
    kind=
  done
  echo "${B}Freed about $(mb $total).${N}"; return $failed
}
