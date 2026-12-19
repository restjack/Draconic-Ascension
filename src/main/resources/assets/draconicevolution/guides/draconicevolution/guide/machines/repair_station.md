---
navigation:
  title: "Repair Station"
  parent: machines/index.md
  icon: draconicascension:draconic_repair_station
  position: 24
item_ids:
  - draconicascension:drake_repair_station
  - draconicascension:wyvern_repair_station
  - draconicascension:draconic_repair_station
  - draconicascension:chaotic_repair_station
---

# Repair Station

A **Repair Station** repairs the item in its input slot with energy. No XP, no materials: put in a damaged tool, weapon or piece of armour, feed it energy, and its durability goes back up a few points every tick. It comes in four tiers: the Drake, Wyvern, Draconic and Chaotic Repair Station. Higher tiers repair faster and take harder items.

| Tier | Points a second | Holds | Takes |
|---|---|---|---|
| Drake | 5 (a point every 4 ticks) | 250k OP | Vanilla gear below diamond: iron, gold, chain, leather, stone, bows, shears and the like. A point costs a quarter more |
| Wyvern | 20 | 1M OP | Also vanilla diamond gear |
| Draconic | 80 | 4M OP | Also netherite gear, elytras, maces and tridents |
| Chaotic | 320 | 16M OP | Anything with durability, other mods' gear too |

## What a point costs

Each point of durability costs **2,000 OP** at the base price, and more:

- **How much is missing:** a nearly broken item pays up to 3 times the base for each point; a nearly whole one about the base.
- **Enchantments:** each enchantment adds its level times its rarity (1 for common ones up to 8 for very rare ones), and each point of that adds a tenth of the base. A pickaxe with Efficiency V, Unbreaking III and Fortune III pays about 3.3 times as much.

The screen shows what the next point costs and the energy to finish the item. A point that costs more than the station holds can never be paid: the status says so.

## What it skips

- Items **without durability**: blocks, books, and tools that have none.
- Items that **run on energy**, even if they also have durability: Draconic Evolution's tools and armour, Draconic Ascension's gear, other mods' powered tools. Charge those instead.
- Items on the server's **blocklist**, and items that need a **higher tier**.

A skipped item goes **straight to the output slot**, so it never blocks the input. So does an item whose next point costs more than the station can ever hold.

It never adds Mending or any other enchantment, and never changes the anvil's repair cost: after a Repair Station the item works at an anvil the same as before.

## Input and output

A finished item moves from the input slot to the **output slot** at once, so the next item can go in. When the output is full, the finished item waits in the input until the output is free.

## Redstone

- The Redstone button on the screen sets when it works: always, with a signal, without one, or never (off). While it is stopped it repairs nothing and moves nothing to the output; it still takes in energy.
- While a fully repaired item waits, a **comparator** next to it reads 15. It gives no direct signal, so hoppers next to it keep working.

## Pipes and sides

Pipes and hoppers can put any item into the input (it can't go into the output), and take items out of the output. From the input they only take a finished or skipped item, never one it is still repairing.

The **Sides** button on the screen sets each side: **In** (pipes put items in), **Out** (pipes take items out), **Both**, or **Off**. Every side is Both until you change it. A hopper on top and a hopper underneath repair a whole chest of tools one after the other.

## Good to know

- Server owners: the base price, the extras, the tier rules, the blocklist, speed (`pointsPerTick`, `ticksPerPoint`), price per tier (`costPercent`), store and input are in `[repairStation]` in `config/draconicascension-server.toml`; players see the server's numbers. The tier rules are lines like `minecraft:netherite_*=draconic`, first match wins.
- The **worn counter**, off by default: when a server switches it on (`wornCounter`), each finished repair of the same item makes its next one cost more (a quarter more each time). The count stays on the item.
- Energy goes in from cables, crystals and Rift Crystals (OP or RF). Breaking the station drops its item; its stored energy is lost.

## Recipes

The Drake Repair Station is crafted from an anvil with Draconium Ingots, Draconium Cores and iron blocks. The Wyvern Repair Station is fused from a Drake Repair Station with Wyvern Cores, Draconium Blocks and diamond blocks. Each tier above is fused from the one below: Awakened Cores with Awakened Draconium Blocks and netherite ingots, then Chaotic Cores with Large Chaos Fragments and a Nether Star.

<Recipe id="draconicascension:repair_station/drake_repair_station" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:repair_station/wyvern_repair_station" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:repair_station/draconic_repair_station" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:repair_station/chaotic_repair_station" fallbackText="This recipe is switched off on this server." />
