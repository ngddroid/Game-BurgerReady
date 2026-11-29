#!/bin/bash
# Exports the Godot gameplay renderer (godot/) to app/src/main/assets/godot/bunvoyage.pck.
# Godot 4.7.2 is not committed: unpack the official macOS build into tools/godot/bin (see README.md),
# or point GODOT at a Godot 4.7.2 binary.
set -euo pipefail
cd "$(dirname "$0")/../.."
GODOT="${GODOT:-tools/godot/bin/Godot.app/Contents/MacOS/Godot}"
[ -x "$GODOT" ] || { echo "Godot not found at $GODOT (see tools/godot/README.md)"; exit 1; }
"$GODOT" --version
mkdir -p app/src/main/assets/godot
# Import once so the editor cache (.godot/) exists, then export the pack.
"$GODOT" --headless --path godot --import >/dev/null 2>&1 || true
"$GODOT" --headless --path godot --export-pack "Android" ../app/src/main/assets/godot/bunvoyage.pck
ls -la app/src/main/assets/godot/bunvoyage.pck
