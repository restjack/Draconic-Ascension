# Job 19, runs 2f + 2g: Rift Vault screen redesign, per-tier channels, double vaults, upgrade cards

Asked by Eli on 2026-12-05 after testing run 2e in game. **Branch:** `feat/rift-vault` (from `9fbaaf0`).
**Reference:** `docs/mockups/rift-vault-2g.html` (open it in a browser; it is the spec for look and behaviour).
`rift-vault-2f.html` is the earlier step, kept for comparison. Everything below was tried in the mockup and approved
by Eli. Where the mockup and this file disagree, this file wins.

Two runs, one branch. **2f** = the screen (no data changes). **2g** = channels, double vaults, cards (data changes).
Plan step first for both (see the end).

## Run 2f: screen and settings redesign

### Main page

1. **Title** = the channel name when one is set and "Channel name in title" is on, with the tier under it in the accent
   colour (`Base storage · Chaotic Rift Vault`); otherwise the tier name. Never the colour code. Three small colour
   dots after the title show the colours.
2. **Info panel removed**, with its `i` button, the 2e hide toggle and the `riftVault.showInfo` client config (delete
   `VaultClientConfig` if nothing else uses it). The grid always gets the full width.
3. **Fill bar** under the title (thin, tier colours). Tooltip: `30 / 180 slots used · up to 65,536 per slot (stack card
   x1024) · 17%`.
4. **Status line removed.** Messages become short pop-up hints (toasts) at the bottom of the screen, about 2 s.
   Settings has a switch to bring the status line back and one to turn the pop-ups off.
5. **Search box:** search icon, tier-coloured border, glow when focused, brighter placeholder, hit count on the right.
   Synced both ways with JEI's search field. Enter saves the query; the last 5 show as a dropdown.
6. **Buttons (right column):** Settings ⚙, Sort ⇅, Fill existing ⇪, **Deposit ⤓** (moves the 27 main inventory slots
   in, hotbar and locked slots stay), **Restock ⤒** (tops up hotbar stacks from the vault), **Pin 📌**. Crafting and
   slot memory move to settings.
7. **Sort:** right-click ⇅ opens a menu: Name A→Z, Name Z→A, Count high→low, Count low→high, Mod A→Z, Mod Z→A. Picking
   one sorts at once and remembers it. A small badge on ⇅ shows the order (A↓, Z↓, 9↓, 1↓, @↓, @↑).
8. **Pin** replaces no-sort: a pinned slot is never sorted **and pipes never pull from it** (hand use is fine).
9. **Player area** laid out like the survival inventory: armour column (4 working slots), player model, offhand
   (working), then 3x9 + hotbar. No 2x2 crafting. The 3x3 crafting grid (when on) sits to the right.
10. **Click rules:**
    - Ctrl+Shift-click moves every stack of that item, either way.
    - Scroll wheel over a slot: up sends one item across, down pulls one back.
    - Alt-click a player slot locks it (🔒). Deposit, Fill and Ctrl+Shift-click skip locked slots.
    - Number keys and the "one stack at a time" rule stay as now.
11. **Tooltips** on vault items add the channel total: `Cobblestone ×1,024 · channel total 2,048 in 2 slots`.
12. **Who's viewing:** small player heads and "2 viewing" in the header when others have the channel open (setting).

### Settings page (full redesign, cards with headings, toggles, not grey blocks)

- **Channel:** name + Set, three colour swatches (click next, Shift-click previous), scope as one segmented control,
  owner or team shown next to scope. Note: colours and scope move this vault, never items.
- **Screen:** switches for crafting grid, slot memory, channel name in title, show who's viewing, status line, pop-up
  hints, light theme. These are per player (client), not per vault.
- **Automation:**
  - An isometric drawing of the vault (latch and inlays show the front) with an arrow per side:
    in = blue arrow into the vault, out = orange arrow out, both = green both ways, off = grey ✕.
    Hidden sides (back, left, bottom) have dashed arrows. Click a side on the drawing or in the list to cycle
    Off → In → Out → Both.
  - Sides are named **Front, Back, Left, Right, Top, Bottom** as seen standing at the latch, with the compass name small
    next to each. A double vault draws one long box with a dashed seam; one setting covers both halves.
  - The outline colour and weight follow the tier.
  - **Export switch removed.** The sides alone decide. New Team and Personal vaults start with every side on In (same
    protection as export-off); Public starts on Both.
