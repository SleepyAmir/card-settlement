#!/usr/bin/env bash
set -euo pipefail
exec java -Xmx512m -XX:TieredStopAtLevel=1 -Djava.io.tmpdir=/tmp -jar target/card-settlement.jar "$1" "$2"