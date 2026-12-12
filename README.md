# FakeHorizon

A client-side Fabric mod for Minecraft **26.4** that answers the Horizon client
handshake, so a normal Java/Fabric client can join a Horizon server that has
`horizon-clients-only = true`.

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
   connection with `missing response on horizon:payloads`. The build-mismatch
   text above it is just the newer error wording — the real cause is the
   missing answer.

## What the mod sends

Everything happens in the **configuration** phase, before play starts. This is
the wire format from `crates/horizon-protocol/src/payload_negotiation.rs`
(`RAW_PROTOCOL = 1`):

| Direction | Channel | Bytes | Meaning |
|---|---|---|---|
| client → server | `minecraft:brand` | VarInt 7 + `horizon` | identify as a Horizon client |
| client → server | `horizon:payloads` | `00 01` | `Query` — tag 0, revision 1 |
| client → server | `horizon:mod_list` | `00` | no both-side mods |
| server → client | `horizon:payloads` | `00 01` | the server's `Query` |
| **client → server** | `horizon:payloads` | **`01 01 00`** | **`Offer` — tag 1, revision 1, 0 declarations** |

That last packet is the one Meteor can't send for you. The server freezes the
negotiation when it receives the Offer; an empty manifest is a valid
intersection for an unmodded server (its engine declarations are optional).

The mod only acts after the server sends its own `minecraft:brand = horizon`,
so vanilla servers never see anything unusual.

## Built and tested

Built with the current 26.4 toolchain:

| Piece | Version |
|---|---|
| Minecraft | 26.4 (unobfuscated — no mappings artifact) |
| Fabric Loom | 1.19.7 |
| Gradle | 9.8.2 |
| JDK | 25 |
| Fabric Loader | 0.20.1 |
| Fabric API | 0.169.3+26.4 |

`gradle build` passes, including four codec tests that assert the exact Query,
Offer and mod-list bytes.

Each release targets exactly one Minecraft version; the newest one is built and
published automatically when Mojang ships a new release (see
`.github/workflows/release.yml`).

## Build it yourself

```sh
cd FakeHoizon
./gradlew build
```

Needs JDK 25 on the path. The jar is `build/libs/fakehorizon-1.0.0.jar`.

## Install

1. Install **Fabric Loader** for Minecraft **26.4** (Prism / Modrinth App both
   have it under Game version 26.4 → Loader Fabric).
2. Put **Fabric API** for 26.4 and `fakehorizon-1.0.0.jar` in `.minecraft/mods/`.
3. Join the server. `logs/latest.log` shows:

```
[FakeHorizon] loaded: brand + horizon:payloads negotiation enabled
[FakeHorizon] Horizon server found: brand, query and mod list sent
[FakeHorizon] answered horizon:payloads Query with an Offer
```

Meteor's brand spoof can stay on or off; this mod sends its own brand.

## Why the code looks like this

26.x changed custom payloads in two ways that matter here, and both are
verified against the real game jar:

- `ResourceLocation` is now `net.minecraft.resources.Identifier`, and
  `CustomPayload` is now `CustomPacketPayload`.
- `DiscardedPayload` (the fallback for an unknown channel) now keeps only the
  channel id and **throws the body away**. So a channel whose bytes matter
  must be registered with its own codec. The mod registers
  `horizon:payloads` and `horizon:mod_list` through Fabric's
  `PayloadTypeRegistry`, which is also what lets the bytes survive decoding.

The brand is a vanilla payload (`BrandPayload`), so it is sent directly on the
connection; everything else goes through Fabric's configuration networking.

## Limits — read this part

- **Modded Horizon servers will still refuse.** If the server has native mods
  marked *both sides*, its `horizon:mod_list` and required manifest entries are
  real gates. This mod deliberately does not impersonate mods you don't have,
  because that breaks custom world content (custom blocks/items) in confusing
  ways.
- **Custom-content servers** may also fail the `horizon:content_identity`
  handshake for the same reason.
- **`horizon-clients-only` is a convenience filter, not security.** Horizon's
  own docs say so plainly: the brand is fakeable, and the real gates are online
  mode, the whitelist and bans. Those still apply to you.
- Only use this where you're welcome. Bypassing a server owner's client filter
  against their wishes is a good way to get banned.

## Protocol reference

- `docs/design/raw-custom-payload-transport.md` — "On `horizon:payloads`,
  Query is bytes `[0, 1]`; Offer begins `[1, 1]`".
- `crates/horizon-protocol/src/payload_negotiation.rs` — the codec and the
  `MissingProtocolResponse` error text this mod answers.
- `crates/horizon-client/src/net.rs` (`configure`) — the real client's order:
  server brand → client brand, Query, mod list → Offer.

MIT licensed. Not affiliated with Horizon, Mojang or Microsoft.