- **Filter** (was whitelist): Allow list or Block list, 18 item slots, plus tag and mod entries (`#c:ores`, `@mekanism`)
  as removable chips. Drag from JEI (needs a JEI ghost-ingredient handler) or click with a held item; right-click
  clears. Entries are markers, nothing is used up. Hand inserts are never filtered.
- **Vaults on this channel:** name, dimension, coordinates, tier, a Ping button (vault shimmers 10 s). Scrolls when long.
- **Copy / Paste settings:** copies sides, filter and screen options; never colours, scope or name.
- **Reset to defaults** with a confirm; keeps colours, scope, name, items and cards.

### Look ("Forged" skin, our own textures)

Eli's references were BDCraft-style packs (`[128x] AEAdditions BDCraft`); do not copy them. Draw our own in that spirit:

- dark forged-metal plates with fine grain and seams; a thick dark frame with an inner tier-colour edge and glow;
- tier-coloured corner brackets (Drake orange, Wyvern purple, Draconic gold, Chaotic red);
- riveted inset plates behind the grid, inventory, model and settings cards;
- recessed slot sockets with a faint hexagon; raised metal buttons that light up in the tier colour when on.

Keep the light theme working. Textures go in `textures/gui/rift_vault/` as nine-slice parts.

## Run 2g: per-tier channels, double vaults, upgrade cards

### Each tier is its own channel (Eli decided)

- **Channel key = scope + 3 colours + tier.** Red/Red/Blue Drake and Red/Red/Blue Wyvern are different stores.
- **Upgrading a vault** (in place or fusion) moves the channel's items and cards up to the same colours on the next
  tier, after a confirm. The other lower-tier vaults on those colours then show an empty lower channel until they are
  upgraded too. If the higher channel already has items they merge; if they don't fit, refuse with a message.
- Placing a vault whose colours have items on a lower tier shows a hint: "Your Drake Red/Red/Blue has 840 items:
  upgrade a Drake vault to bring them."
- Labels everywhere (title, Jade, tooltip, `/rift vault info`) show the tier with the colours.
- Existing test-world channels migrate to tier = their current size tier.

### Double vaults

- Two vaults of the **same tier, colours and scope**, side by side, facing the same way, join into one wide chest (like
  vanilla). The channel's slots double (Drake 60 → 120 etc.) and never shrink after.
- The grid shows every slot and **scrolls** when taller than 10 rows (no page tabs).
- Upgrading one half upgrades both. One set of side settings for the whole double.
- **No extra card slot** for a double.

### Upgrade cards (replace the per-tier stack multiplier)

The tier now sets **slots** and **card slots**. Without a stack card a slot holds 1 stack (64).

| Tier | Slots | Card slots |
|---|---|---|
| Drake | 60 | 1 |
| Wyvern | 90 | 2 |
| Draconic | 135 | 3 |
| Chaotic | 180 | 4 |

Cards belong to the **channel**: every vault on it shows the same cards. They are in **Settings › Upgrade cards**, not
on the main page. Click an empty socket with a card to insert it; click an inserted card to open its panel (setup,
Take out, Close). Only players who may change the vault's settings may move cards. **Public channels can't hold
cards.**

| Card | What it does |
|---|---|
| Drake / Wyvern / Draconic / Chaotic **Stack** | 4 / 16 / 64 / 1,024 stacks per slot. **One stack card per channel.** Needs a vault of its tier or higher. Unstackable items stay 1. |
| **Void** | Destroys listed items. Mode **Always** (as soon as pipes bring them in, e.g. mob-farm armour) or **Only when full** (e.g. quarry cobble). |
| **Compacting** | 9 ingots or gems into a block. |
| **Push / Pull** | Out sides push into the block next to them; In sides pull. "Here only" (default) or "Every vault". Needs power. |
| **Remote Range** | Rift Tablet reach (part 2). |

- **Void card panel:** When (Always / Only when full); 9 item slots; tag and mod chips (`#c:armors`,
  `#minecraft:swords`, `@minecraft`); quick picks "Anything that doesn't stack" and "Damaged items"; **Keep enchanted
  items** on by default; hand inserts never destroyed; **Recently destroyed** tray of the last 9, kept 5 min (not
  saved), click to take one back; "Destroyed today: N".
- **Power** for Push / Pull: from a **Rift channel or a cable**, like the Rift Magnet (no Energy card). Stops and waits
  without power. Use the Rift Magnet's upkeep numbers.
- **No Magnet card** (the Rift Magnet covers it). **No XP card.**
- **No item loss:** taking out or swapping a stack card is refused while any slot holds more than the new limit
  ("Can't: Cobblestone slot holds 1,024, more than 64 without this card").
