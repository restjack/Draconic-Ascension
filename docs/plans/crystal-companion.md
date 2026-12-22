# Crystal Companion (#613)

A crystal creature in the mod's crystal colours that follows its owner the way a tamed wolf does and helps out: it
guards, farms and collects, it grows with the tiers, and when it dies it shatters into a core that can be grown back
into the same creature. The concept art and the two model sheets are in `docs/mockups/crystal-companion/`.

This page is the plan for the whole feature. It is built in six parts, one at a time; each part lands on its own and
leaves the game working.

## The creature

- **Body:** a four-legged wolf/fox-like creature: a dark stone body covered in crystal shards, cyan eyes and a glowing
  heart on its chest. About 1 block tall and 1.5 blocks long at the first tier.
- **Model:** cuboids built in code, from the model sheets (16 px = 1 block): body 6x6x10, head 6x6x6, snout 4x3x3,
  ears 2x2x1, legs 2x6x2, tail 2x2x6, crystal shards 2x3x2 and 2x4x2, leg shards 1x2x1. About 8 to 14 shards per
  tier, so it stays readable and cheap to draw. The head sits a little higher and further forward than on the sheet,
  so the chest heart shows.
- **Tiers:** Draconium (purple / blue-violet shards), Wyvern (magenta, gold-bronze trim), Draconic (orange-gold), Chaos
  (red, glowing cracks). The body stays dark stone on every tier; the shard colour and count rise per tier, and it
  grows: 1.0x, 1.15x, 1.3x, 1.5x.
- **Animation:** the head looks at its owner, at nearby players and mobs, and around on its own. The tail shows its
  mood: up when healthy and following, down when hurt or sitting. Walk and trot leg swing, a sit pose, idle moves
  (sniff, stretch, lie down after sitting a while). The chest heart pulses and glows brighter at night (and when
  charged, from part 3).
- **Water:** it can go into water, paddles like a wolf, never drowns, and follows its owner through water. Back on land
  it shakes off the water like a wolf, with a few crystal sparkles.
- **Sounds (later part):** crystal chime footsteps, a low hum, a glass shatter on death.

## Controls

- **Right-click** (owner, empty hand): sit or stand.
- **Shift-right-click** (owner, empty hand): pick it up into the inventory as its item, with all its data. This is also
  the way to dismiss it on purpose.
- **Right-click with an item:** set its role (part 2: sword, shield or bone), or heal it (part 3).
- Only the owner can pick it up or give it orders. Name tags work.
- **Whistle or remote** (part 6): calls it back to its owner from anywhere.

## Roles (parts 2 and 4)

- **Follow:** follows its owner like a tamed wolf, teleporting to them when far away (never into lava or onto a water
  edge; the vanilla follow rules).
- **Guard area:** stays at one spot and defends it, like an Iron Golem.
- **Fighter:** with a tier effect: Draconic knocks enemies back, Chaos deals chaos damage. Target filter: never attacks
  players or tamed animals, and can keep away from creepers so explosions don't hit the base.
- **Farmer:** harvests and replants from a linked chest, uses bonemeal from the chest, a small carry pouch at higher
  tiers. A config switch turns farming off on servers.
- **Collector:** picks up nearby dropped items and XP and puts them in a linked chest.

## Death, core, seed and charger (part 3)

- When it dies it shatters into a burst of crystal pieces. One piece is its **core**: an item that keeps all of the
  creature's data (name, tier, role, upgrades, linked chest). The core never despawns and survives fire and lava.
- The core's tooltip says: throw it into water with glowstone. Done that way it turns into a **seed** that still holds
  the data (the summoning-crystal ritual code from the Guardian respawn can be reused).
- The seed goes in a **charger** (a dark steel block with blue light strips and a heart window). It uses power and the
  creature regrows on top of it. The power per tier is the balance lever.
- **Healing:** slowly near DA crystals or on its charger, fast when fed crystal shards.
- **Last stand** (part 5): higher tiers get a shield once a day that saves them from one death.

## Upgrades (part 5)

Put it (picked up, as its item, core or seed) in the charger with the upgrade material, or in a crafting table. Both
fit, since a picked-up creature is an item. Built in part 5: see "Part 5" below.

