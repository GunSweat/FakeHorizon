# FakeHorizon

A client-side Fabric mod that answers the Horizon client handshake, so a normal
Java/Fabric client can join a Horizon server that has
`horizon-clients-only = true`.

**One release, one jar per Minecraft version, 1.21 → 26.4.** Pick the jar that
matches your game version from the [releases page](https://github.com/GunSweat/FakeHorizon/releases).
Only the **26.x** jars can join a Horizon server: Horizon speaks the 26.x
protocol, and a 1.21 client is refused at the version handshake before the
Horizon check runs. The 1.21.x jars are built because they were requested, but
they cannot join Horizon.

It fixes the exact error you hit:

```
This server runs Horizon 0.1.0; your game is an older Horizon build. Update your game to join.
Horizon raw protocol: missing response on horizon:payloads
```

## Why the Meteor brand spoof wasn't enough

A Horizon server has two gates, not one:

1. **The brand.** `horizon-clients-only` reads `minecraft:brand` and expects
   `horizon`. That part Meteor already fixed.
2. **The payload negotiation.** Since Horizon commit `2a292167f`
   ("Require marked raw transport negotiation for Horizon peers"), a
   Horizon-branded client must also answer a query on `horizon:payloads`.
   A server that gets no answer calls `finish_without_offer()` and refuses the
   connection with `missing response on horizon:payloads`.

## What the mod sends

Everything happens in the **configuration** phase, before play starts. This is
the wire format from `crates/horizon-protocol/src/payload_negotiation.rs`
(`RAW_PROTOCOL = 1`):

| Direction | Channel | Bytes | Meaning |
|---|---|---|---|
| client → server | `minecraft:brand` | VarInt 7 + `horizon` | identify as Horizon |
| client → server | `horizon:payloads` | `00 01` | `Query` — tag 0, revision 1 |
| client → server | `horizon:mod_list` | `00` | no both-side mods |
| server → client | `horizon:payloads` | `00 01` | the server's `Query` |
| **client → server** | `horizon:payloads` | **`01 01 00`** | **`Offer` — tag 1, revision 1, 0 declarations** |

That last packet is the one Meteor can't send for you. The server freezes the
negotiation when it receives the Offer; an empty manifest is a valid
intersection for an unmodded server.

The mod only acts after the server sends its own `minecraft:brand = horizon`,
so vanilla servers never see anything unusual.

## Build every version

Needs **JDK 25** on `JAVA_HOME`. The 1.21.x builds compile with `--release 21`.

```sh
./tools/build-all.sh
```

It walks `tools/versions.tsv` (18 versions, 1.21 → 26.4) and writes one jar per
version to `dist/`, plus `dist/SHA256SUMS`. Each row carries the exact Loom,
Java, mappings mode and Fabric API version that version needs:

- **1.21 – 1.21.10:** `ResourceLocation`, Mojang mappings, Loom 1.17.11.
- **1.21.11:** `Identifier`, Mojang mappings, Loom 1.17.11.
- **26.1 – 26.4:** `Identifier`, unobfuscated, built with the empty identity
  mapping (`identity-mappings.jar`) that Loom's classic plugin still requires.

A single build:

```sh
./gradlew -Pmc=1.21.1 -Pvariant=legacy -Pjava_level=21 -Pobfuscated=true \
  -Ploom_version=1.17.11 -Papi_version=0.116.19+1.21.1 build
```

## Install

1. **Fabric Loader** for your Minecraft version.
2. **Fabric API** for the same version.
3. Drop the matching `fakehorizon-1.0.0+mc<version>.jar` into `mods/`.

`logs/latest.log` shows:

```
[FakeHorizon] loaded: brand + horizon:payloads negotiation enabled
[FakeHorizon] Horizon server found: brand, query and mod list sent
[FakeHorizon] answered horizon:payloads Query with an Offer
```

Meteor's brand spoof can stay on or off; this mod sends its own brand.

## Why the code looks like this

Since 1.21, an unknown custom payload is decoded as `DiscardedPayload`, which
keeps only the channel id and **throws the body away**. So a channel whose
bytes matter must be registered with its own codec. The mod registers
`horizon:payloads` and `horizon:mod_list` through Fabric's
`PayloadTypeRegistry`, which is also what lets the bytes survive decoding.

Fabric renamed the registry factories between 1.21 (`configurationS2C`) and
26.x (`clientboundConfiguration`), so the code resolves whichever exists.
`ResourceLocation` became `Identifier` in 1.21.11, hence the two source
variants (`src/legacy`, `src/modern`).

The brand is a vanilla payload (`BrandPayload`), so it is sent directly on the
connection; everything else goes through Fabric's configuration networking.

## Releases are automatic

`.github/workflows/release.yml` runs hourly. When Mojang ships a new release it
adds the version to `tools/versions.tsv`, builds every jar, commits the row and
updates the **single** release (`v1.0.0`) with all jars and `SHA256SUMS`.
A build that fails opens an issue instead of publishing.

## Limits — read this part

- **Modded Horizon servers will still refuse.** If the server has native mods
  marked *both sides*, its `horizon:mod_list` and required manifest entries are
  real gates. This mod deliberately does not impersonate mods you don't have.
- **Custom-content servers** may also fail the `horizon:content_identity`
  handshake for the same reason.
- **`horizon-clients-only` is a convenience filter, not security.** Horizon's
  own docs say so plainly: the brand is fakeable, and the real gates are online
  mode, the whitelist and bans. Those still apply to you.
- Only use this where you're welcome.

## Protocol reference

- `docs/design/raw-custom-payload-transport.md` — "On `horizon:payloads`,
  Query is bytes `[0, 1]`; Offer begins `[1, 1]`".
- `crates/horizon-protocol/src/payload_negotiation.rs` — the codec and the
  `MissingProtocolResponse` error text this mod answers.
- `crates/horizon-client/src/net.rs` (`configure`) — the real client's order:
  server brand → client brand, Query, mod list → Offer.

MIT licensed. Not affiliated with Horizon, Mojang or Microsoft.
