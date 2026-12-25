# Changelog

All notable changes to Draconic Ascension, newest first. The format follows
[Keep a Changelog](https://keepachangelog.com/en/1.1.0/): each version has Added, Changed, Fixed and Removed parts.

Every job that lands on `main` adds one plain-language line under **Unreleased** (what a player notices, with the issue
number). At release time the Unreleased section becomes the version's section, and the GitHub release notes are copied
from it. Also bump `update.json` (the Mods list update check) to the new version. Versions 1.8.2 and before were
moved here from the README (#475) as they were written there, without the Added / Changed parts.

## [Unreleased]

### Added

- **Crystal Companion**, part 1 (off by default while it is built: `crystalCompanion`): a crystal creature that
  follows its owner like a tamed wolf. Right-click a block with the Crystal Companion item to let it out; right-click it
  to make it sit or stand, sneak and right-click to pick it up again with its name and health. Only its owner can give
  it orders. It swims, never drowns and shakes off the water; its tail shows its mood and its chest heart glows. If it
  dies it drops its item again. Most per player: 3, set by the server (#613).
- **Crystal Companion**, part 2: roles. Right-click your companion with a sword to make it a **Fighter** (it defends
  you like a tamed wolf and pounces at what hurts you or what you attack), with a shield to make it **guard** the spot
  where it stands (it attacks hostile mobs that come within 8 blocks, like an Iron Golem, and stays there), or with a
  bone to make it just follow you. It never attacks players, pets, villagers, golems, other companions or creepers.
  It keeps its role when picked up. Jade and the tooltip show the role. Bite damage (5) and the guard radius are
  server settings (#613).
- **Crystal Companion**, part 3: death and regrowth. A companion that dies shatters into a **Dormant Crystal Core**
  that keeps its name, tier, role and owner; the core never despawns, can't burn or be blown up, and comes back to its
  owner from the void. Throw it into water with glowstone dust to turn it into a **Crystal Seed**, and put the seed in
  the new **Companion Charger**: with power (1M OP over 30 seconds for Draconium) it regrows the same companion on top.
  Amethyst shards heal a hurt companion by 4, and a powered charger heals companions near it slowly and on top of it
  fast. The world now keeps a list of every companion, so a copied item, core or seed is refused and the per-player
  limit counts companions in unloaded chunks too (#613).
- **Crystal Companion**, part 4: Farmer and Collector. Next to a chest, right-click your companion with a hoe to make
  it a **Farmer**: it harvests fully grown crops up to 8 blocks around the chest into the chest, plants them again
  with seeds from the chest, uses the chest's bone meal sparingly and never tramples farmland; claims and spawn
  protection stop it. Right-click it with a hopper to make it a **Collector**: it picks up dropped items around the
  chest and puts them in it, and holds XP orbs for you until you come near. It skips items just thrown by a player and
  items other mods mark as not for magnets. The chest stays linked through pick-up, death and regrowth; Jade shows the
  chest and what it is doing. Server settings: `farming` (on) and `workRadius` (8) (#613).
- **Crystal Companion**, part 5: tiers. A companion now grows through Draconium, Wyvern, Draconic and Chaos: bigger
  (up to 1.5 times), more crystals in the tier's colour, more health, a harder bite, a wider work area and, for a
  Farmer or Collector, a carry pouch (3, 6 or 9 slots) for what the chest can't take. Upgrade it one tier in the
  Companion Charger (put in the picked-up companion, its core or seed, then the next tier's Wyvern, Awakened or
  Chaotic Core, for power) or in a crafting table (the companion, the core and four tier ingots or fragments); it keeps
  its name, role and chest. A Wyvern bite slows, a Draconic bite knocks back, a Chaos bite deals chaos damage through
  armour, and Draconic and Chaos companions survive one deadly blow a day (last stand). Jade and the tooltip show the
  last stand and the pouch (#613).
- **Crystal Companion**, part 6: the Companion Whistle calls your following companions to you (sneak-use lists them
  all). Any dye colours a companion's crystals, and the colour stays through pick-up, death and regrowth; Draconium
  and Chaos companions get a collar band. A Farmer now picks cocoa (and plants it again) and melons and pumpkins (never
  the stem). A Collector's XP comes out as orbs at your feet, so Mending works, and it never takes them back. New
  advancements for the first companion, its first harvest, the first regrowth, each tier and the first last stand.
  Jade marks an old copy. Ops get `/da companion list`, `clear` and `adopt` to sort out lost or restored companions
  (#613).
- **Crystal Companion** sounds: the companion now has its own sounds, all made from vanilla amethyst sounds: a soft
  chime now and then, crystal hits when hurt, an amethyst shatter when it dies, light crystal footsteps, and its own
  sounds for being let out, picked up, fed, given a role, called by the whistle and its last stand. A bigger tier
  sounds deeper. The Companion Charger, the whistle and the core-to-seed ritual have their own sounds too, and a
  Farmer or Collector at work plays one quiet amethyst tick at most every 2 seconds (no more pick-up sound per item).
  Every sound has a subtitle (#613).
- Crystal Weave: a Weave Relay or Weave I/O placed on a bottom slab, a path, farmland, snow layers or a carpet now sits
  on it instead of floating above it; the diamond, the jewels and the link beams move down with it. Full blocks, top
  slabs and stairs look as before, and the Weave Tap is unchanged (#668).
- Crystal Weave, part 1 of blocks with a built-in crystal (off by default while it is tried: `weaveBuiltIn`): a
  **Ward Crystal** or a **Crystal Quarry**'s crystal joins the Weave without a Weave I/O. Sneak-click a Weave Relay with
  the Crystal Binder, then click the block: it takes one of the Relay's links, and the range is the lower of the two
  tiers'. In the Relay's screen the block shows under the links with its own ports: click a port to turn it on,
  right-click to pick its colour. A Ward Crystal gives redstone while it turns mobs away (Threat) and while its power
  is short (Low power), and takes food into its store (Food). A quarry crystal gives the drops it holds (Mined items),
  gives redstone while it mines (Running), and a signal on Pause pauses it. A port only reaches the block itself. Jade
  on the block shows "Woven: linked to" the Relay. Breaking either end drops the link on both (#669).
- Crystal Weave, part 2 of blocks with a built-in crystal (same `weaveBuiltIn` switch): a **Solar Crystal**, a **Field
  Crystal** and a **Companion Charger** join a Weave Relay the same way. A Solar Crystal gives redstone while it makes
  power (Producing); its power still goes out by crystal links or its faces, not the Weave. A signal on a Field
  Crystal's Control port counts as a redstone signal on the crystal, so its own Control setting decides (With signal:
  on, Without signal: off). A Companion Charger gives redstone while it regrows or upgrades a companion (Growing); it
  still takes its power from a cable or crystal next to it (#669).
- Crystal Weave: **Weave Logic Cards** (off by default while they are tried: `weaveLogic`). One card for every gate:
  AND, OR, XOR, NOT, Timer, Counter, Compare and Latch, working on the Weave's redstone colours instead of redstone
  wiring. Right-click a Weave I/O with a card to put it in a logic slot (Drake 2 up to Chaotic 8), then set its gate,
  input colours, output colour and number in the I/O's new Logic view; right-click the air with a card to pick its gate
  first. A card taken out keeps its settings; a Counter's count, a Latch and a Timer are saved with the I/O. Jade and the
  Network view show what each card reads and gives. Cards run once per network update in a fixed order (a loop settles
  on the next tick), and the server caps the cards run per network (`logicCardsPerPass`, 64) (#670).
- Crystal Companion: **its own screen**. Sneak and right-click your companion with an empty hand to open it: a live 3D
  view of it that turns (drag to turn it), its health, name (Rename), tier and what it is doing, and four tabs. Role:
  the five roles and each role's settings (how close it stays; a Fighter's defend me, attack what I attack, attack
  hostiles nearby, retreat at low health; a Guard's radius, guard spot and area box; a Farmer's radius, which crops,
  replant, bone meal and chest; a Collector's radius, item filter, XP and chest). Behaviour: teleport to you on or off
  and from how far, and which players can hurt it (Nobody, Not me, Anyone; mobs always can, and other players still
  need PvP on). Look: the tier's colour, any of the 16 dye colours, any colour or rainbow (free in the screen), glow,
  collar, name tag and sound volume. Info: its numbers, its pouch with Take out, and the next tier. Sit / Stand, Call to
  me and Pick up are buttons in its side column, and Settings can copy, paste and reset its settings. The settings stay
  with it through a pick-up, a death and regrow, and a tier upgrade. Role items and dyes in your hand still work (#671).

### Changed

- Crystal Companion: a working Farmer or Collector still checks its chest once a second, but no longer posts a
  right-click event on it each time (other mods could see that as a click every second). The once-a-second check now
  uses the protection rules directly: spawn protection, another team's claim and a Ward Crystal that was there first.
  Linking a chest with a hoe or hopper still asks claim mods as before (#686).
- Needs Draconic Evolution `3.1.4-unofficial-1.50` (was 1.49). On an unlimited core fed by creative sources, the Monitor's
  1 h and 24 h graphs, "Avg 1 h" and the peak cards no longer show a big negative flow for a filling core (#651).
- The Monitor's Stats page and the screen's Low card say how far back the lowest fill goes while the core has less
  than a day of history (Low 45 min, Low 5 h); it starts over when the core's chunk unloads or the server restarts
  (#656).
- Ward Crystal: the food store now keeps the food you put in and gives back exactly those items when the crystal is
  broken (it used to turn everything into cooked beef and dried kelp). It holds up to 54 stacks within its food points,
  takes only whole items that fit (an item too big for the room left is refused, not eaten for less), and feeds
  players whole items, the biggest that fits what they are missing. Food stored before this update comes back once as
  cooked beef and dried kelp, as before (#662).
- Ward Crystal: the food store refuses food with special effects (golden apples, chorus fruit, spider eyes, rotten
  flesh, raw chicken, pufferfish and the like), since feeding gives only hunger and saturation. Such food already in a
  crystal stays there, is not fed to anyone, and drops as itself when the crystal is broken (#662).
- Crystal Companion: sneak + right-click with an empty hand now opens its screen instead of picking it up; Pick up is a
  button there. Other players now need the server's PvP on to hurt a companion (#671).
- Ward Crystal: sneak + right-click with an empty hand now asks first ("Sneak-click again within 3 s to reset this
  Ward"); only a second sneak-click within 3 seconds resets the crystal (#665).

### Fixed

- Crystal Quarry: a quarry paused by the Weave (its Pause port) now stays paused when the Relay's chunk unloads or the
  server restarts. The pause is saved with the controller and lasts until the Relay gives it no signal, is broken or
  unlinks the quarry; with the Weave built-in switch off it no longer counts (#683).
- Laser Drill: Freeze now turns only lava and water sources solid; flowing lava and water are cleared without leaving
  a block, so flowing water no longer gives endless packed ice. With the drill in the off hand, the main-hand tool's
  Fortune or Silk Touch no longer counts (the drill's own modules still do) (#681).
- Solar Crystal: taking the capacitor out, or swapping it for a smaller one, no longer deletes the stored OP above the
  smaller buffer. The crystal keeps it and sends it out as usual, and makes no new OP until it is below the new buffer,
  the same rule as the Fusion Conductor (#680).
- Config: pressing Reset on the config screen no longer runs the one-time config updates again at the next start
  (features switched back on, Laser Drill link ranges, Crystal Quarry speeds and Repair Station rules changed again).
  The `configVersion` marks now default to the current version; a file that a Reset already set to 0 is taken as
  updated (#673).
- Rift Tank screen: each player with the screen open now gets their own view. A player who may use the channel
  sees its contents while someone who may not has the same screen open, and that player sees none of them.
- Rift Tank: Cauldron mode, JEI recipe fill and the Bucket Card now pay the other-dimension OP cost away from the
  channel's home dimension, as pipes do. Without enough power they move nothing; JEI fill and the Bucket Card say so
  (#678).
- Personal and Team Rift Vaults and Rift Tanks: a side set to Off or In now shows its slots as empty (only their
  number and size), so a block put next to it can no longer read the channel's contents; a side set to Out or Both
  and Public channels show them as before. Items and fluids put in through such a side still go where they belong.
  The computer read methods follow the same rule: they show the contents only while a side is set to Out or Both
  (#677).
- Rift Tank upgrade: the channel's stored OP (up to the new tier's pool) now goes to the higher tier with the
  fluids and XP, and so do the slot locks, overflow modes, Spill target and alert when the higher channel has none of
  its own. A fluid keeps its slot, and the old channel is forgotten when no other tank uses it (#676).
- Weave built-in links (with the `weaveBuiltIn` switch on): a linked block whose chunk unloads and loads again
  gets its Weave power back; turning the switch off now gives every linked block 0 (a paused quarry runs again); and
  the Binder can unlink a built-in block while the switch is off (#682).
- Core Monitor: the Energy Core's rate limits stay with the whole screen that set them. A panel added to another
  screen watching the same core no longer claims them, breaking a screen's first panel hands them to the panels
  left, and they are cleared only when the screen's last panel goes. Screens from older saves keep their limits (#684).
- Weave Logic Cards (with the `weaveLogic` switch on): a card put into a lower-tier Weave I/O has any colour that
  tier can't use moved to one it can, as designs and copied threads already do, and the action bar says so. Clicks
  in the Relay's built-in list and the Logic view now name the block or card itself, so a click made just after
  another player changed the same list can't change the wrong row (#685).
- Laser Drill Tunnel mode: the "blocks left" count is worked out only when the bar is shown (twice a second, not
  every tick), and tunnel layers in chunks that are not loaded are no longer read, so a long tunnel does not load
  chunks (#679).
- Rift Tank and Vault fixes (#675): a fluid frozen while its mod was missing comes back once the mod is back; a
  Vault Upgrade Kit checks again that the items fit before it replaces the vault and uses the kit; Sort no longer
  throws an error on tanks with 32 or more slots and a frozen slot (frozen slots now go last); after Sort, each
  tank's shown slot, comparator slot and picked slot, the level graph and the Bucket Card follow their fluid; the
  Bucket Card only counts as near its tank while that tank is still there on the channel.
- Rift Tank: Take on a liquid XP channel holding more than about 2.1 billion points (only possible with a much raised
  server setting) takes only the points asked for; the rest used to be lost (#674).
- Field Crystal, Crystal Network Monitor and gadget screens (Compact Energy Core, Rift Magnet, Sensor, Weave,
  Pedestal): an action the screen does not know gets no answer, a change from a player who may not edit the block is
  answered only as often as a screen refresh, and changes are handled at most 20 a second per player and block.
- Vault Terminal pins: a terminal now keeps a pin only for a channel that exists and that its list shows the player,
  at most 64 per terminal and player. When the list is full, the channel opened longest ago that is not pinned makes
  room. On load, an entry over 64 keeps its pins and most recent channels (the channels themselves are untouched).
- Placed Crystal Lights: changing the shape or redstone mode now checks build rights (not in adventure mode, someone
  else's claim or spawn protection), like the Decorative Crystal.
- Compact Energy Core: a core placed from an item is now owned by the player who places it, and keeps its saved
  channel storage only if that player may join the channel (placed by a machine, storage is off). A core joins a
  channel only while its owner may use it. Cores already placed keep their owner and channel.
- Ward Crystal: what stood in a chunk before a Ward Crystal warded it keeps working for its owner. A Crystal Quarry job,
  a Crystal Companion's chest link and a Weave thread that were set up first are no longer stopped by another
  player's ward painted over them later; a ward that was there first still keeps new ones out. Each warded chunk now
  remembers when it was painted (chunks of crystals from older saves count as warded from the start, so nothing
  changes for them).
- Chrono Crystal: a placed Chrono Crystal now follows the same rule. It keeps speeding up blocks in a chunk that
  another player's Ward Crystal warded after the Chrono Crystal was placed; a ward that was there first still keeps it
  out. The crystal remembers when it was placed (one picked up and placed again counts from then; one from an older
  save counts from its first look after loading). The Chrono Burst Module still stops at any other player's ward.
- Rift Magnet: a placed Rift Magnet now follows the same rule. It keeps pulling items and XP in a chunk that another
  player's Ward Crystal warded after the magnet was placed; a ward that was there first still stops it. The magnet
  remembers when it was placed (one picked up and placed again counts from then; one from an older save counts from
  its first look after loading). What it takes is unchanged.
- Laser Drill config update: a Rift Link range a server owner had set by hand (any number of 0 or more, which used to
  mean "this dimension only") now keeps that tier in its own dimension, and a tier with `linkVaultAnywhere = false`
  keeps its old Rift Vault distance (Drake 64 stays 64) (#640, #641).
- The Laser Drill's Rift Link costs no extra power per block while its container is out of reach (in a dimension the
  drill can't reach, or past a server's distance limit); its drops come to you then anyway (#642).
- The Rift Link module's tooltip and the Rift Link and Tank Link JEI pages show the server's reach and power settings,
  not the defaults (#645).
- Taking the capacitor out of a Fusion Conductor (or breaking the conductor) no longer deletes stored OP above the
  smaller buffer: the conductor keeps it, takes no more in until it is below the size again, and crafts use it up.
  Only the owner, their team or an operator can take the capacitor out (#647).
- Monitor: switching a core off, its rate limits, flipping pylons, the reactor's "Shut down on alarm", a computer's
  `setActive` and linking with the binder now need access to the core or reactor itself (its FTB Chunks claim, or a
  Compact Core's owner), checked on every change. A stranger's panel placed against a screen keeps its own link and
  owner (#648).
- An Energy Core's rate limits set from a Monitor go away when that Monitor screen is broken or linked to something
  else, and Jade shows them on the core while they are set (#649).
- Alerts (Monitor, Rift Tank, Ward Crystal) no longer repeat when a value hovers at the alarm level: an alert goes out
  again only after the value was 2 points (or 2% of the scale) past the level, and at most once every 30 seconds per
  alarm. Reactor alarms on the Monitor (field, temperature, fuel, about to explode) keep the 2 point margin but have no
  30 second wait: a reactor that recovers and turns bad again alerts again at once (#650).
- Crystal Weave: holding a Crystal Binder no longer shows the thread targets and link channels of crystals you may
  not see (another team's); those crystals show plain beams and no threads, as the screen and Jade already did (#659).
- Crystal Quarry: with access set to Owner only, the Quarry Remote's reading of an unloaded quarry and its map marks
  are now hidden from teammates too; only the owner (or an op) sees them (#634).
- Crystal Quarry: a quarry removed with `/setblock` or `/fill` now lets its chunks go at once, and a chunk ticket left
  from before a restart is dropped when no quarry stands there any more (#630).
- Crystal Quarry: the Power cap and Auto-throttle now also hold back a Restore fill and the restore pass after a dig,
  using the fill's lower cost per block (#631).
- Crystal Quarry: the liquid pass now asks claim and protection mods before it freezes or drains water and lava, as it
  does for every block it mines; Liquid Void and Lava to Power ask too (#632).
- Crystal Quarry: the Quarry Remote, the overlay and Jade show the right time left, percent and power use during a
  Restore fill and the restore pass (#633).
- Crystal Quarry: comparators keep their reading through a reload and update when the quarry forms or unforms (#636).
- Crystal Quarry: an open quarry screen costs the server much less: the Restore tab's numbers are kept per chunk and
  only worked out with Restore fitted, and clicks on storage sides or Show on map rebuild at most a few times a second
  (#635).
- Crystal Quarry: Jade shows a built quarry's status, power and progress on its casings and crystal too, not only on
  the hidden controller (#637).
- Crystal Companion: an old copy of a companion (after a backup restore) no longer counts as the companion being out
  or towards its owner's limit, so the real item, core or seed can be let out, regrown or upgraded (#615). Checking
  whether a companion is out is now cheap, and a waiting charger asks less often (#623).
- Crystal Companion: an old copy that dies now drops its pouch's items and its XP; it still leaves no core (#616).
- Companion Charger: a Chaos upgrade no longer waits for power forever when the server sets a short regrow time (#617).
- Crystal Companion: a last stand no longer plays the death sound first (#618).
- Crystal Companion: a Farmer at a big field reads its crops a part at a time, and looks for bone-meal targets only
  when its chest has bone meal (#624).
- Crystal Companion wording: the charger's lines say "companion" when it holds a core or a picked-up companion; the
  upgrade line names the crafting table's four ingots or fragments, and the core and seed show their charger upgrade;
  the whistle says "Called 1 companion" (#627).
- JEI: the example companions in the upgrade recipe can no longer be let out, put in a charger or upgraded (#629).
- Crystal Companion: the copy guard is stricter. A creature is checked against the world's list again when it is
  picked up or dies, so an old copy whose AI has not run yet can never be picked up or leave a core; a second creature
  with the same id and number (a creative pick-block or `/summon` clone) is an old copy; and "last seen" is written at
  every world save and when the server stops (#626).
- Companion Charger: Jade now says what is inside: a seed, core or picked-up companion, its name, the tier it regrows
  at or upgrades to, whether the upgrade material is in, and its owner (#628).
- Crystal Companion: a Farmer or Collector no longer links or uses a chest that a claim, spawn protection or a
  stranger's Ward keeps from its owner. The hoe or hopper links the next chest instead (or says the chest is
  protected), and a claim added later stops it with "A claim stops it here: its chest is protected" (#619).
- Companion Charger: only the companion's owner and their team can put it in, add the upgrade material or take it out;
  anyone else gets "This belongs to ...'s team" (#620).
- Crystal Companion: a Collector no longer picks up items other players threw or dropped when they died; its owner's
  and their team's own drops are still put away (#621).
- Crystal Companion: an old copy (after a backup restore) now sits still: it does no work, never fights and does not
  follow. Jade says to ask an op to adopt it (#622).
- Crystal Weave: a link left on one end after the other crystal was broken or unlinked while its chunk was not loaded
  is dropped when both ends are loaded, shows as not working on the screen, and can no longer be listed twice (#658).
- Crystal Weave: busy networks cost the server less: the link channels are only worked out again when links or
  settings change, and a block change on an item, fluid or energy thread's block no longer starts a network pass (#661).
- Crystal Weave: old Weave cards can no longer make a thread onto a block in someone else's claim, spawn protection or
  Ward (#664).
- Ward Crystal: Mob griefing now also guards blocks just inside the ward from mobs standing just outside it (endermen,
  ravagers, withers), and fire from a blaze's or ghast's shot that lands in the ward (#660).
- Ward Crystal: a crystal removed without a player (an explosion, `/setblock`, a block breaker) leaves `/da ward list`
  (#663).
- Ward Crystal: the JEI page says it stops block damage from mob blasts, not from every explosion (#666).
- Laser Drill Rift Link: the reach line no longer says "fee per item" for a Rift Vault, which never pays a fee (#643),
  and a link in another dimension that the drill's tier can't reach now says it is out of reach and drops come to you
  (#646). Small clean-ups in the link code (#644).
- Core Monitor: the Pylons page and pylon count work again for a core that is off after a restart or chunk reload, and
  its pylons can be flipped (#652). On a Monitor watching a reactor, the computer's `getEta()` now gives -1 (#653).
  Panels of a big screen no longer search the whole screen every second (#655).
- Fusion Conductor: Jade shows the speed line once while crafting, and none with no capacitor (#654).
- Rift Tank: the bucket slots, the upgrade slot and Cauldron mode now check that the tank's owner may use its
  channel, as pipes do, and the screen shows the channel's fluids only to players who may use it. A tank placed by a
  player who may not use its saved Personal or Team key starts unlinked on that player's own key.
- Bucket Card: picking up and pouring now check build rights at that spot, as a bucket does (spawn protection, the
  world border, Adventure mode).
- Rift Magnet: it now leaves items whose pickup delay runs (also display items that never expire), items other mods
  mark not to be moved (`PreventRemoteMovement`), and items another player threw or dropped when they died, unless
  that player is the magnet's owner or on the owner's team (the Crystal Companion Collector's rule).
- Laser Drill Undo puts a block back from an item only as that item places it: grown plants such as nether wart come
  back as new plants, and a resin clump, glow lichen or sculk vein takes one item per face it covers.
- Laser Drill Tank Link checks build rights before it takes a water or lava source: where breaking blocks is not
  allowed (claims and other protection mods), the source stays and nothing goes into the channel.
- Laser Drill Undo, Freeze and Fill Holes check for players and mobs first: a spot someone stands in is left open (Undo
  gives its item back and counts it as changed), as when placing a block by hand.

## [1.12.0] - 2026-12-22

Needs Draconic Evolution `3.1.4-unofficial-1.49`, Brandon's Core `port.7` and CodeChicken Lib `port.3`.

### Added

- **Reset recipe**: put a modular item (Drake gear, Laser Drills, Scythes, Chaos Lances, Shield Gauntlets, Draconic's
  Wyvern, Draconic and Chaotic tools, armour and capacitors) alone in a crafting grid to get a clean copy, the same as a
  freshly made one, so AE2 takes an older item as a fusion catalyst again. Installed modules go back to your inventory
  (dropped at your feet if it is full); energy, settings and identity are lost; damage, enchantments and a custom name
  stay. With modules in, it works in a player's crafting grid only, never in an autocrafter. JEI shows it (#612).
- Crystal Quarry **Auto-throttle** (Quarry settings, off by default): on a thin power line the quarry mines slower to
  match the power coming in, keeping a little in its store, instead of stopping and starting. The Jobs tab, Jade and
  the Quarry Remote say "Slowed to match power: 40% speed", and it sends no "no power" alert while it is only slowed.
  With no power coming in it still uses its store and then waits, as before (#520).
- Crystal Quarry **Power cap** (Quarry settings, no cap by default): the most OP/t the quarry may use, in steps of 1k
  OP/t or typed. It mines slower to stay under it ("Capped at 20k OP/t: 40% speed"); its store still fills as fast as
  before. The Setup estimate's time counts the cap. Both settings stay with the quarry when it is saved or picked up
  with a wrench (#520).
- Crystal Quarry **Comparator** (Quarry settings): a comparator on the controller or a casing reads Job progress (the
  default, as before) or Power store: the store's fill, 0 when empty, 1 to 14 as it fills, 15 only when full. Jade
  shows the mode when it is Power store; it stays with the quarry when saved or picked up with a wrench (#520).

### Changed

- Needs Draconic Evolution `3.1.4-unofficial-1.49` (was 1.47). Fresh Wyvern, Draconic and Chaotic gear now carries no
  item data until used, so AE2 can use it as a fusion catalyst (#609), and the Wyvern, Draconic and Chaotic chestpieces
  stay in the Curios body slot after a rejoin or /reload (#606).
- Laser Drill Rift Link: the action bar says why drops come back to you ("in another dimension", "not loaded", "vault full"...),
  the tooltips show the link's reach and whether it is reachable now, and a Drake drill reaches a linked Rift Vault from
  anywhere, like Wyvern and up (#608).
- Laser Drill Rift Link has no distance limit any more. Drake and Wyvern drills reach a linked chest anywhere in their
  own dimension, Draconic in any dimension (with the small fee per item when crossing), Chaotic in any dimension for
  free. Each block mined while linked costs extra power by drill: Drake +20%, Wyvern +10%, Draconic +5%, Chaotic
  nothing (was +10%, +20% to another dimension, for every drill). A chest still has to be in a loaded area; the
  tooltip and the "not loaded" message point to a Rift Vault for long distances. Rift Vault links are unchanged. The
  Tank Link follows the same reach. For server owners: `linkRange` is now an optional limit (0 = none, the new
  default) and a saved 64 / 256 / -1 that was still the old default moves to 0 once; new per-tier `linkDimensions`
  (SAME, ANY_WITH_FEE, ANY); `[laserDrill.moduleCost] riftLink` and `riftLinkOtherDimension` are replaced by
  `riftLinkDrake`, `riftLinkWyvern`, `riftLinkDraconic`, `riftLinkChaotic` (#608).
- Crystal Quarry power status: the Jobs tab, Jade and the Quarry Remote show one level, OK / Low / None (green, amber,
  red), with the draw and the power coming in, and the store with how long it lasts at the drain now ("steady" when
  the input keeps up). The card's tooltip has the details (#520).
- Crystal Quarry estimate: the Setup estimate's and each queued job's tooltip compare the job's OP with the store
  ("Needs 41M OP: 2.6x your store") and the input now, with the power-limited time when the input is short (#520).
- Crystal Quarry Modules tab: while a job runs, each module's OP/t and the total line are worked out at the chunk being
  mined (with its distance fee and a Chrono Crystal's speed-up), so the total is the quarry's draw at full speed (#520).

### Fixed

- The Enchanter guide page didn't open ("Unexpected character"): a bold "<" read as a tag. A test now checks every
  guide page for it (#605).
- AE2 autocrafting can now use a freshly made DA item as a fusion catalyst (e.g. a Drake Pickaxe for the Drake Laser
  Drill): fresh Drake gear, Laser Drills, Scythes and tablets no longer get data before their first use (#607).
- A Drake Chestpiece worn in the Curios body slot no longer drops into the inventory when the player joins (#606).

## [1.11.1] - 2026-12-20

Hotfix. Same Draconic Evolution, Brandon's Core and CodeChicken Lib as 1.11.0.

### Fixed

- Clicking Join or Direct Connect on the title screen did nothing: the Laser Drill strip made item icons before items
  were set up. Icons are now made when drawn.

## [1.11.0] - 2026-12-18

**Requires Draconic Evolution 3.1.4-unofficial-1.47** (or newer), Brandon's Core `3.2.1+26.1.2-port.7` and CodeChicken
Lib `4.7.0+26.1.2-port.3`, on the server and on every player. An older one is refused at start with a message naming
the version needed (#455). New blocks and packets: the server and every player update together.

All 14 features that were still off are now on by default, and an older config file gets them switched on once (see
Changed).

### Added

**New machines and tools**

- **Crystal Quarry** (#511): a 3x3 multiblock (a Quarry Controller from Drake to Chaotic, plus Creative, eight Quarry
  Casings and the Quarry Crystal on top) that mines a Lane, a Box or a Tunnel, from the top down to a Y you pick, into
  storage or tanks touching a casing. Power goes into the controller, any casing or the Quarry Crystal (#524, #562).
  It waits instead of dropping items when storage is full, and stops at the world border, claims and other players'
  Ward Crystals.
  - Setup: one layout for every shape (#538): Shape, Where (with Mark to use a linked Laser Drill), Start after, Size,
    heights, Quick shape (Flatten, Basement, Clear sky), Mine (Everything or Liquids only), a see-through area preview
    with every chunk border (#523, #536), and an estimate of chunks, power and time. Depth to Y has a Max button
    (#532); a Tunnel can start further out (#537).
  - **Flatten** shape (#586): a flat build site at one Y. It cuts everything above and fills each column below from
    its own ground up, with the biome's surface on top.
  - **Jobs** tab (#534): the job now (progress, time left, power, warnings), a summary when it ends, an Up next queue
    with times, and a map. The ore report (#582): ores mined by type, a Job reports window with the last 5 jobs, and
    the ores named in the end message.
  - **Restore** (#527, #577, #589, #594): with the Restore module, Put land back As it digs, or a Restore button that
    fills an area back without mining it (also land dug by hand). It fills with the saved ground, else the world seed,
    else level ground, from dirt and stone in storage, and puts water back where there was water. The tab shows what
    the land needs and what storage has, and the quarry waits in amber when it runs out.
  - Modules: 2 / 4 / 6 / 8 slots by tier for the Laser Drill's Fortune, Silk Touch, Shears, Liquid Void, Filter and
    Restore modules, and the quarry's own Speed, Efficiency, Ore Scanner, Extra Head, Auto-Smelt, Clean Cut, Mob Guard,
    Lava to Power, Rift Output (items and liquids, #576) and **XP Collector** (#581: ore XP into the controller's tank,
    the Rift Tank or out as liquid XP). The Filter has a **Trash** switch for junk blocks (#580). An "All modules"
    button lists every module (#530). The Creative quarry has them all built in.
  - Extra Heads mine their own strip of the same chunk and go down together (#520, #557); a **Heads** setting picks how
    many to use (#554).
  - **Quarry settings** window (#535, #584): Alerts (Off, Problems only, Problems + done), a Beacon, Keep structures and
    geodes, the Sound volume, Show on map, and **Access** (Owner only, Team or Anyone).
  - Redstone **Control** tab and a comparator reading of the job (#515); a **Sides** tab in 3D for each chest or tank
    next to it (#517).
  - A **Quarry Remote** with the quarry's state, job, time left, power and storage from anywhere, chat alerts the owner
    can mute, and the same numbers in an overlay and in Jade (#511).
  - Looks and sound: the "Swarm" look (#521), a big floating crystal that sends a cluster of shards per head, with an
    energy arc back to the crystal (#558); a teal swarm while it restores (#574, #593, #595); a glowing ring round the
    formed base (#514); a progress ring, hum and start/stop sounds (#585); a build helper outline for missing parts
    (#578). Client setting Quarry animation: Full, Light (much cheaper, #592) or Off.
  - It sucks up loose items in the chunk it works on (#588) and sweeps fallen sand and gravel when a chunk is done
    (#570). Water freezes and lava turns to stone before a layer is mined, so nothing pours into the pit (#516).
  - Sneak + wrench picks up the controller with its modules, settings, queue, job, items and power (#579).
  - Jade names the tier on every part (#603).
- **Chrono Crystal** in four tiers and a Creative one (#512, #559): speeds up machines and growing plants in a cube
  around it, 2x to 16x, for energy for each block. Its screen sets the cube per axis and lists every block in range
  with All / Allow / Deny and a speed per row. Growth speeds up only growing plants (#590); storage, energy crystals,
  Rift and Weave blocks, wards, the Chaos Crux, the Chaos Planter Feeder and AgriTech planters are never sped up
  (#566). Sped-up DA machines show their real power and Jade says "Sped up 16x" (#587).
- **Laser Drill** (#375) with its own modules: Shears (#416), Liquid Void (#417), Muffler (#419), Undo of the last digs
  (#418), Drake Range and Efficiency, an on/off for every module (#400), a sneak lock (#406), a Creative Laser Drill
  with every module built in and a 15x15 size (#401, #412), and a drill sound setting Full / Quiet / Off (#420).
  - Settings strip above the hotbar (#473, #474): hold V and pick Dig, Items, Restore, Modules or Sound.
  - **Restore module** (#437, #438, #476-#479, #481): fills holes back to the ground the world had, ores as their
    stone, with the biome's own blocks (sand in deserts, netherrack in the Nether, end stone in the End). Topsoil only,
    Plants, Flowing water and Mine ores options by tier; a store for dirt and stone with Keep fill and Take out (#467);
    blocks from the store, your inventory, then a linked Rift Vault; a preview line of what the next fill needs; Area
    restore of a whole box on Chaotic and Creative drills (#469); works on superflat worlds (#472); Undo takes it back.
- **Chaos Lance** in four tiers and a Creative one (#374, #428).
- **Repair Station** (#421, #436), **Enchanter** (#422, #433-#435) and **Disenchanter** (#499, #504) in Drake (#602),
  Wyvern, Draconic and Chaotic tiers.
  - The Repair Station has sides, redstone control and an output slot.
  - The Enchanter goes past vanilla levels, with a searchable picker, prices paid over time, learned books, a library
    view (#465) and automation: a job list and an Auto switch (off by default) paid in energy only.
  - The Disenchanter takes one picked enchantment or all of them onto books, with Split level, Drop level and a book
    splitter, a liquid XP cost, a filter, Store and Take of your own XP, and Feed Enchanter.
- **Shield Gauntlet** in Drake (#602), Wyvern, Draconic and Chaotic tiers (#500, #506, #509): worn in a Curios hands
  slot or held in the off hand, a dome keeps hostile mobs out and stops arrows and thrown things. A knockback pulse,
  reflect (Draconic and up), who passes, planting the dome as a 30-second base shield (Alt+P), fall and lava cover,
  explosions kept out both ways, and a settings screen (Alt+G). The **Chrono Burst Module** speeds up the machine you
  look at for 10 seconds (#513).
- **Chaotic Rift Nexus** (#12): while its upkeep is paid, its owner's and team's Rift power, Vaults and Tanks work
  across dimensions.
- **Rift Tanks** (#11), Drake to Chaotic: tanks with the same three colours share one fluid store, like the Vault does
  for items, with sides set in 3D, Push / Pull, Void, Remote Range, Fluid Filter and Bucket cards.
- **Soul Spawner** tiers, screen and upgrades (#16, #227, #313, #314).
- **Network Map** (#10, #246, #279): the Portal Tablet's Map button shows your and your team's crystal networks from
  above, in every dimension, with a Warnings list.

**Crystal Weave**

- Weave Item Card and Weave Fluid Card (#69): move items and fluids (liquid XP too) between blocks over Weave links.
- Weave I/O screen with Items, Fluids and Redstone tabs (#187), a shared Control tab (#487), and channel jewels on top
  that light up in use (#565).
- Link and thread strands shown while you hold a Crystal Binder (#188, #321); Jade lists a crystal's links.
- Threads, fluid threads, I/O design cards and upgrade kits (#81, #185-#192, #217, #285, #318-#326).

**Decorative blocks**

- Connecting and inner-corner pieces, crystal doors and trapdoors, double doors, stone walls and pillars, glyph tiles,
  rune circles, launch pads, elevator crystals, framed and clear crystal glass, decorative pipes and dragon statues
  whose jaw opens on redstone (#71, #78, #221, #224, #298, #349, #354-#358, #362-#365, #371-#373, #377, #378), HD
  resource packs, and Decorative Crystals in the real DA crystal looks, Still or Animated (#361).
- DA's own 3D look for the Drake tools and chestpiece (#180; client option `drakeLook`).

**Commands** (ops, except `/da report`)

- `/da report` makes a short bug report to paste into a GitHub issue, copied to your clipboard; every player may run
  it, and players get a short version (#453, #550).
- `/da chunks` (#544), `/da quarry` (#545), `/da owner` (#546), `/da ward` (#547), `/da celestial` (#548) and
  `/da retrogen` (#549) look into and fix DA blocks from anywhere.
- `/da export` moves Rift Vault items into shulker boxes in barrels, so nothing is lost if DA leaves a world (#451).

**Guide, advancements and other mods**

- 39 advancements that walk you up the tiers (#444); a Getting Started guide page and JEI pages that say how to power
  each machine (#446); Creative blocks on their block's page and a Cards page (#551).
- Creative tabs per tier and a JEI "da" alias (#379, #380); Creative tier items (#181, #193, #215).
- FTB Quests: an optional "Draconic Ascension Path" quest chapter (`questChapter` in the startup config, #445).
- ComputerCraft: computers can read Repair Stations, Enchanters, Disenchanters, Compact Generators, Mob Grinders,
  Solar Crystals, Rift Vaults, Rift Tanks, Rift Chargers and Ward Crystals, and set the redstone mode of some (#460).
- JourneyMap: each of your and your team's Crystal Quarries shows a waypoint and its area outline (#583).
- The Mods list shows links to the issue tracker and the wiki, credits, and an "update available" notice (#442).

### Changed

**Features and config**

- The 14 features that were off by default are now on: Crystal Weave, Soul Spawners, Rift Nexus, Launch Pads,
  Elevator Crystals, Chaos Lances, Laser Drills and the Restore module, Enchanters, Repair Stations, Disenchanters,
  Shield Gauntlets, Crystal Quarries and Chrono Crystals. Servers can still switch any of them off.
- A config file from before 1.11.0 gets those 14 switched on once, at the first start (one log line lists them). It
  then records `configVersion`, so switching one off again sticks. Other switches keep their value.
- The **GPU glass** (#431) and Compact Energy Core **GPU shell** (#596) client options are on by default; a client
  config you already have keeps its value.
- Alerts start off on new blocks: a new Ward Crystal's low-power warning and a new Monitor's alert ways (#111).

**Balance**

- Recipe balance (#567): easier before Wyvern (no Nether Star for the Drake Compact Core, Portal Tablet and Pedestal,
  the Wyvern Weave blocks or the Network Monitor), harder for the Drake Quarry Controller, the Field Crystals, the
  Wyvern Soulbound Module, the Chaotic Injector Kit and several Chaotic blocks.
- The Drake Chrono Crystal takes a Dragon Heart, and the Draconic and Chaotic ones cost more (#561, #567).
- The Wyvern Shield Gauntlet, Disenchanter, Enchanter and Repair Station are fused from the new Drake ones (#602), and
  Draconic Evolution's Mob Grinder, Celestial Manipulator, Stabilized Mob Spawner and Drake Fusion Injector are shown
  as the Drake step of their ladders.
- Crystal Quarry speed: 1 / 2 / 6 / 16 / 48 blocks a second by tier, each Extra Head adds half a head (#572); Speed
  costs +50% power a block (#511). An old server file still at the old speeds gets the new ones once.

**Screens and looks**

- The flat look on every Rift, crystal, power, machine and portal screen, with stats cards, info pages and shared
  controls (#196, #210-#214, #229-#281); sharp HD icons and glyphs at every GUI scale (#568, #569).
- One shared **Control** tab on every machine, with the four redstone modes and why it waits (#482, #487, #488, #490,
  #497); status lines say "Off" or "Waiting for redstone".
- **Sides** window in 3D with the real neighbouring blocks (#182, #564), with a red "!" on a side the neighbour can't
  use; client option `sides3d` brings back the flat drawing.
- Shorter item tooltips: hold Shift for numbers and hints (#447). Clearer key names in Controls (#452).
- Every Creative block glows in one Creative pink (#503). New Compact Core orb, Rift portal rim and crystal veins
  (#441). The Laser Drill modules the quarry also takes drop "Laser" from their names; item ids stay (#529, #604).
- Ward Crystal screen and info pop-ups readable on the light theme (#111); a tidier Field Crystal screen (#563).

**Performance**

- Much lower render cost: batched crystal draws (#260, needs Brandon's Core `port.7`), steel parts, Compact Cores and
  Solar glass drawn on the GPU (#359, #425, #431, #596), cheaper idle blocks (#426), batched Chaos Lance and Rift beams
  (#427), a simpler idle Portal Pedestal (#429).
- Less network traffic from busy blocks (#448, #462) and smaller world saves over long play (#449).
- Holding a Laser Drill with Restore on costs the server far less (#489).

**Crystal Weave**

- Weave energy is local (#228): the Energy tab moves power only between one I/O's or Tap's own sides and threads.
  Links and Relays no longer carry energy; use Draconic's crystal links or a Rift channel. Settings are kept.

### Removed

- Crystal Quarry modules Overclock, Safe Edges and Muffler (#530): one already in comes out into storage; a Muffler
  that was on sets the Sound volume to 20%. They no longer show in the creative tab or JEI (#542).
- Crystal Quarry Ores only (#533), Turn at the end (#532; old jobs load as the same Box), Stop at finds and Continue
  (#535; finds go on the Finds list) and the pylon frame look (#521).
- Laser Drill Depth and Range settings: it digs one layer a swing at full reach (#473).
- JEI no longer finds blocks by the names changed in 1.10.0 (#170).

### Fixed

- Crystal Quarry beams, Rift Crystal beams and Chaos Lance beams mostly missing with Draconic Evolution 1.47 (#598).
- Crystal Quarry: Restore over an old pit, with no saved ground or by the seed (#589, #594); each head's beam on the
  block it breaks, with the block's own sound and particles (#526, #557); fossils mined with Keep structures (#571);
  Energy I/O Crystals filling it (#562); waiting for dirt and stone now says why (#573); a box over a lake ends empty
  (#519); chunk counts, OP numbers and the Creative quarry's bar (#519); reload fixes (#528); the Sides 3D view
  flicker (#531); many fixes from a code review (#540).
- Protection: Decorative Crystal looks, Disenchanter items, Core Monitor alert tests and ComputerCraft on unowned
  blocks follow the block's owner rules (#494, #541).
- Rift Vaults no longer vanish 64 blocks away; Fusion Conductors, Animated Decorative Crystals and Rift Crystals are
  drawn further (#480). The Compact Core's inner sphere shows its outside (#468).
- Shield Gauntlets can be moved in any inventory and fit the Curios hands slot (#501); held tools no longer bob each
  time the Rift network charges them (#508).
- The Monitor on a Draconic Reactor: flows off the scale read 0, and Jade says "fuel used" (#15). The Ward Crystal map
  no longer hangs on "Reading the map..." (#111).
- The Sides window stays on small screens (#439); ComputerCraft keeps its own item, fluid and energy methods on four
  DA blocks (#463); Rift Tank jewels (#485) and the Creative Rift Charger's colours (#496).
- Many smaller fixes from the UI review and the performance pass (#209, #219, #234, #238, #271, #280, #383, #386,
  #409).

### For server owners and pack makers

- Every DA recipe can be changed with a datapack or KubeJS; see `docs/RECIPES-SCRIPTING.md` (#459).
- New server settings: `speedDaBlocks` (Chrono Crystal), `extraHeadPercent` and `[crystalQuarry.xpCollector]`; the
  Repair Station's old default tier rules update once (logged).
- `/da devshowcase bind` (ops) and the showcase datapack's `/function da:powered_showcase` work in any game (#601).
- The jar carries DA's licence and its version in the manifest, with a new Mods list description (#552). Test builds
  are named `1.11.0-dev+<commit>`; only releases get the plain number (#464, #466).
- Bug report and feature request forms on GitHub (#454). Every push is built and tested on GitHub Actions with the
  forks at pinned commits (`ci/forks.properties`, #461).

## [1.10.0] - 2026-12-08

### Added

- Smooth screen text (Roboto) on by default (#79); DA's own animated crystal shader with an Animated crystals option
  (#174).
- The Monitor, which also watches a Draconic Reactor (#107, #15); Drake Compact Energy Core (#116) and Drake Rift
  Magnet (#121); `/da config` (#75) and `/da feature`; What to Build Next guide pages (#10); Rift Charger on the Energy
  Transfuser (#108); Celestial Manipulator pendant look (#72).

### Changed

- The UI review (#65): every DA screen, word, tooltip, Jade line, sound and command reviewed.
- Config is three files (common, server, client); old files move in once and become `*.toml.moved` (#134, #165).
  `decorative` is on by default for new files; Rift Charger fees follow the Rift rule (`feeModel`).
- Renames, ids kept: Crystal Network Monitor, Portal Pedestal, Portal Tablet, Vault Tablet, Vault Terminal, Vault
  Colour Key, Sensor, Scythe, Chaos Planter Feeder. The guide is GuideME only (#82).
- New blocks and packets: the server and every player update together.

### Removed

- Rift Meter (now a Monitor), inverted lights, Creative Rift Void Crystal, Rift Crystal slots, wireless redstone, chat
  alerts and the Energy Core section, the channel log, Sensor channel send and Energy watch, the Compact Generator
  charge slot, Field Crystal Oxygen and Food (now on the Ward Crystal). Old worlds convert, nothing is lost.

## [1.9.2] - 2026-12-07

### Added

- Config button in the Mods list, with a name and tooltip for every DA option (server files in single player only).
- Own crystal art (#70): a six-sided crystal shape and its own far texture, and a halo behind the pedestal orb.

### Changed

- Config option comments reviewed (#77); feature switches warn that recipes change after `/reload`. No key renames.
  Works with a 1.9.1 server or players.

## [1.9.1] - 2026-12-06

### Changed

- Injector Upgrade Kits, the Soulbound module, Looting modules and the Draconic Sensor are on by default. An existing
  `config/draconicascension-common.toml` keeps its old values.
- Renaming a row in the Vault list names the channel for everyone who may use it.
- Own art for the Compact Generator, Mob Grinder, Celestial Manipulator, Chaos Crux, Chaos Feeder, Chaos Summoning
  Crystal, the Fusion Conductor's ring, beam and particles, and the Looting and Soulbound icons. A new Field Crystal
  starts with its outline hidden.

### Fixed

- The Vault Tablet and Vault Terminal list drew no rows.

## [1.9.0] - 2026-12-06

### Added

- Vault Tablet (Drake to Chaotic), Vault Terminal and Remote Range card; a new list screen; 13 Vault quests, guide and
  JEI pages.
- A Draconic Ascension advancement tab, a "Draconic Ascension" guide section, tiered block bases, and 84 decorative
  blocks (off by default).

### Changed

- Vaults are on by default. Players need CodeChicken Lib `port.3`.
- Teams: every owned block uses one Personal / Team / Public rule; new optional `protectOwnedBlocks`.

### Fixed

- The Vault lid flickered; a placed Mob Grinder lost its OP on restart; the Chaos Summoning ritual could load chunks.

## [1.8.2] - 2026-12-05

- The red "Hold the tablet, or wear it in a charm slot" hint is gone: pressing the key left of 1 or Alt+T / B / H
  without a tablet held or worn does nothing (other mods use those keys).

## [1.8.1] - 2026-12-05

- Fixed: a server (or single-player world) with some mods' recipes failed to start with `Failed to load datapacks`
  (`StackOverflowError`): the chaos recipe filter now skips a recipe it can't write and checks its fields instead.

## [1.8.0] - 2026-12-05

- Needs Draconic Evolution fork build `3.1.4-unofficial-1.43` and Brandon's Core `port.6` (JEI's item list shows
  beside every Brandon's Core screen again). Network version changed: server and players update together.
- New, **off by default** (`riftVault = true` in `[features]` of `config/draconicascension-common.toml` to try it):
  Vaults (Drake to Chaotic) that share storage over Rift channels, Vault Colour Keys, Vault Upgrade Kits, upgrade cards
  (Stack, Void, Compacting, Push / Pull), double vaults and `/rift vault` for ops. The Vault Tablet and Terminal come
  later.
- Jade: every DA provider has its own name in Jade's config.
- Chaos Crop: other mods' recipes that take Chaos Seeds or make Chaos Essence (Mystical Automation's Farmer) are
  removed when recipes load, so the crop's OP cost, Crux timer and planter cap can't be skipped.
- Rift Magnet: the per-magnet "respect claims" switch is gone; the server key `respectClaims` (was
  `allowRespectClaims`, on by default) applies to every magnet, and an unowned magnet leaves every claimed or warded
  chunk alone.
- Pedestal: walking back through a return portal needs the origin pedestal's access, and every walker is checked
  against claims and ward teleport locks at the landing, with the pedestal owner's rights (team and FTB allies) for
  anyone the pedestal lets in.
- Pedestal and Tablet: portals may keep at most 90 chunks loaded per player (a full Chaotic pedestal) and 256 server-wide (new config keys
  `maxLoadedChunksPerPlayer` and `maxLoadedChunksServer`); one more is refused with a message.
- Chaos Guardian respawn: an island grid point needs a real island (End Stone around it), and an island DA never
  saw broken starts its cooldown the first time a ritual looks at it, so the cooldown can't be skipped.
- Rift: a channel's Compact Energy Cores follow reach, the cross-dimension rule and the pair's fee, like crystals
  (filling and drawing both pay it).
- Fixed: a Mob Grinder XP request for a huge number of levels could hang the server (now at most 10,000 levels, and
  the XP maths no longer loops).
- Fixed: Rift Crystals checked claims and wards on only about 1 in 20 crystals; now every crystal checks every 5 s.
- Fixed: a possible crash from Ward Crystal spawn checks during world generation.
- Performance: an idle Fusion Conductor rescans recipes every 5 s instead of every half second; Field Crystals skip
  block entities that take no OP and save only when their targets change.
- Frame rate: Field, Ward, Rift and Catalyst crystals, the Compact Energy Core and the Fusion Conductor build their
  models once and only turn them each frame. Past 40 blocks, Field Crystal and Fusion Conductor arcs, Conductor
  injector beams and Rift beams are not drawn; past 32 blocks, the Compact Core's swirl shell; past 64 blocks, the
  Crystal Network Monitor's model (its overlay still reaches 160).
- Crystal Network Monitor overlay: a very big network draws its 4,000 lines nearest you (with a note saying so) instead of
  all of them; the moving dashes no longer copy every line each frame.
- Rift: only a block's owner or their team (or an op) can move it to another channel; channel managers keep its
  settings and the remote on/off. A Drake crystal's chunk-load switch is refused with a message (its buffer can't
  pay). Channels list at most 256 roles. Power fed through the Rift API follows reach and pays fees.
- Privacy: Crystal Network Monitor positions and the overlay, Rift Charger card holders and the Rift flow graph are shown only
  to the owner, their team or an op; others see status and counts.
- Ward Crystal: chunks another team claims leave the ward within 30 s; a ward that stays down or off for 10 minutes
  lets its own chunk unload.
- Screens: refreshes are rate-limited per player (the Ward map to once every 2 s).
- Fixed: a channel manager could move another player's crystal; an admin's ownership transfer recorded the old
  owner under the admin's name; breaking a crystal sent a "member offline" alert; a crystal could pass twice its rate
  in one tick when something drew from it; charge slots charged whole stacks; a channel's once-a-second pass could be
  skipped under load; the Ward option check accepted a bad flag.
- Performance: a starved Rift Magnet waits a second between channel draws; Rift charging skips players whose items
  are full for a second; the ward spawn check uses a type set; Rift member lookups no longer copy the member list.
- Fixed: a Field Crystal powering more than 32 machines showed no arcs; it now shows the 32 nearest.
- Pack installer: copying our quest chapters, setting `chaosIslandSeparation` and renaming old KubeJS scripts now
  needs `packInstaller = true` in `config/draconicascension-startup.toml` (our pack ships it; older pack instances get
  it written once).
- Compact Generator and Mob Grinder have an owner: only the owner, their team or an op change their settings,
  filter or redstone switch, or take and store grinder XP.
- Celestial Manipulator: weather lock and time speed changes are always announced and logged; the cooldown starts
  when a run starts and survives a restart.
- Pedestal: closing a loading portal refunds its OP (also across a chunk unload); held-open portals re-check their
  landing; claims and wards are checked where you land; powered gear is never put in the capacitor slot; 500 points
  by default; a broken pedestal's list is forgotten after 90 days.
- Wrench pick-up skips unbreakable and out-of-reach blocks and keeps the Fusion Conductor's stored OP.
- Soulbound: pieces come back at once when another mod cancels the death late; one unreadable saved piece no longer
  loses the rest.
- Fixed: a stacked fuel's container item was lost in the Compact Generator; Retrogen re-read a broken KubeJS file
  every tick; bad retrogen markers could throw; point pictures could stop being taken; logging out kept other
  worlds' Catalyst, Field Crystal, Rift beam and tablet data; bad screen data from the server could throw.
- Performance: Jade's Summoning Crystal status is cached for a second per island.

## [1.7.4] - 2026-12-03

- Quests for the 1.7 features in the Draconic Ascension chapter's tier columns: Compact Generator, Pedestal,
  Tablet, Scythe, Celestial Manipulator and Mob Grinder tiers, Drake gear (with a "Drake to Wyvern" step), the
  Chaos Summoning Crystal and the Chaos Feeder.
- Jade on the Chaos Summoning Crystal: ritual state (ready, charging, cooldown) and crystals found (n / 4).
- The Drake bow's inventory icon animates while it is drawn.
- Players see the server's numbers for the pedestal, tablet and Chaos Crop in tooltips and Jade.
- New tooltip lines on Chaos Seeds and Chaos Essence; Patchouli fusion pages for the pedestal and tablet tiers.
- Performance: past 24 blocks a pedestal draws only its orb and beams; AgriTech planters growing Chaos Seeds save
  only when their state changes.

## [1.7.3] - 2026-12-02

- Chaos Crop is now craftable by default (needs Mystical Agriculture; the seeds and crux need Mystical Agradditions, the
  feeder AgriTech Evolved). New quest in the Chaotic column. A server with an existing
  `config/draconicascension-common.toml` sets `chaosCrop = true` in `[features]` and runs `/reload`.
- Fixed: an AgriTech planter growing Chaos Seeds without power no longer shows its stage creeping up.
- The Chaos Crux tooltip now explains the planter use (soil slot, with a Chaos Feeder next to the planter).

## [1.7.2] - 2026-12-02

- Drake gear is held as Draconic's 3D models again (with the Drake glow); new Drake-blue inventory icons made from
  Draconic's own Wyvern icons.
- Scythes: new "Rift Edge" look for all four tiers: crescent blade, tier gem and handle wraps, shimmering rift runes,
  and a thicker held model whose runes glow in the dark.
- Now craftable by default: Advanced Dislocator Pedestal, Draconic Tablet, Mob Grinder tiers, Compact Generator,
  Celestial Manipulator tiers, Chaos Summoning Crystal, Drake gear and Scythes. A server that already has
  `config/draconicascension-common.toml` keeps the values written in it: set these keys to `true` in `[features]`
  and run `/reload`. Looting modules, Injector Upgrade Kits, Soulbound, Chaos Crop and the Sensor stay off.

## [1.7.1] - 2026-12-02

- Fixed: the Mob Grinder, Compact Generator and Celestial Manipulator showed at full block size when held.
- Hover text for the Core Monitor and the Chaos Summoning Crystal.
- A beaten Chaos Island's crystal broken by an explosion now starts the island's cooldown too.
- Advanced Dislocator Pedestal: an Open all button next to Close all.
- Screens: cut-off or overlapping text fixed on the Mob Grinder, Rift Charger, Rift Crystal (Extras), Ward Crystal
  (Wards), the Pedestal and Tablet quick wheels, the Tablet header and a few smaller spots.
- Matching Draconic Evolution fork build `3.1.4-unofficial-1.42`: Draconic Evolution's own Dislocator portal is an
  animated, glowing purple swirl instead of black. 1.41 still works with DA 1.7.1; only the portal look differs.

## [1.7.0] - 2026-11-30

1.6.0 was never tagged, so everything since 1.5.0 is in this release.

- Drake rename, Injector Upgrade Kits and Soulbound module (details below).
- Draconic Ascension quest chapter and a tier ladder guide page (Drake → Wyvern → Draconic → Chaotic).
- Chaos Guardian respawn: four Chaos Summoning Crystals around a beaten Chaos Island bring its Guardian back. Needs the
  matching Draconic Evolution fork build, `3.1.4-unofficial-1.41` (per-Guardian shield cap).
- Compact Generator (Drake, Wyvern, Draconic, Chaotic): a fuel generator stronger than Draconic's own; the lower two
  burn items, the upper two burn lava or other fluid fuels.
- Chaos crop (needs Mystical Agriculture): grow Chaos Shards from Chaos Seeds on a powered Chaos Crux instead of
  fighting the Chaos Guardian.
- Drake gear: a pickaxe, sword, bow and chestpiece between Netherite and Wyvern, fused from Netherite gear, with a
  small module grid.
- Scythe (Drake to Chaotic): a modular weapon that hits every mob in an arc in front of you, plus scythe-only
  Looting modules.
- Draconic Sensor (Drake to Chaotic): gives a redstone signal from weather, time, nearby mobs and players, items,
  Wards and stored energy; the Chaotic one can send it over a Rift channel.
- Celestial Manipulator tiers (Wyvern, Draconic, Chaotic): redstone modes, weather lock, multi-day skips and day speed.
- Mob Grinder tiers (Wyvern, Draconic, Chaotic): bigger kill zone, more Looting, faster kills and an XP tank.
- Advanced Dislocator Pedestal (Drake to Chaotic): walk-through portals to saved points on a circle around it, with a
  full screen and a quick radial wheel.
- Draconic Tablet (Drake to Chaotic): a handheld pedestal that opens a portal in front of you, with hotkeys and sync
  with a pedestal.
- Portal snapshots: each saved point gets a picture of its far side, shown on the open portal, in the wheel and on the
  Points page.
- **Basic is now Drake.** The lowest tier of every Draconic Ascension block is called Drake (ladder Drake → Wyvern →
  Draconic → Chaotic): ids `drake_field_crystal`, `drake_ward_crystal`, `drake_rift_crystal`, `drake_rift_charger`,
  `drake_solar_crystal`, lang keys, config keys (`fieldCrystal.drakeMaxRadius`, the `[drake]` sections: old `basic`
  config values reset to the defaults) and textures. Old `basic_*` ids (and `rift_gate`, and `evotweaks:basic_field_crystal`)
  still load as the new blocks and items through registry aliases; one rename table drives them all
  (`Renames.java`). Our Draconic Evolution fork (branch `drake-lang`) shows DE's own Basic crystals and the Draconium
  Fusion Crafting Injector as Drake too (display only, DE ids unchanged).
- **Injector Upgrade Kits.** Wyvern / Draconic / Chaotic kit: right-click a Fusion Crafting Injector of the tier just
  below to swap it in place for the next tier (facing, item and single item / stack mode kept; refused while its core is
  crafting). Fusion recipes: Draconic's own injector step, with a Draconium / Wyvern / Draconic core as the catalyst.
  Guide page under Fusion Crafting.
- **Soulbound module.** `item_wyvern_soulbound`, a 1x1 Wyvern-tier module for any module grid (one per piece). On death
  the piece is taken out before drops and graveless's grave, kept on the player and put back on respawn; costs
  `opPerTrigger` OP (default 4M) from the piece, or it drops if it can't pay (`keepWithoutPower` to keep it anyway).
  Server config `draconicascension-soulbound.toml`. Guide page under Equipment.

## [1.5.0] - 2026-11-29

- Solar Crystal: 4 tiers, sun-tracking gimbal with a cored crystal, sends power to linked relays then its
  output faces, capacitor slot multiplies the buffer, sky dial with sunset countdown. Config: `draconicascension-solar.toml`.

## [1.4.0] - 2026-11-29

- Rift: wireless power channels, Rift Charger (4 tiers) and Link Cards, Rift Meter with alarm, Rift Magnet, Compact Energy Core, Field Crystal Oxygen and Food toggles, ComputerCraft methods. Design: `docs/RIFT-DESIGN.md`.

## [1.3.0]

- Ward Crystal: map zoom / pan, no double warding (`allowOverlap`), other crystals on the map and in the hover
  panel, Locate, Wards page, settings kept on the item and through the fusion upgrade, Copy / Paste / Reset.

## Notes from the old README

These two notes stood under the README's changelog; they describe the mod as it was at 1.8.x.

The Fusion Conductor and Core Monitor switches and the Conductor tier settings live in Draconic's own config
(`config/brandon3055/DraconicEvolution.cfg`, sections Extras and Fusion Conductor).

**Old worlds:** these blocks used to live in our Evo Tweaks mod (`evotweaks:`) and in the Draconic fork
(`draconicevolution:fusion_conductor`, `draconicevolution:core_monitor`). Registry aliases load the old ids as the new
ones, so placed blocks, their settings and items keep working.
