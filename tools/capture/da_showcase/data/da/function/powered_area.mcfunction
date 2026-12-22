# #366 powered showcase, machine part: run by da:powered_showcase, 110 blocks east of where you stand (so it sits
# beside da:all_showcase). Coordinates here are from its own north-west corner.
# Power: a Draconic Evolution Creative OP Capacitor (west of the first row) with a Chaotic I/O Crystal on top pulls
# power into a chain of Draconic Relay Crystals, one per row at x -3. Each relay is linked (DE's own saved
# linked_crystals offsets: this crystal minus the other, so the links work from a datapack) to the crystal-linked
# machines of its row; DA crystals
# (Rift, Field, Ward, Solar, Network Monitor) list the relay back, as the Crystal Binder does. The Charger, Magnet,
# Pedestal and Mob Grinder keep their links as world positions: the relay feeds them from here, and
# /da devshowcase bind (run by da:powered_bind; docs in tools/capture/README.md) adds their side of the link and the rest:
# the Rift channel, Weave links, souls, Vault channels.
# Machines without crystal links take power from a Field Crystal in their group (one per tier, south of row 28).
fill ~-6 ~-1 ~-2 ~52 ~-1 ~36 minecraft:smooth_stone
fill ~-6 ~-1 ~37 ~52 ~-1 ~75 minecraft:smooth_stone
fill ~-6 ~-1 ~76 ~52 ~-1 ~112 minecraft:smooth_stone
fill ~-6 ~ ~-2 ~52 ~9 ~36 minecraft:air
fill ~-6 ~ ~37 ~52 ~9 ~75 minecraft:air
fill ~-6 ~ ~76 ~52 ~9 ~112 minecraft:air
setblock ~-3 ~0 ~0 draconicevolution:creative_op_capacitor
setblock ~-3 ~1 ~0 draconicevolution:chaotic_io_crystal{tech_level:3b,linked_crystals:[[I;0,1,-4]]}
setblock ~-3 ~0 ~4 draconicevolution:draconic_relay_crystal{tech_level:2b,linked_crystals:[[I;0,-1,4],[I;0,0,-4],[I;-3,0,0],[I;-6,0,0]]}
setblock ~-3 ~0 ~8 draconicevolution:draconic_relay_crystal{tech_level:2b,linked_crystals:[[I;0,0,4],[I;0,0,-4],[I;-3,0,0],[I;-6,0,0],[I;-9,0,0],[I;-12,0,0],[I;-15,0,0]]}
setblock ~-3 ~0 ~12 draconicevolution:draconic_relay_crystal{tech_level:2b,linked_crystals:[[I;0,0,4],[I;0,0,-4],[I;-3,0,0],[I;-6,0,0],[I;-9,0,0],[I;-12,0,0]]}
setblock ~-3 ~0 ~16 draconicevolution:draconic_relay_crystal{tech_level:2b,linked_crystals:[[I;0,0,4],[I;0,0,-4],[I;-3,0,0],[I;-6,0,0],[I;-9,0,0],[I;-12,0,0],[I;-15,0,0]]}
setblock ~-3 ~0 ~20 draconicevolution:draconic_relay_crystal{tech_level:2b,linked_crystals:[[I;0,0,4],[I;0,0,-4],[I;-3,0,0],[I;-6,0,0],[I;-9,0,0],[I;-12,0,0],[I;-15,0,0]]}
setblock ~-3 ~0 ~24 draconicevolution:draconic_relay_crystal{tech_level:2b,linked_crystals:[[I;0,0,4],[I;0,0,-4],[I;-3,0,0],[I;-6,0,0],[I;-9,0,0],[I;-12,0,0],[I;-15,0,0]]}
setblock ~-3 ~0 ~28 draconicevolution:draconic_relay_crystal{tech_level:2b,linked_crystals:[[I;0,0,4],[I;0,0,-6],[I;-3,0,0]]}
setblock ~-3 ~0 ~34 draconicevolution:draconic_relay_crystal{tech_level:2b,linked_crystals:[[I;0,0,6],[I;0,0,-6],[I;-9,0,0]]}
setblock ~-3 ~0 ~40 draconicevolution:draconic_relay_crystal{tech_level:2b,linked_crystals:[[I;0,0,6],[I;0,0,-8],[I;-9,0,0]]}
setblock ~-3 ~0 ~48 draconicevolution:draconic_relay_crystal{tech_level:2b,linked_crystals:[[I;0,0,8],[I;0,0,-9],[I;-9,0,0]]}
setblock ~-3 ~0 ~57 draconicevolution:draconic_relay_crystal{tech_level:2b,linked_crystals:[[I;0,0,9],[I;-9,0,0],[I;-3,0,-2],[I;-7,0,-2],[I;-11,0,-2],[I;-15,0,-2]]}
setblock ~0 ~0 ~4 draconicascension:drake_rift_crystal{tech_level:0b,rc_set:{mode:0},linked_crystals:[[I;3,0,0]]}
setblock ~3 ~0 ~4 draconicascension:wyvern_rift_crystal{tech_level:1b,rc_set:{mode:0},linked_crystals:[[I;6,0,0]]}
setblock ~6 ~0 ~4 draconicascension:draconic_rift_crystal{tech_level:2b,rc_set:{mode:1}}
setblock ~9 ~0 ~4 draconicascension:chaotic_rift_crystal{tech_level:3b,rc_set:{mode:1}}
setblock ~12 ~0 ~4 draconicascension:creative_rift_crystal{tech_level:3b,rc_set:{void:1b,mode:1,vcap:100000L}}
setblock ~15 ~0 ~4 draconicascension:rift_meter
setblock ~0 ~0 ~8 draconicascension:drake_rift_charger
setblock ~3 ~0 ~8 draconicascension:wyvern_rift_charger
setblock ~6 ~0 ~8 draconicascension:draconic_rift_charger
setblock ~9 ~0 ~8 draconicascension:chaotic_rift_charger
setblock ~12 ~0 ~8 draconicascension:creative_rift_charger
setblock ~0 ~0 ~12 draconicascension:drake_rift_magnet
setblock ~3 ~0 ~12 draconicascension:wyvern_rift_magnet
setblock ~6 ~0 ~12 draconicascension:draconic_rift_magnet
setblock ~9 ~0 ~12 draconicascension:chaotic_rift_magnet
setblock ~0 ~0 ~16 draconicascension:drake_dislocator_pedestal[facing=north]
setblock ~3 ~0 ~16 draconicascension:wyvern_dislocator_pedestal[facing=north]
setblock ~6 ~0 ~16 draconicascension:draconic_dislocator_pedestal[facing=north]
setblock ~9 ~0 ~16 draconicascension:chaotic_dislocator_pedestal[facing=north]
setblock ~12 ~0 ~16 draconicascension:creative_dislocator_pedestal[facing=north]
setblock ~0 ~0 ~20 draconicascension:drake_ward_crystal{tech_level:0b,linked_crystals:[[I;3,0,0]]}
setblock ~0 ~0 ~24 draconicascension:drake_solar_crystal{tech_level:0b,linked_crystals:[[I;3,0,0]]}
setblock ~3 ~0 ~20 draconicascension:wyvern_ward_crystal{tech_level:1b,linked_crystals:[[I;6,0,0]]}
setblock ~3 ~0 ~24 draconicascension:wyvern_solar_crystal{tech_level:1b,linked_crystals:[[I;6,0,0]]}
setblock ~6 ~0 ~20 draconicascension:draconic_ward_crystal{tech_level:2b,linked_crystals:[[I;9,0,0]]}
setblock ~6 ~0 ~24 draconicascension:draconic_solar_crystal{tech_level:2b,linked_crystals:[[I;9,0,0]]}
setblock ~9 ~0 ~20 draconicascension:chaotic_ward_crystal{tech_level:3b,linked_crystals:[[I;12,0,0]]}
setblock ~9 ~0 ~24 draconicascension:chaotic_solar_crystal{tech_level:3b,linked_crystals:[[I;12,0,0]]}
setblock ~12 ~0 ~20 draconicascension:creative_ward_crystal{tech_level:3b,linked_crystals:[[I;15,0,0]]}
setblock ~12 ~0 ~24 draconicascension:creative_solar_crystal{tech_level:3b,linked_crystals:[[I;15,0,0]]}
setblock ~0 ~0 ~28 draconicascension:crystal_catalyst{tech_level:1b,linked_crystals:[[I;3,0,0]]}
setblock ~6 ~0 ~34 draconicascension:drake_field_crystal{tech_level:0b,fc_rad:[I;4,1,1],linked_crystals:[[I;9,0,0]]}
setblock ~2 ~0 ~34 draconicascension:chaotic_rift_nexus
setblock ~6 ~1 ~36 minecraft:smooth_stone
setblock ~6 ~1 ~35 draconicascension:rift_terminal[facing=north]
setblock ~10 ~0 ~34 draconicascension:fusion_conductor
setblock ~4 ~0 ~34 draconicascension:chaos_crux
setblock ~8 ~0 ~34 draconicascension:chaos_feeder
setblock ~6 ~0 ~40 draconicascension:wyvern_field_crystal{tech_level:1b,fc_rad:[I;6,1,2],linked_crystals:[[I;9,0,0]]}
setblock ~0 ~0 ~38 draconicascension:wyvern_celestial_manipulator
setblock ~4 ~0 ~38 draconicascension:draconic_celestial_manipulator
setblock ~8 ~0 ~38 draconicascension:chaotic_celestial_manipulator
setblock ~12 ~0 ~38 draconicascension:creative_celestial_manipulator
setblock ~0 ~0 ~42 draconicascension:drake_rift_tank{tank:{c:[I;14,14,11],scope:0}}
setblock ~4 ~0 ~42 draconicascension:wyvern_rift_tank{tank:{c:[I;14,14,11],scope:0}}
setblock ~8 ~0 ~42 draconicascension:draconic_rift_tank{tank:{c:[I;14,14,11],scope:0}}
setblock ~12 ~0 ~42 draconicascension:chaotic_rift_tank{tank:{c:[I;14,14,11],scope:0}}
setblock ~6 ~0 ~48 draconicascension:draconic_field_crystal{tech_level:2b,fc_rad:[I;6,1,2],linked_crystals:[[I;9,0,0]]}
setblock ~0 ~0 ~46 draconicascension:drake_rift_vault[facing=north]{rv:{key:"public/14.14.11"}}
setblock ~0 ~0 ~50 draconicascension:drake_compact_energy_core
setblock ~3 ~0 ~46 draconicascension:wyvern_rift_vault[facing=north]{rv:{key:"public/14.14.11"}}
setblock ~3 ~0 ~50 draconicascension:wyvern_compact_energy_core
setblock ~6 ~0 ~46 draconicascension:draconic_rift_vault[facing=north]{rv:{key:"public/14.14.11"}}
setblock ~6 ~0 ~50 draconicascension:draconic_compact_energy_core
setblock ~9 ~0 ~46 draconicascension:chaotic_rift_vault[facing=north]{rv:{key:"public/14.14.11"}}
setblock ~9 ~0 ~50 draconicascension:chaotic_compact_energy_core
setblock ~12 ~0 ~46 draconicascension:creative_rift_vault[facing=north]{rv:{key:"public/14.14.11"}}
setblock ~12 ~0 ~50 draconicascension:creative_compact_energy_core
setblock ~6 ~0 ~57 draconicascension:chaotic_field_crystal{tech_level:3b,fc_rad:[I;7,1,3],linked_crystals:[[I;9,0,0]]}
# #369: the Soul Spawners start off: redstone mode With signal (Brandon's Core's rs_mode 1) and a local mob cap of 4
# (the tile's "cap"), with an off lever north of each, inside the glass pen. Flip one to start that spawner; its Mob
# Grinder faces it.
setblock ~0 ~0 ~55 draconicascension:wyvern_soul_spawner{bc_managed_data:{rs_mode:{value:1b},cap:4}}
setblock ~0 ~0 ~54 minecraft:lever[face=floor,facing=north,powered=false]
setblock ~0 ~0 ~59 draconicascension:wyvern_mob_grinder[facing=north]
setblock ~4 ~0 ~55 draconicascension:draconic_soul_spawner{bc_managed_data:{rs_mode:{value:1b},cap:4}}
setblock ~4 ~0 ~54 minecraft:lever[face=floor,facing=north,powered=false]
setblock ~4 ~0 ~59 draconicascension:draconic_mob_grinder[facing=north]
setblock ~8 ~0 ~55 draconicascension:chaotic_soul_spawner{bc_managed_data:{rs_mode:{value:1b},cap:4}}
setblock ~8 ~0 ~54 minecraft:lever[face=floor,facing=north,powered=false]
setblock ~8 ~0 ~59 draconicascension:chaotic_mob_grinder[facing=north]
setblock ~12 ~0 ~55 draconicascension:creative_soul_spawner{bc_managed_data:{rs_mode:{value:1b},cap:4}}
setblock ~12 ~0 ~54 minecraft:lever[face=floor,facing=north,powered=false]
setblock ~12 ~0 ~59 draconicascension:creative_mob_grinder[facing=north]
setblock ~6 ~0 ~66 draconicascension:creative_field_crystal{tech_level:3b,fc_rad:[I;6,2,2],fc_off:[I;0,2,0]}
setblock ~0 ~0 ~64 draconicascension:drake_elevator_crystal
setblock ~0 ~4 ~64 draconicascension:drake_elevator_crystal
setblock ~0 ~0 ~68 draconicascension:drake_launch_pad[facing=south]
setblock ~3 ~0 ~64 draconicascension:wyvern_elevator_crystal
setblock ~3 ~4 ~64 draconicascension:wyvern_elevator_crystal
setblock ~3 ~0 ~68 draconicascension:wyvern_launch_pad[facing=south]
setblock ~6 ~0 ~64 draconicascension:draconic_elevator_crystal
setblock ~6 ~4 ~64 draconicascension:draconic_elevator_crystal
setblock ~6 ~0 ~68 draconicascension:draconic_launch_pad[facing=south]
setblock ~9 ~0 ~64 draconicascension:chaotic_elevator_crystal
setblock ~9 ~4 ~64 draconicascension:chaotic_elevator_crystal
setblock ~9 ~0 ~68 draconicascension:chaotic_launch_pad[facing=south]
setblock ~12 ~0 ~64 draconicascension:creative_elevator_crystal
setblock ~12 ~4 ~64 draconicascension:creative_elevator_crystal
setblock ~12 ~0 ~68 draconicascension:creative_launch_pad[facing=south]
# #421: the Repair Stations (#602: the Drake one at ~10) between the Elevator Crystals and the Launch Pads, beside the Creative Field Crystal
setblock ~0 ~0 ~66 draconicascension:wyvern_repair_station
setblock ~3 ~0 ~66 draconicascension:draconic_repair_station
setblock ~9 ~0 ~66 draconicascension:chaotic_repair_station
setblock ~10 ~0 ~66 draconicascension:drake_repair_station
# #422: the Draconic Enchanters (#602: the Drake one at ~2) between the Elevator rows, beside the Repair Stations, powered by the Creative Field Crystal there
setblock ~4 ~0 ~66 draconicascension:wyvern_enchanter
setblock ~8 ~0 ~66 draconicascension:draconic_enchanter
setblock ~12 ~0 ~66 draconicascension:chaotic_enchanter
setblock ~2 ~0 ~66 draconicascension:drake_enchanter
# #499: the Disenchanters in the row south of them, powered by the same Creative Field Crystal (#602: the Drake one at ~3)
setblock ~3 ~0 ~67 draconicascension:drake_disenchanter
setblock ~1 ~0 ~67 draconicascension:wyvern_disenchanter
setblock ~6 ~0 ~67 draconicascension:draconic_disenchanter
setblock ~11 ~0 ~67 draconicascension:chaotic_disenchanter
# #511: the Crystal Quarries, formed, in a row south of the Disenchanters; power goes in through the casings
fill ~0 ~0 ~70 ~2 ~0 ~72 draconicascension:quarry_casing
setblock ~1 ~0 ~71 draconicascension:drake_quarry_controller
setblock ~1 ~1 ~71 draconicascension:quarry_crystal
fill ~4 ~0 ~70 ~6 ~0 ~72 draconicascension:quarry_casing
setblock ~5 ~0 ~71 draconicascension:wyvern_quarry_controller
setblock ~5 ~1 ~71 draconicascension:quarry_crystal
fill ~8 ~0 ~70 ~10 ~0 ~72 draconicascension:quarry_casing
setblock ~9 ~0 ~71 draconicascension:draconic_quarry_controller
setblock ~9 ~1 ~71 draconicascension:quarry_crystal
fill ~12 ~0 ~70 ~14 ~0 ~72 draconicascension:quarry_casing
setblock ~13 ~0 ~71 draconicascension:chaotic_quarry_controller
setblock ~13 ~1 ~71 draconicascension:quarry_crystal
fill ~16 ~0 ~70 ~18 ~0 ~72 draconicascension:quarry_casing
setblock ~17 ~0 ~71 draconicascension:creative_quarry_controller
setblock ~17 ~1 ~71 draconicascension:quarry_crystal
# #512: the Chrono Crystals in a row south of the quarries
setblock ~1 ~0 ~74 draconicascension:drake_chrono_crystal
setblock ~5 ~0 ~74 draconicascension:wyvern_chrono_crystal
setblock ~9 ~0 ~74 draconicascension:draconic_chrono_crystal
setblock ~13 ~0 ~74 draconicascension:chaotic_chrono_crystal
setblock ~17 ~0 ~74 draconicascension:creative_chrono_crystal
# #613: the Companion Charger at the end of the Chrono row
setblock ~21 ~0 ~74 draconicascension:companion_charger
fill ~-1 ~ ~53 ~13 ~2 ~53 minecraft:glass
fill ~-1 ~ ~61 ~13 ~2 ~61 minecraft:glass
fill ~-1 ~ ~54 ~-1 ~2 ~60 minecraft:glass
fill ~13 ~ ~54 ~13 ~2 ~60 minecraft:glass
