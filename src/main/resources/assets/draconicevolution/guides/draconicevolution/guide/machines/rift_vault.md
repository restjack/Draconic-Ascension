---
navigation:
  title: "Vault"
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
  - draconicascension:drake_stack_card
  - draconicascension:wyvern_stack_card
  - draconicascension:draconic_stack_card
  - draconicascension:chaotic_stack_card
  - draconicascension:void_card
  - draconicascension:compacting_card
  - draconicascension:push_pull_card
  - draconicascension:remote_range_card
  - draconicascension:drake_rift_tablet
  - draconicascension:wyvern_rift_tablet
  - draconicascension:draconic_rift_tablet
  - draconicascension:chaotic_rift_tablet
  - draconicascension:rift_terminal
  - draconicascension:creative_rift_vault
---

# Vault

A **vault** (Drake, Wyvern, Draconic or Chaotic Vault) is a chest whose items live on a **channel**, not in the block. Every vault of the same tier with the same scope and the same three colours opens the same items, in any dimension, also while the other vaults are unloaded. Each tier is its own channel: a Red/Red/Blue Drake vault and a Red/Red/Blue Wyvern vault hold different items.

- **Public:** anyone can open it.
- **Team:** members of the owner's team.
- **Personal:** the owner only. A new vault starts on your Personal white/white/white channel.

## Colours and settings

Right-click one of the three inlays on its front with a **Vault Colour Key** to give it that colour; the key is never used up. The settings page (the gear button) sets the colours too: click a colour to open its palette (Shift-click a colour there to set all three), then press **Apply** to move the vault, or **Undo**. It also sets the scope, the channel's name, the sides and the filter. These change only when the screen was opened at the vault itself, and the scope only by the vault's owner.

A new colour or scope moves the vault, never items, and keeps its tier. When the vault leaves a channel that holds items, or joins one, it asks first. The cards stay with the channel they are on. One half of a double vault that gets a new colour or scope leaves its double: both halves become single vaults.

## The screen

The screen looks like a big vanilla chest. The header shows the title: the channel's name, or the tier ("Draconic Vault", "· double" for a double). Under it is the grid, then your inventory and hotbar in the middle, with the 3x3 **crafting grid** to their right (you can turn it off in Settings). How full the channel is shows on the settings page's **Storage** card. Messages pop up at the bottom for a moment (Settings can show a status line instead; that choice is the same on every DA screen).

The buttons are in a column on a tab at the window's right edge, top down:

1. **Settings** (the gear) opens the settings page. While it is open, the tab shows only this button.
2. **Sort** tidies the whole channel, merging part stacks. Right-click it to pick the order: name, count or mod, either way. The button's badge shows the order.
3. **Fill** moves items from your inventory (not the hotbar) into stacks the channel already has.
4. **Deposit** moves all 27 inventory slots in.
5. **Restock** tops up your hotbar stacks from the vault.
6. **Pin** mode: click vault slots to pin them (stripes). Sort leaves a pinned slot alone and pipes never take from it; your hand still can.
7. **Search** opens a search field in the header. It dims the slots that don't match: words match the name, `@mod` the mod, `#tag` a tag. Nothing moves. It follows JEI's search both ways. Enter saves a search; click the empty box for your last 5.

- **Ctrl+Shift-click** moves every stack of that item, either way. The **mouse wheel** over a slot sends one item across (up) or pulls one back (down); over a gap or the scroll bar, or with Shift, it scrolls.
- A **middle click** (the wheel button) over the grid sorts, like the Sort button. In creative a middle click on an item picks it as usual, so click an empty spot.
- **Shift + drag**: hold Shift, press the left button and move over slots. Each stack you pass moves across once, as a Shift-click would, either way.
- **Alt-click** one of your inventory slots to lock it (padlock): Deposit, Fill and Ctrl+Shift-click leave it alone.
- What you leave in the crafting grid comes back to you when you close the screen. Your armour and offhand aren't on this screen: use your inventory for those.

## Settings

- **Storage:** how full the channel is. Hover the bar for the numbers: slots used, how much a slot holds and the stack card in use (or none).
- **Channel:** name, the three colours (pick from the palette, then Apply or Undo) and the scope.
- **Screen:** your own switches, the same for every vault: crafting grid, slot memory, channel name in title. Status line and pop-up hints are one choice for every DA screen.
- **Automation:** a drawing of the vault with an arrow per side. Click a side to go Off, In, Out, Both. Sides are named as seen standing at the latch (Front, Back, Left, Right, Top, Bottom), so a vault keeps its sides when you move it.
- **Filter:** an Allow list or a Deny list of up to 18 items, plus tags (`#c:ores`) and mods (`@mekanism`). Drag items from JEI or click with one held; nothing is used up. It matches the item only, so damage, enchantments and names don't matter. Only pipes are filtered, never your own clicks.
- **Vaults on this channel:** every vault on it. Click a row or its eye to **Locate** it: it shimmers for 30 s (click again to stop; with its position shown, also an outline and a chat waypoint). On a Public channel, other players' vaults show only their dimension.
- **Controls:** the clicks and keys the screen doesn't show (Ctrl+Shift-click, the mouse wheel, Alt-click, Alt+V).
- **Upgrade cards:** the channel's card slots (see below).
- **Copy / Paste settings** copies the sides and the filter to another vault. **Reset to defaults** asks first and keeps colours, scope, name and items.

