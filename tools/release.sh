#!/bin/sh
# Usage: tools/release.sh 3.10.0 "commit message" "- first change" "- second change" ...
# Adds a CHANGELOG entry (the top heading is what CI releases), commits and pushes.
set -e
cd "$(dirname "$0")/.."
VERSION="$1"; MSG="$2"; shift 2
ENTRY="## v$VERSION"
for line in "$@"; do ENTRY="$ENTRY
$line"; done
python3 - "$ENTRY" <<'PY'
import sys
p='CHANGELOG.md'; s=open(p).read()
i=s.index('## v')
open(p,'w').write(s[:i]+sys.argv[1]+'\n\n'+s[i:])
PY
cp CHANGELOG.md app/src/main/assets/CHANGELOG.md  # shown in Lumen as "What's new"
git add -A
git commit -qm "v$VERSION: $MSG"
git -c push.negotiate=true push -q origin HEAD:main 2>&1 | grep -v "^remote:" || true
git log --oneline -1
