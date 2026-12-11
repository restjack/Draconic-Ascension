# A Draconic Reactor for checking the Crystal Network Monitor (#15). Dev worlds only (tools/capture_wiki.py --only reactor).
# Run where you stand: the core is 12 blocks north, 5 up. Stabilizers ring it (axis Y), one injector on top,
# a Draconic Evolution Creative OP Capacitor powers the injector at 2M OP/t (its default 1G OP/t melts the core), a Creative Rift Crystal (Void, intake limit 500k OP/t like a flux gate: the stabilizer pushes all its saturation into whatever takes it, and an unlimited sink empties the core and melts it) eats the east
# stabilizer's output, and a Monitor stands at your left. Fuel: 4 blocks of Awakened Draconium (5184).
# Right-click a stabilizer with an empty hand to form the reactor and open its screen.
# Component facing is DE's own saved data (bc_managed_data.facing): 0 down, 2 north, 3 south, 4 west, 5 east.
fill ~-10 ~-1 ~-24 ~10 ~-1 ~2 minecraft:polished_deepslate
fill ~-10 ~ ~-24 ~10 ~14 ~2 minecraft:air
setblock ~0 ~5 ~-12 draconicevolution:reactor_core{bc_managed_data:{reactable_fuel:5184.0d}}
setblock ~0 ~5 ~-18 draconicevolution:reactor_stabilizer{bc_managed_data:{facing:{value:3b}}}
setblock ~0 ~5 ~-6 draconicevolution:reactor_stabilizer{bc_managed_data:{facing:{value:2b}}}
setblock ~-6 ~5 ~-12 draconicevolution:reactor_stabilizer{bc_managed_data:{facing:{value:5b}}}
setblock ~6 ~5 ~-12 draconicevolution:reactor_stabilizer{bc_managed_data:{facing:{value:4b}}}
setblock ~0 ~11 ~-12 draconicevolution:reactor_injector{bc_managed_data:{facing:{value:0b}}}
setblock ~0 ~12 ~-12 draconicevolution:creative_op_capacitor{bc_managed_data:{power_rate:2000000L}}
setblock ~7 ~5 ~-12 draconicascension:creative_rift_crystal{tech_level:3b,rc_set:{void:1b,mode:1,faces:[I;2,2,2,2,2,2],vcap:500000L}}
setblock ~-3 ~ ~-3 draconicascension:core_monitor[facing=south]
