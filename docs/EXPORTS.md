# Render exports (dev tools)

Two tools in the mod record what the game draws, for the wiki: the **shape export** (block renderers' geometry, frame
by frame, for the 3D viewer) and the **screen export** (pictures of the mod's screens on sample data). Both do nothing
in normal play. Nothing here changes gameplay.

The client FPS bench (#223) is built the same way (dev client, watchdog script, does nothing in normal play): see
`docs/BENCH.md` and `tools/run_client_bench.py`.

## Dev client with a watchdog (use this from scripts and sessions)

`python tools/run_client_export.py` (JDK 25 in `JAVA_HOME`) does the steps below for the screen export and guards the
run: it refuses to start while another Minecraft runs, copies DE, Brandon's Core, CCL, Quack and Jade from `libs/` into
`run/client/mods/` (`runClient` loads nothing from `libs/` by itself, so without them the game stops at "Error loading
mods"; older versions of those jars already in `run/client/mods/` are removed first, #389, other mods there stay), and
kills the client when the log shows a load error or crash, stops moving for `--stall` seconds (default 240)
or the run passes `--timeout` (default 1200). `--only <prefixes>`, `--shapes`, `--extra jei`. Exit 0 only when the
export ran; per-shot errors are listed at the end, and any shot error makes the run exit 1 (#410). `--self-test` checks the log rules and the flags.

**Hidden run (#274).** `python tools/run_client_export.py --hidden` (opt-in; the visible run stays the default) keeps
the game window out of the way so the owner can keep working:

- The script sets `DA_EXPORT_HIDDEN=1` for the client and turns FML's early loading window off for this run only
  (`earlyWindowControl = false` in `run/client/config/fml.toml`; the file is put back afterwards, also after a kill).
  Mod code cannot run before a window exists, so the early loading window could not be hidden.
- In the game (`HiddenExportWindow`, only with that variable and a request file there): right after the window is
  made, focus-on-show is turned off and the window is hidden; if it stays visible it moves far off-screen. It is never
  minimised (a minimised window has a 0x0 framebuffer). Expect at most a short flash when the window is first made.
- Shots are drawn into the game's main render target, an offscreen texture held at 1280x720 whatever the hidden
  window's size, and read from there, so the pictures match a visible run. No pause on lost focus, no AFK frame-rate
  cap and no vsync while hidden. The watchdog works the same (it reads the log, not the window).

**Watchdog test (#282).** `python tools/run_client_export.py --hang --stall 30` (dev only) sets `DA_EXPORT_HANG=1`: the
screen export logs `Screen export: hanging on purpose` and stops before its first shot, so the log stands still. About
30 s later the script must print `Stopping the dev client: log unchanged for 30 s (stuck)` and exit 1. The flag only
counts while a request file is there (never in normal play). The stall clock starts when the run's log first appears,
so a slow Gradle start is not a stall (`--timeout` covers that).

**Client smoke checks (#384).** After the game quits, the export also fails on a new crash report
(`run/client/crash-reports/`) or JVM crash file (`hs_err_pid*.log`), a non-zero exit of the game, or an ERROR / FATAL
log line from DA (its logger, a message naming `draconicascension`, or a stack trace through a DA class). A failed shot
is listed as a shot error (it fails the run, see above). `--no-smoke` skips these checks. The export does not run the in-game smoke run
(title screen, a world, back); that is `python tools/run_client_bench.py --smoke` (docs/BENCH.md).

**Same pictures every run (#282).** The title panorama behind the shots normally turns with real time; in the screen
export it is drawn at a fixed angle, so two runs of one build (hidden or visible) give byte-identical PNGs. Screen
animations (pulses, flow dots, the energy bar's shine, spins, flash timers) read one clock, `ui/ScreenClock`, which
stands still while the export runs (and is the real time in play). Screen code must not read `System.currentTimeMillis`,
`TimeKeeper`, a level's game time or the partial tick directly; `ScreenClockTest` checks this. The export also pins
Brandon's Core's tick counter and `Util.getMillis` while each screen draws, keeps `Util.getMillis` fixed until each
shot's frame is fully drawn (the enchant glint on item icons reads it then), and puts every animated atlas sprite (lava,
water) back to its first frame before each frame is drawn, since a hidden run does a different number of client ticks
than a visible one. All of this only runs while the screen export is on (request file found) and a shot is on screen.

**Crop (#282).** Each picture holds the screen's window plus a 4 GUI pixel margin, widened for a side-button tab and
for any open Settings or Info window (an Info window can grow past the block window, #232).

## How to run them

1. Put a request file in the game folder:
   - dev client (`gradlew runClient`): `run/client/`
   - a normal game: the instance folder (the one with `mods/` and `config/` in it)

   | File | Export |
   |---|---|
   | `shape-export.request` | shapes |
   | `screen-export.request` | screens |

2. Start the game. At the title screen the export runs, deletes its request file, and the game quits by itself.
3. The files are in the same folder:
   - `shape-export/<name>.json` + `<name>.bin` for each model
   - `screen-export/<name>.png` for each screen shot

**Which ones.** An empty request file exports everything. Otherwise write name prefixes, one per line: only names that
start with one of them are exported. For example a `shape-export.request` with

```
dislocator_pedestal
rift
```

exports the nine pedestal files (five pedestals, four portal panes) and `rift_crystal`. `dislocator_pedestal_portal`
alone gives the four portal panes; on the screen side, `compact_generator_` gives all eight generator shots (`_drake`,
`_wyvern`, `_draconic`, `_chaotic`, `_settings`, `_info`, `_control`, `_control_waiting`). Prefixes are case-sensitive; blank lines are ignored.

**Both at once.** With both request files there, the shapes are written first (the game stays open), then the screen
shots, then the game quits.

The screen export sets a 1280x720 window at GUI scale 2 while it runs (hidden run: see above). If it stops halfway, the log (`logs/latest.log`,
lines starting `Screen export` or `Shape export`) says which shot or model failed.

## Shape export files

| Name | What |
|---|---|
| `rift_crystal` | Draconic Rift Crystal, online, flow 5, with the portal plane per frame and the beam |
| `mob_grinder` | Draconic Mob Grinder: swords striking a sample mob 2 blocks out; kill zone in `area` (the body is a plain model) |
| `dislocator_pedestal_drake`, `_wyvern`, `_draconic`, `_chaotic` | Portal Pedestal (job 14): the orb, claw tips and beams, gauge bar, floor ring and spot markers, filling, idle, default circle (the stepped body is a plain model; the decorative Dislocator and the halo are Draconic's art and left out) |
| `dislocator_pedestal_draconic_active` | Draconic Portal Pedestal with a portal open |
| `dislocator_pedestal_portal_drake`, `_wyvern`, `_draconic`, `_chaotic` | A Riftglass portal pane at the tier's default width, loading (swirl, no picture), facing +z; 48 frames (the swirl's cycle). Drawn with one fixed vertex layout: the swirl is still (its second layer doesn't scroll; uv and colour are frame 0's), only the loading band sweeps up; a band half at the pane's end is a zero-height quad |

Every model is 200 frames at 1 tick each (10 s) unless it says otherwise; the loop may jump a little at the end.

- `.bin`: float32 little-endian x, y, z per vertex, every batch in order, frame after frame (block space, 0..1 is the block).
- Every frame must have the same batches, in the same order, with the same vertex counts, because uv and colour are
  stored once. A model that would change them fails (the log says which batch and frame), and its `.bin` and `.json`
  are deleted, so a failed model leaves no file.
- `.json`: the model's own fields first (block, tier, ...), then `frames`, `ticksPerFrame`, `batches` (render type,
  vertex count, uv and colour per vertex), any per-frame arrays (`portalMatrix` for the Rift Crystal), then the rest
  (`portalRadius` and `beam` for the Rift Crystal).
- The Rift Crystal files keep the exact format the viewer page already reads.
- The grinder's swords are UVs 0..1 on `sword_draconic.png` (Draconic Ascension's own texture).

## Licence: what may go on the public site

- **Not public:** `rift_crystal` contains Draconic Evolution's models. Draconic Evolution's licence does not allow
  publishing them: use it in the private viewer only. The public viewer keeps its stand-ins.
- **Public is fine:** `mob_grinder` (since issue #70 its swords are Draconic Ascension's own) and the
  `dislocator_pedestal_*` files are all Draconic Ascension's own geometry.

## Screen export files

Screen shots are named after their screen. The Rift Vault ones (job 19, run 2b; prefix `rift_vault`) are drawn on a
sample channel with vanilla items only:

| Name | What |
|---|---|
| `rift_vault_drake` | Drake vault (60 slots), opened at the vault: the grid with two kept slots (gold corner, one an empty ghost) and a no-sort slot (blue corner) |
| `rift_vault_chaotic` | Chaotic vault (180 slots, stacks x8), scrolled two rows down |
| `rift_vault_search` | Wyvern vault with the search `@mine log` (#281: no `#tag`, tags need a world): the logs show, the rest is dimmed (light wash on the light theme) |
| `rift_vault_craft` | Draconic vault with the crafting 3x3 shown in place of the channel box |
| `rift_vault_settings` | Draconic vault, settings tab (sides, export, scope, name, colours, whitelist button) |
| `rift_vault_whitelist` | Draconic vault, settings tab on the insert whitelist (5 of 18) |
| `rift_vault_remote` | Wyvern vault opened away from the vault (what the Vault Tablet will show): the settings tab has no controls |
| `rift_vault_remote_title` | The same page scrolled to its Screen card, so the "Channel name in title" row shows at GUI scale 2 and 3 (#296). The page scrolls to the card from its own layout, so the shot stays right when cards above it change |

Shots for single checks (#296):

| Name | What |
|---|---|
| `mob_grinder_filter_ids` | Draconic Mob Grinder, filter in its large view, with a known mob id (`minecraft:creeper`, green) and a mistyped one (`minecraft:creper`, red) typed in, for the id colour on both themes (#209) |
| `weave_io_items` | Draconic Weave I/O, Items tab: a Chest on the north side sends items in on red, that side picked; the side list's "Threads 0/8" footer (#285) |
| `weave_io_redstone` | The same I/O on its Redstone tab: a Redstone Lamp on top takes the blue channel's power, that side picked; the Chest side is greyed (no redstone) |
| `weave_io_energy` | The same I/O on its Energy tab (#327): a Draconic Compact Energy Core on the south side sends energy in on magenta, that side picked; with no Filter, Speed, More and the long rate ("1,280,000 RF/10 ticks") sit one slot left |
| `weave_io_settings_designs` | The same I/O (Items tab) with its Settings window open (#351, from #318): the Design rows read "Ore smelting · 3 sides · 0 threads" from the Crystal Binder, and the Saved designs row shows "5 / 8 saved" |
| `weave_io_saved_designs` | The same, with the Saved designs window open over Settings: five designs listed, the second ("Nether ore sorting floor", 24 letters, the longest a name may be) picked and in the name box; Paste, Rename, Delete, To card and From card usable |
| `weave_tap` | A Draconic Weave Tap facing a Chest (north), on its Items tab with that side picked: only the facing side is set; the side column has the Control tab (#487, #491) |
| `weave_design_card_icons` | The Weave Design Card's item icons (#351, from #318), blank and written ("Ore smelting"), each at 16 px in a slot and at 32 px with its tooltip line. Not a game screen: a small window made for the export |

The Weave I/O's 3D view reads the blocks around it from the world, so at the title screen (no world) it stays empty;
the side list, the picked side's rows and the status box carry the sample.

The Soul Spawner screen (#227, prefix `soul_spawner`), default config numbers. #314 added the card's Mob cap row and
the cap stepper in Settings. #313 added the Upgrades row (five card slots, red bars on the ones a tier lacks) and the
player inventory, so the window is taller (re-export all six):

| Name | What |
|---|---|
| `soul_spawner_running` | Wyvern Soul Spawner on zombies, 55% energy, running, the next spawn in 2.5 s; Mob cap "14 / 36"; no cards (2 of 5 slots work on Wyvern) |
| `soul_spawner_capped` | Draconic Soul Spawner on cows, the player's cap 30, waiting at it: Mob cap "30 / 30" (amber status) |
| `soul_spawner_no_power` | Chaotic Soul Spawner on skeletons, empty: "Low power" (red status) |
| `soul_spawner_upgrades` | Draconic Soul Spawner on zombies with Speed, Count and Range cards (3 of 5 slots work): 20 mobs a spawn, the faster rate and the higher cost a mob |
| `soul_spawner_settings`, `soul_spawner_info` | The Settings and Info windows open (Settings: the theme row and the Mob cap stepper at 24, "of 36 at most"; Info: the tier's numbers card and the Guide row) |

The Network Map (#10, prefix `network_map`) is drawn on the Crystal Network Monitor's sample network, run through the
real summary code; four Monitors in three dimensions:

| Name | What |
|---|---|
| `network_map` | Map tab, the sample network picked: crystals, links, the running dots, crystal and Ward chunks, one link past its range (dashed), one into an unloaded chunk (dotted); the stats card shows the network's totals |
| `network_map_crystal` | The same with the Draconic relay hub picked: its ring on the map, its numbers on the card |
| `network_map_warnings` | Warnings tab: the Monitor's alerts and the out-of-range link |
| `network_map_empty` | No Monitors loaded: the list's empty text |
| `network_map_no_tablet` | The answer when the player carries no Portal Tablet |
| `network_map_settings`, `network_map_info` | The Settings and Info windows open |

For the flat-look check (style guide 1b) export them in both themes, both fonts and GUI scale 2 and 3: request lines
`theme=dark` / `theme=light`, `font=pixel` / `font=smooth`, `scale=2` / `scale=3`, plus the prefix `network_map`
(eight runs). The Portal Tablet's shots (`tablet_points` and the other `tablet_` pages) show its new Map button in the side column.

The Crystal Laser Drill (#375; shots added by #390, prefix `laser`). No player and no server: each shot builds a drill
stack (70% energy, modules fitted as the GameTests fit them, the filter and drill settings in its data) and the screens
read it in place of the hand. The filter screen's menu returns that stack; the settings strip (#473) takes it through an
export-only constructor. The drill sits in the first hotbar slot.

| Name | What |
|---|---|
| `laser_filter` | Draconic drill (21 boxes, the last 6 locked) with the Filter module and nine more: 14 boxes named (junk on Void, diamond, emerald and lapis on Keep, a `#c:raw_materials` tag box and coal on Chest), "Other drops" on Chest, the Filter on; the first box (cobblestone, Void) picked |
| `laser_filter_settings`, `laser_filter_info` | The same with the Settings and Info windows open (Info: "14 / 21" boxes) |
| `laser_filter_no_module` | Wyvern drill (15 boxes) with no modules: the preset's six boxes under the grey wash and "no Filter module" in the status box |
| `laser_strip_dig` | #473: the settings strip above the hotbar (it replaced the V wheel) for the same Draconic drill, Dig tab: Mode (Area, its pattern drawn; picked), Size (the square drawn, "5x5 (max 9)"), Floor on. Top right the energy a swing. (The drill was saved 3 deep: it loads as 1, #473) |
| `laser_strip_items` | #473: the Items tab of the same drill: Filter (picked; its module's icon), Magnet, Chest and Tank "not linked", Fill (stone, its block as the icon), Light |
| `laser_strip_sound` | #473: the Sound tab: Hum 40%, Volume 60% (picked), Sounds on, and Undo when the export keeps digs ("-" here) |
| `laser_strip_dig_no_modules` | #473: the Wyvern drill with no modules in Tunnel mode: Mode (the ring picture), Size dimmed ("1x1", no AOE module; picked, so the info line says why), Length 32, Floor |
| `laser_strip_modules_none` | #473: the same drill's Modules tab: no tiles, the line "Fit modules with Shift + C to get more options." |
| `laser_strip_items_off` | #404 / #473: a Draconic drill with only Magnet, Light Placer and Fill Holes, Magnet and Fill switched off: their tiles dimmed (a click switches them on), Light on; Filter, Chest and Tank dimmed "-" (no module) |
| `laser_strip_modules` | #400 / #473: the Modules tab for the Draconic drill: AOE and the nine Laser modules as tiles with their real icons, all on (green) |
| `laser_strip_modules_chaotic` | #400 / #473: the Modules tab for a Chaotic drill with the full build: the row scrolled to its last kind (a "<" at the left), Ore Locate and Speed off (grey) |
| `laser_strip_modules_creative` | #401 / #473: the Modules tab of the Creative Laser Drill (every kind built in): all on but Silk Touch; top right "free" |
| `laser_strip_restore` | #467 / #473: the Restore tab for a Wyvern drill with a Restore module: Restore on, Material (picked; dimmed with a lock, the info line "Needs a Draconic drill or better."), Topsoil on, Layers 2, Mine ores on, Plants, Trees, Flowing and Area locked; Take out "-"; top right the store "Store: 0" |
| `laser_strip_restore_chaotic` | #467 / #473: the same tab for a Chaotic drill: every option open, Flowing and Area (#438) on; the row scrolled to Area (picked) |
| `laser_strip_restore_store` | #467 / #473: a Draconic drill with blocks in its filler store: Take out picked ("1,338 blocks"), Keep fill on beside it (#479), top right "Store: 1,338" |
| `laser_strip_restore_creative` | #471 / #473: the Creative Laser Drill as made: Restore "off" (grey; a click turns the module on) |
| `laser_strip_restore_plan` | #478: the Restore tab of a Draconic drill with Restore picked, the server's preview set by hand: top right red "8 short"; the info line (red) "Fills 49 blocks: 30 Dirt, 15 Grass Block, 4 Stone; you have 41 (store 20, inventory 21, Vault 0). 8 short." |
| `laser_module_guide_creative` | #401: Draconic's module screen for the Creative drill (the grid full of its built-in modules) with the module guide: each kind "Built in" (Silk Touch "Built in, switched off"), "Power: none" |
| `laser_config_hint` | #408: Draconic's item config screen (C) for the Draconic drill (its AOE settings listed), as it first opens (no resize): #395's line "More drill settings: hold V" just above the inventory part |
| `laser_config_hint_no_modules` | #408: the same screen for the Wyvern drill with no modules: the line shows here too |

The settings strip (#473) has no window: in play it sits over the world just above the hotbar, here over the title
panorama at the bottom of the export screen; the picture is the strip, 300 x 83. Both themes and fonts as for the other screens, e.g.
`python tools/run_client_export.py --only laser theme=light font=smooth`.

The shared channel pick page (#93; shots added by #391, prefix `channel_picker`), as the Rift Charger opens it
("Rift channel"). No block screen behind it: the page is drawn alone. The rows have the keys the server sends (name,
colour, Personal / Team / Public, member count); the channel names are made up.

| Name | What |
|---|---|
| `channel_picker` | "No channel" first, then six channels (Main Grid, Reactor Line, Nether Outpost, Storage Hall, Farm Ring, Spare Power) in Personal, Team and Public, member counts 1 to 128; the block is on Reactor Line, so that row has the "Joined" marker (#85) |
| `channel_picker_empty` | No channels the player may use and the block on none: only the "No channel" row (Joined), with the list's empty text under it ("No channels you may use: make one at a Rift Crystal.", #415) |

Both themes and fonts as for the other screens, e.g. `python tools/run_client_export.py --only channel_picker theme=light font=smooth`.

The Draconic Enchanter (#422, prefix `enchanter`) is drawn with fixed rows (no world: the live screen reads the item's
enchantments from the game's registries). Vanilla items only; the prices are the default config's.

| Name | What |
|---|---|
| `enchanter_chaotic` | Chaotic Enchanter, 60% energy, a Diamond Sword with Sharpness V: Sharpness picked at level VI (cap VII), the Price card with the OP from the buffer and the XP points from the player |
| `enchanter_merge` | Draconic Enchanter, 40% energy, a sword and an enchanted book: the merge card (2 enchantments raised, 1 left out for clashing) and its price |
| `enchanter_empty` | Wyvern Enchanter, nearly empty, no item: the status "Waiting (put an item or a book in)" |
| `enchanter_settings`, `enchanter_info` | The Settings and Info windows open (Info: the tier's numbers, the rules text and the guide button) |
| `enchanter_picker` | #433: the Chaotic one's drop-down list open under the name: Fire Aspect to Unbreaking to pick (Sharpness picked, "V" on the right), then grey Bane of Arthropods and Smite ("clashes") and Mending ("treasure"); the search box empty |
| `enchanter_picker_search` | The same list with "sh" typed in the search box: only Sharpness |
| `enchanter_working` | #434: the Chaotic one working on Sharpness VII, 40% paid: Cancel in place of Enchant, the progress bar right of the level, the Paid row |
| `enchanter_library` | #434: the library view open: every vanilla enchantment (curses left out), the learned ones lit with their level, the rest grey "missing", "Library: 9 of 41 learned" on top, "Fits item" off |
| `enchanter_library_fits` | The same with "Fits item" on (a diamond sword in): only what a sword can hold |
| `enchanter_jobs` | #465: the Chaotic one's Settings window with Auto on and three jobs: Sharpness V and Unbreaking III (learned, plain text), Smite V greyed (not learned); the price line under Add |
| `enchanter_jobs_add` | The same with the Add picker open under Add: the learned enchantments with their levels |
| `enchanter_sides` | #465: the Draconic one's Sides window open: top In, bottom Out, the other sides Off |
| `enchanter_auto` | #465: the Chaotic one with Auto on and working (Sharpness VII, 60% paid), a finished Diamond Pickaxe waiting in the output slot |
| `enchanter_drake` | #602: the Drake Enchanter, 60% energy, an iron sword with Sharpness III, Unbreaking II and Looting I: its list open, the three on it to raise, Fire Aspect, Knockback and Sweeping Edge grey ("item full"), Smite and Bane clashing, Mending treasure; Learn book greyed |
| `enchanter_drake_info` | The Drake one's Info window: up to the vanilla max, "3 at most on an item", Books "Can't learn them", 4M store, 16k input |

Both themes and fonts as for the other screens, e.g. `python tools/run_client_export.py --only enchanter theme=light font=smooth`.

The Repair Station (#421, prefix `repair_station`), default config numbers:

| Name | What |
|---|---|
| `repair_station_drake` | #602: repairing an iron pickaxe at 3/5 damage: a point every 4 ticks (5 a second), the Drake price (125%), the store 3/5 full |
| `repair_station_wyvern` | Repairing a diamond pickaxe at 3/5 damage: the state with its speed, the next point and the energy to finish, the store 3/5 full |
| `repair_station_draconic` | A netherite sword at 2/5 damage, waiting for energy (900 OP stored) |
| `repair_station_chaotic` | An undamaged elytra waiting in the output slot (#436): "Done (take it out)", the input free, the comparator signal on |
| `repair_station_empty` | The Wyvern station with nothing in the slot: no durability bar, "-" in the stats card |
| `repair_station_settings`, `repair_station_info` | The Chaotic one's Settings and Info windows (what it skips, the redstone output, speed, base price, store, what it takes) |
| `repair_station_passed` | #436: a Wyvern station that passed a damaged netherite pickaxe straight to the output ("Passed on (needs a higher tier)"), the input free |
| `repair_station_sides` | #436: the Draconic one's Sides window (the shared 3D sides picker): top In, bottom Out, north Off, the rest Both |

Both themes and fonts as for the other screens, e.g. `python tools/run_client_export.py --only repair_station theme=light font=smooth`.

The Disenchanter (#499 step 1, prefix `disenchanter`), default config numbers. The export has no world, so the
enchantments come from the vanilla registry lookup:

| Name | What |
|---|---|
| `disenchanter_wyvern` | A diamond sword with Sharpness V, Unbreaking III and Looting II, All picked, 24 plain books: "Ready (press Pull)", the card's books and cost |
| `disenchanter_draconic` | The same sword with Sharpness picked and no plain books: "Waiting (needs more plain books)"; some pipe sides set |
| `disenchanter_chaotic` | Auto on: the pulled sword in the item output, three single-enchantment books in the book outputs |
| `disenchanter_empty` | The Wyvern one with nothing in it: "-" in the card |
| `disenchanter_picker` | The Wyvern one's pick list open: All, then the sword's three enchantments |
| `disenchanter_sides` | The Draconic one's Sides window: top In, bottom Out, north Off, the rest Both |
| `disenchanter_settings`, `disenchanter_info` | The Chaotic one's Settings and Info windows (the server's rules, tier, a point's cost, store, curses, over max; step 2: Split level, Drop level, Drop XP a point, Books in) |
| `disenchanter_book_split` | #499 step 2: the Draconic one with an enchanted book (Sharpness V, Unbreaking III, Looting II) in the item slot, Pull picked: the book splitter, "Books 3" in the card, the mode pill under it |
| `disenchanter_drop` | The Chaotic one, Drop level picked, the sword in the item slot: the button says Drop, the card "XP back" and "Free" |
| `disenchanter_split_picker` | The Wyvern one, Split level picked, a sword with Sharpness V and Looting I: the pick list open, Looting grey ("level I") |
| `disenchanter_filter` | #499 step 3: the Draconic one's Settings: Filter (this block) with Skip curses on, Keep the picked one on (Mending picked), "Kept: Mending, Unbreaking" and Clear; Links with Feed Enchanter on. A sword with Sharpness V, Unbreaking III and Mending in the item slot |
| `disenchanter_drake` | #602: the Drake one with the same sword, "Next one" picked, 24 plain books: "Ready (press Pull)", the card's one book and its cost |
| `disenchanter_drake_picker` | The Drake one's pick list open: "Next one" (in place of All), then the sword's three enchantments |
| `disenchanter_drake_info` | The Drake one's Info window: tier "One a press, wears", 250k store, Split level Off |
| `shield_settings` | #506: the Shield Gauntlet's settings screen for a Draconic gauntlet at 75% charge, all defaults (on, full size, pulse on hit, edge damage, team and pets pass, Normal look, ground ring on) |
| `shield_settings_custom` | #506: the same screen for a Chaotic gauntlet: size 5 of 8, reflect on, pets only, pulse on hit and edge damage off, Faint look, ground ring off |
| `shield_settings_drake` | #602: the same screen for a Drake gauntlet at 75% charge, all defaults: size up to 2, reflect greyed (Draconic and Chaotic only) |

The Quarry Controller (#511 parts 1 and 2, prefix `quarry`), default config numbers. The export has no world, so the depth row counts from Y -64:

| Name | What |
|---|---|
| `quarry_idle` | A formed Drake controller with no job, a third full: the Setup page in Lane mode (East, stop after 8 chunks, down to Y 0), "Idle (set up a job, press Start)" |
| `quarry_running` | A Draconic one mining North, 6 chunks long and 2 wide, on the Job page: Lane 5 / 12, layer Y 42, blocks mined, the cost a block with the distance fee |
| `quarry_output_full` | The same job on a Chaotic one (3 wide) with 1,408 items held: "Waiting (the storage next to it is full)" |
| `quarry_not_formed` | A Drake controller without its casings and crystal: "Not formed" |
| `quarry_creative` | The Creative one running: the cost row says Free |
| `quarry_settings`, `quarry_info` | The Wyvern one's Settings (the look) and Info windows (what it does, the tier's speed, lane width, heads, cost, fee, store, the chunk cap, chunk loading) |
| `quarry_box` | #511 part 2: the Wyvern one's Setup page in Box mode: 25 x 25 x 25 on the east side, top level with the controller; the estimate (chunks of 144, blocks, energy, time) |
| `quarry_box_flatten` | The same box after Quick shape Flatten down to Y 60: the Flatten shape (#586), its area placed on the east side, Level at Y 59 |
| `quarry_tunnel` | The Draconic one's Setup page in Tunnel mode: 5 x 5 going East, 96 long, its floor at Y 12, floor and lights on |
| `quarry_tunnel_short` | That tunnel running (Job page, chunk 3 / 7): the second line says the floor and lights are skipped for want of blocks |
| `quarry_queue` | The Chaotic one's Queue page with three jobs waiting (a box, a tunnel, a lane), each with up, down and remove |
| `quarry_forgotten` | A Wyvern job paused because its owner has been away too long: "Paused (owner away too long)" |
| `quarry_modules` | #511 part 4a: the Draconic one's Modules page: 4 of 6 slots used (Fortune II, Shears, Filter switched off, Muffler), each with its cost, On / Off and Take out; the Filter's 5 boxes with Copy from drill; what the modules add a block |
| `quarry_modules_creative` | The Creative one's Modules page: every module built in, Silk Touch, Liquid Void and Muffler on, the rest off, all free |
| `quarry_finds` | #535 (was `quarry_found`, the part 5 pause): the Draconic job running on the Jobs tab with three finds (a spawner, a chest, a stronghold); the card's last line names the newest, its tooltip lists them all |
| `quarry_options` | #535: the same with the Quarry settings side window open: Alerts (Problems only), Beacon on, Keep structures and geodes on, Sound volume 100% |
| `quarry_control` | #515: the Draconic job on the Job page with the Control panel open beside the side column: the four mode rows (With signal picked), "Waiting for redstone" / "Needs a signal", the signal row at 0 |
| `quarry_redstone` | #515: the panel closed: the Control tab red (the With signal icon), the status box "Paused by redstone" |
| `quarry_restore` | #527 redesign: the Draconic one's Restore tab: Put land back As it digs, Fill with Like before, where the blocks come from, needs and has (dirt 280 / 105, short 175 that stone fills in; stone 7,898 / 424,552, enough) and the Restore button; no Start / Stop row |
| `quarry_restore_no_module` | #527 redesign: the same tab without the Restore module: both switches and Restore greyed, "Needs the Restore module" |
| `quarry_filling` | #527 redesign: the Job page while Restore fills a 12-chunk area: chunk 4 / 12, Filled 3,200 / 8,100 blocks (39%), left 4,900, the map with 3 chunks filled |
| `quarry_sides` | #517: the Sides tab: the multiblock in 3D with a Rift Vault under a casing (Both), a barrel (Out), a chest (In) and a Rift Tank (Off), the key and the counts; #564: the shared corner bar and the legend under the view (no world: the chest draws no model) |
| `quarry_jobs_card_tip` | #582: the Chaotic lane on the Jobs tab with the mouse on the card: its tooltip with the live ore report (diamond, iron, ancient debris, emerald; blocks mined, voided, liquids) |
| `quarry_jobs_next_tip` | #582: the same tab with the mouse on the first Up next row (the box, cut off on the row): its tooltip with the full words, the estimate and the click-to-edit line |

The Chrono Crystal (#512, prefix `chrono`), default config numbers (base 8 OP a block a tick). The export has no world, so the counts are set by hand:

| Name | What |
|---|---|
| `chrono_running` | A Chaotic one speeding up 12 machines and 40 growing blocks at 16x: the cost (52 x 192 OP a tick) in the stats box, "Speeding up 52 blocks at 16x"; #559: the cube's Rad / Off rows and the list (furnaces, a smoker at 2x, a blast furnace Off, the wheat row, "(+6)") |
| `chrono_no_power` | A Wyvern one with an empty store and 6 machines in range: "Waiting (needs ... OP a tick)", the amber state |
| `chrono_idle` | A Drake one with nothing in range: "Idle (nothing in range to speed up)" |
| `chrono_creative` | The Creative one running: the cost rows say Free, the power line "Needs no power" |
| `chrono_settings`, `chrono_info` | The Chaotic one's Settings (the look) and Info windows (what it does, the power rule, no stacking, the limits; owner, speed, largest radius, per block) |

The Crystal Companion's screen (#671, prefix `crystal_companion`). The export has no world, so there is no companion: the 3D view shows its rune ring and drifting crystals only, and the state is made up:

| Name | What |
|---|---|
| `crystal_companion_role` | A Draconic Fighter named Shard on the Role tab, fighting a Zombie: the five role tiles and the Fighter card (defend me, attack what I attack, attack hostiles nearby on, retreat at low health) |
| `crystal_companion_farmer` | A Wyvern Farmer on the Role tab: work radius, crops (one left out), replant, bone meal, linked chest 3 blocks away, show area |
| `crystal_companion_crops` | The same Farmer's crop list: wheat, carrots and potatoes ticked, beetroots left out |
| `crystal_companion_filter` | A Chaos Collector's item filter: four items, Add held item, Clear |
| `crystal_companion_behaviour` | A Draconium companion on the Behaviour tab: teleport to me (from 12 blocks), who can hurt it (Anyone) |
| `crystal_companion_look` | A Draconic Guard on the Look tab with a colour of its own picked: the dye strip, the colour picker, glow, sounds, collar, name tag |
| `crystal_companion_info` | The Chaos Collector on the Info tab: its numbers, the pouch with Take out, and the top tier |
| `crystal_companion_settings`, `crystal_companion_info_window` | The Fighter's Settings window (the look; copy, paste and reset its settings) and Info window (what the screen does, the Guide) |

The Chaos Lance (#374) has no screen; its icons have a shot of their own (#428):

| Name | What |
|---|---|
| `chaos_lance_icons` | #428: the five Chaos Lance icons (Drake, Wyvern, Draconic, Chaotic, then the Creative Chaos Lance: white crystal, black shaft, rainbow grip), each at 16 px in a slot and at 32 px, with its name and its shot's numbers from the default config (Creative: 40 damage, 64 blocks, 8 targets). Not a game screen: a small window made for the export |

Both themes and fonts as for the other screens, e.g. `python tools/run_client_export.py --only chaos_lance theme=light font=smooth`.

The shared Control panel (#482), on the Compact Generator (Wyvern, set to With signal; the export has no world, so no signal):

| Name | What |
|---|---|
| `compact_generator_control` | #482: the Control panel open beside the side column, under the title band: the four mode rows (With signal picked, lavender with the green bar and a tick), "Waiting for redstone" / "Needs a signal", the signal row at 0; the Control tab blue |
| `compact_generator_control_waiting` | #482: the panel closed: the Control tab red (waiting for redstone; the With signal icon, a lit torch), the status box "Waiting for redstone (needs a signal)" |

Both themes and fonts as for the other screens, e.g. `python tools/run_client_export.py --only compact_generator_control theme=light font=smooth`.

## Draconic Evolution's screens (#409)

For the review of Draconic Evolution's screens (issue #409): every DE screen a player uses, in every look, with one
command. Dev client only (`runClient` from the checkout): never a real instance or a pack. Nothing in Draconic
Evolution, Brandon's Core or CodeChickenLib changes; the shots are only taken.

```
python tools/capture_de_screens.py --harness <devbridge-runner> --mods <a mods folder with DE, BC, CCL, Jade, MA>
```

- Looks: dark and light theme, pixel and smooth font, GUI scale 2 and 3 (8 looks; `--themes light`, `--fonts pixel`,
  `--scales 3` take fewer). A look is one word, `<dark|light>-<pixel|smooth>-gui<scale>`, e.g. `light-smooth-gui3`.
  Draconic draws its own text, so the font only changes DA's parts on its screens: only `de_tool_modules` (DA's guide
  panel) is shot in both fonts, every other shot only in the first font asked for (pixel by default). 64 pictures.
- Pictures: `<out>/<look>-<shot>.png`, e.g. `light-smooth-gui3-de_reactor.png`. `<out>` is `--out`, else the private
  notes repo (`--notes`, `$DA_NOTES`, or the notes folder next to this checkout) under
  `exports/<date>-<commit>-de-screens/`, so later runs can be compared. In the notes repo the script then commits the
  folder (`git add` + `git commit` of that folder only, message `#409 DE screens, <taken> of <all> (<commit>)`; no
  push, the push command is printed). `--no-commit` leaves it uncommitted and prints the commit command.
- The run goes on past a screen that does not open, then lists every missing picture and exits 1 (also when a look
  could not be set or an export failed). `--only items` or `--only blocks` for one half; `--blocks <shot>,...` takes only those block screens (e.g.
  `--only blocks --blocks de_fusion_crafting_core`; the whole row is still built); `--hidden` keeps the export's
  window hidden (items); `--self-test` checks the look words, the block table against `da:de_screens`, the shot names
  against `DeShots` and the picture names, offline.

**Item screens** come from the screen export (`tools/run_client_export.py`, once per look with the request lines
naming the look's shots, and `theme=`, `font=`, `scale=`). Each shot builds a stand-in player (`export/client/StandInPlayer`: an inventory,
the registries, an open menu, alive) holding the item in the first hotbar slot; while the screen is set up, ticked and
drawn that player and its level stand in for the game's player and level (`Shot.player`), since Draconic's item config
screen reads both. Cropped to the screen like the other shots; the item config screen fills the whole screen, so it is
cropped to what its parts cover (`ExportCrop.window`).

| Name | What |
|---|---|
| `de_tool_config` | Draconic's item config screen (C) for a Draconic pickaxe at 70% energy with Draconic AOE, two Draconic Speed and a Draconic Energy module: its settings listed |
| `de_tool_modules` | Draconic's module screen (Shift + C) for the same pickaxe, with two Draconic Speed, a Draconic Damage and a Junk Filter module in the inventory |
| `de_dislocator` | The Advanced Dislocator's screen: five made-up targets (Home, Mine locked and picked, Nether hub, End city, Farm), 40 fuel |

**Block screens** need a world: devbridge-runner (as `tools/capture_wiki.py`, same `--harness` and `--mods`) plays one
script in the capture world. `/function da:de_screens` (showcase datapack, `tools/capture/README.md`) builds the
blocks, all on the floor, and `/da devshowcase form` forms the Energy Core (DE's own Activate) and has the Fusion
Crafting Core find its recipe (DE's own check when an item goes in; the craft is not started); for each look
`/da devlook <look>` sets the theme, font and GUI scale for the run (registered only in a dev run, like
`/da devshowcase`; nothing saved; `/da devlook reset` puts the run's own look back), then for each block the player
faces it, right-clicks it with an empty hand, the mouse goes to the corner (no tooltip) and the window is shot:
`/da devshot <look>-<shot>` (dev only) writes the open screen cropped to its window like the export
(`run/client/de-screens/`). Where that picture is missing the whole-window devbridge shot is kept and the run lists it
as not cropped. Shots: `de_generator`, `de_grinder`, `de_disenchanter`, `de_energy_core` (tier 1, four stabilizers, formed),
`de_energy_transfuser`, `de_flow_gate` (the Flux Gate), `de_reactor` (formed and cold with fuel, opened from a
stabilizer), `de_fusion_crafting_core` (six Wyvern Injectors loaded with the
Wyvern Pickaxe recipe, ready, not started), `de_celestial_manipulator`, `de_dislocation_inhibitor`,
`de_entity_detector` (the basic one), `de_draconium_chest`.

Draconic's `WhatsBrokenGui` is not shot: nothing opens it in the port and its screen builds nothing.
