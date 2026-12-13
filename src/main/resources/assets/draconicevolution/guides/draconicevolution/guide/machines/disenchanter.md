---
navigation:
  title: "Disenchanter Tiers"
  parent: machines/index.md
  icon: draconicascension:draconic_disenchanter
  position: 25
item_ids:
  - draconicascension:wyvern_disenchanter
  - draconicascension:draconic_disenchanter
  - draconicascension:chaotic_disenchanter
---

# Disenchanter Tiers

A **Disenchanter** pulls enchantments off the item in its slot: the one you pick, or all of them. Each enchantment goes onto its own enchanted book, made from a plain book in its book slot. It works with any enchantment, from vanilla, datapacks or other mods. It comes in three tiers: the Wyvern, Draconic and Chaotic Disenchanter.

**Not craftable yet on most servers.** This feature is still being tested, so its recipes are switched off by default. Server owners: `/da feature disenchanter on` (ops), or set `disenchanter = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

| Tier | What it does to the item |
|---|---|
| Wyvern | Wears it down a little for each enchantment it pulls (never breaks it) |
| Draconic | Leaves it as it was |
| Chaotic | Leaves it as it was and sets its anvil repair cost back to 0 |

A pull costs energy or XP levels, as the server sets (`[disenchanter]` in the server config). Curses and levels over an enchantment's normal max stay on the item unless the server allows them, and the server can keep a list of enchantments that are never pulled.
