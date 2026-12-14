#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "$0")"
# .env não é executado como shell: apenas nomes em maiúsculas e valores literais.
if [[ -f .env ]]; then
  while IFS= read -r line || [[ -n "$line" ]]; do
    line="${line%$'\r'}"
    if [[ "$line" =~ ^([A-Z][A-Z0-9_]*)=(.*)$ ]]; then
      name="${BASH_REMATCH[1]}"; value="${BASH_REMATCH[2]}"
      if [[ -z "${!name:-}" ]]; then export "$name=$value"; fi
    fi
  done < .env
fi
java_bin=java
if [[ -x runtime/bin/java ]]; then java_bin=./runtime/bin/java; elif [[ -n "${JAVA_HOME:-}" ]]; then java_bin="$JAVA_HOME/bin/java"; fi
echo "ChamadoTI: http://127.0.0.1:${SERVER_PORT:-8080} — Ctrl+C encerra."
exec "$java_bin" -Xms32m -Xmx256m -Dfile.encoding=UTF-8 -jar ChamadoTI.jar --spring.profiles.active="${SPRING_PROFILES_ACTIVE:-dev}" "$@"
