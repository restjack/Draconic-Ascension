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
fit, since a picked-up creature is an item.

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

Cosmetics (crystal colour dyes, name tags, a collar or trim per tier), advancements or a quest chapter from the first
companion through each tier.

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
