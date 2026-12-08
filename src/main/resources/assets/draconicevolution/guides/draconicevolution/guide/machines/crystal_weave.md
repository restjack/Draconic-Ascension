---
navigation:
  title: "Crystal Weave"
  parent: machines/index.md
  icon: draconicascension:draconic_weave_io
  position: 21
item_ids:
  - draconicascension:drake_weave_relay
  - draconicascension:wyvern_weave_relay
  - draconicascension:draconic_weave_relay
  - draconicascension:chaotic_weave_relay
  - draconicascension:drake_weave_io
  - draconicascension:wyvern_weave_io
  - draconicascension:draconic_weave_io
  - draconicascension:chaotic_weave_io
  - draconicascension:weave_redstone_card
---

# Crystal Weave

**Not craftable yet on most servers.** This feature is still being tested, so its recipes are switched off by default. Server owners: `/da feature crystalWeave on` (ops), or set `crystalWeave = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

The **Crystal Weave** carries redstone between crystals on 16 colour channels, with beams instead of wires. A **Weave Relay** only carries channels on. A **Weave I/O** does that too, and holds **Weave Redstone Cards** that read a block's power onto a colour (**In**) or power a block from a colour (**Out**).

| Tier | Colours | Card slots (I/O) | Remote targets (I/O) | Links | Range |
|---|---|---|---|---|---|
| Drake | 4 | 2 | 2 (8 blocks) | 2 | 16 |
| Wyvern | 8 | 4 | 4 (12 blocks) | 4 | 32 |
| Draconic | 16 | 8 | 8 (16 blocks) | 8 | 64 |
| Chaotic | 16 | 12 | 16 (24 blocks) | 16 | 128 |

The colours come in a fixed order: red, blue, green, yellow (Drake), then purple, cyan, orange, white (Wyvern), then the other eight.

## Quick start

1. Right-click a face of a Weave I/O with a **Weave Redstone Card**: it goes in aimed at that side, as an In card on red.
2. **Link** crystals with Draconic's **Crystal Binder**: sneak-click one Weave crystal, then click another. Click again to unlink. A link reaches as far as the shorter range of the two ends; chains of Relays reach any distance, both ways.
3. Open the I/O and set the cards: one I/O with an In card on a lever, the other with an Out card on a lamp, both on the same colour.

## Cards

- **Target:** one of the I/O's six sides (the touching block), or a **remote target**: with the binder holding a saved I/O, click any block close by to add it (click again to remove it). Remote targets are read (In) only: an Out card works on the I/O's own six sides. Powering a block far away needs a small block placed at it, which comes in a later update.
- **In** puts the target's power on its colour. Several In cards on one colour: the strongest wins, like redstone dust. A colour's strength is worked out once from the In cards, so it never loops round the Weave.
- **Out** gives the colour's strength to its side (strong power, like a repeater). Options: **Invert** (15 minus it), **Threshold** (on, at 15, only from that strength up), **Toggle** (flips at each rising edge), **Pulse** (one pulse of N ticks on each change), **Delay** (0 to 40 ticks; a change inside the wait replaces it).
- **Clock guard:** an Out card that would change more than 10 times in a second is held until the next second (the screen and Jade say so).
- A card keeps its settings when you take it out (the take-out button) or break the I/O (the cards drop).

## The screen

The cards with their target, In / Out, colour and value; under them the picked card's options. On the right every colour's strength on the network. Type a **network name** at the top (every crystal on the network shows it), or click a colour on the right and type a name for that colour. The redstone button picks the colour a **comparator** on the I/O reads. The lock button keeps even the owner's team out.

## Good to know

- Nothing runs while nothing changes: a crystal works its network out again only when a neighbour, a remote target, a card or a link changes.
- No chunk loading: an end in an unloaded chunk reads 0 (and a chain through an unloaded Relay is cut there) until it loads again.
- The diamond glows and the I/O's jewels light while a colour with a card on it is on; beams take the colour that is on.
- The owner, their team or an op can change it; Jade shows strangers values, not names.
- With CC: Tweaked it is a read-only peripheral `weave_crystal`: `getChannels`, `getChannel`, `getNames`, `getNetworkName`, `getTier`.
- Server owners: the tier numbers and the clock guard are in `config/draconicascension-weave.toml`.

## Recipes

<Recipe id="draconicascension:crystal_weave/drake_weave_relay" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:crystal_weave/drake_weave_io" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:crystal_weave/weave_redstone_card" fallbackText="This recipe is switched off on this server." />

Each tier above Drake is fused from the one below: a Wyvern Core and two Ender Pearls, an Awakened Core and two Eyes of Ender, a Chaotic Core and two Medium Chaos Fragments.

<Recipe id="draconicascension:crystal_weave/wyvern_weave_relay" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:crystal_weave/wyvern_weave_io" fallbackText="This recipe is switched off on this server." />
