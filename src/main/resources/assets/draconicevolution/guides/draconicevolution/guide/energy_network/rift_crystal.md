---
navigation:
  title: "Rift Crystal"
  parent: energy_network/index.md
  icon: draconicascension:wyvern_rift_crystal
  position: 10
item_ids:
  - draconicascension:wyvern_rift_crystal
---

# Rift Crystal

A **Rift Crystal** moves power wirelessly over a **channel**. Tiers: **Drake** (cheap, short reach), **Wyvern** (2,000 blocks), **Draconic** (whole dimension), **Chaotic** (anywhere, any dimension) and **Creative**.

Right-click it. On **Link** pick or make a channel and choose **Input** (sends into the channel), **Output** (takes from it) or **Send + Receive**. Only the crystal's owner, their team or an op can move it to another channel.

Feed it from a Draconic crystal network (link it with the **Crystal Binder**; it takes as many links as a relay crystal of its tier: 8 / 16 / 32 / 64) or set its **Sides** to pull from generators and push into machines.

On **Sides**, **Priority** (-99 to 99) sets which outputs are filled first: **higher numbers first**. It only counts when the channel has **Priority** balancing (Overflow outputs always go by it); the label greys out when it has no effect.

Every transfer pays a **fee**: about 2% next door, more with distance, about 8% across dimensions. Higher tiers pay less: Wyvern x0.75, Draconic x0.5, Chaotic x0.25 (a transfer pays the average of both crystals). A **Rift Dimensional Upgrade** lets a lower tier cross dimensions for a higher fee.

Settings stay with the crystal when it is broken or upgraded by Fusion; placed again, it rejoins its channel.

**Extras**: copy / paste / reset, **Surge** (more rate for a while, extra fee), keep its chunk loaded for OP (only if the crystal holds one second of the cost, 100,000 OP by default, so not a Drake), the sky beam, and an **Energy Core** next door with **Reserve** and **Emergency** limits.

<Recipe id="draconicascension:rift/drake_rift_crystal" fallbackText="This recipe is switched off on this server." />
