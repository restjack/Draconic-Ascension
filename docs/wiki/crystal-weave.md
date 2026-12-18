# Crystal Weave (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `crystalWeave` (on by
default); the full in-game page is `assets/draconicevolution/guides/draconicevolution/guide/machines/crystal_weave.md`.
Numbers are the defaults in `[weave]` of `config/draconicascension-server.toml`.

## What it is

A network of crystals joined by beams instead of wires. It carries **redstone** on 16 colour channels, and moves
**items**, **fluids** (liquid XP too) and **energy** between the blocks its crystals touch.

- **Weave Relay:** only carries the colours on to the crystals it is linked to.
- **Weave I/O:** a Relay with six working sides. Each side works on the block it touches.
- **Weave Tap:** a small, one-sided I/O placed against one block (a chest, a tank, a lever). One link only.
- **Weave Thread:** joins an I/O or Tap to one face of a block further away; it works like one more side.

| Tier | Colours | Threads (reach) | Links | Link range |
|---|---|---|---|---|
| Drake | 4 | 2 (8 blocks) | 2 | 16 |
| Wyvern | 8 | 4 (12 blocks) | 4 | 32 |
| Draconic | 16 | 8 (16 blocks) | 8 | 64 |
| Chaotic | 16 | 16 (24 blocks) | 16 | 128 |

Colours unlock in a fixed order: red, blue, green, yellow (Drake), purple, cyan, orange, white (Wyvern), then the other
eight. A Tap has the same numbers but one link. Creative Weave Relays and I/Os have 32 links, 256 blocks of range and 32
threads reaching 64 blocks.

## Linking

- Use Draconic's **Crystal Binder**: sneak-click one crystal, then click the other. Click again to unlink.
- A link reaches as far as the shorter range of its two ends. Chains of Relays reach any distance, both ways.
- **Threads:** sneak-click an I/O or Tap with the Binder, then click the face of a block within reach. The thread picks
  its job (a furnace's top gets items Out, its bottom items In, a side fuel; a tank fluids Out; a lever redstone In) and
  a colour. Scroll on a threaded face with the Binder to step its mode; sneak-scroll steps its colour.
- A thread can't give redstone power, and moves at most at **Half** speed. A thread into another team's claim or a Ward
  Crystal's area stops until it is free again. A broken or replaced block turns the thread red.
- Old Weave Wireless, Item and Fluid Cards are no longer crafted; one in a crystal becomes a thread when the world loads.

## Sides and colours

Open an I/O or Tap and pick a tab: **Items**, **Fluids**, **Energy** or **Redstone**. Each side (and thread) has a mode
per tab: **Off**, **In** (from the block into the network), **Out** (from the network to the block) or **Both**. In and
Out each have their own colour. A 3D view paints each face; drag to turn it, click a face to pick it. Next to a lever,
button or sensor a side starts as redstone In; next to a lamp, door or piston as redstone Out (until you set it).

## What moves

- **Redstone:** In puts the block's power on its colour (the strongest In wins). Out gives the colour's strength as strong
  power, at **Same** or a fixed 15, 8 or 1. Out options: Invert, Threshold, Toggle, Pulse (up to 40 ticks), Delay (0 to
  40 ticks). **Clock guard:** an Out that would change more than 10 times in a second is held until the next second.
  Redstone works on a change only and never loops.
- **Items and fluids:** a move every 10 ticks. Each In end feeds the Out ends of its colour, highest **priority** first
  (-9 to 9), shared within a priority, or **round-robin** (take turns). Each direction has a filter (Allow or Deny, up to
  9 entries: item, id, @mod or #tag), a speed (**Max**, **Half**, **Quarter**, **Slow** = a sixteenth) and **Keep** on
  an Out end (give only until the block holds that much).
- **Energy:** OP (1 OP = 1 FE), no filter and no Keep. Weave energy is **local**: it only moves between the sides and
  threads of one crystal and never crosses a link.

| Tier | Items per move | Fluid per move | Energy per move |
|---|---|---|---|
| Drake | 8 | 1 B | 20,000 |
| Wyvern | 16 | 4 B | 160,000 |
| Draconic | 32 | 16 B | 1,280,000 |
| Chaotic | 64 | 64 B | 10,240,000 |

Rates are per end at Max, every 10 ticks (twice a second). Fluids always move at least 1 B a move. A Creative I/O moves
16 times the Chaotic energy.

## Control tab

The Weave I/O and Weave Tap have the shared **Control** side tab: **Always on** (the default), **With signal**,
**Without signal** or **Always off**, read from a redstone signal at the crystal. While it stops the crystal, no items,
fluids or energy move at its sides and threads; its redstone colours keep working. The status line says "Off" or
"Waiting for redstone". A Relay has no Control.

## Designs and upgrades

- **Designs:** sneak-click an I/O or Tap with the Crystal Binder to copy its whole setup, then **Paste** in another
  crystal's Settings. The Binder keeps up to 8 named designs. A **Weave Design Card** holds one design to share.
- **Weave Upgrade Kit** (Wyvern, Draconic, Chaotic): right-click a placed Relay, I/O or Tap of the tier just below to
  raise it one tier. Links, sides, threads, colours and settings all stay.

## Recipes

| Item | Recipe |
|---|---|
| Drake Weave Relay | shaped: a Diamond, 2 Redstone, an Iron Ingot, 3 Draconium Ingots |
| Drake Weave I/O | shapeless: a Drake Weave Relay, a Comparator, a Repeater, a Draconium Ingot |
| Drake Weave Tap (x2) | shapeless: a Draconium Ingot, a Hopper, an Ender Pearl, a Redstone |
| Wyvern (fusion) | the Drake crystal + a Wyvern Energy Relay Crystal, a Draconium Core and 2 Ender Pearls (4M OP) |
| Draconic (fusion) | the Wyvern crystal + an Awakened Core and 2 Eyes of Ender |
| Chaotic (fusion) | the Draconic crystal + a Chaotic Core and 2 Large Chaos Fragments |
| Weave Upgrade Kit (fusion) | the tier's core (a Wyvern Core for Wyvern), 2 Ender Pearls / Eyes of Ender / Large Chaos Fragments and a Block of Redstone |
| Weave Design Card (x4) | shapeless: a Draconium Ingot, 2 Paper, a Redstone |

A written Design Card crafted with up to 8 blank cards copies onto them (the written card stays).

## Server owners

On by default. Turn it off with `/da feature crystalWeave off` (ops), or set `crystalWeave = false` in the `[features]`
section of `config/draconicascension-common.toml`, then run `/reload`. Per tier in `[weave]`: `colours`,
`wirelessCards` (threads), `links`, `range`, `remoteRange` (thread reach) and `energyPerMove`. Also `clockLimit` (10;
0 = off), `threadSpeed` (1 = Half) and `threadCheckSeconds` (5, the claim and Ward check). An old
`draconicascension-weave.toml` moves in by itself. Limits are checked when a link, thread or colour is made.

## ComputerCraft

With CC: Tweaked a crystal is a `weave_crystal` peripheral: `getChannels`, `getChannel`, `getNames`, `getNetworkName`,
`getTier`, `getRedstoneMode` and `setRedstoneMode` (`always_on`, `with_signal`, `without_signal`, `always_off`; an I/O
or Tap only).
