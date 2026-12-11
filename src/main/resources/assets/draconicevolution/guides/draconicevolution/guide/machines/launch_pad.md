---
navigation:
  title: "Launch Pad"
  parent: machines/index.md
  icon: draconicascension:draconic_launch_pad
  position: 22
item_ids:
  - draconicascension:drake_launch_pad
  - draconicascension:wyvern_launch_pad
  - draconicascension:draconic_launch_pad
  - draconicascension:chaotic_launch_pad
  - draconicascension:creative_launch_pad
---

# Launch Pad

A **Launch Pad** is a low plate that flings a player who steps on it, the way it faces, for a little energy. It comes in four tiers: the Drake, Wyvern, Draconic and Chaotic Launch Pad. Higher tiers have more strength steps, so they throw higher and farther.

**Not craftable yet on most servers.** This feature is still being tested, so its recipes are switched off by default. Server owners: `/da feature launchPad on` (ops), or set `launchPad = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

| Tier | Strength steps | Straight up (top step) | Out at 45° (top step) | Energy a launch | Holds |
|---|---|---|---|---|---|
| Drake | 4 | about 14 blocks | about 12 blocks | 2,000 OP | 100,000 OP |
| Wyvern | 6 | about 24 blocks | about 17 blocks | 4,000 OP | 400,000 OP |
| Draconic | 8 | about 35 blocks | about 22 blocks | 8,000 OP | 1.6M OP |
| Chaotic | 10 | about 49 blocks | about 27 blocks | 16,000 OP | 6.4M OP |

## Aim and strength

- **Way:** it throws the way you looked when you placed it. Break and place it again to turn it.
- **Angle:** sneak + right-click with empty hands for the next angle: 90° (straight up), 75°, 60°, 45° and 30°. The top shows a ring for straight up, then one to four arrows: more arrows, a flatter and longer throw. New pads start at 60°.
- **Strength:** right-click with an empty hand for the next step, back to 1 after the top one. The action bar says the step.
- **Redstone:** while the pad has a signal, the signal sets the strength: 15 is the top step, 1 is step 1, evenly between. Without a signal it uses the step you set.

Jade shows whether it is ready, its stored energy, the step it launches at now and the angle.

## Power

Each launch takes a little energy from the pad's own store. Fill it with any Draconic or Rift power: a cable, a Crystal, a Rift Crystal (OP or RF). With too little stored it gives a soft click and a puff of smoke instead, and tells a player how much a launch needs. The Creative Launch Pad needs no energy.

## Safe landings

- After a launch you take **no fall damage until you land**. The guard ends when you land, when anything else hurts you, or after 10 seconds.
- **Sneak** to stand on a pad, or walk over it, without a launch.
- Each player, mob or item waits half a second before the same or another pad can launch it again.

## Mobs and items

By default only players fly. Server owners can set `flingMobsAndItems = true` in `[launchPad]` of `config/draconicascension-server.toml` to also launch mobs and dropped items, for farms. Mobs get no fall guard.

## Good to know

- Server owners: steps, energy per launch, store size, the fall guard time and the cooldown are in `[launchPad]` in `config/draconicascension-server.toml`; players see the server's numbers.
- It never runs on its own: it only acts when something steps on it.
- Breaking it gives the pad back; its stored energy is lost.

## Recipes

The Drake Launch Pad is crafted from Draconium, a Draconium Core, a piston, slime and a weighted pressure plate. Each tier above is fused from the one below: a Wyvern Core with wind charges, an Awakened Core with breeze rods, a Chaotic Core with chaos fragments and a heavy core.

<Recipe id="draconicascension:launch_pad/drake_launch_pad" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:launch_pad/wyvern_launch_pad" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:launch_pad/draconic_launch_pad" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:launch_pad/chaotic_launch_pad" fallbackText="This recipe is switched off on this server." />
