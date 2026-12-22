---
navigation:
  title: "Crystal Companion"
  parent: equipment/index.md
  icon: draconicascension:crystal_companion
  position: 13
item_ids:
  - draconicascension:crystal_companion
---

# Crystal Companion

**Not craftable yet on most servers.** This feature is still being built, so its recipe is switched off by default. Server owners: `/da feature crystalCompanion on` (ops), or set `crystalCompanion = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`. Companions already out stay.

A **Crystal Companion** is a crystal creature that follows you like a tamed wolf: a dark stone body with purple crystal shards, cyan eyes and a glowing heart on its chest. This first version follows, sits and swims; fighting, farming and tiers come later.

<Recipe id="draconicascension:crystal_companion/crystal_companion" fallbackText="The Crystal Companion recipe is switched off on this server." />

## Using it

1. Right-click a block with the **Crystal Companion** item to let it out. It is yours: only you can give it orders or pick it up.
2. It follows you, and when you are far away it jumps to you, like a wolf. It swims, never drowns, and shakes the water off afterwards.
3. Right-click it with an empty hand to make it **sit** or **stand**.
4. Sneak and right-click it with an empty hand to **pick it up**: it goes back into your inventory as its item and keeps its name and health. The item's tooltip shows its name, health and owner.
5. A name tag names it.

Its tail shows how it feels: up when it is well and following you, down when it is hurt or sitting.

If it dies, it drops its item again, so it is never lost.

The server sets how many one player may have out at once: 3 by default (`maxPerPlayer` in the `[crystalCompanion]` section of `config/draconicascension-server.toml`).
