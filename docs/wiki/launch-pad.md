# Launch Pads (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `launchPad`, **off** by
default (new in #357). The full in-game page is
`assets/draconicevolution/guides/draconicevolution/guide/machines/launch_pad.md` (title "Launch Pad"). Numbers are the
defaults in `[launchPad]` in `config/draconicascension-server.toml`.

## What it does

One block family, the **Launch Pad**, in four tiers (Drake, Wyvern, Draconic and Chaotic) and a Creative one: a low
plate that flings a player who steps on it, the way it faces, for a little energy.

| Tier | Strength steps | Straight up (top step) | Out at 45° (top step) | OP a launch | Buffer |
|---|---|---|---|---|---|
| Drake | 4 | about 14 blocks | about 12 blocks | 2,000 | 100,000 |
| Wyvern | 6 | about 24 blocks | about 17 blocks | 4,000 | 400,000 |
| Draconic | 8 | about 35 blocks | about 22 blocks | 8,000 | 1.6M |
| Chaotic | 10 | about 49 blocks | about 27 blocks | 16,000 | 6.4M |
| Creative | 10 | about 49 blocks | about 27 blocks | none | - |

- **Way:** set when placed, the way the placer looks.
- **Angle:** sneak + right-click (empty hands): 90° (straight up), 75°, 60° (new pads), 45°, 30°. The top shows a ring
  for straight up, then 1 to 4 chevrons: more chevrons, a flatter and longer throw.
- **Strength:** right-click (empty hand): the next step, back to 1 after the top. Each step is 0.3 blocks a tick faster
  (step 1: 0.7).
- **Redstone:** a signal sets the strength while it is there: 15 = the top step, 1 = step 1, evenly between.
- **Power:** OP or RF in from any side (cables, crystals, Rift Crystals). Short of power: a soft click, a puff of smoke
  and an action bar line for players.
- **Jade:** Ready / No power, stored energy, the step it launches at now (redstone marked), the angle and way.

## Rules

- No fall damage after a launch until the player lands. The guard is never saved: it ends on landing, on any other
  damage, after 10 seconds (`fallGuardSeconds`), or when the player logs out.
- Sneak to stand on a pad without a launch. Flying and spectating players are not launched.
- The same player, mob or item can be launched again after half a second (`cooldownTicks` = 10).
- Mobs and dropped items fly only with `flingMobsAndItems = true` (off). They get no fall guard.
- Performance: it only acts when something steps on it (no scans, no ticking), and its block state changes only on a
  click.
- Breaking it gives the pad back; stored energy is lost.

## Recipes

Off by default. To turn them on, set `launchPad = true` in `[features]` of `config/draconicascension-common.toml`
(or `/da feature launchPad on`), then `/reload`.

- Drake: crafted. Draconium Ingots, a heavy weighted pressure plate, slime balls, a piston and a Draconium Core.
- Wyvern: fusion from the Drake pad with a Wyvern Core, two wind charges and a phantom membrane (8M OP).
- Draconic: fusion from the Wyvern pad with an Awakened Core, two breeze rods and a phantom membrane (64M OP).
- Chaotic: fusion from the Draconic pad with a Chaotic Core, two medium chaos fragments and a heavy core (256M OP).
