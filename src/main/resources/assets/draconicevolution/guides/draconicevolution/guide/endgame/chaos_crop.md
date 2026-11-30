---
navigation:
  title: "Chaos Crop"
  parent: endgame/index.md
  icon: draconicascension:chaos_crux
  position: 20
item_ids:
  - draconicascension:chaos_crux
  - draconicascension:chaos_feeder
---

# Chaos Crop

**Not craftable yet on most servers.** This feature is still being tested, so its recipe is switched off by default. Server owners: set `chaosCrop = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

With Mystical Agriculture installed, Chaos Shards can be grown instead of farmed from the Chaos Guardian. It is slow and needs a lot of power: one Chaos Shard per plant every 6 hours of real time (while the chunk is loaded), for 256,000 OP/t the whole time.

## Chaos Seeds

Made on the Infusion Altar: a Prosperity Seed Base in the middle, 4 Large Chaos Fragments and 4 Insanium Essence around it. Seeds never multiply: a harvest gives back only the seed you planted, so more plants means more seeds and more Chaos Cruxes.

<Recipe id="draconicascension:chaos_crop/chaos_seeds" fallbackText="This recipe is switched off on this server." />

## Chaos Crux

Goes two blocks under the plant: Chaos Crux, then farmland, then the Chaos Seeds. It holds 10M OP and grows the crop on its own timer. Random ticks, bone meal, fertilizer, growth accelerators and Time in a Bottle do nothing to this crop.

The Chaos Crux needs a Dragon Heart and 2 Chaotic Cores, so you fight a Chaos Guardian first.

<Recipe id="draconicascension:chaos_crop/chaos_crux" fallbackText="This recipe is switched off on this server." />

## Power and time

- While the crop grows, the Chaos Crux takes **256,000 OP/t** (8 Chaotic Compact Generators, or one Rift Crystal at Wyvern speed).
- **No power, no growth.** The timer waits and keeps its progress; the crop stays at its stage. The crux shows a dull red spark every 2 seconds and Jade says "No power".
- A harvest grows in about 4 min 27 s and drops **9 Chaos Essence** and the seed. Harvest it by hand or with a harvester; the timer starts on the next one when the crop is back to its first stage.
- 9 Chaos Essence make 1 Small Chaos Fragment, so **729 essence (81 harvests) = 1 Chaos Shard**, exactly 6 hours.
- One shard costs about 110.6 billion OP per plant.

<Recipe id="draconicascension:chaos_crop/chaos_fragment_from_essence" fallbackText="This recipe is switched off on this server." />

The crux lights up while it has power. A comparator reads how full its buffer is. Jade shows the harvest progress and time left.

## AgriTech planters

With AgriTech Evolved, Chaos Seeds also grow in a planter, with a Chaos Crux in the soil slot (never used up). Place a **Chaos Feeder** next to the planter and power it: the planter grows Chaos Seeds only while its feeder has power, at the same 256,000 OP/t and the same time. Speed modules, yield modules, fertilizer and better soil change nothing: each harvest is still about 4 min 27 s and exactly 9 Chaos Essence, no seeds. Other crops in the planter don't need the feeder.

One feeder feeds one planter (any side). With two planters next to it, it takes the first one below, above, north, south, west, east. Jade on the feeder and on the planter says which is linked.

<Recipe id="draconicascension:chaos_crop/chaos_feeder" fallbackText="This recipe is switched off on this server." />

Server owners: the time, the power, the buffers and the essence per harvest are in `config/draconicascension-chaoscrop.toml`; `enabled = false` turns the crop off.
