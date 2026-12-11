# Elevator Crystals (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `elevator`, **off** by
default (new in #358). The full in-game page is
`assets/draconicevolution/guides/draconicevolution/guide/machines/elevator_crystal.md` (title "Elevator Crystal").
Numbers are the defaults in `[elevator]` in `config/draconicascension-server.toml`.

## What it does

One block family, the **Elevator Crystal**, in four tiers (Drake, Wyvern, Draconic and Chaotic) and a Creative one: a
full block to stand on. Jump on it to go to the next Elevator Crystal straight above; sneak on it to go to the next one
straight below. Each trip costs a little energy.

| Tier | Range (up and down) | OP a trip | Buffer |
|---|---|---|---|
| Drake | 24 blocks | 500 | 50,000 |
| Wyvern | 48 blocks | 1,000 | 200,000 |
| Draconic | 96 blocks | 2,000 | 800,000 |
| Chaotic | 256 blocks | 4,000 | 3.2M |
| Creative | 256 blocks | none | - |

- **Target:** the nearest Elevator Crystal of any tier straight above or below, within the range of the one you leave,
  with at most 16 solid blocks (`floorBlocks`) between them.
- **Room:** the target needs 2 free blocks on top (nothing you would bump into). One without room is skipped (it
  counts as floor); if no other is found, the action bar says it has no room.
- **Arrival:** on top of the target, in its middle, looking the same way; no speed carried over, no fall damage.
- **Power:** OP or RF in from any side (cables, crystals, Rift Crystals). The crystal you leave pays. Short of power,
  or with no target: a soft click, a puff of smoke and an action bar line.
- **Jade:** Ready / No power, stored energy, the range and the floor limit.

## Rules

- One press is one floor: a held key does nothing more until it is let go. The same player waits half a second after a
  trip (`cooldownTicks` = 10).
- Not while flying, riding, sleeping or spectating.
- Input: Minecraft tells the server nothing about the jump key, so the player's game watches the jump and sneak keys
  only while its player stands on an Elevator Crystal, and sends one small packet per press. The server checks
  everything again (the block under the player, the target, the energy and the cooldown).
- Performance: no ticking and no scans; one column search per accepted press, at most one every 4 ticks per player.
- Breaking it gives the crystal back; stored energy is lost.

## Recipes

Off by default. To turn them on, set `elevator = true` in `[features]` of `config/draconicascension-common.toml`
(or `/da feature elevator on`), then `/reload`.

- Drake: crafted, two at a time. Draconium Ingots, amethyst shards, ender pearls and a Draconium Core.
- Wyvern: fusion from a Drake crystal with a Wyvern Core, two eyes of ender and a popped chorus fruit (8M OP).
- Draconic: fusion from a Wyvern crystal with an Awakened Core, two shulker shells and a popped chorus fruit (64M OP).
- Chaotic: fusion from a Draconic crystal with a Chaotic Core, two medium chaos fragments and an echo shard (256M OP).
