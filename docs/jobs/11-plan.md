> **Approved by Eli 2026-11-30**: every recommendation taken.

# Job 11 plan: Celestial Manipulator tiers

Brief: `docs/jobs/11-celestial-manipulator.md`. Spec: `docs/DESIGN-BACKLOG.md`, "Celestial Manipulator tiers".

## What the code already does (read 2026-11-30)

- **Fork's Drake (DE) block** (`TileCelestialManipulator`, restjack fork unofficial-1.40): one-shot weather (clear 256k,
  rain 256k, storm 384k OP, paid when it lands ~11 s after the click), time skips to six times of day or +24 h at
  320 OP per skipped tick (a day = 7.68M OP), wound at 50 game ticks per tick; 8M OP buffer. It already has: a
  redstone action picker (any action on a rising edge), "keep skies clear" (waits for rain, then pays a full clear),
  owner-only lock (owner, FTB team / scoreboard team, ops), per-dimension cooldown (DE config, 60 s), a chat notice.
- **Minecraft 26.1:** weather (`ServerLevel.getWeatherData()` → `MinecraftServer.getWeatherData()`) and the clocks
  (`ServerLevel.clockManager()` → `MinecraftServer.clockManager()`) are **server-wide**, one copy for every dimension.
  A clock has a **rate** (`ServerClockManager.setRate(clock, float)`): the day runs at that speed, saved in the world
  (`ClockState.rate`) and synced to clients at once. Rate 0 stops the day. Ticks, random ticks and machines are not touched.
- **DA patterns used:** Compact Generator (`feat/compact-generator`: one block entity for all tiers, a data component
  copied by the loot table and passed on by the fusion upgrade, DE model + tier band, Jade class, config class,
  `*Logic` + unit test), Solar Crystal (menu/screen), `RiftTeams` (FTB Teams → scoreboard team → `/rift party`),
  `RiftEngine.admin` (permission level 2), `ScreenKit` + `docs/ui/STYLE-CHECK.md`.

## Files

New (all under `src/main/...`):

