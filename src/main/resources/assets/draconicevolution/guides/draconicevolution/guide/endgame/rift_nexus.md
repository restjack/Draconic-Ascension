---
navigation:
  title: "Rift Nexus"
  parent: endgame/index.md
  icon: draconicascension:chaotic_rift_nexus
  position: 30
item_ids:
  - draconicascension:chaotic_rift_nexus
---

# Rift Nexus

**Not craftable yet on most servers.** This feature is still being tested, so its recipe is switched off by default. Server owners: `/da feature riftNexus on` (ops), or set `riftNexus = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

The endgame Rift block. While it runs and its upkeep is paid, every dimension's Rift networks of its owner, and of the owner's team, act as one network.

<Recipe id="draconicascension:rift_nexus/chaotic_rift_nexus" fallbackText="This recipe is switched off on this server." />

It needs **Chaos Shards**, the reward of the [Chaos Guardian](guardian_respawn.md) fight, and a Chaotic Rift Crystal in the fusion core.

## What the link does

| Network | Without the Nexus | While linked |
|---|---|---|
| Rift power | Only Chaotic crystals cross dimensions; lower tiers need the Dimensional Upgrade (higher fee) | Every tier crosses, for the normal cross-dimension fee |
| Vaults | A Vault Tablet opens a vault in another dimension only at Chaotic, for 4x the cost; a Vault Terminal only sees its own dimension | Any Vault Tablet opens them for the same-dimension cost; a Vault Terminal lists every dimension |
| Tanks | Draconic and Chaotic tanks pay OP per mB away from the channel's home dimension | No OP away from home |

Reach inside one dimension does not change. Drake and Wyvern tanks still keep one store per dimension.

## Whose networks

- The owner's own channels and vaults, and those of the owner's team (FTB Teams, a scoreboard team or a `/rift` party).
- A teammate's personal channels are not covered: they can build their own Nexus.
- One Nexus per owner works at a time. A second one shows **Standby**, takes no upkeep, and takes over if the first stops.

## Upkeep

- **250k OP/t** while linked (5M OP a second), from a buffer of **300M OP** (one minute). Feed it from any side: a Rift Crystal set to Out next to it, a Compact Energy Core, or cables.
- It pays once a second. Short of one second's upkeep, it **pauses**: the link drops and every network goes back to its normal rules. **Nothing is lost**: channels, vault items, tank fluids, tablet pairs and the Nexus's own OP all stay.
- It starts again by itself once its buffer holds **5 seconds** of upkeep.
- The **Link** switch in its screen pauses it by hand (no upkeep while off).
- The link only works while the Nexus's chunk is loaded. A Rift Crystal with chunk loading on, in the same chunk, keeps it loaded.

The numbers are the defaults; servers can change them in the `[riftNexus]` section of `config/draconicascension-server.toml`.

## Screen

The energy bar, the Link switch, and a card with the upkeep, how long the buffer lasts, whom it covers and how many power, vault and tank channels that is. The status line says **Linked**, **Paused** (with the OP it needs to start), **Standby** or **Off**. A comparator next to it gives 15 while linked.
