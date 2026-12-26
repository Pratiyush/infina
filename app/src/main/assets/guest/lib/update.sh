. /opt/infina/lib/themes.sh; . /opt/infina/lib/tools.sh; . /opt/infina/lib/hooks.sh
update_all() {
  local f now new failed=
  echo "${B}Linux packages${N}"; apt-get update && DEBIAN_FRONTEND=noninteractive apt-get upgrade -y || failed=1; apt-get clean
  dpkg_versions
  for f in /opt/infina/tools/*.sh; do
    load "$f"; [ -n "$npm" ] && installed || continue
    now=$(tool_version); new=$(npm view "$npm@latest" version 2>/dev/null)
    if [ -z "$new" ]; then echo "$name: could not check"; failed=1
    elif [ "$now" = "$new" ]; then echo "$name $now is current."
    else echo; echo "${B}$name $now to $new${N}"; tool_install || failed=1; fi
  done
  theme_update; run_hook post-update
  echo; if [ -n "$failed" ]; then echo "${Y}Some things were not updated. See above.${N}"; return 1; else echo "${G}Everything is up to date.${N}"; fi
  echo "Infina itself is updated by the store or the file you installed it from."
}
