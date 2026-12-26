# Checks what usually breaks. Prints no file contents, environment, accounts or addresses, so the
# report is safe to share.
bad=0 warned=0
ok()   { printf "${G}ok${N}    %s\n" "$1"; }
warn() { warned=$((warned+1)); printf "${Y}check${N} %s\n      %s\n" "$1" "$2"; }
fail() { bad=$((bad+1)); printf "${R}fail${N}  %s\n      %s\n" "$1" "$2"; }

fix() {
  echo "${B}Repairing${N}"
  mkdir -p /tmp /var/tmp; chmod 1777 /tmp /var/tmp
  [ -s /etc/resolv.conf ] || printf 'nameserver 1.1.1.1\nnameserver 8.8.8.8\n' > /etc/resolv.conf
  grep -q localhost /etc/hosts 2>/dev/null || printf '127.0.0.1 localhost\n::1 localhost\n' >> /etc/hosts
  DEBIAN_FRONTEND=noninteractive dpkg --configure -a
  DEBIAN_FRONTEND=noninteractive apt-get install -f -y
  apt-get clean; echo
}

doctor() {
  case "$1" in '') ;; --fix) fix ;; *) echo "usage: infinna doctor [--fix]" >&2; return 2 ;; esac
  local st free procs limit t s
  if st=$(app status 2>/dev/null); then ok "App answers commands"; echo "$st" | sed "s/^/      /"
  else fail "App does not answer commands" "Close Infinna fully and open it again."; fi
  ok "Debian $(cat /etc/debian_version), $(uname -m)"

  free=$(free_mb)
  if [ "$free" -lt 500 ]; then fail "Only $free MB free" "Remove a tool, or free space on the phone."
  elif [ "$free" -lt 1500 ]; then warn "$free MB free" "Agents need 340 to 420 MB each."
  else ok "$free MB free"; fi
  procs=$(sed -n 's/^Processes: \([0-9]*\).*/\1/p' <<<"$st")
  if [ "${procs:-0}" -ge 24 ]; then warn "$procs processes running" "Android may start killing them at 32. Close a terminal."
  elif [ -n "$procs" ]; then ok "$procs processes, limit 32"; fi

  if t=$(mktemp /root/.doctor.XXXXXX 2>/dev/null); then rm -f "$t"; ok "Home folder is writable"; else fail "Home folder is not writable" "Check free space."; fi
  if t=$(mktemp /tmp/doctor.XXXXXX 2>/dev/null); then rm -f "$t"; ok "/tmp is writable"; else fail "/tmp is not writable" "Run: infinna doctor --fix"; fi
  if [ -z "$(dpkg --audit 2>&1)" ]; then ok "Packages are consistent"; else fail "A package install was interrupted" "Run: infinna doctor --fix"; fi

  if timeout 8 getent ahosts deb.debian.org >/dev/null; then
    ok "Name lookup works"
    if [ -x /usr/bin/curl ]; then
      if timeout 12 curl -fsSI https://deb.debian.org/ >/dev/null 2>&1; then ok "Secure connections work"
      else fail "Secure connections fail" "Check the phone's date, or a network that blocks HTTPS."; fi
    fi
  elif [ -s /etc/resolv.conf ]; then warn "Name lookup fails" "Is the phone online? Linux still works offline."
  else fail "Name lookup is not set up" "Run: infinna doctor --fix"; fi

  for t in claude codex; do
    [ -e /usr/local/bin/$t ] || [ -L /usr/local/bin/$t ] || continue
    if s=$(timeout 20 $t --version 2>/dev/null | head -1) && [ -n "$s" ]; then ok "$t starts: $s"
    else fail "$t does not start" "Run: infinna install $t"; fi
  done
  [ -e /usr/local/bin/codex ] && warn "Codex cannot sandbox commands on Android" "Read each approval prompt before accepting."

  echo
  if [ $bad -gt 0 ]; then echo "${R}$bad problem(s) found.${N}"; return 1
  elif [ $warned -gt 0 ]; then echo "${G}No problems.${N} $warned thing(s) to know about."; else echo "${G}No problems found.${N}"; fi
}
