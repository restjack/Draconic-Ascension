# Recipes for pack makers (#459)

Every DA recipe is plain datapack JSON. A datapack file, or KubeJS `event.custom({...})` in
`ServerEvents.recipes(event => { ... })`, can add, replace or remove any of them with no DA plugin. Replace = same id;
remove = `event.remove({ id: '<id>' })`, or a datapack file at the same path with
`"neoforge:conditions": [{ "type": "neoforge:never" }]`. A removed recipe leaves its machine idle, never broken.

## DA's own types

| Type | Kind | JSON fields |
|---|---|---|
| `draconicascension:weave_design_copy` | crafting (special) | none: one written Weave Design Card + 1 to 8 blank cards make that many copies |
| `draconicascension:fluid_fuels` | data map on fluids | `burn_ticks_per_mb` (0 to 1000000; lava is 20) |
| `draconicascension:config` | recipe condition | `key`: a feature switch from `[features]` (see [FEATURES.md](FEATURES.md)) |

```js
// weave_design_copy (its own file: draconicascension:crystal_weave/weave_design_card_copy)
event.custom({ type: 'draconicascension:weave_design_copy' }).id('mypack:design_card_copy')
```

`fluid_fuels` is not a recipe, so `event.custom` does not apply. Use a datapack file (KubeJS: `kubejs/data/...`) at
`data/draconicascension/data_maps/fluid/fluid_fuels.json`:

```json
{ "values": { "minecraft:lava": { "burn_ticks_per_mb": 20 }, "mymod:oil": { "burn_ticks_per_mb": 40 } } }
```

`draconicascension:config` goes in any recipe's conditions, to follow a DA feature switch:

```js
event.custom({
  type: 'minecraft:crafting_shapeless',
  'neoforge:conditions': [{ type: 'draconicascension:config', key: 'chaosLance' }],
  ingredients: ['minecraft:blaze_rod', 'draconicevolution:draconium_core'],
  result: { id: 'draconicascension:drake_chaos_lance', count: 1 }
}).id('mypack:cheap_drake_lance')
```

## Other types DA recipes use

| Type | Used for | Notes |
|---|---|---|
| `minecraft:crafting_shaped` / `crafting_shapeless` / `stonecutting` | most DA items, deco | vanilla fields; KubeJS `event.shaped`, `event.shapeless`, `event.stonecutting` |
| `draconicevolution:fusion_crafting` | tiered DA items; run by DE's core and DA's Fusion Conductor | fields below |
| `agritechevolved:crop` | Chaos Seeds in AgriTech planters | that mod's fields (`seed`, `soils`, `drops`) |

```js
// Fusion: what the Fusion Conductor crafts. Same id as DA's file replaces it.
event.custom({
  type: 'draconicevolution:fusion_crafting',
  catalyst: 'draconicevolution:wyvern_relay_crystal',
  ingredients: [
    { consume: true, ingredient: 'draconicevolution:wyvern_core' },
    { consume: true, ingredient: '#c:storage_blocks/gold' }
  ],
  result: { id: 'draconicascension:fusion_conductor', count: 1 },
  techLevel: 'wyvern',        // draconium, wyvern, draconic, chaotic
  totalEnergy: 32000000
}).id('draconicascension:machines/fusion_conductor')
```

## Machines with no recipes

| Machine | What it reads instead |
|---|---|
| Compact Generator | item fuels: `neoforge:furnace_fuels` data map; fluid fuels: `draconicascension:fluid_fuels` |
| Laser Drill | Smelt module: furnace (`minecraft:smelting`) recipes; block tags `draconicascension:laser_drill_immune`, `laser_shearable`, `laser_restore_ground`, `laser_restore_stop` |
| Rift Vault Compacting card | 3x3 crafting recipes of `#c:ingots` / `#c:gems` whose block crafts back into 9 |
| Rift Charger | item tags `draconicascension:rift_battery`, `rift_not_battery` |
| Repair Station, Enchanter, Soul Spawner, Mob Grinder, Solar Crystal | server config numbers; mob drops are loot tables |
| Fusion Injector Upgrade Kits | the kit items are fusion recipes; the tier step is fixed |

Native KubeJS or CraftTweaker helpers: none yet. `event.custom` covers every type above.
