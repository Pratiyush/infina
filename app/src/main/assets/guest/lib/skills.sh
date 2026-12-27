# Skills are folders with a SKILL.md. All live in ~/.agents/skills, where Codex and OpenCode look by themselves.
# ~/.skills is a short name for it. Agents that look elsewhere get a link per skill, so one copy serves all.
SKILLS="$HOME/.agents/skills"
BUILTIN=/opt/infina/agents/skills

# Folders of installed agents that do not read ~/.agents/skills.
skill_dirs() {
  local x
  if [ -e /usr/local/bin/claude ]; then echo "$HOME/.claude/skills"; for x in "$HOME"/.config/infina/accounts/claude/*/; do [ -d "$x" ] && echo "${x}skills"; done; fi
  [ ! -e /usr/local/bin/agy ] || echo "$HOME/.gemini/config/skills"
}

# Safe to run at any time. A folder or link of the user's own with the same name always wins.
skills_link() {
  local s d l n t
  mkdir -p "$SKILLS"; [ -e "$HOME/.skills" ] || [ -L "$HOME/.skills" ] || ln -s .agents/skills "$HOME/.skills"
  for l in "$SKILLS"/*; do [ -L "$l" ] && t=$(readlink "$l") && [[ "$t" == /opt/infina/* ]] && [ ! -d "$t" ] && rm "$l"; done
  for s in "$BUILTIN"/*/; do n=$(basename "$s"); [ -e "$SKILLS/$n" ] || [ -L "$SKILLS/$n" ] || ln -s "$BUILTIN/$n" "$SKILLS/$n"; done
  while read -r d; do
    mkdir -p "$d"
    for l in "$d"/*; do [ -L "$l" ] && [[ "$(readlink "$l")" == "$SKILLS"/* ]] && [ ! -e "$l/SKILL.md" ] && rm "$l"; done
    for s in "$SKILLS"/*/; do n=$(basename "$s"); [ -f "$s/SKILL.md" ] && { [ -e "$d/$n" ] || [ -L "$d/$n" ] || ln -s "$SKILLS/$n" "$d/$n"; }; done
  done < <(skill_dirs); return 0
}

skill_cmd() {
  local s n about
  case "${1:-list}" in
    link) skills_link; echo "Skills are linked." ;;
    list) skills_link
      for s in "$SKILLS"/*/; do [ -f "$s/SKILL.md" ] || continue; n=$(basename "$s")
        about=$(sed -n 's/^description: *//p' "$s/SKILL.md" | head -1 | cut -c1-90)
        printf '%-12s %s%s\n' "$n" "$([[ "$(readlink "${s%/}")" == /opt/infina/* ]] && echo "" || echo "(yours) ")" "$about"; done
      echo; echo "Your own go in ~/.skills/NAME/SKILL.md. Then run: infina skill link" ;;
    *) die "usage: infina skill [list|link]" ;;
  esac
}
