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
  - draconicascension:wyvern_weave_kit
  - draconicascension:draconic_weave_kit
  - draconicascension:chaotic_weave_kit
  - draconicascension:weave_design_card
  - draconicascension:weave_logic_card
  - draconicascension:weave_redstone_card
  - draconicascension:weave_item_card
  - draconicascension:weave_fluid_card
  - draconicascension:creative_weave_relay
  - draconicascension:creative_weave_io
---

# Crystal Weave

The **Crystal Weave** carries redstone between crystals on 16 colour channels, with beams instead of wires. A **Weave Relay** only carries channels on. A **Weave I/O** does that too, and each of its six **sides** reads the block it touches onto a colour (**In**) or powers it from a colour (**Out**). Each side can also move the touching block's **items** and **fluids** (liquid XP too). A **Weave Tap** is a small, one-sided I/O you place on a chest, tank or lever. A **thread** joins an I/O or Tap to one face of a block further away and works like one more side.

| Tier | Colours | Threads (reach) | Links | Range |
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

- Open the I/O and pick a tab: **Items**, **Fluids**, **Energy** or **Redstone** (each says how many sides use it). The 3D view and the list beside it show only that tab.
- Each side has a mode: **Off**, **In** (takes from the block into the network), **Out** (gives to the block from the network) or **Both**. In and Out each have their own colour, so a Both side can send on red and take on blue. A side whose block can't take the type is greyed out ("A chest has no fluids").
- The 3D view paints each face in its colour, with arrows in for In and out for Out (a Both face is split corner to corner). Drag to turn it, click a face to pick that side.
- Click a colour chip to change it: 16 colours, a white dot on the ones used on the network, the colours above your tier locked. **Same as linked** takes the colour a matching end elsewhere uses.
- Under the list, the picked side has a row for each direction it uses (In and Out), each with its own settings.
- **Redstone:** In reads the block's power onto its colour (**Normal** or **Inverted**). Out powers the block from its colour; its **power level** is **Same** (the colour's strength) or a fixed 15, 8 or 1. A side you set keeps its setting when the block changes.
- **In** puts the block's power on its colour. Several Ins on one colour: the strongest wins, like redstone dust. A colour's strength is worked out once from the Ins, so it never loops round the Weave.
- **Out** gives the colour's strength to that side (strong power, like a repeater). Options (the gear button): **Invert** (15 minus it), **Threshold** (on, at 15, only from that strength up), **Toggle** (flips at each rising edge), **Pulse** (one pulse of N ticks on each change), **Delay** (0 to 40 ticks; a change inside the wait replaces it).
- **Clock guard:** an Out side that would change more than 10 times in a second is held until the next second (the screen and Jade say so).
- **Items** and **Fluids:** each direction has a **Filter** (Allow, Deny or Off, up to 9 entries: the held item, an id, @mod or #tag), a **Speed** and **More** (priority, Nearest or Take turns, the face of the block, and Keep on an Out side: give only until the block holds that much). For each type and colour, every In end feeds the Out ends, each at its own speed and through its own filter. They connect to threads and other sides of the same colour.
- **Speed:** **Max**, **Half**, **Quarter** or **Slow** (a sixteenth). A move happens every 10 ticks (twice a second). At Max one end moves 8 / 16 / 32 / 64 items, or 1 / 4 / 16 / 64 B, per move by tier (Drake to Chaotic): a Chaotic I/O at Max moves 64 items/10 ticks, 128 items/s. A speed never goes above the tier. Fluids always move at least 1 B per move, so a cauldron works at every tier and speed.

## Threads

A **thread** carries a crystal's work straight into one face of a block that doesn't touch it. Sneak-click a Weave I/O or Tap with the **Crystal Binder**, then click the face of a block (up to the reach in the table). The thread picks what to do by itself:

- a furnace's top gets items **Out** (its input), its bottom items **In** (takes the smelted items), a side items Out with a fuel filter (coal and charcoal);
- another block with items: items In; a tank: fluids Out; a lever, button or sensor: redstone In.

It takes the colour a thread to the same kind of block and face already uses, so a row of furnaces shares one colour; else the colour of an opposite end on the network; else a free one. Click more faces to add more threads (the Binder keeps the crystal). Scroll on a threaded face while holding the Binder to step its mode (Off, In, Out); sneak-scroll steps its colour. Or look at the crystal: sneak-scroll picks one of its threads (its line glows), and scroll steps that thread's mode. Sneak-click a threaded face to copy its settings, then click another face to paste them.

A thread can't give redstone power: a lamp or door needs the crystal next to it. Threads move at most at **Half** speed (server owners can change that). In the screen the threads are the rows under the six sides, with the block's name, face and distance; set them like a side, or remove one with its **Cut** button. If the block is broken or replaced the thread turns red; click the face with the Binder again to fix it.

**Old cards:** Weave Wireless, Item and Fluid Cards are gone from crafting. An old card in a crystal becomes a thread when the world loads, with its block, face, colour and mode, and the card item drops at the crystal. Right-click an I/O while holding a card to turn it into a thread too (you keep the card).

## Weave Tap

A **Weave Tap** is a small crystal you place against one block, like Draconic's Energy I/O crystal. It works on that block alone: its redstone, items and fluids, set in its screen the same way as an I/O side. Its 3D view shows the block in the middle; click a face there to pick the face its items or fluids use. A Tap takes one Crystal Binder link (to a Relay or another crystal) and can have threads too; it never joins a network by itself. Drake Taps are crafted two at a time; higher tiers are fused from the one below, like the other crystals.

## Moving items and fluids

A move happens every 10 ticks (twice a second): each In end moves up to 8 / 16 / 32 / 64 items, or 1 / 4 / 16 / 64 B, by the tier of its I/O. It fills the ends with the highest **priority** first (-9 to 9). Ends of one priority each get an equal share first, and what is left goes to the nearest; with **round-robin** they take turns, one each move. An end never gives back to its own block, and ends that are full or unloaded are skipped. The panel under the 3D view shows a picked side's or thread's options: the **face** (opens the block in 3D: click the face to use), round-robin, priority, the Stock amount and the **filter** (Off, Allow or Deny; the + button adds the held item, its mod or a tag, or for fluids the fluid in a held bucket or tank; click an entry to remove it; Shift-click the filter button to clear it). XP is the `c:experience` fluid: a fluid side or thread moves it out of a Mob Grinder or Rift Magnet.

## Moving energy

The **Energy** tab moves DE's OP (or Forge Energy; 1 OP = 1 FE) on one crystal: an In side or thread takes it from a generator or an energy core, an Out side or thread of the same crystal gives it to machines on the same colour, by priority, shared, or taking turns, at its speed. Per move (every 10 ticks) at Max: 20,000 / 160,000 / 1,280,000 / 10,240,000 OP by tier (Drake to Chaotic). Energy has no filter and no Keep.

Weave energy is **local**: it only reaches the blocks this I/O or Tap touches and its threads (8 / 12 / 16 / 24 blocks by tier). It never crosses a link, so a Relay doesn't carry it. For power across a base, link Draconic's energy crystals; across the world and into other dimensions, use a Rift channel. An energy end whose partner is on another crystal keeps its setting but waits: its rate shows **Local only**, and Jade says so too.

## Designs

A **design** is a crystal's whole setup: every side's modes, colours, filters, speeds, priority and Keep amounts, its redstone options, its threads and the colour names. Sneak-click a Weave I/O or Tap with the **Crystal Binder** to copy its design (it also saves the crystal for linking, as before); the Binder's tooltip names it. Then open another I/O or Tap, **Settings**, **Paste**. **Keep colours** (beside Paste) keeps the colours already picked on the new crystal; off, it takes the design's.

- An I/O's design turns with you: face the way you faced when you copied it and its sides land where they were; face the other way and they turn with you (up and down stay). A Tap's design goes front to front onto another Tap, and its threads turn with it.
- Threads are made only where the same block sits at the same spot from the new crystal, within its reach and thread count; the others are left out (the message says how many). The crystal's own threads stay.
- Colour names fill only colours the new network has not named. The network name never changes.
- Sneak + right-click the air with the Binder clears it (the design too, but not its saved designs).

### Design cards

A **Weave Design Card** holds one design, to hand to a team mate or keep in a chest. Sneak + right-click a Weave I/O or Tap with a card to copy its design onto it (from a stack of blank cards, one card is written). With a card in your hand, **Copy** in Settings writes the card and **Paste** reads it before the Binder. To make copies, craft a written card with up to 8 blank cards: the written card stays. Sneak + right-click the air with a written card to wipe it.

### Saved designs

The Crystal Binder keeps up to **8 named designs**. In Settings, **Designs** (beside the saved count) opens the list: type a name (up to 24 letters) and **Save** to keep this crystal's design (the same name replaces it); pick a design to **Paste**, **Rename** or **Delete** it. **To card** writes the picked design on a design card you carry, **From card** saves a written card's design on the list.

## The screen

At the top the **network name** (every crystal on the network shows it) and the **Links** button (its tooltip lists the linked crystals and how far they are). Then the tabs, the 3D view, the six sides and the picked side's rows. The status box always says what the I/O does ("Working: Red items in · Cyan fluid out") or why it waits.

On the right edge: **Control** (an I/O or Tap; see below), **Alerts** lists what can't work (click it to go there), **Network** shows every colour in use (what sends it and what takes it, on every crystal) and the threads in the view's place (click a thread to edit it, click a colour to name it), **Settings** has the **comparator colour**, the owner lock and the **Design** buttons, and **Info** explains it all.

## Control

A Weave I/O or Tap has a **Control** tab in the side column, as on DA's machines: **Always on**, **With signal**, **Without signal** or **Always off**, read from a redstone signal at the crystal itself. While it is off, no items, fluids or energy go in or out of that crystal (its sides and threads); its redstone colours keep working. A Relay has no Control. The status box and Jade say when the Control stops it, and a design carries its Control.

## Protected threads

A thread can only be made to a block you may use: not inside another team's claim or an active Ward Crystal of someone who is not you, your team or an ally (the Binder says "You can't use ... here"). A thread already made is checked again every few seconds (and within a second when a Ward Crystal turns on or off), as the crystal's owner. While its block is protected the thread stops: nothing goes in or out, a redstone In reads 0, it shows red with **Protected**, and Alerts lists it. It works again by itself once the claim or ward is gone. Server owners: `threadCheckSeconds` in the `[weave]` section of the server config.

## Blocks with a built-in crystal

A **Ward Crystal** and a **Crystal Quarry**'s crystal can join the Weave without an I/O (off on most servers: a server owner turns it on with `weaveBuiltIn = true` in the `[features]` section of `config/draconicascension-common.toml`). Sneak-click a **Weave Relay** with the Crystal Binder, then click the block: it takes one of the Relay's links, and the range is the lower of the two tiers'. In the Relay's screen the block shows under its links with its own ports: turn a port on and pick its colour there. A Ward Crystal gives redstone while it turns mobs away (**Threat**) and while its power is short (**Low power**), and takes food into its store (**Food**). A quarry's crystal gives its held drops (**Mined items**) and redstone while it mines (**Running**), and a signal on **Pause** pauses it. A port only reaches the block itself, never the blocks round it. Click the block again with the Binder to unlink it.

## Logic cards

A **Weave Logic Card** is a logic gate on the Weave's redstone colours (off on most servers: a server owner turns it on with `weaveLogic = true` in the `[features]` section of `config/draconicascension-common.toml`). Right-click a **Weave I/O** with the card to put it in one of its logic slots (Drake 2, Wyvern 4, Draconic 6, Chaotic 8; a Tap and a Relay have none), then open the I/O's **Logic** view in the side column to set it: click a part to step it, right-click to step back. A card reads input colours and gives 15 on its output colour while it is on, like an In side, so any Out side or card on the network can use it. **AND**, **OR**, **XOR** and **NOT** work as their names say. A **Timer** is on for the first half of each period (2 to 1200 ticks), while its Enable colour is on if it has one. A **Counter** counts each time its input turns on and is on from its target, until its Reset colour is on. A **Compare** is on while its input's strength is above, at or below a number or another colour. A **Latch** turns on with Set and stays on until Reset. A card never touches a block itself: the I/O's own sides and threads do that. Taken out, a card keeps its settings.

Cards run once each time the network works out its colours, in a fixed order, and a loop settles on the next tick; a card that would switch more than the clock guard allows waits until the next second. Server owners: `logicCardsPerPass` in the `[weave]` section caps the cards run per network.

## Good to know

- Redstone runs only on a change: a crystal works its network out again only when a neighbour, a thread's block or a link changes. Item and fluid In ends work every half second.
- No chunk loading: an end in an unloaded chunk reads 0 (and a chain through an unloaded Relay is cut there) until it loads again.
- The diamond glows and the I/O's jewels light while a colour it uses is on.
- Hold a **Crystal Binder** to see the links. Each shows as a glass tube with two stripes winding round it; the stripes take the colour of each channel that crosses the link in turn, every channel however many (items, fluids and redstone; energy never crosses a link). The stripes turn from the In end to the Out end. Threads show as lines from the crystal to their face, one strand per channel in its colour: items are dashed, fluids wavy, energy a zigzag with fast sparks, redstone a dotted glow, running from the In end to the Out end. Jade on a crystal lists its links, channels and threads; Jade on a block lists the threads into it. "Moving dashes" in the client config stops the movement.
- Status glow: the crystal keeps its colour; a glow in its core is steady while any colour is on and gone when all are off. It uses no power, so it never pulses amber.
- The owner, their team or an op can change it; Jade shows strangers values, not names.
- With CC: Tweaked it is a peripheral `weave_crystal`: `getChannels`, `getChannel`, `getNames`, `getNetworkName`, `getTier`, and on an I/O or Tap `getRedstoneMode` and `setRedstoneMode` (its Control). A computer can only change a crystal a player owns.
- Server owners: the tier numbers (energy per move too) and the clock guard are in the `[weave]` section of `config/draconicascension-server.toml` (an old `draconicascension-weave.toml` moves in by itself).

## Upgrading in place

A **Weave Upgrade Kit** (Wyvern, Draconic or Chaotic) raises a placed Weave Relay, I/O or Tap one tier without breaking it: right-click the crystal with the kit of the next tier. Its links, sides, threads, colours, filters, names and owner all stay, and nothing drops. A higher tier only allows more (links, range, colours, threads, reach), so nothing is lost. A kit only takes the tier just below it.

## Creative Weave Relay and I/O

Creative tab only; no recipe makes it. Both work like Chaotic crystals with the most the server allows: at least 32 links reaching 256 blocks, and on the I/O all 16 colours and 32 threads reaching 64 blocks. A Weave Upgrade Kit doesn't take them.

## Recipes

<Recipe id="draconicascension:crystal_weave/drake_weave_relay" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:crystal_weave/drake_weave_io" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:crystal_weave/drake_weave_tap" fallbackText="This recipe is switched off on this server." />

Each tier above Drake is fused from the one below: a Wyvern Energy Relay Crystal, a Draconium Core and two Ender Pearls; a Draconic Core and two Eyes of Ender; a Chaotic Core and two Large Chaos Fragments.

<Recipe id="draconicascension:crystal_weave/wyvern_weave_relay" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:crystal_weave/wyvern_weave_io" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:crystal_weave/wyvern_weave_tap" fallbackText="This recipe is switched off on this server." />

<Recipe id="draconicascension:crystal_weave/wyvern_weave_kit" fallbackText="This recipe is switched off on this server." />

A Weave Upgrade Kit is fused from the tier's core (a Wyvern Core for the Wyvern kit), two items of that tier's Weave step (Ender Pearls, Eyes of Ender, Large Chaos Fragments) and a Block of Redstone.

<Recipe id="draconicascension:crystal_weave/weave_design_card" fallbackText="This recipe is switched off on this server." />

<Recipe id="draconicascension:crystal_weave/weave_logic_card" fallbackText="This recipe is switched off on this server." />
