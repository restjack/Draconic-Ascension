# Compact Energy Cores at four fill levels (#597), for the orb's look: one row per tier north to south (Drake, Wyvern,
# Draconic, Chaotic), empty, a quarter, half and full west to east, then the Creative core (always half, endless).
# The fill is the core's saved energy (cc.e) at the default capacities (4M, 64M, 1G, 16G OP); a lowered config cap
# shows them fuller. Three apart, so no core pushes into another. da:all_showcase runs it 40 west, 62 south.
fill ~-1 ~-1 ~-1 ~10 ~-1 ~13 minecraft:smooth_stone
fill ~-1 ~ ~-1 ~10 ~3 ~13 minecraft:air
setblock ~0 ~ ~0 draconicascension:drake_compact_energy_core{cc:{e:0L}}
setblock ~3 ~ ~0 draconicascension:drake_compact_energy_core{cc:{e:1000000L}}
setblock ~6 ~ ~0 draconicascension:drake_compact_energy_core{cc:{e:2000000L}}
setblock ~9 ~ ~0 draconicascension:drake_compact_energy_core{cc:{e:4000000L}}
setblock ~0 ~ ~3 draconicascension:wyvern_compact_energy_core{cc:{e:0L}}
setblock ~3 ~ ~3 draconicascension:wyvern_compact_energy_core{cc:{e:16000000L}}
setblock ~6 ~ ~3 draconicascension:wyvern_compact_energy_core{cc:{e:32000000L}}
setblock ~9 ~ ~3 draconicascension:wyvern_compact_energy_core{cc:{e:64000000L}}
setblock ~0 ~ ~6 draconicascension:draconic_compact_energy_core{cc:{e:0L}}
setblock ~3 ~ ~6 draconicascension:draconic_compact_energy_core{cc:{e:250000000L}}
setblock ~6 ~ ~6 draconicascension:draconic_compact_energy_core{cc:{e:500000000L}}
setblock ~9 ~ ~6 draconicascension:draconic_compact_energy_core{cc:{e:1000000000L}}
setblock ~0 ~ ~9 draconicascension:chaotic_compact_energy_core{cc:{e:0L}}
setblock ~3 ~ ~9 draconicascension:chaotic_compact_energy_core{cc:{e:4000000000L}}
setblock ~6 ~ ~9 draconicascension:chaotic_compact_energy_core{cc:{e:8000000000L}}
setblock ~9 ~ ~9 draconicascension:chaotic_compact_energy_core{cc:{e:16000000000L}}
setblock ~0 ~ ~12 draconicascension:creative_compact_energy_core
