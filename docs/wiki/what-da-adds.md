# What Draconic Ascension adds and changes (wiki source)

Source text for the wiki (gh-pages is the wiki session's job). The in-game pages are the **Draconic Ascension** section of Draconic's guide: `assets/draconicevolution/guides/draconicevolution/guide/draconic_ascension/` (GuideME; the guide needs GuideME installed). Defaults are from `Features.java` and `docs/FEATURES.md`.

New to DA? The in-game **Getting Started** page (`draconic_ascension/getting_started.md`) covers the first steps: what to build first, power, the Rift network and the Control tab.

Draconic Ascension (DA) is an add-on for this port. It adds blocks and items to every part of Draconic Evolution, mostly in the same four tiers: Drake, Wyvern, Draconic and Chaotic. Each part below lists what DA adds to one section of Draconic's guide, what it changes in Draconic's own blocks (very little), and what is switched off.

## Off by default

A feature that is off can't be crafted: its recipes don't load and JEI doesn't show them. Server owners can switch one on: `/da feature <key> on` (ops), then `/reload`. Editing `config/draconicascension-common.toml` works too, but packs that turn off NeoForge's config watcher (FTB Evolution 2 does) only read it at a restart. In single player: Mods, Draconic Ascension, Config, Features.

These features are off by default (the in-game start page and `docs/FEATURES.md` list the same ones):

- `crystalWeave`: Crystal Weave (Weave Relays, Weave I/Os, Weave Taps, Weave Threads)
- `soulSpawner`: Soul Spawner Tiers
- `launchPad`: Launch Pads
- `elevator`: Elevator Crystals
- `repairStation`: Repair Stations
- `chaosLance`: Chaos Lance (a beam weapon)
- `shieldGauntlet`: Shield Gauntlet (an area shield)
- `laserDrill`: Laser Drill (a mining laser)
- `enchanter`: Enchanters
- `riftNexus`: Rift Nexus
- `disenchanter`: Disenchanter Tiers
- `laserRestore`: the Laser Drill's Restore module (also needs `laserDrill`)

Every other feature is on.

Recipes only change after `/reload` (or rejoining a single-player world), also when a switch is changed in the Config
screen; the screen's tooltips say so.

## Everywhere

- Draconium ore is added once to chunks made before Draconic Evolution was installed.
- Draconium ore works in other mods' crushers (Ender IO, Energized Power, FTB IC, LTXI, Oritech): switch `crusherOreRecipes`, on, in `[features]` in `config/draconicascension-common.toml`.
- Mystical Agriculture's Draconium ore infusion recipe is fixed.
- Sneak + right-click any DA block with a wrench to pick it up with its settings and energy.
- In creative mode DA has three tabs: **Draconic Ascension: Blocks** (machines and other working blocks), **Deco Blocks** (stone sets, walls, glass, lights, statues, pipes and more) and **Items** (tools, gear, kits, cards and keys).
- **Smooth screen text** (client option, on by default): DA's own screens draw their text with a smooth font instead of Minecraft's pixel font. Mods, Draconic Ascension, Config, or `smoothText` in `[screens]` of `config/draconicascension-client.toml`.
- **Energy unit** (client option, RF by default): DA's own text (screens, tooltips, Jade, chat, JEI pages) shows energy as RF, RF/t and RF/s instead of OP; the same energy, 1:1. Set it to OP for OP, OP/t and OP/s. Draconic Evolution's own screens and the guide keep OP. Mods, Draconic Ascension, Config, Units, or `energyUnit` in `[units]` of `config/draconicascension-client.toml`.
- **3D sides view** (client option, on by default): Sides pages draw the block in 3D with its real neighbours; click a face to set that side, drag to turn, a red "!" marks a side whose neighbour takes nothing. `sides3d` in `[screens]` of `config/draconicascension-client.toml` turns it off.
- **Animated crystals** (client option, on by default): DA's crystals draw with DA's own animated shader up close, slow light veins in the tier colour drifting up. Off gives the plain crystal texture everywhere, for slow computers or shader packs. `animatedCrystals` in `[crystals]` of `config/draconicascension-client.toml`.
- **Animated range** (client option, 48 blocks by default): how far the animated shader reaches. Past it the crystals use the plain far look, which costs much less with many crystals in view. 64 gives the old look. `animatedRange` in `[crystals]` of `config/draconicascension-client.toml`.
- **Batched draws** (client option, on by default): many crystals share one draw, which is faster with many crystals in view; the look is the same. Off draws each crystal on its own, as before, to compare or if something looks wrong. `batchedDraws` in `[crystals]` of `config/draconicascension-client.toml`.
- **GPU steel** (client option, on by default): the still steel parts of the crystals (rings, Rift rim, Solar posts) stay on the graphics card and are only moved each frame; the look is the same. It also keeps the Solar Crystal's see-through shell and gems on the card (#431; where they overlap other see-through parts they can draw in another order). Off rebuilds them every frame, as before. **GPU glass** (off by default) does the same for the other see-through parts, for testing only. `gpuSteel` and `gpuGlass` in `[crystals]` of `config/draconicascension-client.toml`.
- In our pack: a Draconic Evolution quest chapter and a Draconic Ascension chapter that follows The Tier Ladder.

## Fusion Crafting

What Draconic Ascension adds to Draconic's **Fusion Crafting** section, and what it changes there. "Switch" is the key in the `[features]` section of `config/draconicascension-common.toml`.

### Added

| Block or item | Tiers | What it does | Switch |
|---|---|---|---|
| Fusion Conductor | - | Sits on a Fusion Crafting Core and runs it from pipes | `machines` (on) |
| Injector Upgrade Kits | Wyvern, Draconic, Chaotic | Raises a placed injector one tier | `injectorKits` (on) |

The Tier Ladder shows how DE and DA share the four tiers. Most DA blocks climb them by fusion: the block itself is the catalyst and keeps its settings.

### Changes to Draconic

None. Fusion crafting, the core and the injectors work as in Draconic. DA only adds recipes.

### Off by default

No feature on this page is off.

## Energy Core

What Draconic Ascension adds to Draconic's **Energy Core** section, and what it changes there. "Switch" is the key in the `[features]` section of `config/draconicascension-common.toml`.

### Added

| Block or item | Tiers | What it does | Switch |
|---|---|---|---|
| Compact Energy Core | Drake to Chaotic | A one-block energy store, no stabilizers; can be a Rift channel's store | `gadgets` (on) |
| Monitor | - | A wall screen, 1x1 to 4x4, with a core's, Rift channel's or reactor's numbers from anywhere | `machines` (on) |

The Monitor gives redstone by a core's fill level. (The Chaotic Sensor's energy watch is gone: a Sensor watches the world.)

