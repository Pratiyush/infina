id=agy name=Antigravity bin=/usr/local/bin/agy size=340 source='Google, official installer' about='Coding agent from Google' docs=https://antigravity.google/docs
note='Not officially supported on Android. Commands it runs can reach everything in Infina.'
tool_version() { timeout 15 /usr/local/bin/agy --version 2>/dev/null | head -1; }
tool_install() (
  apt_install curl ca-certificates && d=$(mktemp -d /tmp/agy.XXXXXX) && trap 'rm -rf "$d"' EXIT &&
  curl -fsSL https://antigravity.google/cli/install.sh -o "$d/install.sh" && bash "$d/install.sh" --dir /usr/local/bin && /usr/local/bin/agy --version >/dev/null
)
tool_remove() { rm -f /usr/local/bin/agy; }
