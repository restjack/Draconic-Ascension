# Chrono Crystal at work (#597): a Draconic Chrono Crystal (radius 5) on a Draconic Evolution Creative OP Capacitor,
# with what it speeds up in its cube: four furnaces smelting raw iron on coal blocks, a Drake Rift Magnet fed by the
# same capacitor (a powered DA machine, so the screen's "Normal -> now" draw column shows), wheat, carrots and
# potatoes on wet farmland round a water source, and an oak sapling. da:all_showcase runs it 40 west, 46 south of
# where you stand; the five crystal tiers stand in all_showcase's own chrono rows. Coordinates from the area's corner.
fill ~-1 ~-1 ~-1 ~12 ~-1 ~11 minecraft:smooth_stone
fill ~-1 ~ ~-1 ~12 ~4 ~11 minecraft:air
setblock ~5 ~ ~5 draconicevolution:creative_op_capacitor
setblock ~5 ~1 ~5 draconicascension:draconic_chrono_crystal
setblock ~6 ~ ~5 draconicascension:drake_rift_magnet
setblock ~2 ~ ~2 minecraft:furnace[facing=south]{Items:[{Slot:0b,id:"minecraft:raw_iron",count:64},{Slot:1b,id:"minecraft:coal_block",count:16}]}
setblock ~4 ~ ~2 minecraft:furnace[facing=south]{Items:[{Slot:0b,id:"minecraft:raw_iron",count:64},{Slot:1b,id:"minecraft:coal_block",count:16}]}
setblock ~6 ~ ~2 minecraft:furnace[facing=south]{Items:[{Slot:0b,id:"minecraft:raw_iron",count:64},{Slot:1b,id:"minecraft:coal_block",count:16}]}
setblock ~8 ~ ~2 minecraft:furnace[facing=south]{Items:[{Slot:0b,id:"minecraft:raw_iron",count:64},{Slot:1b,id:"minecraft:coal_block",count:16}]}
fill ~2 ~-1 ~7 ~8 ~-1 ~9 minecraft:farmland[moisture=7]
fill ~2 ~ ~7 ~4 ~ ~9 minecraft:wheat[age=0]
fill ~5 ~ ~7 ~6 ~ ~9 minecraft:carrots[age=0]
fill ~7 ~ ~7 ~8 ~ ~9 minecraft:potatoes[age=0]
setblock ~5 ~ ~8 minecraft:air
setblock ~5 ~-1 ~8 minecraft:water
setblock ~9 ~-1 ~5 minecraft:dirt
setblock ~9 ~ ~5 minecraft:oak_sapling
