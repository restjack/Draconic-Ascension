# Stabilized Spawner tiers (#16)

Status: slices 2, 3 and 5 built, slice 4 as placeholder art, part 2 (below) built. The `soulSpawner` switch is off until the owner tests it in game.

## What Draconic Evolution gives (1.41 compile jar, 1.43 GameTest jar: same public members)

DE's Stabilized Spawner (`draconicevolution:stabilized_spawner`, tile `TileStabilizedSpawner`) **already has four
tiers**. You right-click it with a core to set the tier, and the core it held drops back:

| DE tier (core) | Delay min-max (ticks, DE config `spawnerDelays`) | Mobs per spawn | Mobs a second (avg) | Cluster cap (3 x mobs) | Needs a player in 24 blocks | Spawn rules (light etc.) |
|---|---|---|---|---|---|---|
| Basic (Draconium) | 200-800 | 4 | 0.16 | 12 | yes | kept |
| Wyvern | 100-400 | 6 | 0.48 | 18 | no | kept |
| Draconic (Awakened) | 50-200 | 8 | 1.28 | 24 | no | ignored |
| Chaotic | 25-100 | 12 | 3.84 | 36 | no | ignored |

Other facts:
- It uses no power. Redstone signal = off. Spawn area is 4 blocks around it (9x9), 3 blocks high.
- It takes a DE Mob Soul or a spawn egg. Breaking it clears the soul (the soul is lost).
- Mobs from tiers above Basic are kept from despawning for 30 s.
- DE's `spawnerList` / `spawnerListWhiteList` / `allowBossSouls` apply only when souls drop, not when it spawns.
- The public fields we can read: `spawnerTier`, `mobSoul`, `isPowered`, `spawnDelay`. `MobSoul.createEntity` and
  `getRenderEntity` are public. The tier numbers live in a DE enum: DA cannot change them without changing DE.

So the issue's "Wyvern / Draconic / Chaotic upgrades" and "ignore player range" are already in DE. DA adds what DE
lacks: more speed and mobs, OP use, caps, redstone, Jade, a screen later, and a soul kept when broken.

## Design options

| Option | How | For | Against |
|---|---|---|---|
| A. Change DE | Edit DE's enum and logic | Simplest | Not allowed (no DE changes) |
| B. DA tick hook | NeoForge attachment on DE's tile, DA lowers `spawnDelay` faster and adds OP storage | DE block stays | Mobs per spawn and the cluster cap are fixed in DE's enum; adding spawn batches depends on DE internals and breaks with DE updates |
| **C. DA block, kit swaps in place (picked)** | Like the Injector Kits: a kit on DE's spawner swaps it for a DA block that keeps the soul, the redstone state, and gives back DE's core | Full control, testable, like the Mob Grinder tiers (own tile, OP buffer, Jade, config) | Needs our own art and renderer |

## Tiers (picked; all in the server config)

Set to about 75-80% of the same-tier Mob Grinder's kill rate, so a matched grinder never falls behind.

| DA tier | Delay min-max (ticks) | Mobs per spawn | Mobs a second (avg) | Grinder kills / s | Local cap (same type nearby) | Needs a player | OP per mob health point (at least 5) | Buffer | Input / t |
|---|---|---|---|---|---|---|---|---|---|
| Wyvern | 40-80 | 12 | 4 | 5 | 36 | no | 50 | 2M | 128k |
| Draconic | 20-40 | 16 | 10.7 | 13.3 | 48 | no | 80 | 8M | 512k |
| Chaotic | 10-30 | 24 | 24 | 40 | 72 | no | 128 | 32M | 2M |

OP is half of the grinder's per-health cost (a zombie at Wyvern: 1,000 OP to make, 2,000 OP to grind).

## Mob caps and server limits

- Local cap per tier (as DE: same mob type within the spawn area plus 4 blocks).
- `maxMobsNearby` (all mobs within 16 blocks, default 100): stops buildup when nothing kills them.
- `maxSpawnsPerTick` per dimension (default 200): many spawners can't lag a tick; the rest wait a tick.
- `obeyMobCap` (default off, as vanilla and DE spawners): when on, also stop at the dimension's mob cap for that mob's category.
- DE's `spawnerList` (whitelist or blacklist) and `allowBossSouls` are also checked at spawn time.
- Spawns post NeoForge's `PositionCheck` with reason SPAWNER, so Ward Crystals ("block spawners") and claim mods apply.
- `checkSpawnObstruction` always applies. Spawn rules (light) are ignored by default, per tier switch.
- Kept from despawning for 30 s (`keepSeconds`), as DE.
- Master switch `enabled` (when false, the DA spawners spawn nothing).

## Config

- Feature switch `soulSpawner`, **off** by default (new feature; recipes only), `/da feature soulSpawner on`, row in
  `docs/FEATURES.md`, lang keys (`ConfigLangTest`).
- Server config section `[soulSpawner]` in `config/draconicascension-server.toml`, one sub-section per tier (the
  `GrinderConfig` pattern; synced to players by NeoForge).

