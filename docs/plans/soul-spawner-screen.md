# Soul Spawner screen and redstone control (#227, part 1 of 3)

Follow-up to #16. #227 was split in three: this part is the **screen** and **redstone control**. Upgrades are #313,
the mob cap setting and the Jade / guide status lines are #314. The block stays behind the `soulSpawner` switch.

## What it adds

- **Screen** (right-click with an empty hand; a soul or spawn egg still goes in, sneak + empty hand still takes it
  out). Flat look (STYLE-GUIDE 1b), 236 wide, like the Compact Generator:
  - energy bar on the left (`{E}` words, #301);
  - a stats card: the mob, the tier, the stored energy, the next spawn (timer), mobs per spawn and a second, the cost of
    one mob, and mobs made;
  - an **Upgrades** spot under the card (empty for now: "None yet"), where #313 puts its slots;
  - a soft status box: the state and why it waits;
  - the side column: **Redstone**, **Settings** (theme), **Info** (what it does, a stats card, the Guide row).
- **Why it waits:** a status enum (`SpawnerStatus`) with fixed saved codes, so later parts add reasons at the end:
  no soul, running, no power, redstone off, off in the config, cap reached, blocked mob, no player in range, too bright,
  no free spot. "No player in range" is in the enum and the lang now but nothing sets it yet: the DA tiers need no
  player today; #313's "works without a player" upgrade is where a player check would come in.
  "Too bright" shows when the server turns spawn rules back on (`ignoreSpawnRules = false`) and a monster could not
  spawn for light; "no free spot" when every try found no room (or a Ward Crystal / claim refused it).
- **Redstone control:** Always on / With signal / Without signal (the shared words and icons, #98), click = next,
  right-click = back. Stored where the spawner always stored it: Brandon's Core's saved redstone mode, the same code
  as the other machines (0 Always on, 1 With signal, 2 Without signal). Only the owner, their team or an op may change
  it (the menu refuses others, as the Compact Generator's does).
- **ACTIVE light (#264 / #266 leftover):** `active` (light 7) now means "spawning": on while the status is running, and
  held on for 40 ticks (`CropLogic.LIGHT_HOLD`) after the last running tick. A spawner hovering at the power edge or on a
  redstone clock no longer relights its area every retry. The block state is only written on a real change.

## Old saves

- A saved spawner keeps the redstone mode it has saved. Before this change new spawners were Without signal (Draconic
  Evolution's rule), so every placed spawner keeps working exactly as before.
- A spawner with **no saved mode** (a new one, or an item with no settings) is **Always on**.
- A saved Always off (never offered on this block, only reachable by a hand-edited item) loads as Always on.
- No ids, blocks or saved fields change; nothing needs a `Migrations` entry.

## Picked for the owner

- **Default for new spawners:** picked Always on (as the brief asks). Other option: Without signal, Draconic's rule.
- **Kit swap from Draconic's spawner:** picked "keep Draconic's rule" (Without signal), so a spawner wired to a lever
  works the same after the kit. Other option: Always on, like a new spawner.
- **Modes offered:** picked the three asked for (no Always off). Other option: the four-mode `STANDARD` set every other
  machine has.
- **Upgrades spot:** picked a small "Upgrades: None yet" box under the stats card and no player inventory yet (nothing to
  put items in). Other options: no spot at all until #313; or the player inventory now.
- **What "active" means:** picked "spawning" (running), with the 40-tick hold. Before it meant "allowed to run", so it
  stayed lit while capped or out of power. Other option: keep the old meaning and only add the hold.
- **Two extra reasons:** picked "too bright" and "no free spot" so a spawner that fails every try no longer says
  "Running". Other option: only the six reasons the issue names.

## Tests

- Unit: `SpawnerStatusTest` (codes fixed, words, state colours, unknown code, the light hold, the redstone
  table).
- GameTests: each redstone mode with and without a signal; a fresh spawner is Always on; a save with no mode loads as
  Always on and an old save with Without signal keeps it; the setting goes through break and place; the waiting
  reasons (no soul, no power, redstone off, cap reached, blocked mob, no free spot); the `active` hold (a power edge for
  100 ticks: one write on, one off).

## Owner checks in game

1. Right-click a Soul Spawner with an empty hand: the screen opens. Soul in / out by hand still works.
2. The card shows the mob, tier, energy, the next spawn counting down, the rates and cost (RF and OP unit option).
3. Redstone button: each mode with a lever; the status says "Stopped (redstone control)" when it is off.
4. Status reasons: no soul, no power (empty it), cap reached (let mobs pile up), a blocked mob (`blockedMobs`), a
   Ward Crystal set to block spawners (no free spot).
5. An old world with a spawner from before: it still stops with a signal (Without signal shown on its button).
6. Both themes, both fonts, GUI scale 2 and 3; Info window with the Guide row; Settings theme switch.
7. A redstone clock or a power edge next to the spawner: its light no longer flickers.

## Left for #313 / #314

- #313: done, see below.
- #314: done, see below.

## #314: mob cap and Jade / guide status lines (part 3 of 3)

### How the cap worked before

The tier's `localCap` in `[soulSpawner]` (36 / 48 / 72): the spawner waits while that many of its soul's mob are alive
in the cap area (the 9x3x9 spawn area plus 4 blocks every way, `SpawnerLogic.CAP_MARGIN`). Apart from it,
`maxMobsNearby` (any mob within 16 blocks), the per-dimension tick budget and the optional `obeyMobCap`.

### What it adds

- **Per-spawner cap:** a saved setting `cap` on the block (`SoulSpawnerTile.capSet`). 0 means "not set" and uses the
  tier's `localCap`, so every spawner saved before #314 keeps today's cap. The player picks 1 to the tier's
  `localCap` (the config sets the top); the server clamps, and checks the owner (`mayEdit`). A config lowered below a
  setting wins (`SpawnerLogic.capFor`). Setting it back to the top saves 0, so it follows the server's number again.
- **On the item:** `settings()` carries `cap` (only when set), so a broken spawner, a kit step and the Fusion upgrade
  keep it. A higher tier keeps the number (it may now go higher).
- **Screen:** the stats card has an eighth row, **Mob cap** "12 / 36" (its mob near now / the cap; "waits at 36" before
  the first count). The count is synced to open screens on each try and once a second. **Settings** has a **Mob cap**
  heading and a - [value] + row with the shared number steps and type box (#88), and "of 36 at most".
- **Jade:** the state line was already the screen's words and colour; now also "Mob cap: 12 / 36" (the screen's own
  key and line, `SoulSpawnerTile.capLine`) and "Mob Grinders reaching it: 1" when a Mob Grinder's kill zone reaches
  into the spawn area (the issue's idea; it looks in loaded chunks up to 32 blocks out, only when Jade asks).
  The server data moved to `SoulSpawnerTile.jadeData` so a GameTest can check it.
- **Guide:** a table of every status line in the lang's words with its colour and what to do, a Mob cap paragraph,
  and the Jade sentence. `SpawnerStatusTest` fails if a status line or its colour is missing from the table.
- No new status: "cap reached" (`CAPPED`) already existed. No ids or blocks change; no `Migrations` entry (a missing
  `cap` already loads as "not set").

### Picked for the owner

- **Where the stepper goes:** picked the Settings window (heading "Mob cap", - [value] +) and a read-only Mob cap row on
  the main card. Other options: the stepper on the main card (no room in the 236 px card without moving rows); the
  Info window.
- **Bounds:** picked 1 to the tier's `localCap` from the config (the server's number is the most). Other options: 1 to
  1000 (the config's own range), which lets players go past the server's cap.
- **Top of the range:** picked "at the top = follow the config" (saved as 0), so a server raising `localCap` raises
  untouched spawners. Other option: save the number, so it stays put when the config changes.
- **Which cap the stepper sets:** picked only the local cap (its own mob). `maxMobsNearby` (any mob within 16) stays a
  server-only number. Other option: a second stepper for it.
- **Grinder link:** picked a Jade line counting Mob Grinders whose zone reaches the spawn area. Other options: only a
  grinder touching the spawner; or skip it.
- **"No player in range":** left out of the guide table (nothing sets it before #313). Other option: list it as "later".

### Tests (#314)

- Unit: `SpawnerStatusTest.capBounds` (no setting, bounds, a lowered config, what is saved) and
  `guideListsTheScreensStatusLines`.
- GameTests (`SpawnerCapGameTests`): a cap of 5 pauses at 5 and spawns again after two mobs go, a raised cap spawns
  more; the setting through save and load, the item, the top saved as 0, the lowest 1; an old save with no cap uses
  the config's cap and follows a config change (a setting above it is cut down); Jade's data (status code, its mob near,
  the cap, the soul), the shared cap line, and a Mob Grinder next to it counted.

### Owner checks in game (#314)

1. Settings: Mob cap - / + (Click 1, Shift 10), type a number, type 999 (snaps to the tier's top, with a message).
2. Set the cap to 5 on a spawner with power: it stops at 5 mobs ("Waiting (too many mobs nearby)", card "5 / 5"),
   kill two, it spawns two more.
3. Someone not on the owner's team can't change the cap (the number springs back).
4. Break the spawner and place it again; use a kit on it: the cap stays.
5. An old world's spawner: card shows "n / 36" (Wyvern), Settings shows 36.
6. Jade on the spawner: the state line matches the screen's (words and colour), "Mob cap: n / max"; place a Mob
   Grinder next to it: "Mob Grinders reaching it: 1".
7. The guide page's status table and Mob cap paragraph.
8. Both themes, both fonts, GUI scale 2 and 3: the card's 8 rows and the Settings window's cap row fit.

## #313: upgrade cards (part 2 of 3)

### What it adds

- **Five cards** (items `spawner_speed_card`, `spawner_count_card`, `spawner_range_card`, `spawner_no_player_card`,
  `spawner_light_card`), the Rift Vault's card pattern: one item per kind, the rules in one plain class
  (`SpawnerUpgrades`, like `VaultCards`), a tier sets how many slots work, one card of each kind, a card in a slot the
  tier lacks stays (can be taken out) but does nothing, and the locked slot gets the vault's red bar.
  - Speed: the waits are `speedDelayPercent` (75) % of the tier's.
  - Count: mobs a spawn are `countPercent` (125) % of the tier's, at least one more.
  - Range: the spawn area reaches `rangeSpawnArea` (6) blocks around (13x3x13 from 9x3x9; the cap area and the Mob
    Grinder link follow it), and a player check reaches `rangePlayerPercent` (200) % as far.
  - No Player: no player check. Light: ignores the mob's spawn rules (light, ground; free space still needed).
- **Cost:** each card in use adds its `<card>CostPercent` (25 / 25 / 10 / 50 / 25) to the OP of every mob, the same
  per-mob way the tier's own cost works. A card that does nothing on this spawner (No Player with no player check,
  Light where spawn rules are already ignored) costs nothing.
- **Player check:** each tier's `playerRange`, default 0 = no player needed. With a number it waits with "Waiting (no
  player in range)" (the #227 status, now set) and spends nothing; the No Player card skips it.
- **Slots:** each tier's `upgradeSlots`, 2 / 3 / 5 (Creative: the Chaotic 5).
- **Numbers:** all in `[soulSpawner]` of the server config (the config the tier numbers live in, sent to players so the
  tooltips and screen show the server's numbers): per tier `upgradeSlots`, `playerRange`; `[soulSpawner.upgrades]`
  the cards' numbers and costs.
- **Screen:** the Upgrades row holds the five slots (flat slots, the word "Upgrades", "2 of 5 work", a tooltip with the
  cards in use and the extra cost), and the player inventory is at the bottom (owner rule 3), so the window is 238 high
  (fits 320x240). Shift-click moves a card in or out. The card's "Each spawn" row and the cost, and the Info window's
  area, wait, "Needs a player" and "Cards add +n% a mob" rows, follow the cards. Only the owner, their team or an op
  may put cards in or take them out (the slots refuse others).
- **Saved:** in the block's save (`ss.up`) and on the item like the soul (`up`, plus `up_ids` for the tooltip): breaking
  keeps them on the spawner item, never dropped; a kit and the Fusion upgrade carry them. Not offered to pipes.
- **Jade:** "Upgrades: Speed, Count" (the cards that work). **Item tooltip:** "Upgrades: Speed, Count" on a carried
  spawner, and the "waits at n of its mob nearby" line now shows the spawner's own mob cap (#314 follow-up).
- **Guide:** an Upgrade cards section (table, recipes, server keys) and the "no player in range" row in the status
  table. JEI info pages for the five cards; recipes (Wyvern Core in the middle, behind `soulSpawner`); a quest after the
  Wyvern Soul Spawner (Speed and Count cards, invisible while the switch is off). Art: `tools/make_spawner_cards.py`
  recolours DA's own Push / Pull vault card (plain Python, no Pillow) and draws each card's symbol.

### Balance (against #16)

| Tier | Plain, mobs a second | Speed + Count | Limit kept | OP a zombie, Speed + Count |
|---|---|---|---|---|
| Wyvern | 4 | 6.7 | below Draconic's plain 10.7 | 1,500 |
| Draconic | 10.7 | 17.8 | below Chaotic's plain 24 | 2,400 |
| Chaotic | 24 | 38.7 | below the Chaotic Mob Grinder's 40 kills | 3,840 |

`SpawnerUpgradesTest.balance` keeps these, and with every card (and a server that turns both checks on) a full batch
of 100 health mobs still fits in the buffer, the local cap holds two upgraded batches, and cables are never the limit.

### Old saves

- A spawner or item from before #313 has no `up`: no cards, the tier's numbers exactly (GameTest). `playerRange` is 0
  by default, so old worlds spawn exactly as before (no player needed). New config keys load with their defaults.
- No ids, blocks or saved fields change; no `Migrations` entry.

### Picked for the owner

- **"No player" with tiers that need no player:** picked "the tiers need no player by default (`playerRange` 0); a
  server can set one per tier, and the card removes it; where there is no check the card does nothing and costs
  nothing". Keeps old worlds exactly as before. Other options: a base check of N blocks on every spawner (changes old
  worlds); drop the No Player card.
- **"Ignore light" when spawn rules are already ignored:** picked the same way: the Light card only works (and only
  costs) where the server turned `ignoreSpawnRules` off. Other option: turn spawn rules on by default and make the card
  the way to skip them (changes old worlds).
- **What the Light card skips:** picked the mob's whole spawn rules (light and ground), the same switch as the
  config's `ignoreSpawnRules`. Other option: light only (vanilla mixes light into each mob's own rule, so it would need
  a check per mob kind).
- **Slots as menu slots:** picked real menu slots on the block (with the player inventory), keeping the vault's rules,
  locked-slot mark and "one of each". The vault uses clicked sockets because its cards belong to a channel, not a
  block. Other option: the vault's packet sockets (no inventory on screen; cards only from the cursor).
- **Slots per tier:** picked 2 / 3 / 5. Other options: 3 / 4 / 5; all five on every tier.
- **Card numbers:** picked Speed 75% wait, Count 125%, Range 6 (13x3x13), player check x2; costs +25 / +25 / +10 /
  +50 / +25% a mob. Other options: stronger cards with a cap on the total (Chaotic with Speed + Count would pass the
  Chaotic grinder); stacking tiers of each card.
- **Cards when broken:** picked "kept on the spawner item" (like its soul and OP; the vault's cards also stay with
  their channel, never drop). Other option: drop them as items.
- **Config file:** picked the server config next to the tier numbers (`[soulSpawner]`), which is where every Soul
  Spawner number already lives and is sent to players. Other option: the common config file.
- **Recipes:** picked shaped crafting, a Wyvern Core in the middle with Draconium Ingots and the card's own items.
  Other option: fusion recipes per tier.
- **Quest:** one quest (Speed and Count cards) after the Wyvern Soul Spawner. Other option: one quest per card.

### Tests (#313)

- Unit: `SpawnerUpgradesTest` (defaults, no cards = the tier, slots and one of each, each card's effect, cost rounding,
  No Player / Light only where the server asks, balance).
- GameTests (`SpawnerUpgradeGameTests`): Speed turns a fixed 40-tick wait into 30 and Count a batch of 4 into 5 with
  the +50% OP paid; Range spawns past the 9x9 area and never past 13x13; a server player check says "no player in
  range" and spends nothing, Range doubles it, No Player spawns; spawn rules on over glowstone say "too bright" and the
  Light card spawns; slots (Wyvern 2, one of each, the menu's slots refuse a second card and someone not on the team);
  save and load, the item (no items dropped) and a kit; an old save and an old item have no cards and the tier's
  numbers. Each spawning test has its own spawn budget (`SoulSpawnerTile.ownBudget`), so the other tests of the same
  tick can't change its counts.
- `soul_spawner_cap_pauses_and_resumes` was flaky (one run made 0 after two pigs went): it now has its own spawn
  budget too and tries until a spawn makes mobs.

### Owner checks in game (#313)

1. The screen: the Upgrades row with five slots, red bars on the ones the tier lacks (Wyvern 3 of 5 barred), "2 of 5
   work", the player inventory below; it fits at GUI scale 2 and 3, both themes, both fonts.
2. Put in a Speed card (drag, and Shift-click from the inventory): the card's "Each spawn" rate and "Cost a mob" go up;
   the countdown is shorter. A second Speed card is refused. A card on a barred slot is refused.
3. Count card: more mobs each spawn (15 at Wyvern), the cost row up.
4. Range card on a Draconic spawner: mobs land up to 6 blocks out; Info shows 13x3x13.
5. Break the spawner: no cards drop; the item tooltip lists "Upgrades: Speed, Count"; place it: the cards are back.
   Use a kit on it: the cards stay.
6. Someone not on the owner's team can't take cards out or put them in.
7. Server config: set `playerRange = 16` on a tier and walk away: "Waiting (no player in range)"; come back: it spawns;
   a No Player card lets it spawn with nobody near. Set `ignoreSpawnRules = false` and use a zombie soul in daylight:
   "too bright"; the Light card fixes it.
8. Jade: "Upgrades: Speed, Count". The item tooltip's "waits at n" shows a cap set on the screen.
9. JEI pages and recipes for the five cards (with the `soulSpawner` switch on), the guide's Upgrade cards section, and
   the quest after the Wyvern Soul Spawner. The card icons (own art).
10. An old world's spawner: no cards, spawns as before.
