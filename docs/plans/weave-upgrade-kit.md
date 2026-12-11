# Weave Upgrade Kit (#320)

Status: **built** (branch `ui/320-weave-upgrade-kit`), not seen in game yet. Split from #81.

## Goal

A **Weave Upgrade Kit** raises a placed Weave Relay, Weave I/O or Weave Tap one tier in place, like the Vault and
Injector Upgrade Kits. Links, threads, sides, colours, filters, designs, names, owner and lock all stay; nothing drops.
A tier's limits (links, range, colours, threads, thread reach 8 / 12 / 16 / 24) only grow, so nothing is lost.

## How it works (same pattern as the Vault and Injector kits)

- Three items, named by the tier they make: `wyvern_weave_kit`, `draconic_weave_kit`, `chaotic_weave_kit`
  ("Wyvern Weave Upgrade Kit" ...). One kit fits all three Weave blocks (`WeaveKitItem`).
- Right-click a placed Weave crystal of the tier just below (`onItemUseFirst`, before the crystal opens its screen).
- Refused, with a message on the action bar and the kit kept:
  - the crystal is already this tier or higher ("already"), or Chaotic or Creative ("top");
  - the crystal is two or more tiers below ("too_low");
  - the player may not edit the crystal (another team's, or locked): the usual team message.
- Adventure mode (no building): the kit does nothing, like the Injector kit.
- The upgrade (`WeaveKitItem.upgrade`):
  1. save the crystal's whole state (`writeExtraNBT`: links, sides, threads, names, colour names, owner, lock,
     comparator colour, channel levels);
  2. take its threads off the watch list and remove its block entity first, so the block change does not run its
     "broken" side effects (which would unlink the other ends);
  3. put the next tier's block in, with the same block state values (a Tap keeps its facing);
  4. load the saved state into the new block entity, put its threads back on the watch list, and recompute the
     network at once, so every crystal on it sees the new tier (links, range, threads, energy per move) and no linked
     crystal keeps a reference to the old block entity.
- The other ends keep their links: they list positions, and the position is the same.
- The kit is used up (not in creative). Sound: the Weave upgrade sound (`block.weave.upgrade`, the beacon "power select",
  high pitched like the Weave chime) and the Weave link chime. Message: "The crystal is Draconic now".
- Weave energy (local only since #228) is not touched: the tile holds no energy and its energy ends keep their settings.

## Feature switch

`crystalWeave`, like every Weave item: it gates the recipes (the switch is "recipes only"). The quest is invisible while
the switch is off by default.

## Recipes

Fusion, like the Vault kits: the tier's core as catalyst, plus the two items of that tier's Weave fusion step and a
Block of Redstone; energy as the Relay step.

| Kit | Catalyst | Ingredients | Energy |
|---|---|---|---|
| Wyvern | Wyvern Core | 2 Ender Pearls, Block of Redstone | 8M |
| Draconic | Awakened Core | 2 Eyes of Ender, Block of Redstone | 64M |
| Chaotic | Chaotic Core | 2 Medium Chaos Fragments, Block of Redstone | 256M |

## Other parts

- Art: the Vault kit art per tier, its vault body recoloured to the Weave steel with a red jewel (plain Python, no
  new tools).
- Lang: item names, tooltip (what, keeps, KeyHints use line), messages, JEI info (`weave_kit`), sound subtitle.
- Guide: a paragraph and the recipes on the Crystal Weave page; the kits in its `item_ids`.
- Quest: "Weave Upgrade Kit" after the Drake Weave Tap quest, invisible while the switch is off.
- Tab order: the `weave_kit` family after the Weave Tap.

## Tests

- `WeaveKitGameTests`: each kind (Relay, I/O, Tap) upgraded keeps its links, sides, threads, colours, filters, names,
  owner, lock; a Tap keeps its facing; the linked crystal still links to it and the network pass sees the new tier;
  nothing drops; the kit is used up. Wrong tier, too low, top tier (Chaotic and Creative) refused with the kit kept.
- `WeaveKitTest` (unit): the refusal rule.

## Picked for the owner

- One kit for all three Weave blocks (not a kit per block kind): fewer items, the same as the Vault kit.
- Kit per step (Wyvern, Draconic, Chaotic), like the Vault and Injector kits; no jumping two tiers.
- Recipe: the tier core plus the Weave step's two items and a Block of Redstone (table above).
- Creative Weave crystals are refused as top tier.