## Tiers

| Tier | Slots | Card slots |
|---|---|---|
| Drake | 60 | 1 |
| Wyvern | 90 | 2 |
| Draconic | 135 | 3 |
| Chaotic | 180 | 4 |

Without a stack card a slot holds one stack (64 of most items). Tools and other items that don't stack stay at 1 a slot. A slot gives one normal stack at a time.

## Double vaults

Place two vaults of the same tier, colours and scope side by side, facing the same way, and they join into one wide vault, like a double chest. The channel's slots double (Drake 60 becomes 120) and stay doubled, even if you break one half later. More than 10 rows scroll. One set of side settings covers both halves; each half keeps its own inlays and latch. Sneak while placing to keep a vault single. A double has no extra card slot.

## Upgrade cards

Cards belong to the channel: every vault on it shows the same cards. They live on the settings page: open **Settings › Upgrade cards**, click an empty slot with a card on your cursor to put it in, and click a card to set it up or take it out. Only players who may change the vault's settings, at the vault, can move cards. Public channels can't hold cards.

- **Drake / Wyvern / Draconic / Chaotic Stack card:** 4 / 16 / 64 / 1,024 stacks a slot. One per channel; it needs a vault of its tier or higher. Each is made from the one below, so upgrading wastes nothing. A Chaotic vault with a Chaotic Stack card holds 180 x 65,536, about 11.8 million items (a double, 23.6 million).
- **Void card:** destroys listed items that pipes or hoppers bring in: **Always** (mob-farm armour) or **Only when full** (quarry cobble). 9 items plus tags and mods, quick picks for items that don't stack and damaged items, and **Keep enchanted items** (on). Items you put in by hand are never destroyed. The last 9 destroyed wait 5 minutes in **Recently destroyed**: click one to take it back.
- **Compacting card:** 9 ingots or gems become a block, when that block crafts back into 9 of them.
- **Push / Pull card:** Out sides push into the block next to them, In sides pull, 64 items a side every half second. **Here only** (the vault you set it up at) or **Every vault**. It needs power, chosen on the card: a Rift channel or a cable. Each working vault pays 256 OP/t while it moves items plus 200 OP per item, from its own 1M OP store, and waits when it runs dry. **Cable** takes power from anything that feeds the vault's power port: a cable, a Draconic wireless crystal linked to the vault, an I/O crystal on it, or a Field Crystal nearby. Set the card to Cable before you link a wireless crystal: the port is only there while the card is on Cable and works at that vault, and the crystal drops its link a few seconds after the port goes (switching to Rift channel, taking the card out, or Here only at another vault). Link it again after switching back. Jade shows the vault's store while the port is open.

- **Remote Range card:** any Vault Tablet paired with the channel reaches it from any distance and any dimension. The open still costs the tablet's charge.

You can't take out or swap a stack card while a slot holds more than it could without it: take some items out first.

## Vault Tablet

The **Vault Tablet** opens paired vaults from afar.

- **Pair:** sneak and right-click a vault with the tablet. Pairing is free. The tablet pairs the vault's channel, so a new colour on the vault (which moves the vault, never the items) keeps the tablet on the same items.
- **Open:** right-click the tablet to reopen the vault it opened last. With nothing opened yet, or when that open is refused, the list opens instead. **Sneak + right-click** the tablet, or press **Alt+V** while it is in a hand or a Curios charm slot, for the list. Press Alt+V again (or Esc) to close the list or the vault screen. Every DA key is in Options, Controls, Key Binds, under **Draconic Ascension**.
- **List, top:** the tablet's name and how many pairs are used; the charge bar with its numbers; the open cost on its own line. Then a search box (name, label, colours, tier, owner or dimension), a sort menu (Name, Tier, Distance, Fill) with a button that reverses it, and **All / Public / Team / Personal** chips with how many rows each shows.
- **List, rows:** in sections **Pinned**, **Recent** (the last 5 opened, newest first), **Channels** and **Lost**. Each row has a tier stripe, a star, the three key colours, the name (or your label) with its tier and owner, a fill bar with used / total slots, and the distance or the dimension. A row that can't open is dimmed, with the reason in red.
- **Click** a row to open it, or its star to pin it. **Hover** a row for **rename** (a names the channel for everyone: Enter saves, Esc cancels, empty goes back to its colours) and **unpair** (click it twice). **Right-click** a row for the menu: Open, Pin / Unpin, Rename, Unpair. Hover a row for its items, slots, vaults, dimension and the open cost. Every click answers in a short pop-up at the bottom of the list.
- **Lost channels:** your and your team's channels whose vaults were all broken show in the Lost section, so you can take the items out.
- **Cost:** each open takes 20,000 OP from the tablet's charge, 80,000 OP into another dimension. Charge it like the Portal Tablet (any OP or FE charger).
- A screen opened from afar moves items only: the name, colours, scope, sides, filter and cards change only at the vault itself.