## Data model

- **One id per creature.** Each creature gets a random id (a UUID) the first time it is placed. The id never changes:
  not on pick-up, death, regrowth or upgrade.
- **The item holds the data.** The creature's item (and later its core and seed) carries one data component with the
  id, name, tier, health and owner, and later the role, upgrades and linked chest. Picking it up writes the component;
  placing it reads it back.
- **No duplicates.** A living creature and its item, core or seed can never both exist. Part 1 keeps this by its
  actions: placing uses up the item, and picking up removes the creature. Placing refuses an id that is already alive
  in a loaded world. Part 3 adds a saved list of ids per world (alive, core, seed), so an old copy of an item from a
  backup or a duplication bug is refused everywhere and the per-player limit counts unloaded creatures too.
- **Owner only.** The item keeps its owner. Only the owner can place a creature that has an owner, pick it up or give
  it orders. A freshly crafted item has no owner; whoever places it first becomes the owner.

## Info, config and safety

- Jade and the item tooltip show tier, health, role and owner.
- Config: the `crystalCompanion` feature switch (the recipes), a limit per player, later a farming switch. The server
  bench checks its load: goals stay vanilla and cheap, farm scans are throttled.

## Later

A quest chapter for the companion branch (the advancements came in part 6), its own sounds, a whistle that reaches other
dimensions.

## The six parts

1. Entity, model and animation (head, tail, idle moves), taming, follow, sit, water, pick up.
2. Fighter and Guard area roles, target filter.
3. Core, seed and charger regrow loop, healing, no-duplicate id list.
4. Farmer and Collector roles with a linked chest.
5. Tier upgrades (charger or crafting table), tier effects, last stand shield.
6. Whistle or remote, Jade, config, cosmetics, advancements.

## Part 1

- **Entity** `crystal_companion`: a tamable animal like a wolf, first tier only (Draconium look). Goals: float in water,
  sit when ordered, follow the owner (vanilla teleport rules), a short stroll, look at players and nearby mobs, look
  around. No fighting, no breeding.
- **Model and texture:** cuboids in code from the sheet; the texture is drawn by `tools/make_crystal_companion.py`
  (plain Python, no image libraries). A glow layer lights the eyes, heart and shards; the heart pulses and is
  brighter at night.
- **Animation:** head look, tail mood, leg swing, sit, idle sniff and stretch, lie down after sitting a while, the
  shake with sparkles after leaving water.
- **Obtaining:** the **Crystal Companion** item, crafted from Draconium and crystal materials (behind the
  `crystalCompanion` switch). Right-clicking a block with it places the creature, owned by the player.
- **Controls:** right-click to sit or stand, shift-right-click to pick it up as the same item with its id, name and
  health. Owner only. Name tags work.
- **Data:** the id on the creature and on the item; the tooltip shows the name, health and owner.
- **Death (until part 3):** it drops its Crystal Companion item (fire resistant, never despawns), with the same id and
  full health, so nothing is lost before the core and seed loop exists.
- **Config:** `crystalCompanion` switch for the recipe, off by default until the owner has tried it in game; `[crystalCompanion] maxPerPlayer` in the server file. Until
  part 3 the limit counts the player's creatures in loaded chunks.
- A guide page, a Jade line, the CHANGELOG line.

## Part 2

- **Roles** (`CompanionRules.Role`, saved on the creature as `Role` and on its item as `role`; a part 1 item or save
  loads as Follow): **Follow** (the default, never fights), **Fighter**, **Guard area**.
- **Setting the role:** the owner right-clicks the creature with an item: a sword (`#minecraft:swords`) makes it a
  Fighter, a shield (`#c:tools/shield`) makes it guard where it stands, a bone (`#c:bones`) sets it back to Follow. One
  item per role, so there is no cycle to learn. A stranger gets the "belongs to" message. The action bar says the new
  role; the item tooltip and Jade show it (Jade adds the guard radius).
