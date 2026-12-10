---
navigation:
  title: "Rift Crystal"
  parent: energy_network/index.md
  icon: draconicascension:wyvern_rift_crystal
  position: 10
item_ids:
  - draconicascension:drake_rift_crystal
  - draconicascension:wyvern_rift_crystal
  - draconicascension:draconic_rift_crystal
  - draconicascension:chaotic_rift_crystal
  - draconicascension:creative_rift_crystal
  - draconicascension:rift_dimensional_upgrade
---

# Rift Crystal

A **Rift Crystal** moves power wirelessly over a **channel** (who may join and how power is shared: [Rift Channels](rift_channels.md)); every member is listed on the [Network page](rift_network.md). Tiers: **Drake** (cheap, short reach), **Wyvern** (2,000 blocks), **Draconic** (whole dimension), **Chaotic** (anywhere, any dimension) and **Creative**.

Right-click it. On **Link** pick or make a channel and choose **Input** (sends into the channel), **Output** (takes from it) or **Send + Receive**. Only the crystal's owner, their team or an op can move it to another channel.

Feed it from a Draconic crystal network (link it with the **Crystal Binder**; it takes as many links as a relay crystal of its tier: 8 / 16 / 32 / 64) or set its sides with the **Sides** button: **In** from generators, **Out** into machines.

On the **Flow** page, **Priority** (-99 to 99) sets which outputs are filled first: **higher numbers first**. It only counts when the channel has **Priority** balancing (Overflow outputs always go by it); the label greys out when it has no effect.

Every transfer pays a **fee**: about 2% next door, more with distance, about 8% across dimensions. Higher tiers pay less: Wyvern x0.75, Draconic x0.5, Chaotic x0.25 (a transfer pays the average of both crystals). A **Rift Dimensional Upgrade** lets a lower tier cross dimensions for a higher fee.

Settings stay with the crystal when it is broken or upgraded by Fusion; placed again, it rejoins its channel.

A Draconic **Energy Core** (or a pylon) next to the crystal works like any other block on its sides: an **In** side draws from it, an **Out** side fills it. To limit how much moves, use the rate limit, the priority or redstone control.

The buttons on the right edge of its screen:

- **Sides** and **Redstone** (Always on, With signal, Without signal, Always off).
- **Surge**: more rate for a while, at an extra fee, then a cooldown.
- **Settings**: copy / paste / reset, the light or dark theme, the sky beam, keeping its chunk loaded for OP (only if the crystal holds one second of the cost, 100,000 OP by default, so not a Drake; free where a Ward Crystal already loads the chunk) and what a comparator reads (buffer fill or flow).
- **Info**: what it does, this crystal's numbers (tier, rate cap, reach, whether it crosses dimensions, fee, tier fee rate, buffer, owner) and the **Guide** button that opens this page.

**Status glow**: the crystal keeps its tier colour; a glow in its core shows its state: steady while it runs, an amber pulse when it is short of power (no power, buffer empty, no input), none when it is offline. A crystal in Void mode always glows.

Unloaded members are offline; their power stays in them.

To charge items from a channel, use a **Rift Charger**. For a warning when a channel runs low or a member goes offline, use a [Monitor](../energy_core/core_monitor.md) set to the channel. Crystals from older versions that had items in their item slots drop them on the crystal.

<Recipe id="draconicascension:rift/drake_rift_crystal" fallbackText="This recipe is switched off on this server." />

## Creative Rift Crystal

The **Creative Rift Crystal** is for testing. It has no recipe, no fee and the Chaotic reach. Its **Creative** page has a **Source / Void** switch:

- **Source**: endless power. As an input it fills its channel; its **Out** sides feed the blocks next to it.
- **Void**: an energy trash can. It destroys every OP it receives: as an output on its channel, from cables or blocks on its **In** sides (all of them when none was set), and from Draconic crystals linked to it. It also works without a channel.

In Void mode, set the **intake limit**: a preset from 1k to 1G OP/t, Unlimited, or click the box and type a value like 2.5M or 10k. The page shows the intake now, the 10 second average, the peak and the total destroyed; both can be reset. A comparator reads the intake.

The Creative Rift Void Crystal of older versions is now this crystal in Void mode: placed ones and items load that way with their settings.
