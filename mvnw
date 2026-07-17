#!/usr/bin/env sh
set -eu
if command -v mvn >/dev/null 2>&1; then
  exec mvn "$@"
fi
echo "Maven is not installed or not available on PATH. Install Maven 3.9+ or set PATH." >&2
exit 127
