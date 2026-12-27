# The tool registry. Each tools/*.sh file sets:
#   id name about bin size(MB, estimate) source docs   and optionally   apt npm needs note
# A tool with neither apt nor npm defines tool_install, tool_remove and tool_version itself.
KEEP_FREE_MB=500

load() {
  unset -v id name about bin size source docs apt npm needs note
  tool_install() { if [ -n "$npm" ]; then npm_install; else apt_install $apt; fi; }
  tool_remove() { if [ -n "$npm" ]; then npm rm -g "$npm"; else apt_remove $apt; fi; }
  tool_version() {
    if [ -n "$npm" ]; then sed -n 's/^ *"version": *"\([^"]*\)".*/\1/p' "/usr/local/lib/node_modules/$npm/package.json" | head -1
    else local p=${apt%% *}; sed -n "s/^$p	//p" <<<"$DPKG"; fi
  }
  . "$1"
}
find_tool() {
  case "$1" in ''|*[!a-z0-9-]*) return 1 ;; esac
  local f; f=$(ls /opt/infina/tools/*-"$1".sh 2>/dev/null | head -1); [ -n "$f" ] && load "$f" && [ "$id" = "$1" ]
}
dpkg_versions() { DPKG=$(dpkg-query -W -f='${db:Status-Status}\t${Package}\t${Version}\n' 2>/dev/null | sed -n 's/^installed\t//p'); }
# A dangling link counts as not installed, so Install repairs it.
installed() { [ -e "$bin" ]; }

tools_list() {
  dpkg_versions; local tsv=; [ "$1" = --tsv ] && tsv=1
  for f in /opt/infina/tools/*.sh; do (
    load "$f"; state=absent version=
    installed && { state=installed; version=$(tool_version); }
    if [ -n "$tsv" ]; then printf '%s\t%s\t%s\t%s\t%s\t%s\t%s\t%s\n' "$id" "$name" "$state" "$version" "$size" "$source" "$about" "$note"
    elif [ $state = installed ]; then printf "${G}●${N} %-12s %5s MB  %s\n" "$id" "$size" "${version:-installed}"
    else printf "${D}○ %-12s %5s MB  %s${N}\n" "$id" "$size" "$about"; fi
  ); done
}

apt_install() {
  [ -n "$(ls /var/lib/apt/lists/*_Packages* 2>/dev/null)" ] && [ -z "$(find /var/lib/apt/lists -maxdepth 0 -mmin +1440)" ] || apt-get update || return
  DEBIAN_FRONTEND=noninteractive apt-get install -y "$@"; local rc=$?
  apt-get clean; return $rc
}
# apt asks for confirmation only if something beyond this tool would be removed as well.
apt_remove() {
  local extra p
  extra=$(apt-get -s remove "$@" | sed -n 's/^Remv \([^ ]*\).*/\1/p')
  for p in "$@"; do extra=$(grep -vxF "$p" <<<"$extra"); done
  if [ -n "$extra" ]; then apt-get remove "$@"; else apt-get remove -y "$@"; fi
}
# npm's cache can be as large as the agent itself, so use a throwaway one.
npm_install() {
  local c; c=$(mktemp -d /tmp/npm.XXXXXX) || return
  # Never update in place. Android forbids hard links, so PRoot fakes them with absolute symlinks,
  # which break when npm renames the old folder. Reach the registry first, then start clean.
  if [ -d "/usr/local/lib/node_modules/$npm" ]; then
    npm view --cache "$c" "$npm@latest" version >/dev/null || { rm -rf "$c"; echo "Could not reach npm. Nothing changed." >&2; return 1; }
    npm rm -g "$npm"
  fi
  # Only this package may run its setup script; npm 12 blocks them unless named.
  npm install -g --no-fund --no-audit --allow-scripts="$npm" --cache "$c" "$npm@latest"; local rc=$?
  rm -rf "$c"; [ $rc = 0 ] && "$bin" --version >/dev/null
}

tools_install() {
  local yes= t failed=0; [ "$1" = --yes ] && { yes=1; shift; }
  [ $# -gt 0 ] || { echo "Which tool? Run 'infina tools' to see them." >&2; return 2; }
  dpkg_versions
  local plan=() total=0 dep
  for t in "$@"; do
    find_tool "$t" || { echo "infina: no tool called '$t'. Run 'infina tools'." >&2; return 2; }
    for dep in $needs; do
      ( find_tool "$dep" && installed ) || [[ " ${plan[*]} " == *" $dep "* ]] || plan+=("$dep")
    done
    find_tool "$t"; [[ " ${plan[*]} " == *" $t "* ]] || plan+=("$t")
  done
  echo "${B}This will install or update:${N}"
  for t in "${plan[@]}"; do
    find_tool "$t"; installed || total=$((total + size))
    echo "  $name: about $size MB, from $source"; [ -n "$note" ] && echo "  ${Y}Note:${N} $note"
  done
  local free; free=$(free_mb); echo "Needs about $total MB more. The phone has $free MB free."
  if [ $((free - total)) -lt $KEEP_FREE_MB ]; then
    echo "${R}Not enough space.${N} Infina keeps $KEEP_FREE_MB MB free so the phone stays healthy." >&2; return 1
  fi
  if [ -z "$yes" ]; then read -rp "Continue? [y/N] " a; [[ "$a" == [yY]* ]] || { echo "Nothing changed."; return 1; }; fi
  for t in "${plan[@]}"; do
    find_tool "$t"; echo; echo "${B}Installing $name${N}"
    if tool_install && installed; then dpkg_versions; echo "${G}$name $(tool_version) is ready.${N}"
    else echo "${R}$name did not install.${N} Run 'infina doctor' to look for the cause." >&2; failed=1; break; fi
  done
  . /opt/infina/lib/skills.sh; skills_link # a new agent gets the shared skills at once
  return $failed
}

tools_remove() {
  [ $# -gt 0 ] || { echo "Which tool? Run 'infina tools' to see them." >&2; return 2; }
  local t other
  for t in "$@"; do
    find_tool "$t" || { echo "infina: no tool called '$t'." >&2; return 2; }
    installed || { echo "$name is not installed."; continue; }
    other=$(for f in /opt/infina/tools/*.sh; do ( load "$f"; [[ " $needs " == *" $t "* ]] && installed && echo "$name" ); done)
    [ -z "$other" ] || { echo "Still needed by: ${other//$'\n'/, }. Remove those first." >&2; return 1; }
    find_tool "$t"; echo "${B}Removing $name${N}"; tool_remove || return
    installed && { echo "$name was not removed." >&2; return 1; }
    echo "$name removed. Your files and logins were kept."
  done
}
