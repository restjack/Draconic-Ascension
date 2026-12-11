---
navigation:
  title: "Elevator Crystal"
  parent: machines/index.md
  icon: draconicascension:draconic_elevator_crystal
  position: 23
item_ids:
  - draconicascension:drake_elevator_crystal
  - draconicascension:wyvern_elevator_crystal
  - draconicascension:draconic_elevator_crystal
  - draconicascension:chaotic_elevator_crystal
  - draconicascension:creative_elevator_crystal
---

# Elevator Crystal

An **Elevator Crystal** is a block you stand on. **Jump** on it to go up to the next Elevator Crystal straight above you; **sneak** on it to go down to the next one straight below. Each trip costs a little energy. It comes in four tiers: the Drake, Wyvern, Draconic and Chaotic Elevator Crystal. Higher tiers look farther.

**Not craftable yet on most servers.** This feature is still being tested, so its recipes are switched off by default. Server owners: `/da feature elevator on` (ops), or set `elevator = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

| Tier | Looks up and down | Energy a trip | Holds |
|---|---|---|---|
| Drake | 24 blocks | 500 OP | 50,000 OP |
| Wyvern | 48 blocks | 1,000 OP | 200,000 OP |
| Draconic | 96 blocks | 2,000 OP | 800,000 OP |
| Chaotic | 256 blocks | 4,000 OP | 3.2M OP |

## Building a lift

- Put Elevator Crystals in a straight column, one on each floor. Any tiers work together: the crystal you **leave** sets the range and pays.
- Between two crystals there can be up to **16 blocks of floor** (solid blocks). Air, torches and other blocks you walk through don't count.
- The crystal you go to needs **2 free blocks on top**, so you fit. A crystal without room is skipped, and the trip goes on to the next one; if there is no other, the action bar says it has no room.
- You arrive on top of the next crystal, in its middle, still looking the same way.

## Using it

- One press is one floor: hold jump or sneak and nothing more happens until you let go and press again. After a trip you wait half a second.
- With no crystal in range, or too little energy, it gives a soft click and says why on the action bar.
- It does not work while you fly, ride or spectate.

Jade shows whether it is ready, its stored energy and its range.

## Power

Each trip takes a little energy from the crystal you leave. Fill it with any Draconic or Rift power: a cable, a Crystal, a Rift Crystal (OP or RF). The Creative Elevator Crystal needs no energy and has the Chaotic range.

## Good to know

- Server owners: the range, the floor limit, energy a trip, store size and the cooldown are in `[elevator]` in `config/draconicascension-server.toml`; players see the server's numbers.
- It never runs on its own: your game only watches the jump and sneak keys while you stand on one.
- Breaking it gives the crystal back; its stored energy is lost.

## Recipes

Two Drake Elevator Crystals are crafted from Draconium, amethyst shards, ender pearls and a Draconium Core. Each tier above is fused from the one below: a Wyvern Core with eyes of ender, an Awakened Core with shulker shells, a Chaotic Core with chaos fragments and an echo shard.

<Recipe id="draconicascension:elevator/drake_elevator_crystal" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:elevator/wyvern_elevator_crystal" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:elevator/draconic_elevator_crystal" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:elevator/chaotic_elevator_crystal" fallbackText="This recipe is switched off on this server." />
