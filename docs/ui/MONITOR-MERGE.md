# Monitor merge: Rift Meter + Core Monitor (#107, with #96)

Owner decision (2026-12-08): merge. One **Monitor** block; what you link it to sets what it watches: an Energy Core, a
Compact Energy Core, or a Rift channel. One screen with the same pages for every kind: values, alarms, redstone out,
alerts. Old Rift Meters load as Monitors set to Rift. Chat alerts for channels (#96) are the Monitor's shared alerts.

## Plan

1. **Block**: the Core Monitor block (`core_monitor`, its tile and saved data) is the Monitor. Shown name **Monitor**.
   A new saved byte `watch` says what it watches: 0 Energy Core (every monitor saved before), 1 Compact Energy Core,
   2 Rift channel. Linking sets it: a Crystal Binder that saved an Energy Core or a Compact Energy Core (Shift-click
   the core), or a channel picked on the Control page (the shared channel list, #93).
2. **One set of values**: every kind fills the same synced numbers (stored, capacity, in, out), so the wall screen,
   Jade, the computer peripheral and the redstone output work for all three. A Rift channel's numbers are its store
   (the Compact Cores on it) and its flow.
3. **Alarms** (Alerts page, right column): "Warn below" and "Alarm below" (%) for every kind. Energy Core: also
   stabilizers and core off. Rift: also flow below, a member offline, no source, and **someone joined** (new, #96,
   off by default). A bell at the block while the alarm rings (was the Meter's sound), for every kind.
4. **Alerts** (Alerts page, left column): the shared ways (chat, toast, sound, team, each with a Test, #123) for every
   kind. Each condition alerts once when it turns bad (`Alerts.Edge`); "someone joined" alerts once per new member.
5. **Redstone** (side button): one output table for every kind, saved ints keep their meaning: Off, Fill level,
   On below alarm, On while full, On while draining, and new **On while the alarm rings**. A comparator output (fill
   level; a Rift Monitor picks Store / Flow / Members online like the Meter). The Meter's redstone control stays as
   "Alarm works: Always on / With signal / Without signal / Always off" for every kind.
6. **Old Rift Meters**: the `rift_meter` block id stays registered, hidden (no tab, no recipe, no JEI), with its tile.
   `LoadMigrations` swaps a placed one for a Monitor when its chunk loads, and the Meter's tile hands its data to the
   Monitor's tile (new `Migrations` handover line, used through `LoadMigrations.convert`). Kept: channel, alarm
   conditions, bell, redstone control and output, comparator choice, owner. The old member entry leaves the channel
   (a Monitor watches a channel; it is not a member). The `rift_meter` **item** id is an alias of the Monitor item,
   so items in chests and inventories load as Monitors; one with saved settings carries them and starts on Rift when
   placed. GameTests for both. #172: the Meter's own screen code (the Rift screen's Device page) is gone; clicking an
   old Meter before its swap swaps it at once (GameTest), so nothing opens that screen any more.
   #173: its server side is gone too (no Meter state or actions in `RiftUi`; a Meter is not a Rift screen target,
   GameTest) and the Meter-only screen words left the lang file.
7. **Art**: the Rift Meter's textures, models and blockstate stay in the repo.
8. **Text**: lang, one guide page (Monitor, the Rift Meter page goes), quests (the Meter quest now asks for a Monitor,
   same id so progress stays), Jade (#138 order), JEI search aliases "Rift Meter" and "Core Monitor" (`OldNames`),
   MESSAGES / SOUNDS / JADE / COMMANDS / TEAMS tables, release notes for players and server owners.

## Picked for the owner

| Question | Picked | Other options |
|---|---|---|
| Shown name | **Monitor** | Energy Monitor; keep "Core Monitor" |
| Is a Rift Monitor a channel member? | No: it watches, like a Rift Charger draws. Old Meters leave the member list; "member offline" counts the other members. | Keep it a member (it would show on the Network page) |
| Facing of an old Meter | The first of north, east, south, west with open space in front and no same-facing Monitor beside it (so two old Meters never join into one screen) | Always north |
| Store-low % of the Meter | Becomes the Monitor's "Alarm below" (one level for every kind; 0 = off) | A Rift-only level |
| Meter's sound | The Monitor's **Bell** (every kind) | Rift only; drop it |
| Meter's redstone control | Kept for every kind: "Alarm works" Always on / With signal / Without signal / Always off | Drop it (it confused, #107) |
| Meter's alarm output | New shared option "On while the alarm rings" (saved 5) | Rift-only table |
| Meter's comparator modes | Kept on Rift Monitors; other kinds read fill level | Drop the comparator |
| Alert ways for old Meters | None on (they never chatted); new Monitors start with chat + toast as before | Chat + toast for all |
| "Someone joined" | One alert per new member, off by default | |
| Compact Core link | Shift-click it with a Crystal Binder, like an Energy Core | Pick from a list |
| Switches | Energy Core watching still follows Draconic's `coreMonitor` switch; Compact and Rift always work. Recipe: `machines` and (`coreMonitor` or `rift`) | Recipe on `machines` only |
| Settings on a broken Monitor | A Rift Monitor keeps its channel and alarms on the item (as the Meter did); core kinds still don't (the open SavedSettings question) | |
| Pages per kind | Display, Control, Alerts for all (Control = the channel on Rift); Pylons and Stats for Energy Cores only | |
