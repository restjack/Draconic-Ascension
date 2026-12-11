# #366: the powered showcase, every machine on a creative crystal network, plus the deco join sections. It builds
# 110 blocks east of where you stand, so it sits beside da:all_showcase (which stays as it is) when both are run from
# the same spot. Machine rows: da:powered_area. Weave loops: da:powered_weave (20 east of the rows). Deco joins:
# da:powered_deco (20 east, from z 24). In a dev run (runClient / runServer from the checkout) stand in the area and
# run /da devshowcase bind afterwards: it finds the marker this function leaves and binds what a datapack can't (see
# tools/capture/README.md). ShowcaseCoverageTest checks that every machine that takes power is placed here.
execute positioned ~110 ~ ~ run function da:powered_area
execute positioned ~130 ~ ~4 run function da:powered_weave
execute positioned ~130 ~ ~24 run function da:powered_deco
execute positioned ~110 ~ ~ run kill @e[type=minecraft:marker,tag=da_powered_showcase,distance=..2]
summon minecraft:marker ~110 ~ ~ {Tags:["da_powered_showcase"]}
tellraw @s {"text":"Powered showcase placed 110 blocks east: machine rows (one Field Crystal per group south of row 28), Weave loops and the deco joins 20 further east. Dev runs: go there and run /da devshowcase bind.","color":"aqua"}
