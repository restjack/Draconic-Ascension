# Render exports (dev tools)

Two tools in the mod record what the game draws, for the wiki: the **shape export** (block renderers' geometry, frame
by frame, for the 3D viewer) and the **screen export** (pictures of the mod's screens on sample data). Both do nothing
in normal play. Nothing here changes gameplay.

## Dev client with a watchdog (use this from scripts and sessions)

`python tools/run_client_export.py` (JDK 25 in `JAVA_HOME`) does the steps below for the screen export and guards the
run: it refuses to start while another Minecraft runs, copies DE, Brandon's Core, CCL, Quack and Jade from `libs/` into
`run/client/mods/` (`runClient` loads nothing from `libs/` by itself, so without them the game stops at "Error loading
mods"), and kills the client when the log shows a load error or crash, stops moving for `--stall` seconds (default 240)
or the run passes `--timeout` (default 1200). `--only <prefixes>`, `--shapes`, `--extra jei`. Exit 0 only when the
export ran; per-shot errors are listed at the end. `--self-test` checks the log rules.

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
alone gives the four portal panes; on the screen side, `compact_generator_` gives all four generator shots (`_drake`,
`_wyvern`, `_draconic`, `_chaotic`). Prefixes are case-sensitive; blank lines are ignored.

**Both at once.** With both request files there, the shapes are written first (the game stays open), then the screen
shots, then the game quits.

The screen export sets a 1280x720 window at GUI scale 2 while it runs. If it stops halfway, the log (`logs/latest.log`,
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
| `rift_vault_search` | Wyvern vault with the search `@minecraft #logs`: slots that don't match are dimmed |
| `rift_vault_craft` | Draconic vault with the crafting 3x3 shown in place of the channel box |
| `rift_vault_settings` | Draconic vault, settings tab (sides, export, scope, name, colours, whitelist button) |
| `rift_vault_whitelist` | Draconic vault, settings tab on the insert whitelist (5 of 18) |
| `rift_vault_remote` | Wyvern vault opened away from the vault (what the Vault Tablet will show): the settings tab has no controls |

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
