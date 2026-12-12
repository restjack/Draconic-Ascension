# Draconic Evolution's block screens, for the screen review (#409). Dev worlds only (tools/capture_de_screens.py).
# Run where you stand: everything is built from there, east (+x) and south (+z). Clears its own area first.
# Row 1 (z 0), one block every 3: Generator, Grinder, Disenchanter, Energy Transfuser, Flux Gate, Celestial
# Manipulator, Dislocation Inhibitor, Entity Detector, Draconium Chest. The capture opens each from its north side.
# Row 2 (z 12), the multiblocks, each the smallest that forms, all on the floor (#409: the player stands on the floor
# in front of the block it opens; a block up in the air left the player falling and the click missed):
# - Fusion Crafting Core at x 2 with six Wyvern Injectors, three 3 west (z 11 to 13) facing east and three 3 east
#   facing west, loaded with DE's Wyvern Pickaxe recipe: a Diamond Pickaxe in the core; a Draconium Core, two
#   Draconium Ingots, two Basic Relay Crystals and a Wyvern Energy Core in the injectors (a wyvern recipe needs
#   wyvern injectors). Opened from the north. Nothing starts the craft; /da devshowcase form makes the core look at
#   its injectors again (DE does that when an item goes in by hand), so its screen shows the recipe, ready, idle.
# - Energy Core (tier 1) at x 14 with four stabilizers 4 away round the y axis: west, east, north and south (opened
#   from the north, the three blocks between it and the north stabilizer stay free). /da devshowcase form forms it.
# - Reactor at x 26: four stabilizers 6 away round it (facing it), an injector 6 above facing down, fuel 5184
#   (4 blocks of Awakened Draconium), as da:reactor_test. Opened from the south stabilizer (an empty hand forms it).
# Component facing is DE's own saved data (bc_managed_data.facing): 0 down, 2 north, 3 south, 4 west, 5 east.
fill ~-4 ~-1 ~-4 ~34 ~-1 ~24 minecraft:polished_deepslate
fill ~-4 ~ ~-4 ~34 ~10 ~24 minecraft:air
setblock ~0 ~ ~0 draconicevolution:generator
setblock ~3 ~ ~0 draconicevolution:grinder
setblock ~6 ~ ~0 draconicevolution:disenchanter
setblock ~9 ~ ~0 draconicevolution:energy_transfuser
setblock ~12 ~ ~0 draconicevolution:flux_gate
setblock ~15 ~ ~0 draconicevolution:celestial_manipulator
setblock ~18 ~ ~0 draconicevolution:dislocation_inhibitor
setblock ~21 ~ ~0 draconicevolution:entity_detector
setblock ~24 ~ ~0 draconicevolution:draconium_chest
setblock ~2 ~ ~12 draconicevolution:crafting_core{bc_caps:{inventory:{Items:[{Slot:0,id:"minecraft:diamond_pickaxe",count:1}]}}}
setblock ~-1 ~ ~11 draconicevolution:wyvern_crafting_injector[facing=east]{bc_caps:{inventory:{Items:[{Slot:0,id:"draconicevolution:draconium_core",count:1}]}}}
setblock ~-1 ~ ~12 draconicevolution:wyvern_crafting_injector[facing=east]{bc_caps:{inventory:{Items:[{Slot:0,id:"draconicevolution:draconium_ingot",count:1}]}}}
setblock ~-1 ~ ~13 draconicevolution:wyvern_crafting_injector[facing=east]{bc_caps:{inventory:{Items:[{Slot:0,id:"draconicevolution:basic_relay_crystal",count:1}]}}}
setblock ~5 ~ ~11 draconicevolution:wyvern_crafting_injector[facing=west]{bc_caps:{inventory:{Items:[{Slot:0,id:"draconicevolution:wyvern_energy_core",count:1}]}}}
setblock ~5 ~ ~12 draconicevolution:wyvern_crafting_injector[facing=west]{bc_caps:{inventory:{Items:[{Slot:0,id:"draconicevolution:draconium_ingot",count:1}]}}}
setblock ~5 ~ ~13 draconicevolution:wyvern_crafting_injector[facing=west]{bc_caps:{inventory:{Items:[{Slot:0,id:"draconicevolution:basic_relay_crystal",count:1}]}}}
setblock ~14 ~ ~12 draconicevolution:energy_core
setblock ~10 ~ ~12 draconicevolution:energy_core_stabilizer
setblock ~18 ~ ~12 draconicevolution:energy_core_stabilizer
setblock ~14 ~ ~8 draconicevolution:energy_core_stabilizer
setblock ~14 ~ ~16 draconicevolution:energy_core_stabilizer
setblock ~26 ~ ~12 draconicevolution:reactor_core{bc_managed_data:{reactable_fuel:5184.0d}}
setblock ~26 ~ ~6 draconicevolution:reactor_stabilizer{bc_managed_data:{facing:{value:3b}}}
setblock ~26 ~ ~18 draconicevolution:reactor_stabilizer{bc_managed_data:{facing:{value:2b}}}
setblock ~20 ~ ~12 draconicevolution:reactor_stabilizer{bc_managed_data:{facing:{value:5b}}}
setblock ~32 ~ ~12 draconicevolution:reactor_stabilizer{bc_managed_data:{facing:{value:4b}}}
setblock ~26 ~6 ~12 draconicevolution:reactor_injector{bc_managed_data:{facing:{value:0b}}}
