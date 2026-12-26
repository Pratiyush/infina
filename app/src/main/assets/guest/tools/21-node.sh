id=node name='Node.js and npm' bin=/usr/local/bin/node size=200 source=nodejs.org docs=https://nodejs.org/docs
about='JavaScript runtime, long-term support version'
tool_version() { sed -n 's/^#define NODE_\(MAJOR\|MINOR\|PATCH\)_VERSION \([0-9]*\)/\2/p' /usr/local/include/node/node_version.h | paste -sd.; }
# Chained with && because bash ignores "set -e" when the caller tests the result, and a failed
# checksum must stop the install.
tool_install() (
  url=https://nodejs.org/dist/latest-v24.x
  apt_install curl ca-certificates xz-utils && d=$(mktemp -d /tmp/node.XXXXXX) && trap 'rm -rf "$d"' EXIT && cd "$d" &&
  curl -fsSL $url/SHASUMS256.txt -o sums &&
  f=$(grep -o 'node-v[0-9.]*-linux-arm64\.tar\.xz' sums | head -1) && [ -n "$f" ] &&
  curl -fL --progress-bar $url/$f -o $f &&
  grep " $f\$" sums | sha256sum -c - &&
  tar xJf $f -C /usr/local --strip-components=1 --no-same-owner --exclude='*/CHANGELOG.md' --exclude='*/README.md' --exclude='*/LICENSE'
)
tool_remove() { rm -rf /usr/local/bin/{node,npm,npx,corepack} /usr/local/include/node /usr/local/lib/node_modules/{npm,corepack} /usr/local/share/doc/node /usr/local/share/man/man1/node.1; }
