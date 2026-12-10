# Drake gear (issue #180): an armour stand wearing the chestpiece with the sword and pickaxe in its hands, the four
# pieces in item frames on a wall, and the four on the floor. Run where a 10 x 8 floor fits (capture_wiki --only gear).
# Which look shows is the client option [drakeGear] drakeLook (OWN or DRACONIC).
fill ~-1 ~-1 ~-1 ~9 ~-1 ~7 minecraft:smooth_stone
fill ~-1 ~ ~-1 ~9 ~4 ~7 minecraft:air
kill @e[type=minecraft:armor_stand,distance=..12]
kill @e[type=minecraft:item_frame,distance=..12]
kill @e[type=minecraft:item,distance=..12]
summon minecraft:armor_stand ~1.5 ~ ~2.5 {ShowArms:1b,NoBasePlate:1b,NoGravity:1b,Invulnerable:1b,Rotation:[0f,0f],Pose:{RightArm:[-60f,0f,0f],LeftArm:[-30f,0f,0f]},equipment:{chest:{id:"draconicascension:drake_chestpiece",count:1},mainhand:{id:"draconicascension:drake_sword",count:1},offhand:{id:"draconicascension:drake_pickaxe",count:1}}}
fill ~4 ~ ~0 ~8 ~2 ~0 minecraft:smooth_stone
summon minecraft:item_frame ~4 ~1 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:drake_pickaxe",count:1}}
summon minecraft:item_frame ~5 ~1 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:drake_sword",count:1}}
summon minecraft:item_frame ~6 ~1 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:drake_bow",count:1}}
summon minecraft:item_frame ~7 ~1 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:drake_chestpiece",count:1}}
summon minecraft:item ~4.5 ~ ~4.5 {Item:{id:"draconicascension:drake_pickaxe",count:1},PickupDelay:32767s,Age:-32768s,NoGravity:1b,Motion:[0d,0d,0d]}
summon minecraft:item ~5.5 ~ ~4.5 {Item:{id:"draconicascension:drake_sword",count:1},PickupDelay:32767s,Age:-32768s,NoGravity:1b,Motion:[0d,0d,0d]}
summon minecraft:item ~6.5 ~ ~4.5 {Item:{id:"draconicascension:drake_bow",count:1},PickupDelay:32767s,Age:-32768s,NoGravity:1b,Motion:[0d,0d,0d]}
summon minecraft:item ~7.5 ~ ~4.5 {Item:{id:"draconicascension:drake_chestpiece",count:1},PickupDelay:32767s,Age:-32768s,NoGravity:1b,Motion:[0d,0d,0d]}
