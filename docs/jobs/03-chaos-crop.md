# Job 03: Chaos crop (#12)

**Size:** large. **Repo:** `/work/Draconic-Ascension`. **Start from:** `drake-rename-kit-soulbound` after job 01 (can
run after job 02; different files). **New branch:** `feat/chaos-crop`. **Spec:** `docs/DESIGN-BACKLOG.md`, the Chaos
Shard grower item ("Settled 2026-11-29: a Mystical Agriculture Chaos crop" and the bullets under it).

## Two steps: plan first

**Step 1, plan only (no code, no branch).**

- Check the compile-only jars are on Tower: Mystical Agriculture (and its API), AgriTech Evolved (the pack has 2.2.0.7).
  If missing, say which file you need; Eli or the hub gets it. Don't download from anywhere the hub didn't name.
- Read MA's plugin API (crop registration, `crop_enabled` condition) and AgriTech's `agritechevolved:crop` recipe and
  its events `PlanterProcessingTimeEvent`, `PlanterPostHarvestEvent`.
- Reply to the hub with: files to add, how the soft dependencies stay soft (DA must load without MA or AgriTech), your
  proposal for every point under "Not decided yet", and anything in the spec that looks wrong.

Then stop and wait for the hub's answers.

## Decided (from the spec)

- **Chaos Seeds** (MA infusion altar): Prosperity Seed Base + 4 Large Chaos Fragments + 4 Insanium Essence. Tier 6 crop.
- **Chaos Crux** (DA block, under every plant): shaped `EHE / CSC / EWE`; E = Insanium Essence, H = Dragon Heart,
  C = Chaotic Core, S = Chaos Shard, W = Awakened Draconium Block. Holds an OP buffer (~10M) and drives growth on its
  own **timer**, not random ticks, so growth accelerators / Time in a Bottle can't speed it up.
- **Power:** `opPerTick` default **256,000 OP/t** per plant while growing; no power = no growth.
  **Time:** `hoursPerShard` default **6 real hours** (loaded-chunk time) per plant per shard.
- **Output:** Chaos Essence; 9 essence → 1 Medium Chaos Fragment (729 essence = 1 shard). Seeds never multiply.
- **AgriTech planters** (only when AgriTech is loaded): DA ships a planter recipe for Chaos Seeds with soil = Chaos Crux
  (never used up). Use `PlanterProcessingTimeEvent` so the time follows `hoursPerShard` whatever modules are in, and
  `PlanterPostHarvestEvent` to cap the drops so yield modules / fertilizer can't multiply chaos.
- **Chaos Feeder** (DA block, one per planter, placed next to it): takes the same `opPerTick`; the planter grows Chaos
  Seeds only while its feeder is powered. Other crops in that planter aren't affected.
- Recipes use MA's `crop_enabled` condition so the pack can turn the crop off.
- Guide pages: seed, crux, feeder, planter use, power, 6 h / 729 essence per shard (GuideME + Patchouli).

### Decided in step 1 (Eli 2026-11-29, plan approved as written)

**Jars** (Eli copies them into `libs/`): `MysticalAgriculture-26.1.2-9.0.11.jar`, `Cucumber-26.1.2-9.0.8.jar`,
`agritechevolved-2.2.0.7-neoforge-mc26.1.2.jar`. Don't download anything.

**Files:** package `chaoscrop/` (`ChaosCrop` registration, only called with MA loaded; `CropConfig`; `CropLogic` pure
maths; `ChaosCruxBlock` / `ChaosCruxTile` with the OP buffer and growth timer; `ChaosFeederBlock` / `ChaosFeederTile`),
`chaoscrop/ma/` (`DAMysticalPlugin`, MA's annotated plugin class; `ChaosCropBlock`, our crop block that ignores random
ticks and bonemeal), `chaoscrop/agritech/PlanterHooks` (the two event listeners, registered only with AgriTech loaded),
`compat/DAJadeCrop`. Resources: chaos_crux, chaos_feeder, chaos_essence models / items; recipes (MA infusion for the seeds,
shaped crux and feeder, 9 essence → 1 Medium Chaos Fragment, `agritechevolved:crop` for Chaos Seeds on a Chaos Crux), all
with `mod_loaded` + `mysticalagriculture:crop_enabled` conditions; loot tables; lang; GuideME + Patchouli pages. Tests:
`CropLogicTest` plus a source-scan test (only `chaoscrop/ma` and `chaoscrop/agritech` may import MA, Cucumber or AgriTech
packages). README row, backlog "Decided" note.

**Soft dependencies:** MA classes only in `chaoscrop/ma` (MA loads the plugin itself); `DraconicAscension` calls
`ChaosCrop.register` only inside `ModList.isLoaded("mysticalagriculture")`; AgriTech listeners only with AgriTech loaded.
Crux, feeder and essence register only with MA; the feeder recipe also needs AgriTech. No MA types in any signature of an
always-loaded class.

1. **Feeder:** shaped `ADA / DCD / ADA` (A = Awakened Draconium Ingot, D = Draconic (Awakened) Core, C = Large Chaos
   Fragment). Buffer 10M OP. Feeds one adjacent planter (any face) and claims it; with two planters next to it, the first in
   the order down, up, N, S, W, E; Jade on both says which is fed. A planter with two feeders uses the one that claimed it.
   Draws only while its planter holds Chaos Seeds on a crux and is growing.
