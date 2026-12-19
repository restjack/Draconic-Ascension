# Draconic Evolution render checks (#597), for the look of our DE fork's blocks next to DA's. da:all_showcase runs it
# 100 west of where you stand. Coordinates from the area's north-west corner.
# - x 0-20, z 2-28: the reactor of da:reactor_test (run here: core 12 north of x 10 z 26, 5 up), built, not started.
#   Right-click a stabilizer with an empty hand to form it.
# - x 30-38, z 8-16: a tier 1 Energy Core with four stabilizers 4 away (as da:de_screens). Two Energy Pylons south of
#   it, glass on their core side (DE turns it into the sphere): the west one Input, fed by a Creative OP Capacitor,
#   the east one Output into a Draconic Compact Energy Core. Run /da devshowcase form (dev runs) or use the core's
#   Assemble button to form it; pylons do nothing while the core is inactive.
# - z 34: a linked crystal network west to east: a Creative OP Capacitor with a Basic I/O Crystal on it, then a Basic,
#   Wyvern, Draconic and Chaotic Relay Crystal, ending in a Creative Rift Crystal set to Void (eats 100k OP/t), so
#   energy flows down the beams all the time. Links are DE's saved linked_crystals offsets (this crystal minus the
#   other), both ends listed.
# - z 40: the other crystals unlinked, for their look: Wireless Crystals of each tier, Wyvern, Draconic and Chaotic
#   I/O Crystals on stone posts.
# - z 46: three DE Generators on coal blocks, each pushing into a Drake Compact Energy Core beside it.
fill ~-1 ~-1 ~-1 ~44 ~-1 ~50 minecraft:smooth_stone
fill ~-1 ~ ~-1 ~44 ~14 ~50 minecraft:air
execute positioned ~10 ~ ~26 run function da:reactor_test
setblock ~34 ~ ~12 draconicevolution:energy_core
setblock ~30 ~ ~12 draconicevolution:energy_core_stabilizer
setblock ~38 ~ ~12 draconicevolution:energy_core_stabilizer
setblock ~34 ~ ~8 draconicevolution:energy_core_stabilizer
setblock ~34 ~ ~16 draconicevolution:energy_core_stabilizer
setblock ~31 ~ ~21 draconicevolution:creative_op_capacitor
setblock ~31 ~ ~20 draconicevolution:energy_pylon[mode=input]
setblock ~31 ~ ~19 minecraft:glass
setblock ~37 ~ ~21 draconicascension:draconic_compact_energy_core
setblock ~37 ~ ~20 draconicevolution:energy_pylon[mode=output]
setblock ~37 ~ ~19 minecraft:glass
setblock ~0 ~ ~34 draconicevolution:creative_op_capacitor
setblock ~0 ~1 ~34 draconicevolution:basic_io_crystal{tech_level:0b,linked_crystals:[[I;-4,1,0]]}
setblock ~4 ~ ~34 draconicevolution:basic_relay_crystal{tech_level:0b,linked_crystals:[[I;4,-1,0],[I;-4,0,0]]}
setblock ~8 ~ ~34 draconicevolution:wyvern_relay_crystal{tech_level:1b,linked_crystals:[[I;4,0,0],[I;-4,0,0]]}
setblock ~12 ~ ~34 draconicevolution:draconic_relay_crystal{tech_level:2b,linked_crystals:[[I;4,0,0],[I;-4,0,0]]}
setblock ~16 ~ ~34 draconicevolution:chaotic_relay_crystal{tech_level:3b,linked_crystals:[[I;4,0,0],[I;-4,0,0]]}
setblock ~20 ~ ~34 draconicascension:creative_rift_crystal{tech_level:3b,rc_set:{void:1b,mode:1,vcap:100000L},linked_crystals:[[I;4,0,0]]}
setblock ~0 ~ ~40 draconicevolution:basic_wireless_crystal
setblock ~3 ~ ~40 draconicevolution:wyvern_wireless_crystal
setblock ~6 ~ ~40 draconicevolution:draconic_wireless_crystal
setblock ~9 ~ ~40 draconicevolution:chaotic_wireless_crystal
setblock ~12 ~ ~40 minecraft:smooth_stone
setblock ~12 ~1 ~40 draconicevolution:wyvern_io_crystal
setblock ~15 ~ ~40 minecraft:smooth_stone
setblock ~15 ~1 ~40 draconicevolution:draconic_io_crystal
setblock ~18 ~ ~40 minecraft:smooth_stone
setblock ~18 ~1 ~40 draconicevolution:chaotic_io_crystal
setblock ~0 ~ ~46 draconicevolution:generator[facing=north]{bc_caps:{inventory:{Items:[{Slot:0,id:"minecraft:coal_block",count:64},{Slot:1,id:"minecraft:coal_block",count:64},{Slot:2,id:"minecraft:coal_block",count:64}]}}}
setblock ~1 ~ ~46 draconicascension:drake_compact_energy_core
setblock ~4 ~ ~46 draconicevolution:generator[facing=north]{bc_caps:{inventory:{Items:[{Slot:0,id:"minecraft:coal_block",count:64},{Slot:1,id:"minecraft:coal_block",count:64},{Slot:2,id:"minecraft:coal_block",count:64}]}}}
setblock ~5 ~ ~46 draconicascension:drake_compact_energy_core
setblock ~8 ~ ~46 draconicevolution:generator[facing=north]{bc_caps:{inventory:{Items:[{Slot:0,id:"minecraft:coal_block",count:64},{Slot:1,id:"minecraft:coal_block",count:64},{Slot:2,id:"minecraft:coal_block",count:64}]}}}
setblock ~9 ~ ~46 draconicascension:drake_compact_energy_core
