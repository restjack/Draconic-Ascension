---
navigation:
  title: "Fusion Conductor"
  parent: fusion_crafting/index.md
  icon: draconicascension:fusion_conductor
  position: 3
item_ids:
  - draconicascension:fusion_conductor
---

# Fusion Conductor

The **Fusion Conductor** automates a fusion setup. Place it directly on top of a **Fusion Crafting Core**.

Pipes, hoppers, AE2 or Refined Storage put items into its input; finished items come out of its output. Without a conductor the core still works by hand.

## Fusion Conductor

### Fusion: <ItemLink id="draconicascension:fusion_conductor" />

<Row><ItemImage id="draconicevolution:wyvern_relay_crystal" scale="2" /><ItemImage id="draconicascension:fusion_conductor" scale="2" /></Row>

Catalyst (core): <ItemLink id="draconicevolution:wyvern_relay_crystal" />  
Injectors:

<ItemGrid><ItemIcon id="draconicevolution:wyvern_core" /><ItemIcon id="minecraft:gold_block" /><ItemIcon id="draconicevolution:basic_crafting_injector" /><ItemIcon id="draconicevolution:wyvern_core" /><ItemIcon id="minecraft:gold_block" /><ItemIcon id="draconicevolution:basic_crafting_injector" /></ItemGrid>

Wyvern injectors, 32M OP

## How it crafts

It picks the first recipe it can fully load: catalyst, every ingredient, and enough empty injectors of a high enough tier. It uses the lowest tier that works, so Chaotic injectors stay free for Chaotic recipes.

When the craft is done the result goes to the output, and leftovers go back.

## Power

With **Power injectors** on (the lightning button) it charges the injectors itself from its energy buffer, with ice-blue beams. Feed it OP, RF or FE from any side.

Turn it off to use your own crystals or pylons on the injectors instead.

## Upgrade slot

Put a Draconic capacitor in the **Upgrade** slot under the energy bar:
- Wyvern: 2x speed, 4x energy
- Draconic: 4x speed, 16x energy
- Chaotic: 8x speed, 64x energy

The capacitor is not drained. Low power only slows the craft down; it never cancels.

## Controls

- **Recipe lock**: the slot labelled "Recipe: any" or "Locked: item". Click it holding the item you want, or use JEI's +. Right-click clears.
- **Batch**: craft this many, then stop. It shows how many are left, like "Batch: 2/4".
- **Switches** (right of your inventory, each with its word): Auto-craft, Push, Power, what the injectors hold (1 item or a stack), Redstone and Locate.
- **Redstone**: Always on, With signal, Without signal, Always off, or Pulse (one craft per pulse).
- **Locate** (the eye): shows the core and its injectors through walls for 30 s.

## Live view

The map at the top right shows the core and its injectors from above; the arrow by the N points north. Green: loaded by the conductor. Red: an item put there by hand, which stops the conductor until you take it out. Grey: empty. Hover the map for the full key. Off a core it says where to place it.

The core's auto-craft, push output, show injectors and 1/64 buttons move to the conductor.

## More

A comparator reads 1-14 while it crafts. With CC: Tweaked it is the peripheral **fusion_conductor**: status, start, lock, batch, stats.

Only the player who placed it, their team and operators can change its settings. Breaking it drops everything, including a craft in progress. Its stored OP stays on the item, also when you pick it up with a wrench (sneak + right-click).
