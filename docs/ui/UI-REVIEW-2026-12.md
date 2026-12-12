# UI and block review (December 2026)

Owner-led review of every DA block for consistency, clarity and purpose. Umbrella: **#65**. Issues **#85 to #141**.
No code was written during the review; this file is the hand-off for the work. Screenshots used in the issues live on
the `issue-images` branch (`ui-2026-12/`), not on `main`.

Earlier style work: `docs/ui/STYLE-CHECK.md` (320x240 fit, tooltip on every control, status message on every click,
toggles green / grey + red corner) and the shared helper `ScreenKit`. Build on both.

## Rules decided by the owner

Apply these to every screen, new ones too.

1. **Same action, same icon** on every screen (redstone, locate, power, auto, push, copy / paste / reset, beams, ...): #115. Same tab type, same tab icon: #94.
2. **Side buttons** like the Rift Vault's gear: **Info** (what it does, its numbers, quick start, hidden controls), **Settings** (copy / paste / reset, theme toggle, looks-only toggles such as Beams, rarely used options), **Permissions** (owner / team / public, locks): #86. The header is the title only: #100.
3. **Blocks that take any item keep the player inventory** on their screen (drag in / out; future items for the slot just work). Never remove it to save space.
4. **Keep the art** (textures, models) of anything merged or removed; only code, registrations, recipes and lang go.
5. **Renames change the shown name only.** Block / item ids and saved data stay so placed blocks keep working.
6. **New tiers never renumber saved tiers** (add Drake without shifting Wyvern / Draconic / Chaotic), with a test that old blocks keep their tier (#116, #121).
7. **Nothing is lost on load** when a slot or block goes away: items drop or move, settings map to the nearest new option.
8. **Creative blocks match the normal block, just infinite** (#128).
9. **Tier ladders keep lower-tier abilities** (e.g. Compact Generator fluid tiers keep item fuel, #117).
10. **DA upgrades build on the DE block** where one exists (Transfuser → Rift Charger #108, DE Generator → Compact Generator, DE Mob Grinder / Celestial / Dislocator Pedestal → DA tiers).
11. **Charging items belongs on the Rift Charger and DE's Energy Transfuser**, not on other blocks (#95, #117).
12. **Sensor watches the world, Monitor watches energy** (#118, #107).
13. Notifications that reach other players are **off by default** (Rift, Celestial done).
14. **Break time by tier from two tables**: crystals 3 / 5 / 8 / 12, machines and storage 5 / 8 / 12 / 20 (Chaotic blast-proof); every tiered block needs a pickaxe (#142).

## Shared parts to build first

Most block issues just say "use the shared X". Building these first makes the per-block work small.

Each part has its own class in the shared package `dev.restjack.draconicascension.ui` (#144, next to `ScreenKit`),
so sessions can build parts side by side. A class starts as an empty stub with a doc comment naming its issue; the
part's issue fills it in. New parts add a class there (rules in the package's `package-info.java`, checked by
`UiPackageTest`). Example screen using the package: the crystal light shape picker (`LightShapeScreen`).

| Shared part | Issue | Class (in `ui`) | Notes |
|---|---|---|---|
| Side buttons (Info / Settings / Permissions), header | #86, #100 | `SideButtons`, `Header` | theme toggle and Beams in Settings |
| Icons per action, tab icons | #115, #94 | `UiIcons` | one sprite sheet, one on / off style (done; [ICONS.md](ICONS.md)) |
| Sides picker | #87 | `SidesPicker`, `SidesPopup`, `SideControl`, `SideFrame`, `SidesIso`, `SideRowFit` | Vault-style rendered block; new side options match it (done: STYLE-GUIDE section 3, "Sides"); `SideRowFit` (#288): the list rows' columns, one cut for every row |
| Number input | #88 | `NumberInput`, `NumberBox` | Click 1 / Shift 10 / Ctrl 100 / Ctrl+Shift 1000; item counts 1 / 16 / 64, Ctrl+Shift to max / min; click to type (model: Creative Rift Void Crystal input "2.5M") |
| Redstone control + redstone output | #98, #123, #148 | `RedstoneControl`, `RedstoneOutput`, `RedstoneOutputPicker` | Always on / With signal / Without signal / Always off; optional Pulse and block extras; separate output picker (built in #123 on the Core Monitor; #148 moves the other blocks) |
| Alerts | #123 | `Alerts` (plain Java), `AlertSender` (server) | chat / toast / sound / team, a Test per way, once per turn to bad; Core Monitor first, then #107, #96, #113 |
| Chat and action-bar lines | #133 | `Feedback` (kinds = the `CommandFeedback` colours) | action bar for short feedback, chat "[Name] ..." only for what is worth keeping, nothing to other players by default; [MESSAGES.md](MESSAGES.md), `FeedbackTest` |
| Number format | #99 | `NumberFormat` (plain Java) | up to 3 significant digits, OP/t everywhere |
| Status box | #101 | `StatusBox`, `StatusState` and `StatusLine` (plain Java) | state only; green working / amber waiting / red stopped; pop-up or fixed line |
| Locate | #91 | `LocateButton`, `LocateMarks` (world side), `LocateWaypoint` (plain Java) | eye icon, 30 s, click again to stop, chat waypoint; STYLE-GUIDE section 3, "Locate" |
| Flow words | #92 | (lang only) | Sent / Received for totals, In / Out for rates |
| Box-area picker | #109 | `BoxPicker` | in-world outline; "front of face" anchor for the Mob Grinder |
| Filter editor | #120 | `FilterEditor`, `FilterList` (plain Java) | base: Rift Vault filter; used by the Rift Vault and Rift Magnet, Sensor syntax shared (its screen moves with #118); STYLE-GUIDE section 3, "Filters" |
| XP panel | #125 | `XpPanel`, `XpMath` (plain Java), `XpTanks` (server) | tank bar, levels and points, Take / Store (Click 1 level, Shift 10, Ctrl all), liquid XP and comparator lines; Mob Grinder and Rift Magnet; STYLE-GUIDE section 3, "XP tanks" |
| Break-time table | #142 | `BreakTimes` (plain Java) | crystals 3 / 5 / 8 / 12, machines 5 / 8 / 12 / 20 |
| Channel screen | #93, #85 | `ChannelList`, `ChannelMembers`, `ChannelPicker`, `ChannelRows`, `ChannelRoles`, `ChannelJoin` (plain Java, #85), `AuditLog` (server log) | Rift channels only; joined marker; channel logs off screens, server log behind a switch (off by default, on for Celestial) |
| Tooltips, cut-off names, colour-only status | #104, #103, #102 | `KeyHints` (key hint lines, #104), `Texts` and `TextTrim` (trim with "...", full text on hover, #103), `StatusState.icon` and `StatusBox.paint` / `prefixed` / `word` (state icon before every coloured state, #102) | ✔ / ⌛ / ✖ before each coloured state line; `StatusColourTest` |
| Jade wording | #105 | `compat.JadeLines` (stored, flow, owner lines) | same words as the screens; screen lang keys reused; `JadeWordsTest`; STYLE-GUIDE section 3, "Jade" |
| Jade coverage | #138 | `compat.JadeLines` (state, owner with details, redstone output, colours) | a provider on every DA block or a reason; one line order; [JADE.md](JADE.md); `JadeCoverageTest` |
| Settings on broken blocks | #106 | `SavedSettings` (plain Java) | all blocks keep settings on the item; one "Saved settings: ..." tooltip line; list in STYLE-GUIDE section 3 |
| Capacitor slot labels | #112, #114, #124 | `SlotRole` (plain Java) | **Battery** when drained, **Upgrade** when it multiplies; icons `ui/slot_battery`, `ui/slot_upgrade` (done in #112, Solar Crystal) |
| Owner and team check | #14, #135 | `team.TeamAccess.who` and `team.TeamRules.Who` (plain Java; in `team`, not `ui`, since it is server logic) | owner / team / FTB ally / op worked out once; every block's rules in [TEAMS.md](TEAMS.md) |
| Window panel for plain vanilla screens, 320x240 rule | #144 | `Panel` | Brandon's Core screens keep their own background |
| Sounds | #140 | `UiSounds` | one click (Brandon's Core's), one alarm bell, a repeat gap for machines; every sound listed in [SOUNDS.md](SOUNDS.md) |
| Screen font, base screens | #79 | `UiFont`, `DaScreen`, `DaContainerScreen` | the smooth / pixel font choice (client option "Smooth screen text"); every screen extends one base class |
| List box colours | #177 | `ListColours` | list, graph and stats boxes follow the light / dark theme; dark keeps the old near-black box; a screen's own accents go through `ListColours.on` (darkened on light); `ListColoursTest` |
| Scroll mark | #179 | `ScrollMark` | the thin bar on hand-drawn lists (Portal Pedestal Portals, Points, Add; Portal Tablet Points); `GuiList` lists keep `vanillaScrollBar`; `ScrollMarkTest` |
| Screen clock | #282 | `ScreenClock` (plain Java) | the one time source for screen animations and timers; real time in play, fixed while the screen export runs, so shots are byte-identical; `ScreenClockTest` checks no screen code reads the raw clocks |
| Live item icon | #382 | `LiveItemIcon` | draws a 16 px item icon; the compass, recovery compass and clock (pictures that read the live world) are a fixed frame of their texture while the screen export runs, the real item in play; wheels and the gadget wheel middle use it; `LiveItemIconTest` |
| Wrapped tooltips | #370 | `WrappedTooltip`, `TooltipWidth` (plain Java) | long tooltip lines wrap at 200 px or the room beside the mouse, then the vanilla positioner flips them at the edge; first used on the Decorative Crystal picker; `TooltipWidthTest` |
| First-draw hook | #408 (from #405, #410) | `FirstDraw`, `FirstDrawSpot` (plain Java) | for parts DA adds to a Brandon's Core screen it doesn't own (Draconic's): runs a job on the window's first draw, when the screen's queued parts are in place; its 1 x 1 box stays on the screen (a 0 x 0 box is never drawn); used by the Laser Drill module guide and C-screen hint |

Built so far: `FilterList` and `FilterEditor` (#120), `Panel`, `Header` (vanilla screens), `StatusBox` (one or two lines, 2 s click message), `StatusState` and `StatusLine` (#101: green working /
amber waiting / red stopped on every block screen's state line), `Texts` and `KeyHints` (#104), `SavedSettings` (#106), `RedstoneControl` and `RedstoneButton` (#98); `RedstoneOutput` and `RedstoneOutputPicker` (#123, Core Monitor; #148
moved the Crystal Network Monitor, Sensor, Rift Meter alarm and Portal Pedestal); `Alerts` and `AlertSender` (#123, Core Monitor). `BoxPicker`, `BoxArea` and `BoxOutline` (#109; Field Crystal, Rift Charger, Rift Magnet). `XpPanel`, `XpMath` and `XpTanks` (#125; Mob Grinder, Rift Magnet). `ChannelList`, `ChannelMembers`, `ChannelPicker`, `ChannelRows` and `ChannelRoles` (#93; Rift Crystal Link and Channel pages, pick page for the Rift Charger, Compact Core storage and Rift Vault push card); `ChannelJoin` (#85; the joined marker and the "join / leave MyNetwork" words); `AuditLog` (#93, #122; `[auditLog]` in the common config). Brandon's Core screens still use `ScreenKit` and `GadgetView` until a part's issue
moves them.

## Block decisions

| Block | Issue | Decision |
|---|---|---|
| Rift Crystal | #85, #89, #90, #95 | joined marker; priority wording; **wireless redstone removed**; item slots, chat alerts and Energy Core section removed |
| Rift Meter | #107, #96 | **merged into the Monitor** (one block; done in #107); its chat alerts are the Monitor's shared alerts |
| Rift Charger | #108 | Drake recipe built on DE's Energy Transfuser; Transfuser-style 4 charge / discharge slots; one fee model; Link Card stays |
| Field Crystal | #110 | power only; **oxygen and food move to the Ward Crystal** |
| Ward Crystal | #111 | review later; gains oxygen and food; tier colour + status glow (#97) |
| Solar Crystal | #112 | tab row = pages only; wording; capacitor = Upgrade |
| Crystal Catalyst | #113 | renamed **Crystal Network Monitor**; the one place that reads a network (#10 shows it remotely) |
| Fusion Conductor | #114 | labelled toggles, recipe lock label, injector view empty state, lang keys to DA namespace |
| Compact Energy Core | #116 | **Drake tier** 4M OP, 64k OP/t, built on DE's Energy Core |
| Compact Generator | #117 | items and fluids on every tier; **charge slot removed** |
| Sensor | #118 | family named "Sensor"; Rift channel send and energy level removed |
| Chaos Crux / Feeder / Summoning Crystal / Rift Terminal | #119 | Feeder → **Chaos Planter Feeder**; Terminal → **Vault Terminal** |
| Rift Magnet | #121 | **Drake tier** reach 4, XP 10,000 |
| Celestial Manipulator | #122 | "Weather lock" name everywhere; Strength table; look with #72 |
| Core Monitor | #123 | base of the Monitor family; owner + team; its alerts are the shared model |
| Dislocator Pedestal | #124, #84 | renamed **Portal Pedestal** (done); empty-pedestal hint (done); cables count for the orb (done); Settings / Permissions split waits for #86 |
| Mob Grinder | #126 | crystal links + Rift channel power; "Drake (DE's Mob Grinder)" label |
| Trophy Pedestal | #127 | owner lock, spin toggle |
| Creative crystals | #128 | one Creative Rift Crystal with Source / Void |
| Decorative lights | #129 | inverted blocks removed (old ids stay as hidden blocks, load in inverted mode); one redstone mode on every light |
| Rift Vault | #130 | reference screen; Locate eye on the vault list; Rift Tablet → **Vault Tablet** (done in #131); message choice DA-wide (`[screens] messages`); Controls card; one "Draconic Ascension" key group (`ui.DAKeys`) |

## Still open

- **Ward Crystal tweaks:** owner to add to #111.
- **Wrap-up passes:** commands #132, chat #133, config files #134, teams #135, guide #136, JEI + creative tab #137,
  Jade coverage #138, advancements + quests #139, sounds #140, wiki + site #141.

Item review (#131, done): every item stays and keeps its purpose; nothing merges. Shown names: Rift Tablet →
**Vault Tablet**, Rift Colour Key → **Vault Colour Key**, the scythe family is **Scythe** (the Draconic tier keeps
"Draconic Scythe"); ids stay. Item tooltips that said "Right-click a ..." now say what the item does and end with a
`KeyHints` line (Dimensional Upgrade, Injector and Vault Upgrade Kits, Vault Colour Key, Vault Tablet pairing). The
Looting module names the lowest scythe it fits. The Link Card stays (#108).

Decided by the owner on 2026-12-07 (no longer open):

- **Crystal status glow (#97):** every crystal keeps its tier colour; a small core glow shows status (steady running,
  pulsing amber low power, none off), and Jade says it in words.
- **Rift Meter → Core Monitor merge (#107):** merge into one Monitor block (Energy Core, Compact Core or Rift
  channel); old Rift Meters load as a Monitor; Phase 3 after #123; keep the Rift Meter's art.
- **Dislocator Tablet name (#124):** shown name **Portal Tablet**; item id and saved data stay.
- **Inverted lights (#129):** option A, old inverted-lamp ids stay as hidden blocks (no tab, no recipe) and load in
  the inverted mode, so old builds behave as before.

## Phases (GitHub milestones)

Every review issue has the label `ui-review`, a type label (`shared-part`, `block`, `migration`, `wording`) and a
milestone. Issues with `needs-decision` or `later` are not for sessions to start. Each issue that depends on others ends
with a **Blocked by:** line; start an issue only when everything it names is closed.

| Milestone | Issues | Notes |
|---|---|---|
| Phase 0: groundwork | #143 style guide + word list, #144 shared widget package, #145 migration helper | #143 first: writing only, no game; #144 after it; #145 any time |
| Phase 1: shared parts | #86, #87, #88, #91, #92, #93, #94, #98 to #106, #109, #115, #120, #125, #142, #146, #147 | one part per session; parts live in their own files (#144), so sessions can run side by side |
| Phase 2: removals and merges | #90, #95, #110, #117, #118, #128, #129 | each uses #145; ship together in one release with "Removed / changed" notes |
| Phase 3: new tiers and block passes | #84, #85, #89, #107, #108, #112, #113, #114, #116, #119, #121 to #124, #126, #127 | per block, using the shared parts; #107 after #123 |
| Phase 4: names and docs | #82, #136, #137, #139, #141 | #82 (GuideME only) before #136 |
| Later | #96, #97, #111, #130 to #135, #138, #140 | parked (#97 is decided; built with the crystal passes) |

**Waiting on the owner (`needs-decision`):** Ward tweaks (#111). Decided 2026-12-07: #97, #107, #124, #129 (see
"Still open").

**Watch for:** `RiftScreen` is one large file touched by #85, #89, #90, #93 and #95: run those one at a time (or split
it into page files first). Removals may be in use on live servers: migrations must cover every placed block and item.

## How to work an issue

1. Pick the lowest open phase; inside it, an issue whose **Blocked by** issues are all closed and that has no
   `needs-decision` / `later` label. Read this file, `docs/ui/STYLE-CHECK.md` and `docs/ui/STYLE-GUIDE.md` (look, icons, word list, number steps, break times).
2. One issue per branch. Keep the change to that issue; note anything else you find as a comment or a new issue.
3. Follow the owner rules above (keep art, shown-name-only renames, no tier renumbering, nothing lost on load,
   inventory stays on item blocks).
4. Build with JDK 25 and run the unit tests and GameTests (`gradlew build runGameTestServer`). Add tests for new
   logic and for every migration. Migrations (removed blocks, slots, settings, new lower tiers): [MIGRATIONS.md](MIGRATIONS.md).
5. When a feature switch or default changes: `FeatureSwitchesTest`, `docs/FEATURES.md`, guide pages, quests and
   `WhatDaAddsGuideTest`.
6. For screen changes, export the screen before and after (screen export / `*Shots` classes) and put both in the PR.
7. Tick the issue's checkboxes; close it with a comment saying what changed and what was left out.
8. Commit messages and PRs carry no AI attribution. Pushing, merging and releasing only with the owner's OK.

## Suggested order

1. Shared parts (table above), starting with side buttons, icons, number input, redstone, status box.
2. Removals and merges that change saved data (#90, #95, #110, #117, #118, #128, #129), each with its load migration and tests.
3. New Drake tiers (#116, #121).
4. Per-block screen passes, using the shared parts.
5. Renames, then the guide / JEI / quests / wiki passes (#136, #137, #139, #141) in one go.

Every change: `FeatureSwitchesTest`, `docs/FEATURES.md`, guide pages, quests and `WhatDaAddsGuideTest` follow
feature and default changes.
