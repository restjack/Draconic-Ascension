# Repair Stations (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `repairStation`, **on** by
default (new in #421). The full in-game page is
`assets/draconicevolution/guides/draconicevolution/guide/machines/repair_station.md` (title "Repair Station").
Numbers are the defaults in `[repairStation]` in `config/draconicascension-server.toml`.

## What it does

One block family, the **Repair Station**, in four tiers (Drake, Wyvern, Draconic and Chaotic): an input slot, an output slot and an energy store.
Put a damaged tool, weapon or piece of armour in, feed it energy, and its durability goes back up a few points every
tick. No XP and no materials.

| Tier | Points a second | Buffer | Input a tick | Takes |
|---|---|---|---|---|
| Drake | 5 (a point every 4 ticks), a point costs 125% | 250k | 25k | vanilla gear but diamond, netherite, elytra, mace and trident |
| Wyvern | 20 | 1M | 100k | also vanilla diamond gear |
| Draconic | 80 | 4M | 400k | all vanilla gear |
| Chaotic | 320 | 16M | 1.6M | anything with durability |

## Cost

- A point costs `opPerPoint` (2,000 OP), times (1 + `missingScale` (2.0) x the share that is missing), times (1 +
  `enchantScale` (0.1) x the enchantment weight). The weight adds up each enchantment's level times its anvil cost
  (1 common to 8 very rare).
- A fully broken unenchanted diamond pickaxe takes about 6.2M OP; with Efficiency V, Unbreaking III and Fortune III
  about 20M.
- The worn counter (`wornCounter`, off): each finished repair of the same item makes the next one cost `wornStep`
  (0.25) more, up to `wornMax` (20) repairs. The count is kept on the item (`draconicascension:repair_worn`).

## Rules

- Skipped: items without vanilla durability, items that run on energy (an OP or FE item capability: Draconic
  Evolution's and Draconic Ascension's tools, other mods' powered gear), items on `blocklist`, and items a tier rule
  gives a higher tier. A skipped item (and one whose next point costs more than the buffer) goes straight to the output
  slot, so it never blocks the input; a finished one moves there too.
- Tier rules (`tierRules`), first match wins: `minecraft:netherite_*=draconic`, `minecraft:elytra=draconic`,
  `minecraft:mace=draconic`, `minecraft:trident=draconic`, `minecraft:diamond_*=wyvern`, `minecraft:*=drake` (#602; an old
  file still on the old default, which ended in `minecraft:*=wyvern`, is updated once); anything else needs
  `otherItemsTier` (chaotic). Patterns: an item id (`*` for any letters), a tag (`#c:tools`) or a mod (`@somemod`).
- It never adds Mending or any enchantment and never reads or writes the anvil's repair cost.
- Redstone: a comparator reads 15 while a fully repaired item waits (no direct signal, so hoppers next to it are not
  locked). The screen's Redstone button sets when it works (always, with a signal, without one, never); while stopped
  nothing is repaired or moved to the output.
- Pipes and hoppers put any item into the input and take from the output (from the input only a finished or skipped
  item). The screen's Sides button sets each side In, Out, Both or Off (all Both by default).
- Breaking it drops its items; stored energy is lost.

## Recipes

On by default. To turn them off, set `repairStation = false` in `[features]` of `config/draconicascension-common.toml`
(or `/da feature repairStation off`), then `/reload`.

- Wyvern: fusion from an anvil with two Wyvern Cores, two Draconium Blocks and two diamond blocks (16M OP).
- Draconic: fusion from a Wyvern station with two Awakened Cores, two Awakened Draconium Blocks and two netherite
  ingots (128M OP).
- Chaotic: fusion from a Draconic station with two Chaotic Cores, four Large Chaos Fragments and a Nether Star (1,024M
  OP).
