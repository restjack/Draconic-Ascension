# Shield Gauntlets (#597; Drake #602): an armour stand per tier (Drake, Wyvern, Draconic, Chaotic) holding its gauntlet in
# the off hand (where a player without Curios wears it), two blocks apart, and the four gauntlets and the Chrono Burst
# Module in item frames on a five-block wall. Items, not blocks: the dome itself shows only on a player wearing one
# (take one from da:kit_new).
# da:all_showcase runs it 40 west, 88 south of where you stand.
fill ~-1 ~-1 ~-1 ~9 ~-1 ~7 minecraft:smooth_stone
fill ~-1 ~ ~-1 ~9 ~4 ~7 minecraft:air
kill @e[type=minecraft:armor_stand,distance=..10]
kill @e[type=minecraft:item_frame,distance=..10]
summon minecraft:armor_stand ~1.5 ~ ~4.5 {ShowArms:1b,NoBasePlate:1b,NoGravity:1b,Invulnerable:1b,Rotation:[180f,0f],Pose:{LeftArm:[-60f,0f,0f]},equipment:{offhand:{id:"draconicascension:drake_shield_gauntlet",count:1}}}
summon minecraft:armor_stand ~3.5 ~ ~4.5 {ShowArms:1b,NoBasePlate:1b,NoGravity:1b,Invulnerable:1b,Rotation:[180f,0f],Pose:{LeftArm:[-60f,0f,0f]},equipment:{offhand:{id:"draconicascension:wyvern_shield_gauntlet",count:1}}}
summon minecraft:armor_stand ~5.5 ~ ~4.5 {ShowArms:1b,NoBasePlate:1b,NoGravity:1b,Invulnerable:1b,Rotation:[180f,0f],Pose:{LeftArm:[-60f,0f,0f]},equipment:{offhand:{id:"draconicascension:draconic_shield_gauntlet",count:1}}}
summon minecraft:armor_stand ~7.5 ~ ~4.5 {ShowArms:1b,NoBasePlate:1b,NoGravity:1b,Invulnerable:1b,Rotation:[180f,0f],Pose:{LeftArm:[-60f,0f,0f]},equipment:{offhand:{id:"draconicascension:chaotic_shield_gauntlet",count:1}}}
fill ~2 ~ ~0 ~6 ~2 ~0 minecraft:smooth_stone
summon minecraft:item_frame ~2 ~1 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:drake_shield_gauntlet",count:1}}
summon minecraft:item_frame ~3 ~1 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:wyvern_shield_gauntlet",count:1}}
summon minecraft:item_frame ~4 ~1 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:draconic_shield_gauntlet",count:1}}
summon minecraft:item_frame ~5 ~1 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:chaotic_shield_gauntlet",count:1}}
summon minecraft:item_frame ~6 ~1 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:chrono_burst_module",count:1}}
