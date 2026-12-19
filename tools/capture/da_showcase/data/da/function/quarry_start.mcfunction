# #597: run by da:quarry_showcase 3 seconds after it built (the quarry forms on its own tick first). Presses Start
# on the miner at the marker it left, then removes the marker. /da quarry start takes a dimension: overworld only.
execute at @e[type=minecraft:marker,tag=da_quarry_run] run da quarry start minecraft:overworld ~ ~ ~
kill @e[type=minecraft:marker,tag=da_quarry_run]
