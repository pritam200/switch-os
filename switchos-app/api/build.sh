#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
export GS_CA_ALLOW_STALE=1
if [ -z "${SWITCHOS_JAVA_HOME:-}" ] && [ -x /usr/libexec/java_home ]; then
  JAVA_HOME="$(/usr/libexec/java_home -v 25 2>/dev/null || /usr/libexec/java_home -v 21)"
  export JAVA_HOME
else
  export JAVA_HOME="${SWITCHOS_JAVA_HOME:-$JAVA_HOME}"
fi
exec mvn "$@"