## Jade, JEI, guide, wiki

- Jade: tier, soul mob, state (Running / Waiting / No power / Off by redstone / Capped / Disabled), next spawn, OP.
  Shared `JadeLines`, `NumberFormat`.
- JEI: kit recipes (fusion, from DE's category) and an info page.
- Guide page `machines/soul_spawner_tiers.md` (GuideME) under Machines, with the "Not craftable yet" note while off.
- Wiki source `docs/wiki/soul-spawner.md`. Quests invisible while off.

## Old saves

DE spawners are not touched unless a kit is used. A DA spawner is a new block, so no old data is involved. If a later
change moves slots or settings, add `Migrations` / `LoadMigrations` lines with tests.

## Slices in build order

| # | Slice | Needs the real client | Tests |
|---|---|---|---|
| 1 | This plan | No | - |
| 2 | `SpawnerLogic` plain Java (tier numbers, delay pick, batch size, caps, OP cost, kit refusal, DE core refund) + `SpawnerConfig` + feature switch (off) + `DeSpawnerRead` (reads DE's tile without changing it) | No | `SpawnerLogicTest`, `FeatureSwitchesTest`, `ConfigLangTest`; GameTest: read a real DE spawner, no change |
| 3 | Block, tile, kit swap in place (soul kept, DE core given back), OP storage, spawn tick, caps, redstone, Jade, lang | No (art placeholder) | GameTests: swap keeps the soul, wrong tier refused, spawns with power, none without, caps, Ward refusal |
| 4 | Renderer (soul mob spins), block art, kit icons (`tools/make_kit_icons.py` can draw the kits) | Yes | owner checks in game |
| 5 | Recipes behind the switch, JEI, guide page, wiki source, quests | Look only | `GuideNamesTest`, `QuestFilesTest`, `PublicRepoTest` |
| 6 | Screen (soul, redstone mode, spawn area box via `BoxPicker`), in-game balance check, switch on | Yes | owner |

Art needed (own art only, no DE pixels): a block model and textures per tier (cage on the tier's crystal slab), item
models, three kit icons. No tool draws a spawner yet: the block art goes to the PC hub list; the kits can use
`tools/make_kit_icons.py`.

## Picked for the owner

| Question | Picked | Other options |
|---|---|---|
| DE already has core tiers: still add DA tiers? | Yes, above DE's Chaotic in output, with OP cost and caps | Drop the issue; only add Jade lines to DE's spawner |
| How | DA block swapped in place by a kit (option C) | DA tick hook on DE's tile (B) |
| Block ids and names | `wyvern_soul_spawner` etc., shown "Wyvern Soul Spawner" (not the same name as DE's Wyvern tier) | "Empowered Spawner"; reuse "Stabilized Spawner" |
| Which DE spawner a Wyvern kit takes | Any DE tier; DE's core comes back; then one kit per step (Wyvern to Draconic to Chaotic) | Needs DE's same tier first |
| Soul when broken | Kept on the item (nothing lost) | Cleared, as DE |
| Mob cap | Local cap + nearby cap + tick budget; vanilla category cap off by default | Vanilla cap always on |
| Feature switch default | Off until tested in game | On |

## Done so far

- Slice 1 (this plan).
- Slice 2: `SpawnerLogic`, `SpawnerConfig` (`[soulSpawner]` server config), the `soulSpawner` switch (off),
  `DeSpawnerRead`. Tests: `SpawnerLogicTest`, a GameTest reading a real DE spawner.
- Slice 3: the three blocks, the tile, the kits (swap in place, soul kept, DE core given back), OP storage, the spawn
  tick, the local cap, nearby cap and tick budget, redstone (runs without a signal by default, as DE), Jade, lang,
  the guide page. 12 GameTests in `SpawnerGameTests`.
- Slice 4 (placeholder only): block models are the tier's field crystal slab with a cage drawn with the vanilla
  spawner texture; kit icons drawn by `tools/make_kit_icons.py spawner`. No DE pixels. The soul mob renderer and the
  final block art are on the PC hub list.
- Slice 5: kit recipes behind the switch (16M, 128M, 512M OP), JEI info pages, guide recipes, the wiki source
  (`docs/wiki/soul-spawner.md`), three quests (invisible while the switch is off).
- Slice 6 skipped: the tile has a fixed 9 x 3 x 9 spawn area, as DE's, so a `BoxPicker` would add a new setting; the
  soul and redstone already work by right-click. A screen needs the real client to check. Do it with the in-game test.

## Part 2 (second job): what was left, checked against the code

The hub's list after d07af5b, and what each one is:

| Item | Found in the code | This job |
|---|---|---|
| Higher tiers | Wyvern, Draconic, Chaotic done | Add the **Creative Soul Spawner** (#181 pattern): creative tab only, no recipe, Chaotic numbers, needs no OP. The caps still apply (they protect the server, not the player's wallet). |
| Kit upgrade | Kits work in place on a placed spawner | Also a **fusion upgrade for a spawner in the inventory**: the lower Soul Spawner as catalyst and the next kit as the only ingredient give the next tier with its soul, OP and settings (the Mob Grinder's fusion upgrade, `IFusionDataTransfer`). Small extra cost (1M / 4M OP), the kit pays the rest. DE's spawner item is left out: in place only, so its core always comes back. |
| Mob caps / server limits | Local cap, nearby cap, tick budget, `obeyMobCap`, DE's soul list and boss rule, PositionCheck | Add **`blockedMobs`**: a DA-only list of mob ids (or `modid:*`) the Soul Spawners never make, on top of DE's list (DE's list also changes which souls drop). GameTests for the nearby cap and the tick budget (they had unit tests only). |
| Jade / JEI / guide / wiki | Done (Jade lines, JEI info pages, guide page under Machines, `docs/wiki/soul-spawner.md`) | Add the Creative block, the fusion upgrade and `blockedMobs` to the guide, wiki and JEI text. |
| Switch and balance | Switch off; numbers in the config | Balance checked below, with a unit test that ties the defaults to the Mob Grinder's and DE's. The switch stays **off** until the in-game test (owner rule for new features). |

## Balance against the pack (checked in part 2)

| Machine | Mobs a second | OP a mob (zombie, 20 HP) | Needs |
|---|---|---|---|
| DE spawner, Basic core | 0.16 | none | a player in 24 blocks |
| DE spawner, Wyvern core | 0.48 | none | - |
| DE spawner, Draconic core | 1.28 | none | - |
| DE spawner, Chaotic core | 3.84 | none | Chaotic core |
| **Wyvern Soul Spawner** | 4 | 1,000 | Wyvern kit (16M OP fusion) |
| **Draconic Soul Spawner** | 10.7 | 1,600 | Draconic kit (128M OP) |
| **Chaotic Soul Spawner** | 24 | 2,560 | Chaotic kit (512M OP) |
| Mob Grinder Wyvern / Draconic / Chaotic (kills) | 5 / 13.3 / 40 | 2,000 / 3,200 / 5,120 to kill | - |

Rules kept by the defaults (and by `SpawnerLogicTest`):
- Each tier is faster than the one below, and the Wyvern tier is at least DE's Chaotic core (so the kit is never a step down).
- Each tier makes at most 80% of the same-tier grinder's kills, so a matched grinder never falls behind.
- A mob costs half the OP the same-tier grinder pays to kill it.
- The power a Chaotic spawner needs at full speed on zombies (about 3k OP/t) is far below its 2M OP/t input, so cables are never the limit.

Why the Wyvern tier is close to DE's Chaotic core: it is reached much earlier (a Wyvern kit, not a Chaotic core), and the
Chaotic core comes back if one was in DE's spawner. It costs OP where DE's is free, but needs no core at all.

## Picked for the owner (part 2)

| Question | Picked | Other options |
|---|---|---|
| A "higher tier" past Chaotic? | Creative Soul Spawner only (#181 pattern, testing block). No survival tier above Chaotic: DA's tiers stop at Chaotic. | A fifth survival tier; none |
| Does the Creative spawner skip the caps? | No: it skips OP only. The caps protect the server. | Skip the caps too |
| Item-form upgrade | Fusion: lower Soul Spawner (catalyst) + next kit, 1M / 4M OP, data carried | Crafting table recipe; kit in place only |
| DE spawner item to Wyvern by fusion? | No (in place only, so DE's core comes back) | Allow it and lose the core |
| DA's own mob block list | `blockedMobs` (ids or `modid:*`), empty by default | Only DE's list; a tag |
| Switch default | Still off until the in-game test | On now |

## Done in part 2

- Creative Soul Spawner (`creative_soul_spawner`): block, item, loot, placeholder model (the Chaotic slab with the
  Creative rift texture), pickaxe tag, break times, lang, guide and wiki lines. Not on the kit ladder; carries no OP on
  its item.
- Fusion upgrade recipes `soul_spawner/draconic_soul_spawner` and `soul_spawner/chaotic_soul_spawner` (behind the
  switch), `SoulSpawners.SpawnerItem` carries the data.
- `blockedMobs` in `[soulSpawner]`, `SpawnerLogic.blockedByServer`.
- Tests: `SpawnerLogicTest` (balance rules, block list, lang keys), GameTests `soul_spawner_nearby_cap`,
  `soul_spawner_tick_budget`, `soul_spawner_creative_needs_no_power`, `soul_spawner_fusion_upgrade_keeps_data`, and the
  Creative id in `CreativeTierGameTests`.

## Left after part 2 (for the issue)

- [ ] In-game test (kit swaps, fusion upgrade, rates, caps, redstone, break and place, Ward, Creative spawner), then the switch on.
- [ ] Final art per tier and for the Creative block; kit icons; a renderer for the soul mob in the cage (PC hub list).
- [ ] Optional screen (the spawn area is fixed like DE's; needs the real client).
- [ ] Wiki publish from `docs/wiki/soul-spawner.md` (hub).
