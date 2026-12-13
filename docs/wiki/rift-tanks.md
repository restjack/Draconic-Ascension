# Rift Tanks, Fluid Filter Card, Bucket Card (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `riftTank`; the full in-game
page is `assets/draconicevolution/guides/draconicevolution/guide/machines/rift_tank.md`. Numbers are the defaults in
`[riftTank]` in `config/draconicascension-server.toml`.

## Rift Tank

The fluid twin of the Vault. Every tank of the same tier, scope and three colours shares one store of fluids on a
**channel**. Set the colours on the Channel page (click a square; right-click goes back). Scope: **Public** (anyone),
**Team** (the owner's team), **Personal** (the owner; the default). Breaking a tank loses no fluid: it stays on the
channel, and the tank item keeps its colours and settings.

| Tier | Fluids | Each holds | Card slots | Push / Pull per side | Dimensions | Liquid XP |
|---|---|---|---|---|---|---|
| Drake | 2 | 64 B | 1 | 500 mB/t | one | 3,200 points |
| Wyvern | 4 | 256 B | 2 | 1,000 mB/t | one | 12,800 points |
| Draconic | 8 | 1,024 B | 3 | 2,000 mB/t | all, 2 OP per mB away | 51,200 points |
| Chaotic | 16 | 4,096 B | 4 | 4,000 mB/t | all, 1 OP per mB away | 204,800 points |

- **Away:** a tank outside the dimension of its channel's first tank pays OP for each mB that goes through it. A Chaotic
  Rift Nexus link makes every dimension home (no cost).
- **Energy:** cables (OP or FE) fill the tank; it moves the power into the channel's pool, so any tank on the channel
  can use it. Buffer: 100k / 400k / 1.6M / 6.4M OP.
- **Fluid slots:** lock a slot to its fluid (it keeps it while empty); when a slot is full: **Stop**, **Void** (destroy
  the rest) or **Spill** (send it to the Spill channel, set by three colours). **Sort** moves the fullest slots up.
- **Buckets:** use any fluid container on the tank, or put them in **Bucket In** (full ones are emptied, empty ones
  are filled with the picked fluid; they come out of **Bucket Out**). JEI's "+" fills empty buckets from your
  inventory with a recipe's fluids, from the tank.
- **Mode:** Normal; Drain only (pipes and Push / Pull put nothing in); Cauldron (fills the cauldron below with water
  or lava).
- **Comparator** reads all slots or one. **Alert:** a Ward alert once when the channel goes above or below a mark
  (5% steps). The screen shows the last hour of each slot's fill (one sample a minute).
- **Vault** button opens the Vault with the same colours, scope and tier.

## Sides and filters

Each side is **Off**, **In**, **Out** or **Both** (all Off at first). Ctrl-click a side to pick the one fluid it moves
(or any). Shift-click sets the side's rate, in 250 mB/t steps up to the tier's most; the rate limits the Push / Pull
card. A Team tank whose owner left the team stops its pipes.

## Cards

On the tank's card slots; one of each kind. The tier sets how many slots work.

- **Fluid Filter Card:** Allow or Block list (up to 12 entries) for what pipes and Push / Pull may put in. Hold a
  bucket or tank of a fluid and click **Add held**. The list lives on the card. Buckets and the player are not filtered.
- **Push / Pull** (Vault card): Out sides push into the block there, In sides pull from it, every 10 ticks. 100 OP
  per bucket moved.
- **Void** (Vault card): what pipes push in that the filter refuses or that does not fit is destroyed.
- **Remote Range** (Vault card): while a loaded tank on the channel holds it, linked Bucket Cards work from anywhere.

## Bucket Card

Sneak-use it on a tank to link it to that channel. Use it on a fluid source to pick it up into the channel; sneak-use
it on a block to pour a bucket of the picked fluid; sneak-use it in the air to pick the next slot. It works within 64
blocks of the linked tank in its dimension (or anywhere with a Remote Range card), needs channel access and uses no
energy.

## Liquid XP

On the Channel page: **Take** and **Store** levels between you and the channel. The channel holds as many XP points as
one fluid slot holds mB / 20. When a mod adds liquid XP, pipes can put it in and take it out (20 mB a point).

## Vault Tablet and Vault Terminal

Sneak + right-click a tank with a Vault Tablet to pair its channel (counts toward the tablet's pairs). Tanks show in
the Tablet's and Terminal's list with their fill. Holding a Tablet near a tank draws beams to the channel's other
tanks nearby (Settings: Beams).

## Recipes and upgrades

| Item | Recipe |
|---|---|
| Drake Rift Tank | shaped: 4 Draconium Ingots, 3 Glass, a Bucket, an Ender Pearl |
| Wyvern Rift Tank | fusion: Drake tank, a Wyvern Core, 2 Ender Pearls (8M OP) |
| Draconic Rift Tank | fusion: Wyvern tank, an Awakened Core, 2 Eyes of Ender (64M OP) |
| Chaotic Rift Tank | fusion: Draconic tank, a Chaotic Core, 2 Medium Chaos Fragments (256M OP) |
| Fluid Filter Card | shapeless: Paper, a Bucket, a Hopper, a Draconium Ingot |
| Bucket Card | shapeless: Paper, a Bucket, an Ender Pearl, a Draconium Ingot |

A **Vault Upgrade Kit** of the next tier in the upgrade slot moves the channel's fluids and XP to the next tier's
channel and swaps the block (refused if they don't fit). The kits and Vault cards come with `riftVault`.

## Server owners

Per tier in `[riftTank]`: `fluids`, `mbPerFluid`, `cardSlots`, `maxRate`, `otherDimensionCost` (-1 = one dimension),
`energyBuffer`; plus `pushPullPerBucket` (100) and `pushPullInterval` (10 ticks). Changes apply when the file is saved;
raising a number grows every channel, lowering one never deletes fluid. A channel with no tank and nothing in it is
dropped from the save. To turn the recipes off, set `riftTank = false` in `[features]` of
`config/draconicascension-common.toml`, then run `/reload`.

## ComputerCraft

With CC: Tweaked, a tank is a read-only `rift_tank` peripheral: `getState`, `getTier`, `getChannelName`, `getEnergy`,
`getEnergyCapacity`, `getFluids`, `getFill` (slots, sizes, used, capacity, XP). It reads as the tank's owner.
