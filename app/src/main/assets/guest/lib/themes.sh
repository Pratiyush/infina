# Community themes, following Omarchy: a theme is a Git repository named omarchy-NAME-theme. Only
# colours and pictures are kept, so a theme can change how things look and never what runs.
. /opt/infina/lib/projects.sh
THEMES="$HOME/.config/infina/themes"

theme_name() { basename -- "$1" .git | sed -E 's/^(omarchy|infina)-//; s/-theme$//' | tr '[:upper:]' '[:lower:]'; }
theme_install() {
  need git; local url="$1" name tmp dest file
  case "$url" in https://*) ;; *) die "usage: infina theme install https://github.com/NAME/omarchy-THEME-theme" ;; esac
  name=$(theme_name "$url"); [[ "$name" =~ ^[a-z0-9_][a-z0-9._+-]*$ ]] || die "that address does not give a usable theme name"
  tmp=$(mktemp -d /tmp/theme.XXXXXX) || return; trap 'rm -rf "$tmp"' EXIT
  GIT_TERMINAL_PROMPT=0 git clone -q --depth 1 -- "$url" "$tmp/t" || die "could not download $url"
  file="$tmp/t/colors.toml"; [ -f "$file" ] && [ ! -L "$file" ] || die "this theme has no colors.toml, so it is too old for Infina"
  grep -qE '^background *= *"#[0-9A-Fa-f]{6}"' "$file" || die "its colors.toml cannot be read"
  dest="$THEMES/$name"; rm -rf "$dest"; mkdir -p "$dest/backgrounds"; cp "$file" "$dest/"
  find "$tmp/t/backgrounds" -maxdepth 1 -type f \( -iname '*.png' -o -iname '*.jpg' -o -iname '*.jpeg' -o -iname '*.webp' \) -size -12M 2>/dev/null | sort | head -6 |
    while read -r f; do cp -- "$f" "$dest/backgrounds/"; done
  echo "$url" > "$dest/.source"
  app theme set "$name" >/dev/null || die "the theme was saved but could not be used"
  echo "$name is on.$([ -n "$(ls "$dest/backgrounds")" ] && echo " It has its own wallpaper: infina wallpaper theme")"
}
theme_remove() {
  [[ "$1" =~ ^[a-z0-9_][a-z0-9._+-]*$ ]] && [ -d "$THEMES/$1" ] || die "'$1' is not a theme you added"
  [ "$(app theme current)" = "$1" ] && app theme set tokyo-night >/dev/null; rm -rf "${THEMES:?}/$1"; echo "$1 removed."
}
theme_update() { local s; for s in "$THEMES"/*/.source; do [ -f "$s" ] && ( theme_refresh "$(cat "$s")" ); done; }
theme_refresh() { local now; now=$(app theme current); theme_install "$1" >/dev/null && echo "Updated $(theme_name "$1")"; app theme set "$now" >/dev/null; }
theme_make() {
  [ -n "$*" ] || die 'usage: infina theme make "a warm autumn forest"'
  . /opt/infina/lib/agents.sh
  agent_start --project scratch --prompt "Make an Infina theme that looks like: $*. Use the infina skill's section on themes. Pick a short lowercase name, write only ~/.config/infina/themes/NAME/colors.toml, check it, then run: infina theme set NAME"
}
theme_cmd() {
  local c="$1"; case "$c" in
    install) shift; theme_install "$@" ;; remove) shift; theme_remove "$@" ;; update) theme_update ;; make) shift; theme_make "$@" ;;
    *) app theme "$@" ;;
  esac
}
