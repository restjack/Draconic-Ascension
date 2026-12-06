---
navigation:
  title: "Draconic Scythe"
  parent: equipment/index.md
  icon: draconicascension:draconic_scythe
  position: 9
item_ids:
  - draconicascension:drake_scythe
  - draconicascension:wyvern_scythe
  - draconicascension:draconic_scythe
  - draconicascension:chaotic_scythe
  - draconicascension:item_drake_looting
  - draconicascension:item_wyvern_looting
  - draconicascension:item_draconic_looting
  - draconicascension:item_chaotic_looting
---

# Draconic Scythe

A weapon for swarms and mob farms. When you hit a mob with a full-strength swing, the scythe also hits **every other mob in an arc in front of you**. It comes in four tiers, Drake to Chaotic, and each one sweeps about a third wider and further than the one below.

| Tier | Arc | Reach of the sweep | Damage | Attack speed |
|---|---|---|---|---|
| Drake | 90° | 3 blocks | 9 | 1.13 |
| Wyvern | 120° | 4 blocks | 10 | 1.25 |
| Draconic | 160° | 5.3 blocks | 14 | 1.5 |
| Chaotic | 213° | 7.1 blocks | 20 | 2.0 |

- Every mob in the arc takes the full hit. It sweeps 1.5 blocks above and below you, and at most 64 mobs a swing, nearest first.
- It hits harder than a sword of the same tier but swings slower, so one mob at a time a sword is still better.
- Like all Draconic gear it runs on OP: every mob it hits costs OP (the same as a Draconic sword's hit), and the sweep stops when the OP runs out. The Drake Scythe holds **1,000,000 OP** of its own; Wyvern and up need energy modules.
- Module grid: Drake 2x2 (Draconium modules), Wyvern and up the same grid as Draconic's tools. Damage, speed, junk filter, vacuum and ender collection modules work as on a sword. The **AOE module doesn't fit**: the arc is the scythe's own.
- **Sweep Radius**: in the module grid's settings you can turn the sweep down, to 0 for plain single hits.
- It can't break or burn, and it takes weapon enchantments (Sharpness, Looting, Fire Aspect...).

## Who it leaves alone

The mob you click is always hit, like any weapon. The sweep never hits you, your team, your own mount or armour stands, and by default it also leaves alone **other players, pets** (anyone's, and golems a player built), **villagers** and **mobs with a name tag**. Server owners can change each of those in `config/draconicascension-scythe.toml`, along with the arcs, reaches and damage.

## Looting modules

Looting comes from a module: **Drake Looting I, Wyvern Looting II, Draconic Looting III, Chaotic Looting IV**. One per scythe, one grid cell, scythes only (Draconic's own swords don't take it).

| Module | Looting | Fits |
|---|---|---|
| Drake | I | every scythe |
| Wyvern | II | Wyvern, Draconic and Chaotic scythes |
| Draconic | III | Draconic and Chaotic scythes |
| Chaotic | IV | the Chaotic Scythe |

- A Looting enchantment on the same scythe doesn't add to it: the higher level counts. Looting III and a Chaotic module give IV.
- It works on every kill made with the scythe in your main hand, the sweep's kills too. Like the enchantment, it changes mob drops only: blocks use Fortune.
- In a Mob Grinder's weapon slot it counts as the weapon's own Looting, so the grinder uses the higher of its tier's Looting and the module's.
- Each tier is crafted from two of the tier below, so a Chaotic module takes eight Drake ones in all.

**The Looting module recipes are switched off by default** while they are tested. The scythes themselves can always be crafted. Server owners: set `looting = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

<Recipe id="draconicascension:modules/item_drake_looting" fallbackText="This recipe is switched off on this server." />

<Recipe id="draconicascension:modules/item_wyvern_looting" fallbackText="This recipe is switched off on this server." />

<Recipe id="draconicascension:modules/item_draconic_looting" fallbackText="This recipe is switched off on this server." />

<Recipe id="draconicascension:modules/item_chaotic_looting" fallbackText="This recipe is switched off on this server." />

## Making the scythes

Each tier is fused from the one below, keeping its modules, OP and enchantments. The first one starts from a **Netherite Hoe** (enchantments a weapon can't use, like Fortune, are dropped).

### Fusion: <ItemLink id="draconicascension:drake_scythe" />

<Row><ItemImage id="minecraft:netherite_hoe" scale="2" /><ItemImage id="draconicascension:drake_scythe" scale="2" /></Row>

<ItemGrid><ItemIcon id="draconicevolution:draconium_core" /><ItemIcon id="draconicevolution:draconium_ingot" /><ItemIcon id="draconicevolution:draconium_ingot" /><ItemIcon id="draconicevolution:draconium_ingot" /><ItemIcon id="draconicevolution:draconium_ingot" /></ItemGrid>

Drake injectors, 2M OP

### Fusion: <ItemLink id="draconicascension:wyvern_scythe" />

<Row><ItemImage id="draconicascension:drake_scythe" scale="2" /><ItemImage id="draconicascension:wyvern_scythe" scale="2" /></Row>

<ItemGrid><ItemIcon id="draconicevolution:wyvern_energy_core" /><ItemIcon id="draconicevolution:basic_relay_crystal" /><ItemIcon id="draconicevolution:basic_relay_crystal" /><ItemIcon id="draconicevolution:draconium_ingot" /><ItemIcon id="draconicevolution:draconium_ingot" /></ItemGrid>

Wyvern injectors, 8M OP

### Fusion: <ItemLink id="draconicascension:draconic_scythe" />

<Row><ItemImage id="draconicascension:wyvern_scythe" scale="2" /><ItemImage id="draconicascension:draconic_scythe" scale="2" /></Row>

<ItemGrid><ItemIcon id="draconicevolution:wyvern_core" /><ItemIcon id="draconicevolution:draconic_energy_core" /><ItemIcon id="draconicevolution:awakened_draconium_ingot" /><ItemIcon id="draconicevolution:awakened_draconium_ingot" /><ItemIcon id="minecraft:netherite_ingot" /><ItemIcon id="minecraft:netherite_ingot" /><ItemIcon id="minecraft:netherite_ingot" /><ItemIcon id="minecraft:netherite_ingot" /></ItemGrid>

Draconic injectors, 32M OP

### Fusion: <ItemLink id="draconicascension:chaotic_scythe" />

<Row><ItemImage id="draconicascension:draconic_scythe" scale="2" /><ItemImage id="draconicascension:chaotic_scythe" scale="2" /></Row>

<ItemGrid><ItemIcon id="draconicevolution:chaotic_core" /><ItemIcon id="draconicevolution:chaotic_energy_core" /><ItemIcon id="draconicevolution:awakened_draconium_ingot" /><ItemIcon id="draconicevolution:awakened_draconium_ingot" /><ItemIcon id="draconicevolution:awakened_draconium_ingot" /><ItemIcon id="draconicevolution:awakened_draconium_ingot" /><ItemIcon id="draconicevolution:awakened_draconium_ingot" /><ItemIcon id="draconicevolution:awakened_draconium_ingot" /></ItemGrid>

Chaotic injectors, 128M OP
