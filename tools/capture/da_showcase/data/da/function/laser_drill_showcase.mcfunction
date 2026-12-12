# Crystal Laser Drill (issue #375 part 5): a stand per tier holding its drill up (the 3D head: the crystal in its two
# rings), the four drills (#401: and the Creative one) and the laser modules in item frames on a wall, and the drills on the floor (their flat icon).
# Run where a 14 x 8 floor fits (capture_wiki --only laser). Items, not blocks, so ShowcaseCoverageTest does not list it.
fill ~-1 ~-1 ~-1 ~13 ~-1 ~7 minecraft:smooth_stone
fill ~-1 ~ ~-1 ~13 ~4 ~7 minecraft:air
kill @e[type=minecraft:armor_stand,distance=..14]
kill @e[type=minecraft:item_frame,distance=..14]
kill @e[type=minecraft:item,distance=..14]
fill ~0 ~ ~0 ~12 ~3 ~0 minecraft:smooth_stone
summon minecraft:armor_stand ~1.5 ~ ~3.5 {ShowArms:1b,NoBasePlate:1b,NoGravity:1b,Invulnerable:1b,Rotation:[0f,0f],Pose:{RightArm:[-80f,0f,0f]},equipment:{mainhand:{id:"draconicascension:drake_laser_drill",count:1}}}
summon minecraft:armor_stand ~4.5 ~ ~3.5 {ShowArms:1b,NoBasePlate:1b,NoGravity:1b,Invulnerable:1b,Rotation:[0f,0f],Pose:{RightArm:[-80f,0f,0f]},equipment:{mainhand:{id:"draconicascension:wyvern_laser_drill",count:1}}}
summon minecraft:armor_stand ~7.5 ~ ~3.5 {ShowArms:1b,NoBasePlate:1b,NoGravity:1b,Invulnerable:1b,Rotation:[0f,0f],Pose:{RightArm:[-80f,0f,0f]},equipment:{mainhand:{id:"draconicascension:draconic_laser_drill",count:1}}}
summon minecraft:armor_stand ~10.5 ~ ~3.5 {ShowArms:1b,NoBasePlate:1b,NoGravity:1b,Invulnerable:1b,Rotation:[0f,0f],Pose:{RightArm:[-80f,0f,0f]},equipment:{mainhand:{id:"draconicascension:chaotic_laser_drill",count:1}}}
summon minecraft:armor_stand ~12.5 ~ ~3.5 {ShowArms:1b,NoBasePlate:1b,NoGravity:1b,Invulnerable:1b,Rotation:[0f,0f],Pose:{RightArm:[-80f,0f,0f]},equipment:{mainhand:{id:"draconicascension:creative_laser_drill",count:1}}}
summon minecraft:item_frame ~4 ~1 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:drake_laser_drill",count:1}}
summon minecraft:item_frame ~5 ~1 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:wyvern_laser_drill",count:1}}
summon minecraft:item_frame ~6 ~1 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:draconic_laser_drill",count:1}}
summon minecraft:item_frame ~7 ~1 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:chaotic_laser_drill",count:1}}
summon minecraft:item_frame ~8 ~1 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:creative_laser_drill",count:1}}
summon minecraft:item_frame ~1 ~2 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_wyvern_laser_range",count:1}}
summon minecraft:item_frame ~2 ~2 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_draconic_laser_range",count:1}}
summon minecraft:item_frame ~3 ~2 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_chaotic_laser_range",count:1}}
summon minecraft:item_frame ~4 ~2 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_wyvern_laser_efficiency",count:1}}
summon minecraft:item_frame ~5 ~2 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_draconic_laser_efficiency",count:1}}
summon minecraft:item_frame ~6 ~2 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_chaotic_laser_efficiency",count:1}}
summon minecraft:item_frame ~7 ~2 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_wyvern_laser_fortune",count:1}}
summon minecraft:item_frame ~8 ~2 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_draconic_laser_fortune",count:1}}
summon minecraft:item_frame ~9 ~2 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_chaotic_laser_fortune",count:1}}
summon minecraft:item_frame ~10 ~2 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_drake_laser_silk",count:1}}
summon minecraft:item_frame ~1 ~3 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_drake_laser_magnet",count:1}}
summon minecraft:item_frame ~2 ~3 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_draconic_laser_smelt",count:1}}
summon minecraft:item_frame ~3 ~3 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_drake_laser_xp",count:1}}
summon minecraft:item_frame ~4 ~3 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_drake_laser_rift_link",count:1}}
summon minecraft:item_frame ~5 ~3 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_drake_laser_light",count:1}}
summon minecraft:item_frame ~6 ~3 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_drake_laser_freeze",count:1}}
summon minecraft:item_frame ~7 ~3 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_drake_laser_fill",count:1}}
summon minecraft:item_frame ~8 ~3 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_drake_laser_ping",count:1}}
summon minecraft:item_frame ~9 ~3 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_drake_laser_tank_link",count:1}}
summon minecraft:item_frame ~10 ~3 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_drake_laser_filter",count:1}}
summon minecraft:item_frame ~12 ~3 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_drake_laser_muffler",count:1}}
summon minecraft:item_frame ~11 ~2 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_drake_laser_range",count:1}}
summon minecraft:item_frame ~11 ~3 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_drake_laser_efficiency",count:1}}
summon minecraft:item_frame ~12 ~2 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_drake_laser_shears",count:1}}
summon minecraft:item_frame ~12 ~1 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_drake_laser_liquid_void",count:1}}
summon minecraft:item_frame ~11 ~1 ~1 {Facing:3b,Fixed:1b,Item:{id:"draconicascension:item_wyvern_laser_restore",count:1}}
summon minecraft:item ~4.5 ~ ~6.5 {Item:{id:"draconicascension:drake_laser_drill",count:1},PickupDelay:32767s,Age:-32768s,NoGravity:1b,Motion:[0d,0d,0d]}
summon minecraft:item ~5.5 ~ ~6.5 {Item:{id:"draconicascension:wyvern_laser_drill",count:1},PickupDelay:32767s,Age:-32768s,NoGravity:1b,Motion:[0d,0d,0d]}
summon minecraft:item ~6.5 ~ ~6.5 {Item:{id:"draconicascension:draconic_laser_drill",count:1},PickupDelay:32767s,Age:-32768s,NoGravity:1b,Motion:[0d,0d,0d]}
summon minecraft:item ~7.5 ~ ~6.5 {Item:{id:"draconicascension:chaotic_laser_drill",count:1},PickupDelay:32767s,Age:-32768s,NoGravity:1b,Motion:[0d,0d,0d]}
summon minecraft:item ~8.5 ~ ~6.5 {Item:{id:"draconicascension:creative_laser_drill",count:1},PickupDelay:32767s,Age:-32768s,NoGravity:1b,Motion:[0d,0d,0d]}
