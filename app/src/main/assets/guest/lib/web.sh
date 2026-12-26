WEB="$HOME/.config/infina/webapps.tsv"
webapp() {
  local sub="$1" name="$2" url="$3"; mkdir -p "$(dirname "$WEB")"; touch "$WEB"
  case "$sub" in
    ''|list) sed 's/\t/  /' "$WEB" ;;
    add) [ -n "$name" ] && [[ "$url" =~ ^https?://[^[:space:]]+$ ]] && [[ "$name" != *$'\t'* ]] || { echo 'usage: infina webapp add "NAME" https://ADDRESS' >&2; return 2; }
      webapp remove "$name" >/dev/null 2>&1; printf '%s\t%s\n' "$name" "$url" >> "$WEB"; app webapps; echo "$name is in the app list now." ;;
    remove) awk -F'\t' -v n="$name" '$1==n{f=1} END{exit !f}' "$WEB" || { echo "infina: no web app called '$name'" >&2; return 1; }
      awk -F'\t' -v n="$name" '$1!=n' "$WEB" > "$WEB.new" && mv "$WEB.new" "$WEB"; app webapps; echo "$name removed." ;;
    *) echo "usage: infina webapp list|add NAME ADDRESS|remove NAME" >&2; return 2 ;;
  esac
}