| Tier | Pairs | Reach | Charge |
|---|---|---|---|
| Drake | 3 | 256 blocks | 2M OP |
| Wyvern | 6 | 1,024 blocks | 8M OP |
| Draconic | 12 | its whole dimension | 32M OP |
| Chaotic | 24 | any dimension | 128M OP |

Reach counts to the nearest vault of the channel. A **Remote Range card** on the channel lets any tablet reach it from anywhere. Fusing a tablet to the next tier keeps its pairs and charge. Lost your tablet? An op lists your tablets with `/rift vault tablet list <player>` and moves one's pairs onto the tablet in your hand with `/rift vault tablet restore <player> <id>`.

## Vault Terminal

The **Vault Terminal** is a panel for a wall. Right-click it to reopen the vault you opened last there; sneak + right-click it (or right-click before you opened anything) for its list: the Public channels, your Personal channels and your team's Team channels. The list looks and works like the tablet's: the power bar, a status line under it (Ready with the use, 100 OP/t for each open screen; No power; or a warning near the 8-block limit), search, sort, the filter chips and the Pinned / Recent / Channels / Lost sections. Your pins, labels and recent opens are kept for you at that terminal; there is no pairing or unpairing. Click a row to open it (like the tablet, items only). It opens channels that have a vault in its own dimension ("Vaults in this dimension"), plus lost channels; a tablet reaches further. It holds no items. It needs cable power (OP or FE): 100 OP/t for each screen it has open, and nothing per open. Stay within 8 blocks of it.

## Upgrading

A **Vault Upgrade Kit** (Wyvern, Draconic or Chaotic) raises a placed vault one tier in place (a double takes 2 kits, one per half). Since each tier is its own channel, the vault moves to the same colours on the new tier, and it asks to bring the channel's items and cards with it. If the higher channel has items already they merge; if they don't all fit, nothing happens. When both have a stack card, the stronger one stays and you get the other back. The channel's other, lower vaults then show an empty channel until they are upgraded too. A vault upgraded by fusion asks the same when you place it. Placing a vault whose colours have items on a lower tier tells you so.

## Safe by design

- Breaking a vault never drops the channel's items. The vault keeps its key, and the items wait in the channel.
- The last vault removed keeps the channel; an op finds it with `/rift vault orphans` and gets a vault for it with `/rift vault recover`.
- Each side can be Off, In, Out or Both. New Personal and Team vaults start with every side on In (Public on Both), so a hopper under someone's vault can't empty it; the owner sets a side to Out or Both at the vault. A **Weave I/O** is its owner's hand: if its owner may use the vault's channel, it takes and gives through any side, whatever that side is set to. Pipes act as the vault's owner: if the owner leaves a Team channel's team, its pipes stop until a team member presses **Take over**.
- A comparator reads how many of the channel's slots are in use.

## Creative Vault

Creative tab only; no recipe makes it. Endless storage: while it is loaded, its channel holds an endless count in every slot (about a billion, shown as ∞). It uses the Chaotic channels.

## Recipes

The Drake vault is fused from Draconic's Draconium Chest; each tier above from the one below, keeping its key. A **Vault Upgrade Kit** raises a placed vault one tier in place. 1 Draconium Ingot and 1 dye make 2 colour keys.

<Recipe id="draconicascension:rift_vault/drake_rift_vault" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/wyvern_rift_vault" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/draconic_rift_vault" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/chaotic_rift_vault" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/wyvern_rift_vault_kit" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/rift_colour_key_red" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/drake_stack_card" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/wyvern_stack_card" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/draconic_stack_card" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/chaotic_stack_card" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/void_card" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/compacting_card" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/push_pull_card" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/remote_range_card" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/drake_rift_tablet" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/wyvern_rift_tablet" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/draconic_rift_tablet" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/chaotic_rift_tablet" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:rift_vault/rift_terminal" fallbackText="This recipe is switched off on this server." />

Server owners: slots, card slots, the stack cards' sizes, the Push / Pull power, the Vault Tablet and Terminal numbers (`[riftVault.remote]`) and the data limits (1 MB a channel, 64 KB an item) are in `config/draconicascension-server.toml`. Lowering them never deletes items.
