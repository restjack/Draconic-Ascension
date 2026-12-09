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
  - draconicascension:drake_weave_tap
  - draconicascension:wyvern_weave_tap
  - draconicascension:draconic_weave_tap
  - draconicascension:chaotic_weave_tap
  - draconicascension:weave_redstone_card
  - draconicascension:weave_item_card
  - draconicascension:weave_fluid_card
---

# Crystal Weave

**Not craftable yet on most servers.** This feature is still being tested, so its recipes are switched off by default. Server owners: `/da feature crystalWeave on` (ops), or set `crystalWeave = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

The **Crystal Weave** carries redstone between crystals on 16 colour channels, with beams instead of wires. A **Weave Relay** only carries channels on. A **Weave I/O** does that too, and each of its six **sides** reads the block it touches onto a colour (**In**) or powers it from a colour (**Out**). Each side can also move the touching block's **items** and **fluids** (liquid XP too). A **Weave Tap** is a small, one-sided I/O you place on a chest, tank or lever. A **Weave Wireless Card** reads a block that doesn't touch the I/O. **Weave Item Cards** and **Weave Fluid Cards** move items and fluids between blocks further away over the same links.

| Tier | Colours | Wireless cards (I/O) | Links | Range |
|---|---|---|---|---|
| Drake | 4 | 2 (8 blocks) | 2 | 16 |
| Wyvern | 8 | 4 (12 blocks) | 4 | 32 |
| Draconic | 16 | 8 (16 blocks) | 8 | 64 |
| Chaotic | 16 | 16 (24 blocks) | 16 | 128 |

The colours come in a fixed order: red, blue, green, yellow (Drake), then purple, cyan, orange, white (Wyvern), then the other eight.

## Quick start

1. Put a **lever** next to one Weave I/O and a **lamp** next to another. The sides set themselves: next to a lever, button, dust or sensor a side is **In**, next to a lamp, door, piston or dispenser it is **Out**, both on red.
2. **Link** the two with Draconic's **Crystal Binder**: sneak-click one, then click the other. Click again to unlink. A link reaches as far as the shorter range of the two ends; chains of Relays reach any distance, both ways.
3. Flip the lever: the lamp lights. A coloured plate on the slab shows each side that is In or Out.

## Sides

- Open the I/O: the 3D view shows the crystal and the blocks around it. Click a side (in the view or the list beside it) to show its settings below, on three tabs: **Redstone**, **Items** and **Fluids**. A face's colour shows what the side does: grey Off, blue In, orange Out, green both.
- **Redstone:** **Off / In / Out**, the colour and the value. A side you set keeps its setting when the block changes; the auto button makes it follow the block again.
- **In** puts the block's power on its colour. Several Ins on one colour: the strongest wins, like redstone dust. A colour's strength is worked out once from the Ins, so it never loops round the Weave.
- **Out** gives the colour's strength to that side (strong power, like a repeater). Options (the gear button): **Invert** (15 minus it), **Threshold** (on, at 15, only from that strength up), **Toggle** (flips at each rising edge), **Pulse** (one pulse of N ticks on each change), **Delay** (0 to 40 ticks; a change inside the wait replaces it).
- **Clock guard:** an Out side that would change more than 10 times in a second is held until the next second (the screen and Jade say so).
- **Items** and **Fluids:** **Off / In / Out / Stock**, the colour, priority, round-robin, the Stock amount, the face of the block to use, and the filter. They work like an item or fluid card on the touching block (see below), and connect to cards and other sides of the same colour.

## Wireless cards

Right-click any block with a **Weave Wireless Card** to have it read that block, right-click the air to pick its colour (sneak: back), then right-click a Weave I/O close enough to put it in. Wireless cards are In only: powering a block far away needs a small block placed at it, which comes in a later update. The take-out button gives the card back with its block and colour; breaking the I/O drops it.

## Weave Tap

A **Weave Tap** is a small crystal you place against one block, like Draconic's Energy I/O crystal. It works on that block alone: its redstone, items and fluids, set in its screen the same way as an I/O side. Its 3D view shows the block in the middle; click a face there to pick the face its items or fluids use. A Tap takes one Crystal Binder link (to a Relay or another crystal) and no wireless cards; it never joins a network by itself. Drake Taps are crafted two at a time; higher tiers are fused from the one below, like the other crystals.

## Item and fluid cards

1. Right-click a block (a chest, a tank, a Mob Grinder) with a **Weave Item Card** or **Weave Fluid Card** on the face it should use; right-click the air to pick its colour (sneak: back).
2. Right-click a Weave I/O close enough to put it in (the same reach and card count as wireless cards). A block next to the I/O works too.
3. In the I/O's screen set the card to **In** (takes from the block), **Out** (gives to it) or **Stock** (gives until the block holds a set amount of what its filter lets in). In and Out cards of one type and colour anywhere on the Weave connect.

Every half second each In card moves up to 8 / 16 / 32 / 64 items, or 1,000 / 4,000 / 16,000 / 64,000 mB, by the tier of its I/O. It fills the ends with the highest **priority** first (-9 to 9), the nearest first among equals; with **round-robin** it shares between them. A card never gives back to its own block, and ends that are full or unloaded are skipped. The panel under the 3D view shows a picked card's or side's options: the **face** (opens the block in 3D: click the face to use), round-robin, priority, the Stock amount and the **filter** (Off, Allow or Deny; the + button adds the held item, its mod or a tag, or for fluids the fluid in a held bucket or tank; click an entry to remove it; Shift-click the filter button to clear it). XP is the `c:experience` fluid: a fluid card moves it out of a Mob Grinder or Rift Magnet.

## The screen

Top left the 3D view and the six sides; under them the picked side's tabs and options. The **Cards** button on the right edge shows the wireless cards in the view's place: click one to edit it. On the right every colour's strength on the network: hover a colour to see what sends it and what takes it, on every crystal of the network. Type a **network name** at the top (every crystal on the network shows it), or click a colour and type a name for that colour. The redstone button picks the colour a **comparator** on the I/O reads; the lock button keeps even the owner's team out; the links button lists the linked crystals and how far they are.

## Good to know

- Redstone runs only on a change: a crystal works its network out again only when a neighbour, a wireless card's block, a card or a link changes. Item and fluid In cards work every half second.
- No chunk loading: an end in an unloaded chunk reads 0 (and a chain through an unloaded Relay is cut there) until it loads again.
- The diamond glows and the I/O's jewels light while a colour it uses is on; beams take the colour that is on.
- Status glow: the crystal keeps its colour; a glow in its core is steady while any colour is on and gone when all are off. It uses no power, so it never pulses amber.
- The owner, their team or an op can change it; Jade shows strangers values, not names.
- With CC: Tweaked it is a read-only peripheral `weave_crystal`: `getChannels`, `getChannel`, `getNames`, `getNetworkName`, `getTier`.
- Server owners: the tier numbers and the clock guard are in the `[weave]` section of `config/draconicascension-server.toml` (an old `draconicascension-weave.toml` moves in by itself).

## Recipes

<Recipe id="draconicascension:crystal_weave/drake_weave_relay" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:crystal_weave/drake_weave_io" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:crystal_weave/drake_weave_tap" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:crystal_weave/weave_redstone_card" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:crystal_weave/weave_item_card" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:crystal_weave/weave_fluid_card" fallbackText="This recipe is switched off on this server." />

Each tier above Drake is fused from the one below: a Wyvern Core and two Ender Pearls, an Awakened Core and two Eyes of Ender, a Chaotic Core and two Small Chaos Fragments.

<Recipe id="draconicascension:crystal_weave/wyvern_weave_relay" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:crystal_weave/wyvern_weave_io" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:crystal_weave/wyvern_weave_tap" fallbackText="This recipe is switched off on this server." />
