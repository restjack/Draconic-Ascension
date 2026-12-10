# Chaotic Rift Nexus (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `riftNexus`, **off** by
default (issue #12, still being tested). The full in-game page is
`assets/draconicevolution/guides/draconicevolution/guide/endgame/rift_nexus.md`. The plan with every pick is
`docs/plans/chaotic-capstone.md`.

## What it does

The endgame Rift block. While it runs and its upkeep is paid, every dimension's Rift networks of its owner, and of the
owner's team, act as one network:

| Network | Without the Nexus | While linked |
|---|---|---|
| Rift power | Only Chaotic crystals cross dimensions; lower tiers need the Dimensional Upgrade (higher fee) | Every tier crosses, for the normal cross-dimension fee |
| Vaults | A Vault Tablet opens a vault in another dimension only at Chaotic, for 4x the cost; a Vault Terminal only sees its own dimension | Any Vault Tablet opens them for the same-dimension cost; a Vault Terminal lists every dimension |
| Tanks | Draconic and Chaotic tanks pay OP per mB away from home | No OP away from home |

Reach inside one dimension does not change. Drake and Wyvern tanks keep one store per dimension.

## Making it

Fusion at Chaotic level, 2B OP: a **Chaotic Rift Crystal** in the core, with 2 Chaotic Cores, 2 **Chaos Shards**
(the Chaos Guardian's reward), 2 Large Chaos Fragments and a Dragon Heart.

## Upkeep

- 250k OP/t while linked, paid once a second from a 300M OP buffer (one minute). Feed it from any side.
- Short of one second's upkeep it **pauses**: the link drops, the networks go back to their normal rules, and nothing
  is lost (channels, vault items, tank fluids, tablet pairs, its own OP). It starts again by itself at 5 seconds of
  upkeep in its buffer.
- A **Link** switch in the screen pauses it by hand.
- It works while its chunk is loaded.

Server numbers: `[riftNexus]` in `config/draconicascension-server.toml` (`upkeepOpPerTick`, `bufferOP`, `resumeSeconds`).

## Whose networks

The owner's own channels and vaults, and the owner's team's (FTB Teams, a scoreboard team or a `/rift` party). One
Nexus per owner works at a time; a second one stands by and takes over if the first stops.
