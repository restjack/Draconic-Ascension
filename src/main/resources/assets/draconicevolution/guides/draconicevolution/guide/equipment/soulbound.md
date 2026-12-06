---
navigation:
  title: "Soulbound Module"
  parent: equipment/index.md
  icon: draconicascension:item_wyvern_soulbound
  position: 7
item_ids:
  - draconicascension:item_wyvern_soulbound
---

# Soulbound Module

**Not craftable yet on most servers.** This feature is still being tested, so its recipe is switched off by default. Server owners: set `soulbound = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

Install a **Soulbound** module in a piece of Wyvern, Draconic or Chaotic gear (armour, tools, weapons, the chestpiece: any module grid) and that piece stays with you when you die.

- It is taken out of your inventory before anything drops, so it never lands on the ground or in a grave.
- When you respawn it comes back in the same slot (a piece worn in a Curios slot comes back into your inventory).
- Each time it keeps a piece it costs **4,000,000 OP** (one Wyvern energy module's worth) from that piece. A piece holding less than that drops as usual, and chat tells you. A death that is cancelled (Undying module, totem) costs nothing. If another mod cancels the death after Soulbound took the pieces, they come back at once, with their OP.
- One per piece; it takes one grid cell.
- With the `keepInventory` game rule on, it does nothing (you keep everything anyway).
- `/kill` is a death like any other: the pieces are kept and paid for. Leaving the End through the exit portal is not a death: nothing is taken.
- Machines that use a fake player (deployers, turtles) never respawn, so their soulbound gear drops as usual.

Server owners: the cost, a "keep it even without power" switch and an on/off switch are in `config/draconicascension-soulbound.toml`.

<Recipe id="draconicascension:modules/item_wyvern_soulbound" fallbackText="This recipe is switched off on this server." />
