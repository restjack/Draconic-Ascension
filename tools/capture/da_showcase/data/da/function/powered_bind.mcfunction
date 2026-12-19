# #601: run by da:powered_showcase a second after it built (every block exists and has had its first tick). As the
# player who ran it, from where they stand, binds every powered showcase within 256 blocks (only inside each marker's
# box): /da devshowcase bind, op-only, registered in every game. Run from the server console nobody is tagged, so
# nothing happens: then run /da devshowcase bind in the area yourself.
execute as @a[tag=da_powered_binder] at @s run da devshowcase bind
tag @a[tag=da_powered_binder] remove da_powered_binder
