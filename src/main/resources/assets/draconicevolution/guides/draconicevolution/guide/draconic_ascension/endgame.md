---
navigation:
  title: "Endgame: what DA adds"
  parent: draconic_ascension/index.md
  icon: draconicascension:chaos_summoning_crystal
  position: 6
---

# Endgame: what DA adds

What Draconic Ascension adds to Draconic's **Endgame** section, and what it changes there. "Switch" is the key in the `[features]` section of `config/draconicascension-common.toml`.

## Added

| Block or item | Tiers | What it does | Switch |
|---|---|---|---|
| [Respawn the Chaos Guardian](../endgame/guardian_respawn.md) | - | Four Chaos Summoning Crystals regrow a beaten island's Chaos Crystal | `guardianRespawn` (on) |
| [Chaos Crop](../endgame/chaos_crop.md) | - | Grow Chaos Shards with Mystical Agriculture: Chaos Seeds, Chaos Crux, Chaos Planter Feeder | `chaosCrop` (on) |
| [Watching the Reactor](../endgame/reactor_monitor.md) | - | A Monitor shows a reactor's field, temperature and state, rings alarms and gives redstone | `machines` (on) |
| [Rift Nexus](../endgame/rift_nexus.md) | Chaotic | Links its owner's Rift power, Vaults and Tanks across every dimension, for a large OP upkeep | `riftNexus` (**off**) |

## Changes to Draconic

- A beaten Chaos Island can be fought again. Draconic's fight resets and gives the same reward, with a 24 hour cooldown per island.
- With the Chaos Crop on, other mods' recipes that take Chaos Seeds or make Chaos Essence are removed.
- Our pack sets Draconic's `chaosIslandSeparation` to 2000. This only happens with `packInstaller = true` in `config/draconicascension-startup.toml` (off unless the pack ships it).
- The Draconic Reactor and the Chaos Guardian fight itself are unchanged. The Monitor only reads the reactor; with **Shut down on alarm** on (off to start) it presses the reactor's own Shutdown.

## Off by default

Harder repeat fights: `scaleRepeatFights` in `[guardianRespawn]` in `config/draconicascension-server.toml` (+25% health and shield each fight, up to +100%).
