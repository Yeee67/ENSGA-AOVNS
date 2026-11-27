#!/usr/bin/env bash
# Runs ENSGA-AOVNS on every instance of fDRCFAJSP.
# Assumes the Q-learning server is running and the project has been built with:
#   mvn -q -DskipTests compile dependency:copy-dependencies -DoutputDirectory=target/lib
set -euo pipefail

DATA="${1:-fDRCFAJSP}"
POPULATION="${2:-200}"
GENERATIONS="${3:-250}"
OUTPUT="${4:-results}"
CLASSPATH="target/classes:target/lib/*:lib/pack/fms2bspack-0.0.1-jar-with-dependencies.jar"

for instance in "$DATA"/0DAFJS*.txt; do
    case "$instance" in
        *TPF*) continue ;;
    esac
    echo "=== $(basename "$instance") ==="
    java -cp "$CLASSPATH" cc.c3q.algo.evolve.fms.run.EnsgaAovnsRunner \
        -i "$instance" -p "$POPULATION" -g "$GENERATIONS" -o "$OUTPUT"
done
