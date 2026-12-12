#!/usr/bin/env bash
# Append a Minecraft release to tools/versions.tsv with the toolchain it needs.
set -euo pipefail
mc="${1:?usage: tools/add-version.sh <minecraft-version>}"
cd "$(dirname "$0")/.."

if grep -q "^${mc}|" tools/versions.tsv; then
    echo "$mc is already in tools/versions.tsv"
    exit 0
fi

MANIFEST="https://piston-meta.mojang.com/mc/game/version_manifest_v2.json"
URL="$(curl -fsSL "$MANIFEST" | jq -r --arg v "$mc" '.versions[] | select(.id == $v) | .url')"
if [ -z "$URL" ] || [ "$URL" = "null" ]; then
    echo "unknown Minecraft version: $mc" >&2
    exit 1
fi
JSON="$(curl -fsSL "$URL")"

if [ "$(echo "$JSON" | jq -r '.downloads.client_mappings.url // empty')" != "" ]; then
    obfuscated=true
else
    obfuscated=false
fi

# A >= B under version sort.
ge() { [ "$(printf '%s\n%s\n' "$1" "$2" | sort -V | head -1)" = "$2" ]; }

if [ "$obfuscated" = "true" ]; then
    # ResourceLocation became Identifier in 1.21.11.
    if ge "$mc" "1.21.11"; then variant=modern; else variant=legacy; fi
    java=21
    loom=1.17.11
    identity=0
else
    variant=modern
    java=25
    # 26.x is unobfuscated, but Loom's classic plugin still requires a mappings
    # dependency, so every 26.x build gets the empty identity mapping.
    identity=1
    loom=1.19.7
fi

api="$(curl -fsSL --get "https://api.modrinth.com/v2/project/fabric-api/version" \
    --data-urlencode "game_versions=[\"$mc\"]" \
    --data-urlencode 'loaders=["fabric"]' \
    | jq -r --arg mc "$mc" '([.[] | select(.version_number | endswith("+" + $mc))][0].version_number) // (.[0].version_number // empty)')"
if [ -z "$api" ]; then
    echo "no Fabric API version for $mc" >&2
    exit 1
fi

printf '%s|%s|%s|%s|%s|%s|%s\n' "$mc" "$variant" "$java" "$obfuscated" "$identity" "$loom" "$api" >> tools/versions.tsv
echo "added $mc ($variant, Java $java, Loom $loom, API $api)"
