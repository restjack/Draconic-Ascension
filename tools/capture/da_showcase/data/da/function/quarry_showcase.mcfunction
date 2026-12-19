# Crystal Quarry at work (#597): three formed Draconic quarries, each with a Box job area west of it, a Creative OP
# Capacitor (Draconic Evolution) on a casing for power and a Rift Vault (public key, lime) on the east casing for
# storage. da:all_showcase runs it 40 west of where you stand; the formed quarry of every tier is in all_showcase's
# own quarry rows. Coordinates here are from the area's north-west corner.
# - z 4, the miner: a stone mound with a few ores (8 x 6 x 8), Box mode over it, the XP Collector and a Speed module.
#   It is started 3 seconds later (da:quarry_start runs /da quarry start on it; overworld only, else press Start).
# - z 18, Flatten: a stone and dirt hill, the Flatten shape levelled at the floor (#586). Press Start on it.
# - z 32, Restore: a dirt mound, Box mode, the Restore module, Restore set to put back as it digs. Press Start on it:
#   the swarm mines the mound into the vault, then puts it back in teal.
# Quarry data is the controller's own saved tag (quarry: setup, mods, rset), as the dropped controller keeps it.
fill ~-1 ~-1 ~-1 ~14 ~-1 ~38 minecraft:smooth_stone
fill ~-1 ~ ~-1 ~14 ~8 ~38 minecraft:air
kill @e[type=minecraft:marker,tag=da_quarry_run,distance=..60]
fill ~1 ~ ~1 ~8 ~5 ~8 minecraft:stone
setblock ~3 ~1 ~3 minecraft:coal_ore
setblock ~6 ~2 ~5 minecraft:iron_ore
setblock ~4 ~3 ~6 minecraft:copper_ore
setblock ~5 ~4 ~2 minecraft:diamond_ore
setblock ~2 ~2 ~7 minecraft:redstone_ore
setblock ~7 ~1 ~2 minecraft:lapis_ore
fill ~9 ~ ~3 ~11 ~ ~5 draconicascension:quarry_casing
setblock ~10 ~ ~4 draconicascension:draconic_quarry_controller{quarry:{setup:{mode:1,side:3,box:[I;-9,0,-3,8,6,8],lights:0b},mods:{items:["draconicascension:quarry_module_xp_collector","draconicascension:quarry_module_speed"]},rset:{put:0b,with:0b},restore_pass:1b}}
setblock ~10 ~1 ~4 draconicascension:quarry_crystal
setblock ~10 ~ ~2 draconicevolution:creative_op_capacitor
setblock ~12 ~ ~4 draconicascension:draconic_rift_vault[facing=east]{rv:{key:"public/5.5.5"}}
summon minecraft:marker ~10 ~ ~4 {Tags:["da_quarry_run"]}
fill ~1 ~ ~15 ~8 ~1 ~22 minecraft:stone
fill ~2 ~2 ~16 ~7 ~3 ~21 minecraft:dirt
fill ~3 ~4 ~17 ~6 ~4 ~20 minecraft:grass_block
fill ~9 ~ ~17 ~11 ~ ~19 draconicascension:quarry_casing
setblock ~10 ~ ~18 draconicascension:draconic_quarry_controller{quarry:{setup:{mode:3,side:3,box:[I;-9,-1,-3,8,6,8],lights:0b},rset:{put:0b,with:0b},restore_pass:1b}}
setblock ~10 ~1 ~18 draconicascension:quarry_crystal
setblock ~10 ~ ~16 draconicevolution:creative_op_capacitor
setblock ~12 ~ ~18 draconicascension:draconic_rift_vault[facing=east]{rv:{key:"public/5.5.5"}}
fill ~1 ~ ~29 ~8 ~1 ~36 minecraft:dirt
fill ~1 ~2 ~29 ~8 ~2 ~36 minecraft:grass_block
fill ~9 ~ ~31 ~11 ~ ~33 draconicascension:quarry_casing
setblock ~10 ~ ~32 draconicascension:draconic_quarry_controller{quarry:{setup:{mode:1,side:3,box:[I;-9,0,-3,8,3,8],lights:0b},mods:{items:["draconicascension:item_wyvern_laser_restore"]},rset:{put:1b,with:0b},restore_pass:1b}}
setblock ~10 ~1 ~32 draconicascension:quarry_crystal
setblock ~10 ~ ~30 draconicevolution:creative_op_capacitor
setblock ~12 ~ ~32 draconicascension:draconic_rift_vault[facing=east]{rv:{key:"public/5.5.5"}}
schedule function da:quarry_start 3s replace
