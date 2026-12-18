# Chaos Lance (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `chaosLance` (on by
default); the full in-game page is `assets/draconicevolution/guides/draconicevolution/guide/equipment/chaos_lance.md`.
Numbers are the defaults in `[chaosLance]` of `config/draconicascension-server.toml`.

## What it does

A hand-held **beam weapon**. Right-click to fire: a crystal beam in the tier colour hits what you look at, at once (no
projectile). Each shot uses energy stored in the lance. Higher tiers hit harder, reach farther and pierce more targets,
and each shot costs more.

| Tier | Damage | Range | Targets in a line | Energy a shot | Holds |
|---|---|---|---|---|---|
| Drake | 8 | 16 blocks | 1 | 4,000 OP | 400,000 OP |
| Wyvern | 12 | 24 blocks | 2 | 16,000 OP | 1.6M OP |
| Draconic | 18 | 32 blocks | 3 | 64,000 OP | 6.4M OP |
| Chaotic | 28 | 48 blocks | 4 | 256,000 OP | 25.6M OP |

A full lance holds 100 shots at every tier.

## Firing

- The beam goes straight where you look and stops at the first solid block or at the tier's range. It never breaks or
  changes blocks.
- It hits the first living thing on its line, then goes on to the next ones, nearest first, up to the tier's targets.
- After a shot you wait **1 second** (the hotbar slot shows it). The wait is yours, not the lance's: swapping lances
  doesn't skip it.
- Every shot costs its energy, hit or miss. With too little charge it gives a soft click and says so on the action bar.
  In creative mode it is free.

## Who it leaves alone

The beam never hurts you, your team, your mount or armour stands, and by default it passes through **other players**
(`hitPlayers` lets it hit them where PvP and teams allow). The first thing on the line, the one you aim at, is always
hit, like a sword's target. Further along the line it leaves pets, villagers and named mobs alone, as the Scythe's
sweep does.

## Charging

The lance only takes energy in; it never powers anything else. Charge it on a Rift Charger (stand on its pad, stand in
its area, or carry a paired Link Card), or in any Draconic or other charger (OP or RF). It fills in about 5 seconds
when the charger can give that much. The charge bar and the tooltip show the charge; the tooltip also shows damage,
range, targets, cost and the wait. Fusing a lance to the next tier keeps its charge.

## Creative Chaos Lance

For creative mode, tests and showcases: in the creative Combat tab only, no recipe makes it.

- **40 damage, 64 blocks, up to 8 targets** in a line (never less than the Chaotic lance).
- **Needs no energy**, in survival too; no charge and no charge bar.
- **No wait** between shots by default (never longer than the other lances' wait).
- Its beam, sparks and crystal are white.

## Recipes

| Lance | Recipe |
|---|---|
| Drake | Shaped: 4 Draconium Ingots, a Draconium Core, an End Crystal, a Blaze Rod |
| Wyvern | Fusion on a Drake lance: a Wyvern Core, a Wyvern Energy Core, 2 End Crystals (8M OP) |
| Draconic | Fusion on a Wyvern lance: an Awakened Core, a Draconic Energy Core, a Nether Star, an End Crystal (32M OP) |
| Chaotic | Fusion on a Draconic lance: a Chaotic Core, a Chaotic Energy Core, 2 Large Chaos Fragments (128M OP) |

## Server owners

The recipes are on by default. To turn them off: `/da feature chaosLance off` (ops), or set `chaosLance = false` in the
`[features]` section of `config/draconicascension-common.toml`; then run `/reload`.

In `[chaosLance]` of `config/draconicascension-server.toml`: `cooldownTicks` (20 = 1 s) and `hitPlayers` (false), then
per tier (`[chaosLance.drake]` to `[chaosLance.chaotic]`) `damage`, `range` (up to 128), `pierce`, `energyPerShot` and
`capacity`. The Creative lance has its own `damage`, `range`, `pierce` and `cooldownTicks` (0) in
`[chaosLance.creative]`. The server sends its numbers to players, so tooltips show them.