2. **Looks:** DE textures by reference, nothing copied. Crux: full block, `awakened_draconium_block` sides, `chaos_crystal`
   top. Feeder: `infused_obsidian` body, `chaos_crystal` side panels. Both light 7 while powered.
3. **Essence maths (from config):** 729 essence per `hoursPerShard` (6 h = 432,000 ticks). Harvest = 9 essence (1 Medium
   fragment) → 81 harvests per shard, one every 432,000 / 81 = 5,333.3 ticks. The timer keeps the remainder (long tick
   count; harvest when it passes the next 1/81 point), so a shard is exactly 6 h. Crux: 7 growth stages, one every ~762
   ticks; fully grown = ready; harvest drops exactly 9 essence and no extra seed. Planter: `PlanterProcessingTimeEvent`
   sets the cycle to 5,333 ticks with any modules; `PlanterPostHarvestEvent` caps drops at 9 essence and removes extra
   seeds. Power: 256,000 OP/t × 432,000 = 110.6 billion OP per shard.
4. **Starved of power:** the timer pauses, progress kept; crop stays at its stage; planter stops. Jade "No power: needs
   256,000 OP/t" + buffer. Dull red particle on the crux / feeder every 2 s. Comparator on both = buffer fill.
5. **Config** `draconicascension-chaoscrop.toml` (COMMON): `enabled` true, `hoursPerShard` 6 (0.25-720), `opPerTick`
   256000 (0-100M), `cruxBufferOP` 10,000,000, `feederBufferOP` 10,000,000, `essencePerHarvest` 9 (1-729; the interval
   follows: 729 / essencePerHarvest harvests per shard).

**Spec issues (accepted):** (a) needs our own crop block that ignores `randomTick` and bonemeal; if MA's registration
can't take a custom crop block, use a mixin (or a crux that undoes growth it didn't make) and say so in the report.
(b) if AgriTech has no pre-processing cancel, an unpowered feeder stretches the processing time each check; say so.
(c) crux harvest and the planter cap remove MA's bonus seed; hand harvest on a crux gives back only the one seed.
(d) the crux needs a Dragon Heart + 2 Chaotic Cores per plant, so a Guardian fight comes first (intended).

## Not decided yet (propose in step 1)

1. Feeder recipe, buffer size, and how it finds "its" planter (adjacent, which faces, two planters next to one feeder?).
2. Crux and feeder looks (models / textures; reuse DE chaos textures is fine for now).
3. Essence per harvest and harvest interval so that 729 essence comes out every `hoursPerShard`, on the crux and in a
   planter (show the maths).
4. What a player sees when the crop is starved of power (Jade line, crop stops at its stage, particles?).
5. Config file name and keys.

## Done means (step 2)

- Unit tests for the timing / power / essence maths. Build passes with and without MA and AgriTech present (at least
  check DA's classes don't load MA or AgriTech classes when those mods are absent).
- Push `feat/chaos-crop`. Report in the `docs/BUILDER.md` format with the in-game test list.

## In-game test (DA Test, 2026-12-02)

DA Test has Mystical Agriculture, Mystical Agradditions and AgriTech Evolved, and `chaosCrop = true`. Pack balance check:
FTB Evolution 2 has DE's `chaosDropCount = 5`, the value the costs were designed around, so no change. For quick runs set
`hoursPerShard = 0.25` in `config/draconicascension-chaoscrop.toml` (one harvest every ~11 s), back to 6 after.

1. **Recipes (JEI):** Chaos Seeds (Infusion Altar), Chaos Crux, Chaos Feeder, 9 Chaos Essence → 1 Small Chaos Fragment,
   and the AgriTech planter recipe all show. Set `chaosCrop = false`, `/reload`: all gone; back to true, `/reload`.
2. **Looks:** crux, feeder, seeds, essence and the crop have no missing textures held, placed, in JEI. Crux and feeder
   light up while powered.
3. **Crux growth:** Chaos Crux, farmland, Chaos Seeds. Power the crux (Creative Power Source + crystal or a Rift
   Charger). The crop grows through its stages; full crop harvests to 9 Chaos Essence + the one seed, no extra seed.
   Bone meal, fertilizer, an accelerator: no effect.
4. **No power:** cut power mid-growth. Growth stops at its stage, Jade says "No power", red spark every 2 s; power back:
   continues from where it was. Comparator on the crux reads its buffer.
5. **Break and replace:** break a charged crux: the item keeps its OP (tooltip), placing it again keeps it.
6. **Planter:** AgriTech planter (basic and advanced), Chaos Crux in the soil slot, Chaos Seeds in. Unpowered feeder next
   to it: nothing grows. Power the feeder: grows, ~11 s per harvest at 0.25 h, exactly 9 essence, no seeds, crux never
   used up. Speed / yield modules and fertilizer change nothing. A normal crop in another planter next to it doesn't
   need the feeder. Jade on the feeder and the planter names the link; two planters on one feeder: only the first.
7. **Server:** on a dedicated server, client in sync (crop stage, Jade), the server's chaoscrop toml wins.
8. **Old world:** reload the world: crux buffer, crop progress, planter progress all kept.
9. **Without the optional mods:** DA Test minus AgriTech: loads, no feeder recipe, crux still works. Minus Mystical
   Agradditions: loads, no seed or crux recipe (Insanium Essence missing).
10. **Quest:** with `chaosCrop` still off by default the Chaos Crop quest (Chaotic column) is hidden; it shows once the
    flag is removed in the switch-on commit.
