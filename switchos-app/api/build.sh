#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export GS_CA_ALLOW_STALE=1
if [ -n "${SWITCHOS_JAVA_HOME:-}" ]; then
  export JAVA_HOME="$SWITCHOS_JAVA_HOME"
elif [ -x /usr/libexec/java_home ]; then
  if found="$(/usr/libexec/java_home -v 25 2>/dev/null || /usr/libexec/java_home -v 21 2>/dev/null)"; then
    export JAVA_HOME="$found"
  fi
fi
exec mvn "$@"
