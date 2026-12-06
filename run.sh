#!/usr/bin/env bash
set -euo pipefail
ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
exec java -Xmx512m -XX:TieredStopAtLevel=1 -Djava.io.tmpdir=/tmp -jar "$ROOT/target/card-settlement.jar" "$1" "$2"
