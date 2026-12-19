# Showcase datapack (`tools/capture/da_showcase`)

A dev-only datapack (not in the mod jar) that builds DA blocks into a world, for checking blocks in game and for the
wiki pictures (`tools/capture_wiki.py`).

| Function | What it builds |
| --- | --- |
| `da:all_showcase` | Every DA block once, one row per block, tiers west to east (#360). `ShowcaseCoverageTest` fails when a block is missing. |
| `da:deco_showcase` | The decorative rows only (all_showcase runs it). |
| `da:light_shapes` | The 36 crystal light shapes per tier (all_showcase runs it, 30 east). |
| `da:powered_showcase` | #366: every machine that takes power, powered and bound, plus deco join sections. Builds 110 east of where you stand, so it sits beside all_showcase. |
| `da:drake_gear_showcase`, `da:reactor_test` | Drake gear on stands and frames (#180); a Draconic reactor for the Monitor check (#15). |
| `da:quarry_showcase`, `da:chrono_showcase`, `da:core_showcase`, `da:jewel_showcase`, `da:gauntlet_showcase`, `da:kit_new`, `da:de_render_showcase` | #597: the newer blocks at work (quarries, Chrono Crystal, core fill levels, Weave jewels, Shield Gauntlets, kit chests, Draconic Evolution look checks), west of all_showcase, which runs them. Every function and its area: `da_showcase/README.md`. |
| `da:de_screens` | #409: Draconic Evolution's 12 blocks with a screen, the Reactor, Energy Core and Fusion Crafting Core with the smallest structure that forms (the Fusion core with six Wyvern Injectors and the Wyvern Pickaxe recipe in them, ready, not started), all on the floor (the GameTest `de_screens_function_builds` runs it), for `tools/capture_de_screens.py` (docs/EXPORTS.md). |

## Install

Copy the `da_showcase` folder into `<world>/datapacks/`, then in game `/reload` and `/datapack enable "file/da_showcase"`
(the capture tool does this for its own world). Build on a flat, empty spot: the functions clear their area first.

## The powered showcase (#366)

1. In any game (a normal instance with the release jar is fine, #601), as an op, stand on a flat spot and run
   `/function da:powered_showcase`.
2. That's all: a second later the function runs `da:powered_bind`, which runs `/da devshowcase bind` as you, from
   where you stand, and says in chat what it bound. The bind works on every powered showcase within 256 blocks (the
   function leaves a marker entity at its corner) and only on the blocks inside each marker's box (65 x 15 x 119 from
   x -8, y -2, z -4 of the machine area's corner); Rift and Weave blocks another player owns are left alone. Running
   it again changes nothing that is already bound, so `/da devshowcase bind` by hand in the area is safe too (needed
   only when the function ran from the server console, which has no player to own the channel).

`/da devshowcase bind` is registered in every game, op-only (permission level 2, as every `/da` command but help and
report). `/da devshowcase form`, `/da devlook` and `/da devshot` stay dev-only: they exist only in a dev run
(`bash ./gradlew runClient` / `runServer`) or with the JVM argument `-Ddraconicascension.devshowcase=true`.

Without the bind the machines still get power (the crystal links and Field Crystals come from the datapack), but the
Rift crystals have no channel, the Weave is not linked, the spawners have no soul, and the Charger, Magnet, Pedestal
and Mob Grinder don't list their relay in their own screen.

### Layout (from the machine area's north-west corner, which is 110 east of where you stood)

- **Power:** a Draconic Evolution Creative OP Capacitor at x -3, a Chaotic I/O Crystal on it, and a chain of Draconic
  Relay Crystals down x -3, one per row.
- **Crystal-linked rows** (tiers at x 0, 3, 6, 9, 12): z 4 Rift Crystals (Drake and Wyvern In from the relay, Draconic
  and Chaotic Out, Creative Void eating 100k OP/t, so power flows all the time) and a Rift Meter; z 8 Chargers; z 12
  Magnets; z 16 Portal Pedestals; z 20 Ward Crystals; z 24 Solar Crystals; z 28 the Crystal Network Monitor.
- **Field Crystal groups** (one Field Crystal per tier, linked to the relay, its box over the group):
  Drake z 34: Nexus, Chaos Crux, Chaos Feeder, Rift Terminal, Fusion Conductor.
  Wyvern z 38-42: Celestial Manipulators, Rift Tanks (public channel, red-red-blue).
  Draconic z 46-50: Rift Vaults (public key, red-red-blue), Compact Energy Cores.
  Chaotic z 55-59, in a glass pen: Soul Spawners (cow soul after bind) and Mob Grinders facing them. The spawners
  start off (redstone mode With signal, mob cap 4, #369): flip the lever north of one, inside the pen, to start it.
  Creative z 64-68 (needs no link): Elevator Crystal pairs (second one 4 up), Launch Pads aimed south over an empty
  strip.
- **Weave loops** (x 20, z 4-16): per tier a switched-on lever, a Weave I/O, a Weave Relay and a Weave Tap on a lamp.
  After bind the lamps light through the Weave; flip a lever to see it.
- **Deco joins** (x 20-51, z 24-55): tier walls with a mirrored double door, a single door and an open trapdoor; Crystal
  Glass windows and Tinted Crystal Glass L shapes (#371); Clear Crystal Glass windows (#378); stacked
  fence gates; stone walls into a fence, a gate and crystal walls; pillars (base, two, capital; a plain stack; lying on
  x and z); Glyph squares 2x2 to 5x5 unlit and lit; Energy Trim round a raised block, an L wall and a pillar (inside and
  outside corners); Dragon Heads on brick posts, Dragon Busts and pedestals with a bust on them (#372); Decorative
  Pipes (#373): an end, a T, straights, a corner up to a cross, and a flange on a Compact Generator.

Left out: the Compact Generators (they make power, they take none; all_showcase has them), except the four the
Decorative Pipes join in the deco section. The Chaos Crux and Feeder
are powered but only work with Mystical Agriculture's Chaos crop.

### Checks

- `ShowcaseCoverageTest`: every class that takes power (an OPStorage, a crystal port or a Draconic crystal) is listed
  with its blocks, and each of those blocks (plus the Weave blocks and the Rift Meter) is placed by
  `da:powered_showcase`; `da:all_showcase` does not run the powered functions.
- GameTests: `showcase_commands_parse` parses every line of every function; `powered_deco_joins_hold` runs
  `da:powered_deco` on a plot and checks every join; `powered_weave_lamps_light` runs `da:powered_weave` and the binder;
  `powered_bind_feeds_machines` checks the binder and the power on a small copy of the rows;
  `powered_showcase_binds_in_a_normal_game` (#601) registers `/da` as a release jar does and checks the bind is there
  at permission level 2 (form, devlook, devshot are not), that the function schedules it, and that it binds that copy
  through the command, leaves blocks just outside the box and a block another player owns alone, and changes nothing
  the second time.
- `python tools/capture_wiki.py ... --only powered` takes pictures of it (the camera spots are not tried yet).
