---
navigation:
  title: "Rift Vault"
  parent: machines/index.md
  icon: draconicascension:draconic_rift_vault
  position: 30
item_ids:
  - draconicascension:drake_rift_vault
  - draconicascension:wyvern_rift_vault
  - draconicascension:draconic_rift_vault
  - draconicascension:chaotic_rift_vault
  - draconicascension:rift_colour_key
  - draconicascension:wyvern_rift_vault_kit
  - draconicascension:draconic_rift_vault_kit
  - draconicascension:chaotic_rift_vault_kit
---

# Rift Vault

**Not craftable yet on most servers.** This feature is still being tested, so its recipe is switched off by default. Server owners: set `riftVault = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

A **Rift Vault** is a chest whose items live on a **channel**, not in the block. Every vault with the same scope and the same three colours opens the same items, in any dimension, also while the other vaults are unloaded.

- **Public:** anyone can open it.
- **Team:** members of the owner's team.
- **Personal:** the owner only. A new vault starts on your Personal white/white/white channel.

## Colours and settings

Right-click one of the three inlays on its front with a **Rift Colour Key** to give it that colour; the key is never used up. The settings tab (the gear button) sets the colours too, and the scope, the channel's name, the sides and Export. These change only when the screen was opened at the vault itself, and the scope only by the vault's owner.

A new colour or scope moves the vault, never items. When the vault leaves a channel that holds items, or joins one, it asks first.

## The screen

- **Search** dims the slots that don't match: words match the name, `@mod` the mod, `#tag` a tag. Nothing moves.
- **Sort** tidies the whole channel, merging part stacks. **Fill** moves items from your inventory (not the hotbar) into stacks the channel already has.
- The **slot memory** tool keeps a slot for one item (gold corner); the **no-sort** tool keeps Sort away from a slot (blue corner).
- The **crafting grid** is yours while the screen is open; what you leave in it comes back to you when you close it.
- The settings tab has the **insert whitelist**: up to 18 items. Pipes and hoppers may only put these in; an empty list lets everything in. It matches the item only, so damage, enchantments and names don't matter. It changes only at the vault itself.

## Tiers

| Tier | Slots | Stacks | Items a slot | Items in all |
|---|---|---|---|---|
| Drake | 60 | x2 | 128 | 7,680 |
| Wyvern | 90 | x4 | 256 | 23,040 |
| Draconic | 135 | x8 | 512 | 69,120 |
| Chaotic | 180 | x16 | 1,024 | 184,320 |

"Items" counts items that stack to 64. Tools and other items that don't stack stay at 1 a slot. A channel has the slots of the highest tier ever placed on it and never shrinks, so a Drake vault on a Chaotic channel shows all 180 slots. A slot gives one normal stack at a time.

## Safe by design

- Breaking a vault never drops the channel's items. The vault keeps its key, and the items wait in the channel.
- The last vault removed keeps the channel; an op finds it with `/rift vault orphans` and gets a vault for it with `/rift vault recover`.
- Each side can be Off, Insert, Extract or Both; Export off stops all taking out. Export starts off on Personal and Team vaults (on for Public), so a hopper under someone's vault can't empty it; the owner turns it on at the vault. Pipes act as the vault's owner: if the owner leaves a Team channel's team, its pipes stop until a team member presses **Take over**.
- A comparator reads how many of the channel's slots are in use.

## Recipes

The Drake vault is fused from Draconic's Draconium Chest; each tier above from the one below, keeping its key. A **Rift Vault Upgrade Kit** raises a placed vault one tier in place. 1 Draconium Ingot and 1 dye make 2 colour keys.

<Recipe id="draconicascension:rift_vault/drake_rift_vault" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/wyvern_rift_vault" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/draconic_rift_vault" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/chaotic_rift_vault" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/wyvern_rift_vault_kit" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/rift_colour_key_red" fallbackText="This recipe is switched off on this server." />

Server owners: slots, stack multipliers and the data limits (1 MB a channel, 64 KB an item) are in `serverconfig/draconicascension-vault.toml` inside the world folder. Lowering them never deletes items.
