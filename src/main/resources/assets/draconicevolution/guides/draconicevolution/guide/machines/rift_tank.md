---
navigation:
  title: "Rift Tank"
  parent: machines/index.md
  icon: draconicascension:draconic_rift_tank
  position: 31
item_ids:
  - draconicascension:drake_rift_tank
  - draconicascension:wyvern_rift_tank
  - draconicascension:draconic_rift_tank
  - draconicascension:chaotic_rift_tank
  - draconicascension:fluid_filter_card
  - draconicascension:bucket_card
---

# Rift Tank

A **Rift Tank** is the fluid twin of the [Vault](rift_vault.md). Every tank with the same **three colours**, **scope** and **tier** shares one store of fluids: pour lava in at your base and take it out at the far end of a pipe network, or in another dimension. Breaking a tank loses nothing: the fluids stay on the channel, and the tank keeps its colours.

| Tier | Fluids | Each holds | Card slots | Push / Pull per side | Dimensions |
|---|---|---|---|---|---|
| Drake | 2 | 64 B | 1 | 500 mB/t | One |
| Wyvern | 4 | 256 B | 2 | 1,000 mB/t | One |
| Draconic | 8 | 1,024 B | 3 | 2,000 mB/t | All (2 OP per mB away from home) |
| Chaotic | 16 | 4,096 B | 4 | 4,000 mB/t | All (1 OP per mB away from home) |

The numbers are the defaults; servers can change them in the `[riftTank]` section of `config/draconicascension-server.toml`.

## Quick start

1. Place a tank and open it. On the **Channel** page, click the three colour squares (right-click goes back).
2. Place a second tank of the same tier and give it the same colours. Both now show the same fluids.
3. Use a bucket on either tank, put buckets in the **Bucket In** slot, or pipe fluid into a side.

## The screen

- **Fluids**: one row per fluid slot. Click the lock to lock a slot to its fluid (it keeps it while empty). The last cell opens a small menu for what a full slot does: **Stop**, **Void** (destroy the rest) or **Spill** (send it to the Spill channel). Click a row to pick the fluid that empty buckets in the In slot get.
- **Channel**: colours, **scope** (Public, Team, Personal), **Vault** (opens the Vault with the same key), **Unlink**, the **mode** (Normal, Drain only, Cauldron: fills a cauldron below), what the **comparator** reads (all slots or one), **Sort**, a Ward **alert** above or below a mark, the **Spill** colours, liquid **XP** (Take and Store) and the last hour's levels.
- **Filter**: the list of the **Fluid Filter Card** in a card slot.
- **Sides** (side column): the block in 3D with its neighbours. Click a face for **Off**, **In**, **Out** or **Both**; Shift-click changes that side's rate (how fast the Push / Pull Card moves there; pipes are not limited). Ctrl-click picks the one fluid that side moves (or any fluid).
- **Settings** (side column): the look, **Sounds**, **Beams** (lines to the channel's other tanks nearby while you hold a Vault Tablet), what the tank shows behind its glass (**All** fluids or one slot) and the **Unit** (mB, B or kB).
- **Slots**: right of the page, Bucket In and Out, then the upgrade slot and the card slots. Card slots the tier does not have are shown locked.

## Cards and upgrades

- **Vault Tablet and Vault Terminal**: sneak + right-click a tank with a Vault Tablet to pair its channel (it counts toward the tablet's pairs). Tanks show in the Tablet's and Terminal's list with their fill; click one for its slots (mB, B or kB: click the unit) and the last hour of each fluid. Holding a Tablet and looking at a tank draws a beam to the other tanks on its channel nearby.
- **JEI**: with a tank's screen open, the "+" on any recipe that needs a fluid fills empty buckets from your inventory with it, from the tank.
- **Push / Pull Card**: Out sides push into the block there, In sides pull from it, each up to its rate. It costs energy (100 OP per bucket by default). Energy is shared by the channel: feed any one tank and every tank on it can use it.
- **Void Card**: what pipes push in and the filter refuses, or what does not fit, is destroyed.
- **Remote Range Card**: while a loaded tank on the channel holds it, a linked **Bucket Card** works anywhere, not just within 64 blocks.
- **Fluid Filter Card**: Allow or Block a list of up to 12 fluids for what pipes and the Push / Pull Card put in. Hold a bucket or tank of a fluid and click **Add held**.
- **Vault Upgrade Kit** in the upgrade slot: moves the channel's fluids and XP up a tier and swaps the tank.

## Bucket Card

Sneak-use it on a tank to link it. Use it on a fluid source to pick it up into the channel, sneak-use it on a block to pour a bucket of the picked fluid, and sneak-use it in the air to pick the next fluid.

## Recipes

<Recipe id="draconicascension:rift_tank/drake_rift_tank" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_tank/wyvern_rift_tank" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_tank/draconic_rift_tank" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_tank/chaotic_rift_tank" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_tank/fluid_filter_card" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_tank/bucket_card" fallbackText="This recipe is switched off on this server." />
