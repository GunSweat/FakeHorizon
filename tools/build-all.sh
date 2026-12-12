#!/usr/bin/env bash
# Build one FakeHorizon jar for every Minecraft version in tools/versions.tsv.
# Needs JDK 25 in JAVA_HOME (Gradle runs on it; 1.21.x compiles with --release 21).
set -uo pipefail
cd "$(dirname "$0")/.."

: "${JAVA_HOME:?set JAVA_HOME to a JDK 25}"

rm -rf dist
mkdir -p dist build/logs
./gradlew --stop >/dev/null 2>&1 || true
failed=()

while IFS='|' read -r mc variant java obfuscated identity loom api; do
    [[ -z "${mc:-}" || "$mc" == \#* ]] && continue
    echo "=== $mc ==="

    args=(
        -Pmc="$mc"
        -Pvariant="$variant"
        -Pjava_level="$java"
        -Pobfuscated="$obfuscated"
        -Ploom_version="$loom"
        -Papi_version="$api"
        --project-cache-dir "build/pc/$mc"
        --max-workers=1
        -Dorg.gradle.jvmargs=-Xmx1536m
        --no-daemon
        --console=plain
    )
    if [[ "$identity" == "1" ]]; then
        args+=(-Pidentity=true)
    fi

    if ./gradlew "${args[@]}" build > "build/logs/$mc.log" 2>&1; then
        jar="$(ls build/"$mc"/libs/fakehorizon-*.jar 2>/dev/null | grep -v sources | head -1)"
        if [[ -n "$jar" ]]; then
            cp "$jar" dist/
            echo "ok $(basename "$jar")"
        else
            echo "FAILED $mc (no jar)"
            failed+=("$mc")
        fi
    else
        echo "FAILED $mc (see build/logs/$mc.log)"
        failed+=("$mc")
    fi
done < tools/versions.tsv

(
    cd dist
    sha256sum *.jar > SHA256SUMS
)

echo "jars: $(find dist -name '*.jar' | wc -l)"
if (( ${#failed[@]} > 0 )); then
    echo "FAILED: ${failed[*]}"
    exit 1
fi
echo "all versions built"
