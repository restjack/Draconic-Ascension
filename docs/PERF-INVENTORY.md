# Performance inventory (#382)

Every Draconic Ascension block and item, from the game's registries: what it draws, how it ticks, and which
kind of the per-kind check measures it (`tools/run_client_bench.py --perf`, docs/BENCH.md). Made by the GameTest
`perf_inventory_current` (`src/gametest/.../perf/PerfInventoryGameTests.java`); do not edit by hand. When it
fails because this file is out of date, copy `build/perf-inventory/PERF-INVENTORY.md` over it. It also fails
when a block or item that draws or ticks is in no kind (`bench/PerfPlan.kinds()`) and not skipped with a reason
(`PerfPlan.SKIPPED`): such a row would say MISSING.

- Draws: `BER` a block entity renderer (drawn every frame), `particles` its own particles, `item renderer` a
  special item model, `beam` a client effect in the world (`PerfPlan.EFFECTS`: the one hand-kept list, since
  the registries can't show it). Plain block models (baked into the chunk mesh) are not listed.
- Ticks: `block entity` a block entity ticker, `scheduled` its own scheduled block tick, `random` random ticks,
  `in inventory` an item's tick while a player carries it.
- Bench: `yes` and the kinds that place it, `skipped` and why, or `no` when it neither draws nor ticks.

## Summary

| | Count | Draw or tick | In a bench kind |
|---|---|---|---|
| Blocks | 279 | 140 | 157 |
| Items (not block items) | 115 | 23 | 5 |

The 277 block items share their block's row.

## Blocks

| Block | Draws | Ticks | Bench |
|---|---|---|---|
| `chaos_crux` | - | block entity | yes: chaos_machines |
| `chaos_feeder` | - | block entity | yes: chaos_machines |
| `chaos_summoning_crystal` | - | - | no (nothing to measure) |
| `chaotic_celestial_manipulator` | BER | block entity | yes: celestial_manipulators |
| `chaotic_chrono_crystal` | BER | block entity | yes: chrono_crystals |
| `chaotic_clear_crystal_glass` | - | - | yes: joined_glass |
| `chaotic_compact_energy_core` | BER | block entity | yes: compact_cores, compact_cores_gpushell |
| `chaotic_compact_generator` | - | block entity | yes: compact_generators |
| `chaotic_crystal_door` | - | - | no (nothing to measure) |
| `chaotic_crystal_fence` | - | - | no (nothing to measure) |
| `chaotic_crystal_fence_gate` | - | - | no (nothing to measure) |
| `chaotic_crystal_glass` | - | - | yes: joined_glass |
| `chaotic_crystal_lantern` | - | - | no (nothing to measure) |
| `chaotic_crystal_light` | - | - | no (nothing to measure) |
| `chaotic_crystal_trapdoor` | - | - | no (nothing to measure) |
| `chaotic_crystal_wall` | - | - | no (nothing to measure) |
| `chaotic_decorative_pipe` | - | - | yes: pipes |
| `chaotic_disenchanter` | - | block entity | yes: disenchanters |
| `chaotic_dislocator_pedestal` | BER | block entity | yes: portal_pedestals |
| `chaotic_dragon_bust` | - | scheduled | yes: statues, statues_powered |
| `chaotic_dragon_head` | - | scheduled | yes: statues, statues_powered |
| `chaotic_elevator_crystal` | - | - | yes: elevators |
| `chaotic_enchanter` | - | block entity | yes: enchanters |
| `chaotic_energy_trim` | - | - | no (nothing to measure) |
| `chaotic_field_crystal` | BER | block entity | yes: field_crystals |
| `chaotic_inverted_crystal_light` | - | - | no (nothing to measure) |
| `chaotic_inverted_rift_lamp` | - | scheduled | skipped: a lamp: its only tick is the vanilla lamp's short delay when its signal goes off; nothing runs while it stands |
| `chaotic_launch_pad` | - | - | yes: launch_pads |
| `chaotic_mob_grinder` | BER | block entity | yes: mob_grinders |
| `chaotic_quarry_controller` | - | block entity | yes: quarries, quarries_working, quarries_working_light, quarries_working_off, quarries_working_nobreak |
| `chaotic_repair_station` | - | block entity | yes: repair_stations |
| `chaotic_rift_charger` | BER | block entity | yes: rift_chargers |
| `chaotic_rift_crystal` | BER | block entity | yes: rift_crystals |
| `chaotic_rift_lamp` | - | scheduled | skipped: a lamp: its only tick is the vanilla lamp's short delay when its signal goes off; nothing runs while it stands |
| `chaotic_rift_magnet` | BER | block entity | yes: rift_magnets |
| `chaotic_rift_nexus` | - | block entity | yes: rift_devices |
| `chaotic_rift_rune_stone` | - | - | no (nothing to measure) |
| `chaotic_rift_tank` | BER | block entity | yes: rift_tanks |
| `chaotic_rift_vault` | BER, particles | block entity | yes: rift_vaults |
| `chaotic_sensor` | - | block entity | yes: sensors |
| `chaotic_solar_crystal` | BER | block entity | yes: solar_crystals |
| `chaotic_soul_spawner` | - | block entity | yes: soul_spawners |
| `chaotic_stone_base` | - | - | no (nothing to measure) |
| `chaotic_stone_brick_slab` | - | - | no (nothing to measure) |
| `chaotic_stone_brick_stairs` | - | - | no (nothing to measure) |
| `chaotic_stone_brick_wall` | - | - | no (nothing to measure) |
| `chaotic_stone_bricks` | - | - | no (nothing to measure) |
| `chaotic_stone_capital` | - | - | no (nothing to measure) |
| `chaotic_stone_glyph_tile` | - | scheduled | yes: glyph_squares |
| `chaotic_stone_pillar` | - | - | no (nothing to measure) |
| `chaotic_stone_tile_slab` | - | - | no (nothing to measure) |
| `chaotic_stone_tile_stairs` | - | - | no (nothing to measure) |
| `chaotic_stone_tile_wall` | - | - | no (nothing to measure) |
| `chaotic_stone_tiles` | - | - | no (nothing to measure) |
| `chaotic_tinted_crystal_glass` | - | - | yes: joined_glass |
| `chaotic_trophy_pedestal` | BER | - | yes: statues_on_pedestals |
| `chaotic_ward_crystal` | BER | block entity | yes: ward_crystals |
| `chaotic_weave_io` | BER | block entity | yes: weave |
| `chaotic_weave_relay` | BER | block entity | yes: weave |
| `chaotic_weave_tap` | BER | block entity | yes: weave |
| `chiseled_chaotic_stone` | - | - | no (nothing to measure) |
| `chiseled_chaotic_stone_wall` | - | - | no (nothing to measure) |
| `chiseled_draconic_stone` | - | - | no (nothing to measure) |
| `chiseled_draconic_stone_wall` | - | - | no (nothing to measure) |
| `chiseled_drake_stone` | - | - | no (nothing to measure) |
| `chiseled_drake_stone_wall` | - | - | no (nothing to measure) |
| `chiseled_wyvern_stone` | - | - | no (nothing to measure) |
| `chiseled_wyvern_stone_wall` | - | - | no (nothing to measure) |
| `companion_charger` | - | block entity | skipped: one entity box search a second, and while it holds a seed a little energy a tick; nothing more to measure per block |
| `core_monitor` | BER | block entity | yes: core_monitors |
| `creative_celestial_manipulator` | BER | block entity | yes: celestial_manipulators |
| `creative_chrono_crystal` | BER | block entity | yes: chrono_crystals |
| `creative_compact_energy_core` | BER | block entity | yes: compact_cores, compact_cores_gpushell |
| `creative_compact_generator` | - | block entity | yes: compact_generators |
| `creative_dislocator_pedestal` | BER | block entity | yes: portal_pedestals |
| `creative_elevator_crystal` | - | - | yes: elevators |
| `creative_field_crystal` | BER | block entity | yes: field_crystals |
| `creative_launch_pad` | - | - | yes: launch_pads |
| `creative_mob_grinder` | BER | block entity | yes: mob_grinders |
| `creative_quarry_controller` | - | block entity | yes: quarries |
| `creative_rift_charger` | BER | block entity | yes: rift_chargers |
| `creative_rift_crystal` | BER | block entity | yes: rift_crystals |
| `creative_rift_vault` | BER, particles | block entity | yes: rift_vaults |
| `creative_solar_crystal` | BER | block entity | yes: solar_crystals |
| `creative_soul_spawner` | - | block entity | yes: soul_spawners |
| `creative_ward_crystal` | BER | block entity | yes: ward_crystals |
| `creative_weave_io` | BER | block entity | yes: weave |
| `creative_weave_relay` | BER | block entity | yes: weave |
| `crystal_catalyst` | BER | block entity | yes: chaos_machines |
| `decorative_crystal` | BER | - | skipped: measured by the crystal steps of the FPS bench (deco_200_still, deco_200_animated; #365) |
| `dislocator_pedestal_portal` | BER | block entity | skipped: a portal cell: only a Portal Pedestal with a linked point opens one (no clean way to hold 200 open) |
| `draconic_celestial_manipulator` | BER | block entity | yes: celestial_manipulators |
| `draconic_chrono_crystal` | BER | block entity | yes: chrono_crystals |
| `draconic_clear_crystal_glass` | - | - | yes: joined_glass |
| `draconic_compact_energy_core` | BER | block entity | yes: compact_cores, compact_cores_gpushell |
| `draconic_compact_generator` | - | block entity | yes: compact_generators |
| `draconic_crystal_door` | - | - | no (nothing to measure) |
| `draconic_crystal_fence` | - | - | no (nothing to measure) |
| `draconic_crystal_fence_gate` | - | - | no (nothing to measure) |
| `draconic_crystal_glass` | - | - | yes: joined_glass |
| `draconic_crystal_lantern` | - | - | no (nothing to measure) |
| `draconic_crystal_light` | - | - | no (nothing to measure) |
| `draconic_crystal_trapdoor` | - | - | no (nothing to measure) |
| `draconic_crystal_wall` | - | - | no (nothing to measure) |
| `draconic_decorative_pipe` | - | - | yes: pipes |
| `draconic_disenchanter` | - | block entity | yes: disenchanters |
| `draconic_dislocator_pedestal` | BER | block entity | yes: portal_pedestals |
| `draconic_dragon_bust` | - | scheduled | yes: statues, statues_powered |
| `draconic_dragon_head` | - | scheduled | yes: statues, statues_powered |
| `draconic_elevator_crystal` | - | - | yes: elevators |
| `draconic_enchanter` | - | block entity | yes: enchanters |
| `draconic_energy_trim` | - | - | no (nothing to measure) |
| `draconic_field_crystal` | BER | block entity | yes: field_crystals |
| `draconic_inverted_crystal_light` | - | - | no (nothing to measure) |
| `draconic_inverted_rift_lamp` | - | scheduled | skipped: a lamp: its only tick is the vanilla lamp's short delay when its signal goes off; nothing runs while it stands |
| `draconic_launch_pad` | - | - | yes: launch_pads |
| `draconic_mob_grinder` | BER | block entity | yes: mob_grinders |
| `draconic_quarry_controller` | - | block entity | yes: quarries |
| `draconic_repair_station` | - | block entity | yes: repair_stations |
| `draconic_rift_charger` | BER | block entity | yes: rift_chargers |
| `draconic_rift_crystal` | BER | block entity | yes: rift_crystals |
| `draconic_rift_lamp` | - | scheduled | skipped: a lamp: its only tick is the vanilla lamp's short delay when its signal goes off; nothing runs while it stands |
| `draconic_rift_magnet` | BER | block entity | yes: rift_magnets |
| `draconic_rift_rune_stone` | - | - | no (nothing to measure) |
| `draconic_rift_tank` | BER | block entity | yes: rift_tanks |
| `draconic_rift_vault` | BER, particles | block entity | yes: rift_vaults |
| `draconic_sensor` | - | block entity | yes: sensors |
| `draconic_solar_crystal` | BER | block entity | yes: solar_crystals |
| `draconic_soul_spawner` | - | block entity | yes: soul_spawners |
| `draconic_stone_base` | - | - | no (nothing to measure) |
| `draconic_stone_brick_slab` | - | - | no (nothing to measure) |
| `draconic_stone_brick_stairs` | - | - | no (nothing to measure) |
| `draconic_stone_brick_wall` | - | - | no (nothing to measure) |
| `draconic_stone_bricks` | - | - | no (nothing to measure) |
| `draconic_stone_capital` | - | - | no (nothing to measure) |
| `draconic_stone_glyph_tile` | - | scheduled | yes: glyph_squares |
| `draconic_stone_pillar` | - | - | no (nothing to measure) |
| `draconic_stone_tile_slab` | - | - | no (nothing to measure) |
| `draconic_stone_tile_stairs` | - | - | no (nothing to measure) |
| `draconic_stone_tile_wall` | - | - | no (nothing to measure) |
| `draconic_stone_tiles` | - | - | no (nothing to measure) |
| `draconic_tinted_crystal_glass` | - | - | yes: joined_glass |
| `draconic_trophy_pedestal` | BER | - | yes: statues_on_pedestals |
| `draconic_ward_crystal` | BER | block entity | yes: ward_crystals |
| `draconic_weave_io` | BER | block entity | yes: weave |
| `draconic_weave_relay` | BER | block entity | yes: weave |
| `draconic_weave_tap` | BER | block entity | yes: weave |
| `drake_chrono_crystal` | BER | block entity | yes: chrono_crystals |
| `drake_clear_crystal_glass` | - | - | yes: joined_glass |
| `drake_compact_energy_core` | BER | block entity | yes: compact_cores, compact_cores_gpushell |
| `drake_compact_generator` | - | block entity | yes: compact_generators |
| `drake_crystal_door` | - | - | no (nothing to measure) |
| `drake_crystal_fence` | - | - | no (nothing to measure) |
| `drake_crystal_fence_gate` | - | - | no (nothing to measure) |
| `drake_crystal_glass` | - | - | yes: joined_glass |
| `drake_crystal_lantern` | - | - | no (nothing to measure) |
| `drake_crystal_light` | - | - | no (nothing to measure) |
| `drake_crystal_trapdoor` | - | - | no (nothing to measure) |
| `drake_crystal_wall` | - | - | no (nothing to measure) |
| `drake_decorative_pipe` | - | - | yes: pipes |
| `drake_disenchanter` | - | block entity | yes: disenchanters |
| `drake_dislocator_pedestal` | BER | block entity | yes: portal_pedestals |
| `drake_dragon_bust` | - | scheduled | yes: statues, statues_powered |
| `drake_dragon_head` | - | scheduled | yes: statues, statues_powered |
| `drake_elevator_crystal` | - | - | yes: elevators |
| `drake_enchanter` | - | block entity | yes: enchanters |
| `drake_energy_trim` | - | - | no (nothing to measure) |
| `drake_field_crystal` | BER | block entity | yes: field_crystals |
| `drake_inverted_crystal_light` | - | - | no (nothing to measure) |
| `drake_inverted_rift_lamp` | - | scheduled | skipped: a lamp: its only tick is the vanilla lamp's short delay when its signal goes off; nothing runs while it stands |
| `drake_launch_pad` | - | - | yes: launch_pads |
| `drake_quarry_controller` | - | block entity | yes: quarries |
| `drake_repair_station` | - | block entity | yes: repair_stations |
| `drake_rift_charger` | BER | block entity | yes: rift_chargers |
| `drake_rift_crystal` | BER | block entity | yes: rift_crystals |
| `drake_rift_lamp` | - | scheduled | skipped: a lamp: its only tick is the vanilla lamp's short delay when its signal goes off; nothing runs while it stands |
| `drake_rift_magnet` | BER | block entity | yes: rift_magnets |
| `drake_rift_rune_stone` | - | - | no (nothing to measure) |
| `drake_rift_tank` | BER | block entity | yes: rift_tanks |
| `drake_rift_vault` | BER, particles | block entity | yes: rift_vaults |
| `drake_sensor` | - | block entity | yes: sensors |
| `drake_solar_crystal` | BER | block entity | yes: solar_crystals |
| `drake_stone_base` | - | - | no (nothing to measure) |
| `drake_stone_brick_slab` | - | - | no (nothing to measure) |
| `drake_stone_brick_stairs` | - | - | no (nothing to measure) |
| `drake_stone_brick_wall` | - | - | no (nothing to measure) |
| `drake_stone_bricks` | - | - | no (nothing to measure) |
| `drake_stone_capital` | - | - | no (nothing to measure) |
| `drake_stone_glyph_tile` | - | scheduled | yes: glyph_squares |
| `drake_stone_pillar` | - | - | no (nothing to measure) |
| `drake_stone_tile_slab` | - | - | no (nothing to measure) |
| `drake_stone_tile_stairs` | - | - | no (nothing to measure) |
| `drake_stone_tile_wall` | - | - | no (nothing to measure) |
| `drake_stone_tiles` | - | - | no (nothing to measure) |
| `drake_tinted_crystal_glass` | - | - | yes: joined_glass |
| `drake_trophy_pedestal` | BER | - | yes: statues_on_pedestals |
| `drake_ward_crystal` | BER | block entity | yes: ward_crystals |
| `drake_weave_io` | BER | block entity | yes: weave |
| `drake_weave_relay` | BER | block entity | yes: weave |
| `drake_weave_tap` | BER | block entity | yes: weave |
| `fusion_conductor` | BER | block entity | yes: fusion_conductors |
| `polished_chaotic_stone` | - | - | no (nothing to measure) |
| `polished_chaotic_stone_slab` | - | - | no (nothing to measure) |
| `polished_chaotic_stone_stairs` | - | - | no (nothing to measure) |
| `polished_chaotic_stone_wall` | - | - | no (nothing to measure) |
| `polished_draconic_stone` | - | - | no (nothing to measure) |
| `polished_draconic_stone_slab` | - | - | no (nothing to measure) |
| `polished_draconic_stone_stairs` | - | - | no (nothing to measure) |
| `polished_draconic_stone_wall` | - | - | no (nothing to measure) |
| `polished_drake_stone` | - | - | no (nothing to measure) |
| `polished_drake_stone_slab` | - | - | no (nothing to measure) |
| `polished_drake_stone_stairs` | - | - | no (nothing to measure) |
| `polished_drake_stone_wall` | - | - | no (nothing to measure) |
| `polished_wyvern_stone` | - | - | no (nothing to measure) |
| `polished_wyvern_stone_slab` | - | - | no (nothing to measure) |
| `polished_wyvern_stone_stairs` | - | - | no (nothing to measure) |
| `polished_wyvern_stone_wall` | - | - | no (nothing to measure) |
| `quarry_casing` | - | - | yes: quarries, quarries_working, quarries_working_light, quarries_working_off, quarries_working_nobreak |
| `quarry_crystal` | - | - | yes: quarries, quarries_working, quarries_working_light, quarries_working_off, quarries_working_nobreak |
| `rainbow_crystal_light` | - | - | no (nothing to measure) |
| `rainbow_inverted_crystal_light` | - | - | no (nothing to measure) |
| `rift_meter` | - | block entity | yes: rift_devices |
| `rift_terminal` | - | block entity | yes: rift_devices |
| `wyvern_celestial_manipulator` | BER | block entity | yes: celestial_manipulators |
| `wyvern_chrono_crystal` | BER | block entity | yes: chrono_crystals |
| `wyvern_clear_crystal_glass` | - | - | yes: joined_glass |
| `wyvern_compact_energy_core` | BER | block entity | yes: compact_cores, compact_cores_gpushell |
| `wyvern_compact_generator` | - | block entity | yes: compact_generators |
| `wyvern_crystal_door` | - | - | no (nothing to measure) |
| `wyvern_crystal_fence` | - | - | no (nothing to measure) |
| `wyvern_crystal_fence_gate` | - | - | no (nothing to measure) |
| `wyvern_crystal_glass` | - | - | yes: joined_glass |
| `wyvern_crystal_lantern` | - | - | no (nothing to measure) |
| `wyvern_crystal_light` | - | - | no (nothing to measure) |
| `wyvern_crystal_trapdoor` | - | - | no (nothing to measure) |
| `wyvern_crystal_wall` | - | - | no (nothing to measure) |
| `wyvern_decorative_pipe` | - | - | yes: pipes |
| `wyvern_disenchanter` | - | block entity | yes: disenchanters |
| `wyvern_dislocator_pedestal` | BER | block entity | yes: portal_pedestals |
| `wyvern_dragon_bust` | - | scheduled | yes: statues, statues_powered |
| `wyvern_dragon_head` | - | scheduled | yes: statues, statues_powered |
| `wyvern_elevator_crystal` | - | - | yes: elevators |
| `wyvern_enchanter` | - | block entity | yes: enchanters |
| `wyvern_energy_trim` | - | - | no (nothing to measure) |
| `wyvern_field_crystal` | BER | block entity | yes: field_crystals |
| `wyvern_inverted_crystal_light` | - | - | no (nothing to measure) |
| `wyvern_inverted_rift_lamp` | - | scheduled | skipped: a lamp: its only tick is the vanilla lamp's short delay when its signal goes off; nothing runs while it stands |
| `wyvern_launch_pad` | - | - | yes: launch_pads |
| `wyvern_mob_grinder` | BER | block entity | yes: mob_grinders |
| `wyvern_quarry_controller` | - | block entity | yes: quarries |
| `wyvern_repair_station` | - | block entity | yes: repair_stations |
| `wyvern_rift_charger` | BER | block entity | yes: rift_chargers |
| `wyvern_rift_crystal` | BER | block entity | yes: rift_crystals |
| `wyvern_rift_lamp` | - | scheduled | skipped: a lamp: its only tick is the vanilla lamp's short delay when its signal goes off; nothing runs while it stands |
| `wyvern_rift_magnet` | BER | block entity | yes: rift_magnets |
| `wyvern_rift_rune_stone` | - | - | no (nothing to measure) |
| `wyvern_rift_tank` | BER | block entity | yes: rift_tanks |
| `wyvern_rift_vault` | BER, particles | block entity | yes: rift_vaults |
| `wyvern_sensor` | - | block entity | yes: sensors |
| `wyvern_solar_crystal` | BER | block entity | yes: solar_crystals |
| `wyvern_soul_spawner` | - | block entity | yes: soul_spawners |
| `wyvern_stone_base` | - | - | no (nothing to measure) |
| `wyvern_stone_brick_slab` | - | - | no (nothing to measure) |
| `wyvern_stone_brick_stairs` | - | - | no (nothing to measure) |
| `wyvern_stone_brick_wall` | - | - | no (nothing to measure) |
| `wyvern_stone_bricks` | - | - | no (nothing to measure) |
| `wyvern_stone_capital` | - | - | no (nothing to measure) |
| `wyvern_stone_glyph_tile` | - | scheduled | yes: glyph_squares |
| `wyvern_stone_pillar` | - | - | no (nothing to measure) |
| `wyvern_stone_tile_slab` | - | - | no (nothing to measure) |
| `wyvern_stone_tile_stairs` | - | - | no (nothing to measure) |
| `wyvern_stone_tile_wall` | - | - | no (nothing to measure) |
| `wyvern_stone_tiles` | - | - | no (nothing to measure) |
| `wyvern_tinted_crystal_glass` | - | - | yes: joined_glass |
| `wyvern_trophy_pedestal` | BER | - | yes: statues_on_pedestals |
| `wyvern_ward_crystal` | BER | block entity | yes: ward_crystals |
| `wyvern_weave_io` | BER | block entity | yes: weave |
| `wyvern_weave_relay` | BER | block entity | yes: weave |
| `wyvern_weave_tap` | BER | block entity | yes: weave |

## Items

| Item | Draws | Ticks | Bench |
|---|---|---|---|
| `bucket_card` | - | - | no (nothing to measure) |
| `chaotic_chaos_lance` | beam (Rift beam effect) | - | yes: lance_beams |
| `chaotic_dislocator_tablet` | - | in inventory | skipped: ticks only while a player carries it (one player in a bench); no world cost per placed block |
| `chaotic_injector_kit` | - | - | no (nothing to measure) |
| `chaotic_laser_drill` | beam (Rift beam effect), item renderer | in inventory | skipped: its beam follows the player holding it: one beam in a bench with one player; lance_beams draws the same Rift beam effect 200 times |
| `chaotic_rift_tablet` | - | in inventory | skipped: ticks only while a player carries it (one player in a bench); no world cost per placed block |
| `chaotic_rift_vault_kit` | - | - | no (nothing to measure) |
| `chaotic_scythe` | - | - | no (nothing to measure) |
| `chaotic_shield_gauntlet` | - | in inventory | skipped: ticks only while a player carries it, and then only drops a stale shield look (#501); no world cost |
| `chaotic_soul_spawner_kit` | - | - | no (nothing to measure) |
| `chaotic_stack_card` | - | - | no (nothing to measure) |
| `chaotic_weave_kit` | - | - | no (nothing to measure) |
| `chrono_burst_module` | - | - | no (nothing to measure) |
| `compacting_card` | - | - | no (nothing to measure) |
| `companion_core` | - | - | no (nothing to measure) |
| `companion_seed` | - | - | no (nothing to measure) |
| `companion_whistle` | - | - | no (nothing to measure) |
| `creative_chaos_lance` | beam (Rift beam effect) | - | yes: lance_beams |
| `creative_laser_drill` | beam (Rift beam effect), item renderer | in inventory | skipped: its beam follows the player holding it: one beam in a bench with one player; lance_beams draws the same Rift beam effect 200 times |
| `creative_rift_void_crystal` | item renderer | - | skipped: the Creative Rift Crystal's Void form as an item; placed it is a creative_rift_crystal (rift_crystals), and its item renderer only draws in a hand or an inventory |
| `crystal_companion` | - | - | no (nothing to measure) |
| `draconic_chaos_lance` | beam (Rift beam effect) | - | yes: lance_beams |
| `draconic_dislocator_tablet` | - | in inventory | skipped: ticks only while a player carries it (one player in a bench); no world cost per placed block |
| `draconic_injector_kit` | - | - | no (nothing to measure) |
| `draconic_laser_drill` | beam (Rift beam effect), item renderer | in inventory | skipped: its beam follows the player holding it: one beam in a bench with one player; lance_beams draws the same Rift beam effect 200 times |
| `draconic_rift_tablet` | - | in inventory | skipped: ticks only while a player carries it (one player in a bench); no world cost per placed block |
| `draconic_rift_vault_kit` | - | - | no (nothing to measure) |
| `draconic_scythe` | - | - | no (nothing to measure) |
| `draconic_shield_gauntlet` | - | in inventory | skipped: ticks only while a player carries it, and then only drops a stale shield look (#501); no world cost |
| `draconic_soul_spawner_kit` | - | - | no (nothing to measure) |
| `draconic_stack_card` | - | - | no (nothing to measure) |
| `draconic_weave_kit` | - | - | no (nothing to measure) |
| `drake_bow` | - | - | no (nothing to measure) |
| `drake_chaos_lance` | beam (Rift beam effect) | - | yes: lance_beams |
| `drake_chestpiece` | - | - | no (nothing to measure) |
| `drake_dislocator_tablet` | - | in inventory | skipped: ticks only while a player carries it (one player in a bench); no world cost per placed block |
| `drake_laser_drill` | beam (Rift beam effect), item renderer | in inventory | skipped: its beam follows the player holding it: one beam in a bench with one player; lance_beams draws the same Rift beam effect 200 times |
| `drake_pickaxe` | - | - | no (nothing to measure) |
| `drake_rift_tablet` | - | in inventory | skipped: ticks only while a player carries it (one player in a bench); no world cost per placed block |
| `drake_scythe` | - | - | no (nothing to measure) |
| `drake_shield_gauntlet` | - | in inventory | skipped: ticks only while a player carries it, and then only drops a stale shield look (#501); no world cost |
| `drake_stack_card` | - | - | no (nothing to measure) |
| `drake_sword` | - | - | no (nothing to measure) |
| `fluid_filter_card` | - | - | no (nothing to measure) |
| `item_chaotic_laser_efficiency` | - | - | no (nothing to measure) |
| `item_chaotic_laser_fortune` | - | - | no (nothing to measure) |
| `item_chaotic_laser_range` | - | - | no (nothing to measure) |
| `item_chaotic_looting` | - | - | no (nothing to measure) |
| `item_draconic_laser_efficiency` | - | - | no (nothing to measure) |
| `item_draconic_laser_fortune` | - | - | no (nothing to measure) |
| `item_draconic_laser_range` | - | - | no (nothing to measure) |
| `item_draconic_laser_smelt` | - | - | no (nothing to measure) |
| `item_draconic_looting` | - | - | no (nothing to measure) |
| `item_drake_laser_efficiency` | - | - | no (nothing to measure) |
| `item_drake_laser_fill` | - | - | no (nothing to measure) |
| `item_drake_laser_filter` | - | - | no (nothing to measure) |
| `item_drake_laser_freeze` | - | - | no (nothing to measure) |
| `item_drake_laser_light` | - | - | no (nothing to measure) |
| `item_drake_laser_liquid_void` | - | - | no (nothing to measure) |
| `item_drake_laser_magnet` | - | - | no (nothing to measure) |
| `item_drake_laser_muffler` | - | - | no (nothing to measure) |
| `item_drake_laser_ping` | - | - | no (nothing to measure) |
| `item_drake_laser_range` | - | - | no (nothing to measure) |
| `item_drake_laser_rift_link` | - | - | no (nothing to measure) |
| `item_drake_laser_shears` | - | - | no (nothing to measure) |
| `item_drake_laser_silk` | - | - | no (nothing to measure) |
| `item_drake_laser_tank_link` | - | - | no (nothing to measure) |
| `item_drake_laser_xp` | - | - | no (nothing to measure) |
| `item_drake_looting` | - | - | no (nothing to measure) |
| `item_wyvern_laser_efficiency` | - | - | no (nothing to measure) |
| `item_wyvern_laser_fortune` | - | - | no (nothing to measure) |
| `item_wyvern_laser_range` | - | - | no (nothing to measure) |
| `item_wyvern_laser_restore` | - | - | no (nothing to measure) |
| `item_wyvern_looting` | - | - | no (nothing to measure) |
| `item_wyvern_soulbound` | - | - | no (nothing to measure) |
| `push_pull_card` | - | - | no (nothing to measure) |
| `quarry_module_auto_smelt` | - | - | no (nothing to measure) |
| `quarry_module_clean_cut` | - | - | no (nothing to measure) |
| `quarry_module_efficiency` | - | - | no (nothing to measure) |
| `quarry_module_extra_head` | - | - | no (nothing to measure) |
| `quarry_module_lava_power` | - | - | no (nothing to measure) |
| `quarry_module_mob_guard` | - | - | no (nothing to measure) |
| `quarry_module_ore_scanner` | - | - | no (nothing to measure) |
| `quarry_module_overclock` | - | - | no (nothing to measure) |
| `quarry_module_rift_output` | - | - | no (nothing to measure) |
| `quarry_module_safe_edges` | - | - | no (nothing to measure) |
| `quarry_module_speed` | - | - | no (nothing to measure) |
| `quarry_module_xp_collector` | - | - | no (nothing to measure) |
| `quarry_remote` | - | - | no (nothing to measure) |
| `remote_range_card` | - | - | no (nothing to measure) |
| `rift_colour_key` | - | - | no (nothing to measure) |
| `rift_dimensional_upgrade` | - | - | no (nothing to measure) |
| `rift_link_card` | - | - | no (nothing to measure) |
| `spawner_count_card` | - | - | no (nothing to measure) |
| `spawner_light_card` | - | - | no (nothing to measure) |
| `spawner_no_player_card` | - | - | no (nothing to measure) |
| `spawner_range_card` | - | - | no (nothing to measure) |
| `spawner_speed_card` | - | - | no (nothing to measure) |
| `void_card` | - | - | no (nothing to measure) |
| `weave_design_card` | - | - | no (nothing to measure) |
| `weave_fluid_card` | - | - | no (nothing to measure) |
| `weave_item_card` | - | - | no (nothing to measure) |
| `weave_logic_card` | - | - | no (nothing to measure) |
| `weave_redstone_card` | - | - | no (nothing to measure) |
| `wyvern_chaos_lance` | beam (Rift beam effect) | - | yes: lance_beams |
| `wyvern_dislocator_tablet` | - | in inventory | skipped: ticks only while a player carries it (one player in a bench); no world cost per placed block |
| `wyvern_injector_kit` | - | - | no (nothing to measure) |
| `wyvern_laser_drill` | beam (Rift beam effect), item renderer | in inventory | skipped: its beam follows the player holding it: one beam in a bench with one player; lance_beams draws the same Rift beam effect 200 times |
| `wyvern_rift_tablet` | - | in inventory | skipped: ticks only while a player carries it (one player in a bench); no world cost per placed block |
| `wyvern_rift_vault_kit` | - | - | no (nothing to measure) |
| `wyvern_scythe` | - | - | no (nothing to measure) |
| `wyvern_shield_gauntlet` | - | in inventory | skipped: ticks only while a player carries it, and then only drops a stale shield look (#501); no world cost |
| `wyvern_soul_spawner_kit` | - | - | no (nothing to measure) |
| `wyvern_stack_card` | - | - | no (nothing to measure) |
| `wyvern_weave_kit` | - | - | no (nothing to measure) |