- **Fighter:** the tamed wolf's goals: attacks what hurts its owner, what its owner attacks and what hurts it; leaps
  (the wolf's 0.4) and bites. A pounce pose plays on each leap and bite (entity event 4). Damage 5 at the first tier
  (a tamed wolf deals 4), from `[crystalCompanion] damage`, read on each bite. No tier effects yet (part 5).
- **Guard area:** the guard point is the block it stood on when the role was set (saved as `GuardPos`). The point and
  `[crystalCompanion] guardRadius` (8, from 2 to 16) are the mob's home, so vanilla strolls stay inside, target goals
  skip mobs outside it, the bite does not chase out of it, and it walks back when outside (Iron Golem style). It looks
  for hostile mobs (`Enemy`) with the Iron Golem's target goal (a scan about every 5 ticks, line of sight needed) and
  fights back when hurt. A target more than 4 blocks past the radius is dropped (checked once a second). It never
  follows or teleports to its owner while guarding. Picked up and placed again, it guards where it is placed. A lead
  takes over its home while leashed; the area comes back within a second of unleashing.
- **Target filter** (`CompanionRules.mayTarget`, a pure predicate): Follow never attacks. Fighter and Guard attack mobs
  only, never players (also on PvP servers), their owner, pets (any owned animal, so also the owner's other pets),
  villagers and wandering traders, Iron and Snow Golems, other companions, or creepers (never targeted, so a fight never
  sets one off at the base; stepping away from a hissing creeper is left for later). It runs in `canAttack`,
  `wantsToAttack` and `setTarget`, so no goal can get past it.
- **Combat:** it takes damage and can die; the part 1 death drop stays until part 3. No healing yet (part 3).

## Part 3

The death and regrowth loop, healing and the list of companion ids. The owner said "go with suggestions"; the picks
are marked (pick).

- **Death:** it shatters: amethyst cluster and dark stone break particles, a few end-rod sparks, the amethyst cluster
  break and glass break sounds (`CompanionLoop.shatter`). Particles only, no cosmetic shard items (pick: no loot spam).
  It drops one **Dormant Crystal Core** (`companion_core`) with all its data (the same `CompanionData` component: id,
  name, tier, role, owner; health 0 = full when it regrows). This replaces part 1's death drop of the companion item.
  Not through the loot rules, so it drops with mob loot off too.
- **A dropped core, seed or picked-up companion item** (any holder with companion data; `CompanionLoop.guard`): never
  despawns (unlimited lifetime), can't be hurt by anything (`canBeHurtBy` false: fire, lava, cactus, explosions), floats
  up out of lava like Netherite (vanilla, for a fire-proof item). **The void** (pick): when it falls 8 blocks below the
  world's bottom it goes to its owner: into their inventory (or at their feet when it is full) if they are online,
  else onto the world's list and into their inventory on their next login, with an action bar line. A holder with no
  owner (only a never-placed, crafted item, which has no data) is a plain item.
- **The ritual** (pick: no Guardian code reused: the Guardian respawn ritual is a block ritual around summoning crystals,
  not an item in water, so this is a small check of its own): a core item lying in water, checked every 10 ticks, with
  a glowstone dust item within 2 blocks turns into a **Crystal Seed** (`companion_seed`) with the same data, using up
  one glowstone dust. Glow and end-rod particles, the amethyst resonate and brewing stand sounds. A copy that the list
  refuses only puffs smoke. Tooltip: "Throw into water with glowstone dust".
- **Companion Charger** (`companion_charger`): a full block of dark steel with blue light strips and a heart window on
  the sides and a glowing crystal pad on top, from the concept picture. Art from `tools/make_crystal_companion.py`
  (also the 32x and 64x HD faces, run by `make_hd_pack.py`). Right-click it with a seed to put it in (the seed is used
  up, also in creative: one holder); sneak and right-click with an empty hand to take it out (the progress so far is
  lost); right-click with an empty hand: the status on the action bar (also in Jade, with the stored energy). It takes
  OP from cables or a crystal binder (the Brandon's Core energy capability, like the other DA machines; receive only).
  Each tick a seed is in, it pays its share of the regrow cost; no power, no progress. When the time is up it regrows
  the companion on top of it at full health, owned by the seed's owner (who need not be online), once there are two
  free blocks on top, the list allows it and the owner is under the per-player limit (it waits otherwise and says why).
  Breaking the charger drops the seed. **Cost** (pick): 1M OP over 30 seconds for Draconium, 4 times more for each tier
  above (part 5's tiers), `[crystalCompanion] regrowEnergy` and `regrowSeconds`. The buffer holds the Draconium cost.
  Recipe (pick): Draconium ingots, a Draconium Core, tinted glass, amethyst shards and an iron block, behind the
  `crystalCompanion` switch like the companion's recipe. JEI pages for the charger, the core and the seed.
- **Picked-up companion in the charger:** skipped (it heals in the world near the charger instead).
- **Healing** (pick): an amethyst shard right-clicked on a hurt companion heals 4 and is used up (anyone may feed it, like
  a wolf; never at full health, so a shard is never wasted). A powered charger heals companions within 8 blocks one
  point every 5 seconds, and one standing on top of it one point every second, for `healEnergy` (1,000 OP) a point.
  The cheap rule: the charger does one entity box search a second; the companion checks nothing. Only the charger
  counts as a "DA crystal" for healing, so there is one check, not a scan for many block kinds.
- **The list of companion ids** (`CompanionIds`, overworld saved data, `crystal_companions`; rules in
  `CompanionIdRules`, unit-tested): for each id its state (ALIVE, ITEM, CORE, SEED, or GONE when the creature was
  removed without dying), a generation number, its latest owner and where the creature was last seen. Every holder
  (creature, item, core, seed) carries the generation it was made at (`gen` in the data component, `CompanionGen` on
  the creature). Each move (placed, picked up, died, ritual, regrown) writes the next number to the list and to the new
  holder. The rules:
  1. An id not on the list is accepted and added (a new companion, or one from before the list: a creature joins on
     its first tick, an item when it is placed).
  2. A creature with that id alive in a loaded chunk always refuses a second one (as in part 1).
  3. A holder at least as new as the list's number is accepted: the newest valid move wins. A number above the
     list's (the world data restored from an older backup) is accepted too, so the list never loses a companion.
  4. An older holder is a copy and is refused ("an old copy" on the action bar). The one exception: the list says the
     creature is out, but its last known chunk is loaded and it is not there (or it was removed without dying); then
     the holder it came from (one number behind) may take its place, so a crash between saves never loses one.
  5. A creature that loads but is older than the list (a copy, from a backup) is left alone, never deleted, but can't
     be picked up and leaves no core when it dies: its companion lives on in the newer holder.
  The per-player limit counts the list's ALIVE entries for that owner (companions in unloaded chunks too), or the
  loaded ones when more. A real companion is never deleted by the list: it only refuses moves.
- **Config** `[crystalCompanion]`: `regrowEnergy` (1,000,000), `regrowSeconds` (30), `healEnergy` (1,000), read live.
- **Not in part 3:** Jade lines for the core and seed items, a command to clear a stuck id (an op tool for part 6 if
  one is ever needed), upgrades in the charger (part 5).

## Part 4

The Farmer and Collector roles with a linked chest. The owner said "go with suggestions"; the picks are marked (pick).

- **Roles** (`CompanionRules.Role` `FARMER`, `COLLECTOR`; saved by name like the others): a hoe (`#minecraft:hoes`)
  makes it a Farmer, a hopper a Collector (pick: a hopper reads as "into a chest"; a bundle has many colours). Neither
  fights (`fights()` is now Fighter and Guard only) and neither follows its owner while at work.
- **Linking** (pick: the role item links, no second step): the same right-click links the nearest block that holds
  items (any block with the item capability: a chest, barrel, or a modded store) within 4 blocks
  (`LINK_REACH`) of the companion, so the owner walks it next to the chest and clicks. With none near, the old link is
  kept if its chest is still there and within reach; else the order is refused with an action bar line and the role
  stays. A second click next to another chest moves the link. The link (`GlobalPos`: dimension and position) is saved
  on the creature (`Chest`) and in the item data (`chest`), so the item, the core, the seed and a regrowth keep it; it
  is kept when the role changes (a hoe again uses it if no other chest is near).
- **At work:** the chest's area is the mob's home (the work radius + 2, so it reaches the edge), like a guard's; strolls
  stay inside and it walks back when pushed out. More than 32 blocks (`WORK_REACH`) from its chest or in another
  dimension (picked up and let out elsewhere), it follows its owner like Follow until it is back within 32 blocks,
  then goes back to work (pick). Sitting pauses the work. A broken chest pauses it ("its chest is gone" in Jade).
- **Farmer** (`CompanionWork`): the area is `[crystalCompanion] workRadius` (8, 2 to 16) around the chest and 2 blocks
  above and below it. Crops (pick): every `CropBlock` (wheat, carrots, potatoes, beetroot, other mods' crops built on
  it, DA's Chaos crop) and nether wart; not cocoa (needs a facing on a log), melons, pumpkins, sugar cane or the pitcher
  plant (left for later). Ripe = the crop's max age. It walks to the nearest ripe crop and, within 2 blocks, harvests
  it: a block break as the owner (a fake player with the owner's id), refused by spawn protection, claims, Ward
  Crystals and a cancelled break event, the Crystal Quarry's checks (`QuarryWorld.waitAt`, `QuarryWorld.cancelled`);
  a refused crop is skipped until the next full scan and Jade says "a claim stops it here". The drops (the crop's loot,
  no tool) go into the chest; what does not fit lands on top of the chest. It plants the same crop again (its
  pick-block item: wheat seeds, a carrot, nether wart) from the chest, else from the harvest's drops (pick), else
  leaves the spot empty. It only swaps the crop block, so the farmland stays, and it never tramples farmland in any
  role (`canTrample` false). **Bone meal** (pick: sparingly): when no crop is ripe, one bone meal from the chest on the
  nearest young crop, at most one every 5 seconds (`BONEMEAL_EVERY`); never on nether wart. **Farm pose:** entity event
  10 (the sheep's eat-grass number) dips the head for 16 ticks while the server sends item pieces of the seed (or bone
  meal) from its snout.
- **Farming switch** (the owner's "switch to turn farming off on servers"): `[crystalCompanion] farming`, on by
  default (pick, as the owner said), read live; off, Farmers wait at their chest and Jade says "farming is off". The
  whole feature stays behind `crystalCompanion`. GameTests set a switch on the companion (`work.testFarming`), never
  the config.
- **Collector:** every second it looks for dropped items in its area (the chest's square, 3 blocks up and down), walks
  to the nearest and, within 2 blocks, puts it into the chest; what does not fit stays on the ground and Jade says the
  chest is full. The filter (`CompanionRules.mayCollect`, unit-tested): never an item whose pickup delay runs, one a
  player threw less than 5 seconds ago, one flagged `PreventRemoteMovement` in its persistent data (the flag other
  mods' magnets honour), one in the item tag `draconicascension:companion_never_collects` (empty, for packs), or a
  companion's own item, core or seed (left where its owner looks for it). **XP** (pick): a chest can't hold XP and the
  Rift Magnet's XP tank is its own, so the Collector takes whole XP orbs into itself (up to 10,000 points, `StoredXp`)
  and gives them to its owner straight into their XP bar when they come within 4 blocks (not as an orb: one the owner
  can't pick up, as a spectator, would only be taken again); picking it up drops them as an orb at the owner's feet; on death they drop where it fell. Jade shows the points held.
- **Carry pouch:** skipped (tiers are part 5); `CompanionRules.pouchSlots(tier)` is the hook, 0 for now.
- **Cost** (the server bench check): a Farmer scans at most 512 blocks (`SCAN_MAX`) every 40 ticks (`SCAN_EVERY`), so
  the default area (17 x 17 x 5 = 1,445 blocks) is covered in 3 scans (6 seconds); the crops found are kept in a set,
  and every second it picks a job from the set (a block-state read per known crop). A Collector does one entity box
  search a second. Jobs need walking, so at most about one harvest or pick-up a second. A job it can't reach in 10
  seconds is skipped: a crop until the next full scan, an item or orb for 30 seconds. Notes in docs/BENCH.md, "Crystal Companion work".
- **Jade:** the role with the work radius, the linked chest's position, what it is doing (working, no chest, chest
  gone, too far, farming off, a claim, chest full, sitting) and the XP held. The item and core tooltips show the
  linked chest.
- **Not in part 4:** a carry pouch, cocoa and stem crops, a filter for the Collector, putting XP into a tank.

## Part 5

Tiers, upgrades, the tier bites, the last stand and the carry pouch. The owner said "go with suggestions"; the picks
are marked (pick).

- **The tier table** (`CompanionRules.TIERS`, one row per tier, unit-tested; pick: the numbers):

  | Tier | Size | Health | Bite (x `damage`) | Speed | Work radius | Pouch | Bite effect | Last stand |
  |---|---|---|---|---|---|---|---|---|
  | Draconium | 1.0 | 30 | 1.0 (5) | 0.30 | +0 | 0 | none | no |
  | Wyvern | 1.15 | 40 | 1.4 (7) | 0.31 | +2 | 3 | Slowness I, 2 s | no |
  | Draconic | 1.3 | 55 | 2.0 (10) | 0.32 | +4 | 6 | knockback 1.0 | yes |
  | Chaos | 1.5 | 75 | 2.8 (14) | 0.33 | +6 | 9 | chaos damage, knockback 1.0 | yes |

  Only the first tier's bite and the work radius are server settings (`damage`, `workRadius`); the tiers multiply or add
  to them (pick: one table in code, no new config keys). The tier is synced to the client (entity data) and sets the
  max health, speed and the vanilla scale attribute, so the hitbox and the model grow together (pick: the scale
  attribute, not a new entity type per tier). Health is kept on an upgrade and capped at the max.
- **Look:** the same model with a shard set per tier (`CompanionModel.TIER_SHARDS`, the higher tiers' parts shown by
  tier): Draconium 9 body shards (the sparse layout), Wyvern 11 (a shard on each flank), Draconic 13 (a second pair
  along the back, the dense "double crystal" look), Chaos 14 (a big spine shard). One texture pair per tier from
  `tools/make_crystal_companion.py`, all on the same layout, dark stone on every tier: Draconium purple with cyan
  eyes and heart (unchanged), Wyvern magenta with gold-bronze trim bands on the brow, collar and legs, Draconic
  orange-gold (pick: with darker gold bands, as in the concept picture), Chaos red with glowing red cracks in the stone
  (on the glow layer). The eyes and heart take the tier's colour (pick). The item icon stays one icon for all tiers
  (pick; the tooltip says the tier).
- **Upgrade materials** (pick): one tag per tier, `draconicascension:companion_upgrade/wyvern` (a Wyvern Core),
  `.../draconic` (an Awakened Core) and `.../chaos` (a Chaotic Core), so packs can change them. Tiers go one at a time.
- **Charger upgrade** (`CompanionChargerTile`): the charger now also takes a picked-up companion or a Dormant Crystal
  Core (pick: both, as the owner listed; a core skips the water ritual only when it is upgraded). Right-click with the
  holder, then right-click with the next tier's core (one is used; not in creative). It then regrows one tier up for
  the higher tier's regrow cost (part 3's x4 per tier: 4M, 16M, 64M OP by default) over the same 30 seconds, at full
  health, keeping the id, name, role, chest, pouch, last stand and owner. A seed with no material regrows at its own
  tier as before; a core or picked-up companion with no material waits ("waiting for the upgrade material"). The wrong
  tier's core is refused with a line naming the right one; a Chaos core or companion item is refused (nothing above).
  Adding the material restarts the progress (pick: no cheap first ticks). Sneak-right-click takes the holder out as
  what it came in as, with the material. Breaking the charger drops both. A holder that goes in moves on on the id list
  (pick, also for seeds now), so a copy of it is refused from then on.
- **Crafting upgrade** (`CompanionUpgradeRecipe`, type `draconicascension:companion_upgrade`, files
  `recipe/crystal_companion/upgrade_<tier>.json` behind `crystalCompanion`): shapeless, the picked-up companion of the
  tier below, the tier's core and four tier materials (pick: Draconium Ingots, Awakened Draconium Ingots, Large Chaos
  Fragments; more than the charger since it needs no power). Only a picked-up companion item (not a core or seed: pick,
  the owner's "crafting table" was for the picked-up creature). The preview refuses a companion the id list refuses;
  taking the result moves the list on (`CompanionItem.onCraftedBy`), so the old item and any copy are old copies from
  then on and can't be upgraded or placed. The list is not asked while the take works out the leftovers, so the grid is
  always used up as shown. Crafting by a machine with no player (no `onCraftedBy`) still uses the companion up, so no
  copy is made. JEI shows it in the crafting category (`DAJeiCompanionUpgrade`), with an example companion.
- **Bites** (`CrystalCompanion.doHurtTarget`): Wyvern Slowness I for 2 seconds (pick: small); Draconic an extra
  knockback of 1.0 on each bite; Chaos deals its bite as `draconicascension:companion_chaos` damage (pick: DA's own
  damage type with its own death line, put in DE's `draconicevolution:chaotic` tag and the vanilla `bypasses_armor`
  tag; DE's own chaos type is its implosion, with the wrong death line), and the Draconic knockback, with red sparks.
- **Last stand** (pick: Draconic and Chaos only, as the issue's "higher tiers"): once per in-game day (24,000 ticks of
  world time since the last use, `LAST_STAND_COOLDOWN`), a killing blow leaves it at 1 health, clears its effects and
  gives Resistance IV for 5 seconds, with totem and end-rod particles, a chime and an action bar line to its owner.
  Not against damage that bypasses invulnerability (the void, /kill), and never for an old copy. The time is saved on
  the creature (`LastStand`) and in the data (`last_stand`), so picking it up, its core and its seed keep it; a world
  whose clock is behind the saved time (moved to another world) counts it as ready. Jade and the tooltip show "ready"
  or "ready in ...".
- **Carry pouch** (pick: 0, 3, 6, 9 slots): a Farmer's harvest and a Collector's pick-up that the chest can't take go
  into the pouch first, the rest as before (on top of the chest, or left on the ground). Once a second, while at work,
  the pouch is emptied into the chest as far as it has room. A non-worker keeps its pouch but does not use it. It is
  saved on the creature (`Pouch`) and in the data (`pouch`, the vanilla container contents), so picking it up and the
  charger keep it. On death its items drop where it died and the core's pouch is empty (pick: never in two places).
  Jade shows the slots used for a worker; the tooltip the items held.
- **Cost:** no new scans. The largest work radius is now 22 blocks (16 + 6): a full Farmer pass is about 20 scans of
  512 blocks (40 seconds), the same cost a second.
- **Not in part 5:** an item icon per tier, a tier shown in the item's name, upgrades by Fusion Crafting (the owner
  picked the charger and the crafting table), a filter for the pouch.

## Part 6

The whistle, the op command, the Collector's XP, more crops, polish, cosmetics and advancements. The owner said "go
with suggestions"; the picks are marked (pick).

- **Companion Whistle** (`CompanionWhistleItem`, item `companion_whistle`, recipe `recipe/crystal_companion/
  companion_whistle.json` behind `crystalCompanion`: shapeless, a Draconium Ingot, two amethyst shards and a bone;
  pick). Use: every companion of the user's that is out in a loaded chunk is asked `CompanionRules.whistle`: one that
  follows (Follow or Fighter), standing and not on a lead, in the user's dimension, jumps to a free walkable spot 2 to
  3 blocks from the user (`callTo`, 20 tries, the same rules as the wolf's teleport; a "no room" count when none).
  Sitting, Guard and worker companions stay (pick: the whistle never breaks an order). Other dimensions are counted,
  never moved, and unloaded companions are counted from the id list (alive minus loaded), never loaded (pick: no chunk
  loading). One within 4 blocks counts as called. The action bar sums it up; a 2 second cooldown (pick). Sneak-use
  lists each companion out with its role, position and distance (or dimension), then the unloaded count (pick: a
  readout in chat, no screen). It needs no linking: it only ever calls its user's own companions.
- **Op command** `/da companion` (`CompanionCommand`, permission level 2 like every `/da` op command): `list
  [<player>]` (the id list's entries of a player, by name, UUID or the name cache, with state, generation and the last
  seen spot), `clear <id>` and `adopt [<id>]`. Each command is written to the server log. Both look for holders with
  one scan of what is loaded (`find`): companions out, item entities, online players' inventories, ender chests and
  carried items, and cores waiting to go back from the void. Chests, machines, charger slots and offline players'
  inventories are not scanned (pick): a holder there is newer than the list only if the list moved on without it,
  which never happens, so after a clear it can become the companion once, like any holder, and every other copy is
  refused.
  - **Clear** (`CompanionIdRules.mayClear`, `cleared`): refused while the newest holder (the list's generation) is
    found; otherwise the entry becomes `CLEARED` (a new state, saved by name). The next holder of any generation that
    moves is allowed once and the move puts the list above every holder from before, so a copy that turns up later is
    an old copy: never two (pick: no "confirm" flag, the refusal is the safety).
  - **Adopt** (`mayAdopt`): the restored creature (looked at within 8 blocks, else the nearest old copy; or by id) is
    made the real one: the list moves to a new generation that the creature takes (`adopted`). Refused when another
    creature with the id is out, when a holder at the list's generation is found (it would be two), or when the
    creature is not an old copy.
- **Collector XP** (pick: orbs at the owner, so Mending works): the held XP is paid out as new orbs at the owner's
  feet, split like vanilla, with no motion, never merged into other orbs, and flagged with the persistent tag
  `draconicascension:companion_given` (`CompanionWork.giveOrbs`). A Collector never takes a flagged orb
  (`CompanionRules.mayTakeOrb`, `takesOrb`), so a nearby Collector can't take it back. Never paid to a fake player or
  a spectator (`receivesXp`); the XP waits. Picking it up pays out the same way.
- **More crops** (`CompanionWork.harvestKind`): `CROP` (as before), `COCOA` (a cocoa pod, ripe at age 2; replanted
  from a cocoa bean in the chest or the harvest, as the same pod at age 0 on the same log; young pods get bone meal)
  and `FRUIT` (a melon or pumpkin that an attached stem faces, `CompanionRules.stemFaces`; always ripe, taken, never
  replanted, and the stem is never broken or bone-mealed). A melon or pumpkin no stem faces (placed by a player) is
  left alone. Every harvest goes through the same claim and protection check as before.
- **Jade and polish:** Jade marks an old copy ("An old copy: its companion lives on elsewhere"). The item tooltip shows the
  dye. No new config keys (pick).
- **Cosmetics:** any dye on a tamed companion by its owner colours its crystals (one dye used, not in creative; the
  same colour again uses none); sneak with a dye washes it off. The colour is the 12th field of the data (`dye`, -1
  for none), synced to the client and saved on the creature, so pick-up, the core, the seed, the charger and an
  upgrade keep it. The renderer draws a grey copy of the crystals (`dye.png`, `dye_glow.png`, made by
  `tools/make_crystal_companion.py` from the pixels that differ between a grey and a plain draw) tinted with the
  dye's colour over the tier's crystals (pick: the dyed glow replaces the tier glow, so dyed Chaos cracks don't glow).
  Draconium gets a purple collar band and Chaos a dark red one, next to Wyvern's and Draconic's bands (pick: a collar
  per tier, no new model parts).
- **Advancements** (7, under the DA tree, each behind DE and `crystalCompanion`): first companion (from the Drake
  step), first harvest, first regrowth, Wyvern, Draconic and Chaos tier, last stand. Triggers in `DATriggers`, fired
  by `CompanionAdvancements` for the online owner: placing, a regrow, an upgrade (each tier up to the new one), a last
  stand, a Farmer's harvest. The branch is counted apart from the tree's size limit (#444) and has no quests yet
  (pick: quests when the feature is on by default).
- **Proposal: default on?** Keep `crystalCompanion` off until the owner has tried parts 1 to 6 in game (the looks,
  the whistle, a Farmer and Collector at a real farm); then turn it on in its own small job.
- **Not in part 6:** a whistle across dimensions, companion sounds, a quest chapter, a screen for the list, scanning
  chests and offline players for the command.
