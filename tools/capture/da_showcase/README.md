# DA showcase datapack (dev only)

Builds Draconic Ascension blocks into a world for checking them in game and for the wiki pictures. Not in the mod jar.
More on the powered showcase and the checks: `tools/capture/README.md`.

## How to use

1. Copy this `da_showcase` folder into `saves/<world>/datapacks/`.
2. In game: `/reload` (and `/datapack enable "file/da_showcase"` if it is not on yet).
3. Stand on a flat, empty spot (creative, op) and run `/function da:all_showcase`. Each function clears its own area
   first. The areas reach 100 blocks west and about 210 south of you, so keep the view distance at 8 chunks or more
   (a block in an unloaded chunk is not placed).

## Functions

| Function | Where (from where you stand) | What it builds |
| --- | --- | --- |
| `da:all_showcase` | south of you, x -12 to 100 | The one-shot entry: every DA block once, one row per block, tiers west to east, and every function below except the powered ones, `da:de_screens`, `da:drake_gear_showcase` and `da:laser_drill_showcase`. |
| `da:deco_showcase` | z 98 on (run by all_showcase) | The decorative rows. |
| `da:light_shapes` | 30 east (run by all_showcase) | The 36 crystal light shapes per tier. |
| `da:quarry_showcase` | 40 west, z 2-40 (run by all_showcase) | #597: three Draconic Crystal Quarries at work, each with power (a Creative OP Capacitor) and a Rift Vault: a miner on a stone mound (Box, XP Collector and Speed), started by itself 3 seconds later; a Flatten job over a hill; a Restore job (Restore module, put back as it digs) over a dirt mound. Press Start on the last two. |
| `da:quarry_start` | (scheduled) | #597: presses Start on the miner (`/da quarry start`, overworld only) and removes its marker. |
| `da:chrono_showcase` | 40 west, z 46-57 (run by all_showcase) | #597: a Draconic Chrono Crystal on a Creative OP Capacitor with four furnaces smelting, a powered Drake Rift Magnet (the "Normal -> now" draw), crops round water and a sapling in its cube. |
| `da:core_showcase` | 40 west, z 62-75 (run by all_showcase) | #597: Compact Energy Cores per tier empty, a quarter, half and full, and the Creative core. |
| `da:jewel_showcase` | 40 west, z 78-85 (run by all_showcase) | #597: Weave I/O jewels per tier: dark (new), lit (12 colours on its sides), grey (Control Always off). |
| `da:gauntlet_showcase` | 40 west, z 88-95 (run by all_showcase) | #597: the three Shield Gauntlets on armour stands and in frames, with the Chrono Burst Module. |
| `da:kit_new` | 40 west, z 98-100 (run by all_showcase) | #597: three chests: the quarry blocks and modules, the Laser Drill modules a quarry takes (Filter with Trash, Fill, Restore, XP and more), and the gauntlets, Chrono Crystals, Compact Cores, Weave I/Os and newer machines. |
| `da:de_render_showcase` | 100 west, z 2-52 (run by all_showcase) | #597: Draconic Evolution look checks: the reactor of `da:reactor_test` (built, not started), a tier 1 Energy Core with Input and Output pylons, a linked crystal network from Basic to Chaotic with energy flowing, the other crystals unlinked, and three Generators. Form the core with `/da devshowcase form` (dev runs) or its Assemble button. |
| `da:reactor_test` | 12 north, 5 up (also run by de_render_showcase) | A Draconic Reactor for the Network Monitor check (#15). |
| `da:powered_showcase` | 110 east | #366: every machine that takes power, powered. Runs `da:powered_area`, `da:powered_weave` and `da:powered_deco`, then (#601) `da:powered_bind` a second later, so it ends powered and linked in any game. |
| `da:powered_bind` | (scheduled) | #601: runs `/da devshowcase bind` (op-only, every game) as the player who ran powered_showcase: Rift channel, Weave links, souls, owners, only inside the showcase's box. |
| `da:powered_area` | (run by powered_showcase) | The powered machine rows. |
| `da:powered_weave` | (run by powered_showcase) | The Weave loops, one per tier. |
| `da:powered_deco` | (run by powered_showcase) | The deco join sections. |
| `da:de_screens` | east and south | #409: Draconic Evolution's blocks with a screen and the smallest multiblocks, for `tools/capture_de_screens.py`. |
| `da:drake_gear_showcase` | a 10 x 8 floor | Drake gear on a stand, in frames and on the floor (#180). |
| `da:laser_drill_showcase` | a 14 x 8 floor | The Laser Drills and their modules (#375). |

## Not covered

- The Shield Gauntlet's dome shows only on a player wearing it; Restore and Flatten wait for Start.
- The miner starts by itself only in the overworld (`/da quarry start` names the dimension); elsewhere press Start.
- Weave jewels that pulse need something moving (the powered showcase, which binds itself).

## Checks

`ShowcaseCoverageTest` (unit test): every DA block is placed by `da:all_showcase`, every `draconicascension:` id on a
command line is a block or an item, every `draconicevolution:` id is in the DE jar in `libs/`, all_showcase runs the
#597 areas, and this table lists every function. The GameTest `showcase_commands_parse` parses every line.