### Changes to Draconic

None. Draconic's Energy Core, pylons and stabilizers work as before. The monitor only reads them.

### Off by default

No feature on this page is off.

## Energy Transport

What Draconic Ascension adds to Draconic's **Energy Transport** section, and what it changes there. "Switch" is the key in the `[features]` section of `config/draconicascension-common.toml`.

### Added

| Block or item | Tiers | What it does | Switch |
|---|---|---|---|
| Rift Crystal | Drake to Chaotic, Creative | Wireless power over channels, across dimensions at Chaotic; Creative makes power (Source) or destroys it (Void), for testing | `rift` (on) |
| Monitor (was the Rift Meter), Rift Dimensional Upgrade | - | A channel's flow, store and alarm; lets a lower tier cross dimensions | `rift` (on) |
| Rift Charger, Link Card | Drake to Chaotic | Charges players' armour, tools and Curios | `riftCharging` (on) |
| Rift Magnet | Drake to Chaotic | Pulls items and XP into a buffer | `gadgets` (on) |
| Field Crystal | Drake to Chaotic | Powers every machine in a box from a crystal network | `fieldCrystal` (on) |
| Ward Crystal | Drake to Chaotic | Protects the chunks you paint on its map; Oxygen and Food for players there | `wardCrystal` (on) |
| Crystal Network Monitor | - | Shows where a crystal network's power goes | `machines` (on) |
| Solar Crystal | Drake to Chaotic | Power from sunlight | `solarCrystal` (on) |
| Compact Generator | Drake to Chaotic | A fuel generator well above Draconic's own | `compactGenerator` (on) |