| File | What |
|---|---|
| `java/.../celestial/CelestialLogic.java` | Pure maths and rules (no Minecraft classes): tiers, costs, skip lengths, warp step, time speed rates and cost, weather-lock plan, redstone strength → action, night trigger, permission rule, comparator, clock text |
| `java/.../celestial/CelestialConfig.java` | `config/draconicascension-celestial.toml` (COMMON), live reload |
| `java/.../celestial/Celestials.java` | Registration: 3 blocks + items, 1 block entity, 1 menu, data component, config, server events |
| `java/.../celestial/CelestialBlock.java` | Block (DE's shape), owner on placement, comparator, item tooltip |
| `java/.../celestial/CelestialTile.java` | Block entity: OP buffer, actions, warp, weather lock, time speed, redstone, permissions, status, save + item data |
| `java/.../celestial/CelestialData.java` | Server `SavedData`: who holds the weather lock / time speed and the rate DA set (so a crash or a removed block never leaves the day fast) |
| `java/.../celestial/CelestialMenu.java` | Menu, no slots |
| `java/.../celestial/client/CelestialClient.java`, `CelestialScreen.java` | Screen (ScreenKit, 300 x 204) |
| `java/.../compat/DAJadeCelestial.java` | Jade lines |
| `resources/assets/draconicascension/blockstates|items/<tier>_celestial_manipulator.json` | DE's model + a tier plinth (composite item model) |
| `resources/assets/draconicascension/models/block/celestial/<tier>_plinth.json`, `textures/block/celestial/<tier>_plinth.png` | Plinth model; textures drawn by a script (no DE pixels) |
| `resources/data/draconicascension/recipe/celestial/<tier>_celestial_manipulator.json` | Fusion recipes |
| `resources/data/draconicascension/loot_table/blocks/<tier>_celestial_manipulator.json` | Drops itself with its data |
| `resources/assets/draconicevolution/guides/draconicevolution/guide/machines/celestial_tiers.md` | GuideME page |
| `resources/assets/draconicevolution/patchouli_books/guide/en_us/entries/machines/celestial_tiers.json` | Patchouli entry |
| `test/java/.../celestial/CelestialLogicTest.java` | Unit tests |

Changed: `DraconicAscension.java` (register + client), `compat/DAJade.java` (CRLF kept), `lang/en_us.json`,
`data/minecraft/tags/block/mineable/pickaxe.json`, `README.md` (row), `docs/DESIGN-BACKLOG.md` (decided note),
`docs/jobs/11-celestial-manipulator.md` (decided section).

## Proposals for "Not decided yet"

1. **DA blocks, no fork change.** Drake stays DE's own block, untouched. DA adds `wyvern_`, `draconic_` and
   `chaotic_celestial_manipulator`, its own block entity, made by fusion from the tier below (Wyvern from DE's block).
   Not a subclass: DE's tile hard-wires its block entity type and keeps its rules private (clash 3).
2. **Power** (all in the config):

   | | Drake (DE, for reference) | Wyvern | Draconic | Chaotic |
   |---|---|---|---|---|
   | Buffer | 8M | 16M | 64M | 256M |
   | Clear / rain | 256k | 128k | 64k | 32k |
   | Storm | 384k | 192k | 96k | 48k |
   | OP per skipped tick (a day) | 320 (7.68M) | 160 (3.84M) | 80 (1.92M) | 40 (0.96M) |
   | Longest skip | 1 day | 1 day | 7 days | 30 days |
   | Skip speed (game ticks per tick) | 50 | 100 | 200 | 400 |
   | Weather lock | - | - | 256 OP/t | 128 OP/t |
   | Time speed | - | - | - | 4,096 OP/t per step from normal |
   | Cooldown after a run (server-wide, ops skip it) | 60 s (DE) | 30 s | 10 s | 0 |

   Weather changes land at once (no 11 s wait). A skip needs its full cost stored before it starts, then pays per tick.
3. **Permission rule** (config `rule` per tier: `ANYONE`, `TEAM` or `OP`). Defaults: **Wyvern ANYONE** (with DE's
   owner-lock toggle), **Draconic TEAM, Chaotic TEAM**. TEAM = the owner (who placed it), their team (`RiftTeams.same`:
   FTB Teams, else scoreboard team, else `/rift party`) or an operator (permission level 2). OP = operators only.
   The single-player host always counts as an operator, so single-player works without cheats. A block with no owner
   (placed by a machine) is claimed by the first allowed player who clicks. Redstone and automatic actions run as the
   owner (only allowed players can set them up).
4. **Time speed = the 26.1 clock rate**, nothing else: Chaotic sets the Overworld clock's rate to one of
   **0 (stopped), 1/4, 1/2, 1, 2, 4, 8**. Cost 4,096 OP/t per step away from 1 (1/2 and 2 = 4,096; 1/4 and 4 = 8,192;
   0 and 8 = 12,288). No tick-rate or random-tick change, so machines and crop growth are untouched; only day length
   changes (sun, moon, night mobs, daylight sensors, solar panels). One block holds time speed at a time (first come;
   others say who holds it). The rate goes back to 1 when the block is turned to 1, runs out of power, is broken,
   unloads, or the server stops; at server start DA resets a rate it set and nobody holds (crash case). A rate someone
   else set (a command, another mod) is never reset by DA.
5. **Recipes / tier-up:** fusion, the tier below as catalyst; settings and stored OP carry over (data component).
   - Wyvern: catalyst DE Celestial Manipulator + 2 Wyvern Cores, 2 Draconium Blocks, 2 Clocks; 16M OP, Wyvern injectors.
   - Draconic: catalyst Wyvern + 2 Awakened Cores, 2 Awakened Draconium Blocks, 2 Daylight Detectors; 64M OP, Draconic.
   - Chaotic: catalyst Draconic + 2 Chaotic Cores, 4 Large Chaos Fragments; 512M OP, Chaotic.

## What each tier does

- **All DA tiers:** DE's ten actions (clear, rain, storm, sunrise, noon, sunset, moonrise, midnight, moonset, skip
  days), Stop, chat notice toggle, owner-lock toggle, comparator (15 while running, else charge 0-14), Jade, drops itself
  with OP and settings, power on any side (OP and FE).
- **Wyvern: redstone triggers.** Redstone mode: **Off**, **Pulse** (a rising edge runs the picked action, as DE),
  **Strength** (signal 1-10 picks the action in the screen's order, 11-15 = Stop), **Night** (while powered, when the
  night starts (moonrise, 13,000) it skips to sunrise on its own).
- **Draconic:** + **weather lock** Off / Clear / Rain / Storm: holds that weather while it has power (every second it
  sets the weather and pushes the next natural change 5 minutes out); no power = lock paused, nature resumes.
  + **longer skips**: the skip button skips 1-7 days (picker).
- **Chaotic:** + **time speed** (above), skips up to 30 days, cheapest actions.

## Clashes with the spec / code

1. **Redstone triggers and a weather lock already exist at Drake** in the fork:
   `TileCelestialManipulator.java:133` (`rs_action`, any action on a rising edge) and `:145`, `:230` (keep skies clear:
   waits for rain, then pays a full clear). So Wyvern's "redstone triggers" adds Strength and Night modes on top of Pulse,
   and Draconic's lock is a real hold (Clear, Rain or Storm, paid per tick, weather never changes) rather than a re-clear.
2. **"Whole dimension" (Chaotic) is already true for every tier in 26.1**: weather and the Overworld clock are one copy
   for the whole server (`ServerLevel.getWeatherData()` and `clockManager()` both return the server's). Proposal:
   drop it; every DA tier works in any dimension, like DE's. Chaotic keeps time speed.
3. **DE's tile can't be subclassed or wrapped cleanly**: its constructor fixes the type
   (`TileCelestialManipulator.java:165`, `super(DEContent.TILE_CELESTIAL_MANIPULATOR.get(), ...)`), its cooldown map is
   private static (`:125`) and its numbers are constants (`:118-119`, `:162`). Hence DA's own block entity. DA's tiers
   use their own server-wide cooldown, not DE's (`DEConfig.celestialCooldown`).
4. **"Time speed for crops" does not grow crops faster.** Crop growth runs on random ticks, which the clock rate does
   not touch (Eli's brief, point 4: "day-time only, not tick rate"). The guide says so. A faster day only shortens nights.
5. **The clock rate is saved in the world** (`ClockState.rate`), so a forgotten 8x would outlive the block; handled by
   `CelestialData` (point 4).
6. `DraconicAscension.java` and `DAJade.java` also gain lines on `feat/compact-generator`; the two branches touch
   neighbouring lines, so a merge needs a trivial hand fix.

## Questions (each with the recommended answer, taken)

1. Make a DA Drake tier too? **No**: DE's block is Drake; Wyvern is crafted from it.
2. Two Draconic locks asking for different weather? **First one holds it**; the other shows "held by ... at x y z" and
   does nothing (pays nothing).
3. Does the lock cost power while the weather already matches? **Yes**, it is stopping a change (256 / 128 OP/t).
4. Allow rate 0 (stopped day)? **Yes**, at the 3-step price (12,288 OP/t).
5. Time speed when `/gamerule advance_time` is false? It does nothing; the screen and Jade say "day cycle is off".
6. Chat notice for lock and speed changes? **Yes**, when they are switched (not every tick), if the notice toggle is on.
7. GUI icons: use DE's own celestial icons from its GUI atlas at runtime (no copied pixels); the plinth textures are drawn
   by our script.
