<!--
Notes for the next release, gathered as changes are merged. At release time copy into docs/releases/<version>.md
following TEMPLATE.md, and delete this file.
-->
## Changes

- Players need Brandon's Core `3.2.1+26.1.2-port.7` and CodeChicken Lib `4.7.0+26.1.2-port.3`
  ([release](https://github.com/restjack/CodeChickenLib/releases/tag/v4.7.0%2B26.1.2-port.3)), not only the server.
  The batched crystal draws (#260) need Brandon's Core `port.7`; with an older Brandon's Core DA falls back to one
  draw per crystal.
- **Network Map** (#10): the Portal Tablet's new Map button opens a map of your and your team's Crystal Network
  Monitors, in every dimension: the picked network from above (crystals, links by power, the chunks its crystals and
  Ward Crystals cover), click a crystal for its charge and flow, Locate it, and a Warnings list (the Monitor's alerts,
  broken links, links longer than their range). It shows the Monitors' last readings and never reads a network itself.
- JEI no longer finds blocks and items by their old names (Crystal Catalyst, Rift Terminal, Rift Tablet, Dislocator
  Pedestal and Tablet, Rift Meter, Core Monitor and the others renamed in 1.10.0); search by the new names (#170).
- The Monitor on a Draconic Reactor: flow numbers that run off the scale (a full field, a meltdown) read 0 instead of
  "-9.22E OP/t"; the Jade line says "fuel used" (#15).
- Ward Crystal screen (#111): the map no longer hangs on "Reading the map..." when the screen is opened again quickly;
  grey and coloured text is readable on the light theme (stats boxes, map hints, Power and Players pages, mob
  search); Locate moved to the side column (Map page only); the Power total is no longer bold.
- Info pop-ups on every DA screen: dark text on the light theme (the lines were tooltip grey).
- Alerts start off on new blocks: a new Ward Crystal's low-power warning and a new Monitor's alert ways are off until
  you turn them on. Blocks already placed keep their settings (#111).
- Sides window (#182): the block is drawn in 3D with the real blocks around it (a chest, a pipe, a furnace),
  as they stand in the world. Click a face to change that side, right-click goes back, drag to turn, the wheel zooms;
  pointing at a row in the list turns to that side. A red "!" marks a side set to In, Out or Both where the
  neighbour takes nothing. Buttons in the corner hide the neighbours, hide the arrows, or reset the view. Used by
  the Solar Crystal, Rift Crystal, Compact Generator, Rift Magnet, Mob Grinder and the Vault's Automation card (the
  Compact Core's small picker gets the "!" only). Client config `[screens] sides3d = false` brings back the flat
  drawing.
  After a Sides window, the block itself shows its sides' colours in the world for 5 seconds.
- Crystal Weave part 2 (#69): **Weave Item Card** and **Weave Fluid Card** move items and fluids (liquid XP too)
  between blocks over Weave links. Right-click a block on the face to use, put the card in a Weave I/O, then set In,
  Out or Stock with a colour, priority, round-robin and a filter. The card's face can be changed on the block in 3D
  (#182). Behind the `crystalWeave` switch like the rest of the Weave.
- Crystal Weave I/O screen (#187): tabs for Items, Fluids and Redstone; each side is Off, In, Out or Both with its own
  In and Out colour, painted on the 3D view. Each direction has its own Filter, Speed (Max, Half, Quarter, Slow) and
  More (priority, order, face, Keep); a redstone Out has a power level. The status line always says what the I/O does.
  Old I/Os keep every setting.
- Crystal Weave link strands (#188): hold a Crystal Binder and each link shows as a glass tube with two stripes
  winding round it, taking the colour of each channel crossing it in turn (every channel), turning from In to Out.
  Threads show one strand per channel in its colour (items dashed, fluids wavy, redstone dotted), moving from In to
  Out. Jade lists a crystal's links with their channels. Client option "Moving dashes" stops the movement.
- Crystal Weave energy strands (#321): with a Crystal Binder in hand, an energy thread is a zigzag in its colour with
  bright sparks running fast from In to Out (it looked like redstone).
- Crystal Weave energy is local (#228): the Energy tab moves power only between one I/O's or Tap's own sides and
  threads (8 / 12 / 16 / 24 blocks by tier). Weave links and Relays no longer carry energy, and links show and list
  only items, fluids and redstone. For power across a base use Draconic's crystal links; across the world and
  dimensions, a Rift channel. Settings are kept: an energy end whose partner is over a link waits and says
  "Local only" in the screen and Jade.
- **Rift Tanks** (#11), Drake to Chaotic: tanks with the same three colours share one store of fluids, like the
  Vault does for items (Draconic and Chaotic across dimensions). Sides set in the 3D view (Off, In, Out, Both, a rate
  and one fluid per side), every fluid shown behind the glass, one energy pool per channel, Push / Pull, Void, Remote
  Range and Fluid Filter cards, and a Bucket Card. On by default (`riftTank`).