Channels and roles: Rift Channels. The member list: Rift Network Page.

### Changes to Draconic

None. Draconic's crystals, relays and the Crystal Binder work as before. DA blocks link to Draconic's relay, wireless and I/O crystals with the same **Crystal Binder** and take power from them.

### Off by default

No feature on this page is off. A Ward Crystal's own chunk loading starts off on each ward until you turn it on.

## Tools, Armour & Modules

What Draconic Ascension adds to Draconic's **Tools, Armour & Modules** section, and what it changes there. "Switch" is the key in the `[features]` section of `config/draconicascension-common.toml`.

### Added

| Block or item | Tiers | What it does | Switch |
|---|---|---|---|
| Drake Gear | Pickaxe, sword, bow, chestpiece | A step between Netherite and Wyvern, with a 2x2 module grid | `drakeGear` (on) |
| Scythe | Drake to Chaotic | A full-strength hit also hits every mob in an arc | `scythe` (on) |
| Chaos Lance | Drake to Chaotic | A beam weapon that runs on stored energy | `chaosLance` (**off**) |
| [Shield Gauntlet](shield-gauntlet.md) | Wyvern to Chaotic | An area shield worn in a Curios hands slot or the off hand: keeps mobs and projectiles out, plants as a base defence, takes falls and short lava dips | `shieldGauntlet` (**off**) |
| Laser Drill | Drake to Chaotic | A mining laser with a Draconic module grid | `laserDrill` (**off**) |
| Looting Modules (on the scythe page) | I to IV | Looting for the scythe only; also needs `scythe` | `looting` (on) |
| Soulbound Module | Wyvern | The piece stays with you when you die | `soulbound` (on) |
| Portal Pedestal | Drake to Chaotic | Walk-through portals to saved points | `pedestal` (on) |
| Portal Tablet | Drake to Chaotic | A handheld pedestal: a portal in front of you | `tablet` (on) |
| Laser Restore Module (on the laser drill page) | Wyvern | Puts back dug-away ground where the world seed had it; also needs `laserDrill` | `laserRestore` (**off**) |

### Changes to Draconic

- Draconic's Wyvern, Draconic and Chaotic tools, swords, staffs and chestpieces can take vanilla enchantments, for example from enchanted books on an anvil.
- Draconic's modules, module grids, Dislocators and portals are unchanged. The pedestal and the tablet read a Dislocator's saved points.

### Off by default

- `chaosLance`: Chaos Lance
- `shieldGauntlet`: Shield Gauntlet
- `laserDrill`: Laser Drill
- `laserRestore`: Laser Drill (the Restore module)

## Machines

What Draconic Ascension adds to Draconic's **Machines** section, and what it changes there. "Switch" is the key in the `[features]` section of `config/draconicascension-common.toml`.

### Added

