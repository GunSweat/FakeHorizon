#!/usr/bin/env bash
# The single release's notes: one jar per Minecraft version in tools/versions.tsv.
set -euo pipefail
cd "$(dirname "$0")/.."

VER="$(sed -n 's/^mod_version=//p' gradle.properties)"
LATEST="$(tail -1 tools/versions.tsv | cut -d'|' -f1)"

cat <<EOF
## One release, one jar per Minecraft version

FakeHorizon answers the Horizon client handshake. A brand spoof alone gets you past the first check and then fails here:

> Horizon raw protocol: missing response on horizon:payloads

This release adds the missing answer for **Minecraft 1.21 through ${LATEST}**. Pick the jar that matches your game version:

| Minecraft | Jar |
|---|---|
EOF

while IFS='|' read -r mc _; do
    [[ -z "${mc:-}" || "$mc" == \#* ]] && continue
    printf '| %s | `fakehorizon-%s+mc%s.jar` |\n' "$mc" "$VER" "$mc"
done < tools/versions.tsv

cat <<EOF

## What it sends

A \`horizon-clients-only\` server checks two things:

1. \`minecraft:brand\` must say \`horizon\`.
2. A Horizon-branded client must answer the server's \`horizon:payloads\` query with a marked Offer.

| Direction | Channel | Bytes | Meaning |
|---|---|---|---|
| client → server | \`minecraft:brand\` | VarInt 7 + \`horizon\` | identify as Horizon |
| client → server | \`horizon:payloads\` | \`00 01\` | Query, revision 1 |
| client → server | \`horizon:mod_list\` | \`00\` | no both-side mods |
| **client → server** | **\`horizon:payloads\`** | **\`01 01 00\`** | **Offer, revision 1, 0 declarations** |

The mod only acts when the server names itself \`horizon\`, so vanilla servers never see anything unusual.

## Install

1. **Fabric Loader** for your Minecraft version.
2. **Fabric API** for the same version (the exact build is in \`tools/versions.tsv\`).
3. Drop the matching jar into \`mods/\`.

## Compatibility

- **Only the 26.x jars can join a Horizon server.** Horizon speaks the 26.x protocol; a 1.21 client is refused at the version handshake before the Horizon check runs. The 1.21.x jars are built because they were requested, but they cannot join Horizon.
- Servers with both-side native mods still refuse at the real \`horizon:mod_list\` gate; this mod does not impersonate mods you don't have.
- Servers with custom item components may still fail \`horizon:content_identity\`.

## Verified

- Every jar was built with its matching Minecraft, Loom and Fabric API versions (\`tools/versions.tsv\`), and four codec tests run in every build.
- Checksums for every jar are in \`SHA256SUMS\`.

## A note on the client filter

Horizon's own docs call \`horizon-clients-only\` a convenience filter, not security. Use this mod only on servers where you are welcome; online mode, the whitelist and bans still apply.

MIT licensed. Not affiliated with Horizon, Mojang or Microsoft.
EOF
