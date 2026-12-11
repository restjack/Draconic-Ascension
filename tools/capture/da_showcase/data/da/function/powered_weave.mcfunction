# #366 Weave loops, one per tier (north to south: Drake, Wyvern, Draconic, Chaotic, Creative). Run by
# da:powered_showcase. A switched-on lever feeds a Weave I/O (red In), linked through a Weave Relay to a Weave Tap on
# a lamp (red Out): the lamp is lit while the lever is on. /da devshowcase bind makes the links and sets the sides;
# Creative has no Tap: its I/O lights the lamp on its other side itself.
fill ~-1 ~-1 ~-1 ~11 ~-1 ~13 minecraft:smooth_stone
fill ~-1 ~ ~-1 ~11 ~3 ~13 minecraft:air
setblock ~0 ~ ~0 minecraft:lever[face=floor,facing=east,powered=true]
setblock ~1 ~ ~0 draconicascension:drake_weave_io
setblock ~5 ~ ~0 draconicascension:drake_weave_relay
setblock ~9 ~ ~0 minecraft:redstone_lamp
setblock ~9 ~1 ~0 draconicascension:drake_weave_tap[facing=down]
setblock ~0 ~ ~3 minecraft:lever[face=floor,facing=east,powered=true]
setblock ~1 ~ ~3 draconicascension:wyvern_weave_io
setblock ~5 ~ ~3 draconicascension:wyvern_weave_relay
setblock ~9 ~ ~3 minecraft:redstone_lamp
setblock ~9 ~1 ~3 draconicascension:wyvern_weave_tap[facing=down]
setblock ~0 ~ ~6 minecraft:lever[face=floor,facing=east,powered=true]
setblock ~1 ~ ~6 draconicascension:draconic_weave_io
setblock ~5 ~ ~6 draconicascension:draconic_weave_relay
setblock ~9 ~ ~6 minecraft:redstone_lamp
setblock ~9 ~1 ~6 draconicascension:draconic_weave_tap[facing=down]
setblock ~0 ~ ~9 minecraft:lever[face=floor,facing=east,powered=true]
setblock ~1 ~ ~9 draconicascension:chaotic_weave_io
setblock ~5 ~ ~9 draconicascension:chaotic_weave_relay
setblock ~9 ~ ~9 minecraft:redstone_lamp
setblock ~9 ~1 ~9 draconicascension:chaotic_weave_tap[facing=down]
setblock ~0 ~ ~12 minecraft:lever[face=floor,facing=east,powered=true]
setblock ~1 ~ ~12 draconicascension:creative_weave_io
setblock ~5 ~ ~12 draconicascension:creative_weave_relay
setblock ~2 ~ ~12 minecraft:redstone_lamp