| Block or item | Tiers | What it does | Switch |
|---|---|---|---|
| Mob Grinder Tiers | Wyvern, Draconic, Chaotic | Bigger zone, Looting, faster kills, a bigger XP tank | `mobGrinder` (on) |
| Soul Spawner Tiers | Wyvern, Draconic, Chaotic | Draconic's spawner, faster, more mobs, OP per mob, caps | `soulSpawner` (**off**) |
| Celestial Manipulator Tiers | Wyvern, Draconic, Chaotic | Redstone modes, weather lock, longer skips, time speed | `celestial` (on) |
| Sensors | Drake to Chaotic | Redstone from weather, time, mobs, players or items | `sensor` (on) |
| Launch Pads | Drake to Chaotic | Fling a player who steps on one, aimed and powered | `launchPad` (**off**) |
| Elevator Crystals | Drake to Chaotic | Jump to go up to the next one, sneak to go down | `elevator` (**off**) |
| Repair Stations | Wyvern, Draconic, Chaotic | Repair an item's durability with energy, no XP | `repairStation` (**off**) |
| Enchanters | Wyvern, Draconic, Chaotic | Pick an enchantment and its level, up to two past the vanilla max; merge books with no "too expensive" | `enchanter` (**off**) |
| Disenchanters | Wyvern, Draconic, Chaotic | Take enchantments off an item onto books (one or all, or a level at a time); split books; can feed an Enchanter ([wiki source](disenchanter.md)) | `disenchanter` (**off**) |
| Crystal Weave | Drake to Chaotic | Redstone on 16 colour channels between linked crystals; items, fluids and energy too | `crystalWeave` (**off**) |
| Decorative Blocks | Drake to Chaotic | Building blocks, fences and walls, lights, lamps, lanterns, a trophy pedestal | `decorative` (on) |
| Vaults, Vault Tablet, Vault Terminal | Drake to Chaotic | Chests whose items live on a channel; open them from afar | `riftVault` (on) |
| Rift Tanks, Fluid Filter Card, Bucket Card | Drake to Chaotic | Tanks with the same colours share their fluids | `riftTank` (on) |

The vault page also covers the Vault Colour Key, the Vault Upgrade Kits and the upgrade cards.

### Changes to Draconic

- Draconic's own Mob Grinder and Celestial Manipulator work as before. They are the first tier: fusion turns them into the Wyvern tier, and the grinder keeps its XP, filter and weapon.
- Draconic's Rain Sensor and Entity Detectors are unchanged. The Sensors are made from them.
- Draconic's Stabilized Spawner works as before. A Soul Spawner Kit swaps it for a Soul Spawner in place and gives its core back.

### Off by default

- `soulSpawner`: Soul Spawner Tiers
- `launchPad`: Launch Pads
- `elevator`: Elevator Crystals
- `repairStation`: Repair Stations
- `enchanter`: Enchanters
- `disenchanter`: Disenchanters
- `crystalWeave`: Crystal Weave

## Endgame

What Draconic Ascension adds to Draconic's **Endgame** section, and what it changes there. "Switch" is the key in the `[features]` section of `config/draconicascension-common.toml`.

### Added

| Block or item | Tiers | What it does | Switch |
|---|---|---|---|
| Respawn the Chaos Guardian | - | Four Chaos Summoning Crystals regrow a beaten island's Chaos Crystal | `guardianRespawn` (on) |
| Chaos Crop | - | Grow Chaos Shards with Mystical Agriculture: Chaos Seeds, Chaos Crux, Chaos Planter Feeder | `chaosCrop` (on) |
| Watching the Reactor | - | A Monitor shows a reactor's field, temperature and state, rings alarms and gives redstone | `machines` (on) |
| Rift Nexus | Chaotic | Links its owner's Rift power, Vaults and Tanks across every dimension, for a large OP upkeep | `riftNexus` (**off**) |

### Changes to Draconic

- A beaten Chaos Island can be fought again. Draconic's fight resets and gives the same reward, with a 24 hour cooldown per island.
- With the Chaos Crop on, other mods' recipes that take Chaos Seeds or make Chaos Essence are removed.
- Our pack sets Draconic's `chaosIslandSeparation` to 2000. This only happens with `packInstaller = true` in `config/draconicascension-startup.toml` (off unless the pack ships it).
- The Draconic Reactor and the Chaos Guardian fight itself are unchanged. The Monitor only reads the reactor; with **Shut down on alarm** on (off to start) it presses the reactor's own Shutdown.

### Off by default

- `riftNexus`: Rift Nexus

Harder repeat fights: `scaleRepeatFights` in `[guardianRespawn]` in `config/draconicascension-server.toml` (+25% health and shield each fight, up to +100%).
