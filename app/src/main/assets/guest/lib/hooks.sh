# Your own scripts, run when something happens. As in Omarchy: ~/.config/infina/hooks/NAME, and every
# file in ~/.config/infina/hooks/NAME.d/. Files ending in .sample are skipped.
# Hooks: theme-set NAME, font-set NAME, post-update, project-open NAME
run_hook() {
  local name="$1" base h; shift
  case "$name" in ''|*/*|.|..) echo "infina: not a hook name: $name" >&2; return 2 ;; esac
  base="$HOME/.config/infina/hooks/$name"
  for h in "$base" "$base.d"/*; do
    [ -f "$h" ] || continue; case "$h" in *.sample) continue ;; esac
    bash "$h" "$@" || echo "Hook failed: $h" >&2
  done
}