- **Recipes:** Drake and Wyvern cards crafted; Draconic and Chaotic by fusion. A stack card is an ingredient of the next
  tier's card (upgrade, no waste). Other cards about Wyvern cost. Behind the `riftVault` switch.
- Reference size: Chaotic + Chaotic Stack = 180 × 65,536 ≈ 11.8 M items per channel, double ≈ 23.6 M (a Sophisticated
  Netherite chest with 2 Tier 5 stack upgrades in this pack holds ≈ 8.65 M).

### Later (not this run, list in the report only)

Level Emitter, Restock, Feeding, Smelting, Rift Tank and Alarm cards; card tiers for other cards; small card icons next
to the fill bar.

## Questions to answer in the plan

1. Does a Rift Magnet next to a vault push its buffer into the vault by itself (output face), or does it need a pipe?
2. Push / Pull OP/t: match the Rift Magnet's upkeep; give numbers.
3. Card recipes (ingredients per tier).
4. Data: how per-tier keys, double vaults and channel cards are saved, and the migration of existing channels.
5. Anything here that clashes with the code or the job 19 brief (`docs/jobs/19-rift-vault.md`, which this run updates:
   export toggle gone, upgrades become cards in part 1 instead of part 3).

## Two steps: plan first

**Step 1, plan only (no code).** Read this file and the mockup. Reply with: files to add or change per run, the answers
to the questions above, the texture list, and an estimate per run. Then stop for Eli. **Step 2** starts only after the
reply.

## Done means (each run)

- What the run lists, with lang, config, recipes behind `riftVault`. Unit tests for the pure logic (sort orders, pins,
  per-tier keys and migration, double size, card rules and the no-loss check, void modes, filter allow/block with
  tags). GameTests for pipes vs pins, void modes and the upgrade item move. `./gradlew build` passes.
- Dev export shots of the main page, settings (each card open), a double vault and the light theme.
- Report in the `docs/BUILDER.md` format with an in-game test list. No Co-Authored-By lines.

## Decided (Eli, 2026-12-05, after the step-1 plan)

The step-1 plan is accepted as written: the file list, the Q1-Q5 answers, the Push/Pull numbers (256 OP/t per working
vault while it moves items, plus 200 OP per item, 64 items per side every 10 ticks, 1M OP store, all in the config), the
card recipes and the texture list. Build run 2f first, then 2g, with a report after each.

1. The save changes (export removed, sides stored relative to the latch, whitelist becomes an Allow filter) are done in
   2f, with a migration.
2. The builder merges `test/gametests-vault` into `feat/rift-vault` (for the GameTest setup).
3. Toggles keep the house style (green on, grey off). Only the Pin mode button lights in the tier colour.
4. Turning off the status line or the pop-ups forces the other one on.
5. Capacity: on migration, non-Public channels with a slot over 64 get a free stack card of their tier. The Drake stack
   card stays cheap (the planned recipe).
6. Card clash on upgrade: keep the stronger stack card, give the extras to the player (listed in the message).
7. Double vaults: an upgrade costs 2 kits (one per half); each half keeps its own inlays and latch; sneak-place doesn't
   join; breaking one half keeps the doubled slots.
8. Vaults-on-channel list: the anvil name; on Public channels show only the dimension for vaults you don't own; no tier
   column.
9. Scroll wheel: over a slot it moves items; over the scrollbar, a gap, or with Shift held, it scrolls.
10. Remote Range card: held until part 2 (not in 2g).
11. Push/Pull: "Here only" / "Every vault"; the power source is chosen on the card; each vault draws its own power.
12. Void: quick picks off and "Keep enchanted" on by default. "Destroyed today" resets at real midnight, server time.
13. Name sort runs on the server in English. The sort choice is remembered per player.
14. The light theme follows Brandon's Core's global theme (no vault-only switch).
15. Compacting: only `#c:ingots` / `#c:gems` items whose block crafts back into 9.
16. Layout SVGs from Tower as in 2e; in-game shots are taken on Eli's PC.
17. In 2f the fill bar tooltip shows the current multiplier.
18. `VaultClientConfig` stays, for the per-player Screen switches.
19. Update `docs/jobs/19-rift-vault.md` with the plan's Q5 list (per-tier keys replace "one network"; cards replace the
    per-tier stack multipliers; upgrades move into part 1; filter is a vault setting; export removed everywhere; Rule A
    covers cards; `/rift vault move` takes a tier; an admin move to Public refuses or ejects cards).
