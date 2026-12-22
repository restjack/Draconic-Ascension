# Commands (#132)

Every DA command, with who may use it and the old forms that still work. Part of #65 (one UI style). The same rows
are in code: `ui.CommandHelp` (help and usage read it). `CommandHelpTest` fails when a row here and a row there differ,
and a GameTest fails when the real command tree has a command that is not in the table (or the other way round).

**Op** = game masters only (permission level 2; command blocks have it). Anyone else sees only the rows they may use.

## Rules

- **Words**: `list` lists all of a kind, `show` shows one thing, `on` / `off` switch, other verbs say what they do
  (`set`, `delete`, `prune`, `move`, `recover`, `restore`, `create`, `invite`, `accept`, `leave`). Values use the word
  list: `personal` / `team` / `public`, tier names `drake` / `wyvern` / `draconic` / `chaotic`, dye names.
- **Help**: `/rift`, `/rift help`, `/rift party`, `/rift vault`, `/da` and `/da help` list the commands under them.
  A command typed with parts missing (`/rift show`) says it is not complete and shows its usage. Click a help line to
  put it in the chat box.
- **Tab-complete** on every argument: channel names, players, open invites, visibility and scope words, dye colours,
  tiers, tablet ids, feature keys.
- **Feedback** (`ui.CommandFeedback`): list or show title in light purple, rows grey, a change made green, "nothing
  changed" and news for another player gold, errors red. Every error says what to do next. Admin changes are also
  shown to the other ops, like vanilla commands.
- **Old forms** keep working, so admins' habits and command blocks do not break. Help shows only the new form.

## Rift channels

| Command | Op | What it does | Old forms that still work |
|---|---|---|---|
| `/rift help` | | the commands you may use | `/rift` |
| `/rift list` | yes | every Rift channel: owner, members and Out rate | |
| `/rift show <channel>` | yes | one channel: owner, visibility, flow, store and members | `/rift inspect <channel>` |
| `/rift stats` | yes | server load per channel | |
| `/rift set <channel> owner <player>` | yes | hand the channel to another player | |
| `/rift set <channel> visibility <visibility>` | yes | `personal`, `team` or `public` | `private` for `personal` (#135) |
| `/rift set <channel> name <name>` | yes | rename the channel | |
| `/rift delete <channel>` | yes | delete the channel | `/rift set <channel> delete` |
| `/rift prune <channel>` | yes | drop members whose block is not loaded now | |
| `/rift alerts [on\|off]` | | removed (#95): points to a Monitor on the channel (#107); not in help | |

## Rift parties (only without FTB Teams)

| Command | Op | What it does | Old forms that still work |
|---|---|---|---|
| `/rift party create <name>` | | make a party | |
| `/rift party invite <player>` | | invite a player (lasts 5 minutes) | `/rift party add <player>` |
| `/rift party accept <leader>` | | join the party of a player who invited you | |
| `/rift party leave` | | leave your party (the leader ends it) | |
| `/rift party show` | | your party and its members | `/rift party list` |

## Rift Vault channels

| Command | Op | What it does | Old forms that still work |
|---|---|---|---|
| `/rift vault list [<filter>]` | yes | Vault channels; filter `public`, `team`, `personal` or an owner's name | |
| `/rift vault show <channel>` | yes | one channel: key, slots, cards and vaults | `/rift vault info <channel>` |
| `/rift vault orphans` | yes | channels with items but no vault | |
| `/rift vault move <channel> <scope> <owner> <colour1> <colour2> <colour3> [<tier>]` | yes | give a channel another key | |
| `/rift vault recover <channel> [<player>]` | yes | give a vault (the channel's tier) keyed to the channel | |
| `/rift vault tablet list <player>` | yes | a player's Vault Tablets, held or lost, with their ids | `/rift vault tablets <player>` |
| `/rift vault tablet restore <player> <tablet>` | yes | move a lost tablet's pairs onto the Vault Tablet the player holds | |

## Feature switches

| Command | Op | What it does | Old forms that still work |
|---|---|---|---|
| `/da help` | | the commands you may use (a player who is not an op sees only `/da report`) | `/da` |
| `/da feature` | yes | every feature switch, on or off | |
| `/da feature <key>` | yes | one feature switch | |
| `/da feature <key> on\|off` | yes | switch it now and save it (then `/reload`) | |

## Config files (#75)

For ops on a dedicated server, where the Mods list's Config screen can't reach the server's files. `<file>` is
`common`, `server` or `startup`; `<path>` is the option's place in the file, sections joined with dots
(`portalPedestal.costs.openingCost`). Tab completes both, one section at a time. More in
[docs/wiki/server-config.md](../wiki/server-config.md).

| Command | Op | What it does | Old forms that still work |
|---|---|---|---|
| `/da config list <file> [<path>]` | yes | the file's sections, or a section's sections and options with their values | |
| `/da config get <file> <path>` | yes | one option: value, default, what it allows, restart note, comment | |
| `/da config set <file> <path> <value>` | yes | check the value, save it to the file and reload (says the old and new value, and when a restart is needed) | |

## Bug report (#453, #550)

Any player may run it, since most bug reports come from players on a server. A player who is not an op gets the
short version: the game, NeoForge, DA, Draconic Evolution, Brandon's Core and CodeChicken Lib versions and the feature
switches. No config values, log lines, paths or server details, since those may hold the server's details. Ops get
the full report.

| Command | Op | What it does | Old forms that still work |
|---|---|---|---|
| `/da report` | | a bug report to paste into a GitHub issue, copied to the player's clipboard. Players: versions and feature switches. Ops: also the side, other mods, changed config and the last DA warnings, and it is logged | |

## Before removing DA (#451)

Rift Vault items are lost if DA is removed from a world. These move them into vanilla shulker boxes in barrels first.
Rift Tank fluids, liquid XP and power can't go into a vanilla container: the commands list them and leave them alone.

| Command | Op | What it does | Old forms that still work |
|---|---|---|---|
| `/da export` | yes | says what it would move: the player's own (Personal) Vault channels into shulker boxes in barrels next to them; lists shared channels and Rift Tank contents it can't move | |
| `/da export all [<pos>]` | yes | the same for every channel, one barrel group per owner, at the position given or the command's own | |
| `/da export confirm` | yes | does the export asked for in the last 30 seconds; items stay in the Vault when there is no free spot for another barrel | |

## Chunks (#544)

DA blocks that keep chunks loaded: Crystal Quarries, Rift Crystals, Ward Crystals and Pedestal portals (a portal loads
the chunks around its far side, so its row shows the middle of that chunk). Click a row's position to put a teleport
command in the chat box.

| Command | Op | What it does | Old forms that still work |
|---|---|---|---|
| `/da chunks [<kind>]` | yes | every DA block holding chunks: kind, owner, dimension, position and chunks held; `<kind>` is `quarry`, `rift`, `ward` or `pedestal` | |
| `/da chunks release <dimension> <pos>` | yes | drop that block's chunk tickets now; it keeps working only while its chunk is loaded some other way, and takes its chunks again the next time it runs | |

## Crystal Quarries (#545)

The list holds every quarry seen while loaded since the server started (a quarry notes itself every 10 seconds while
it runs, and when its chunk unloads) and every quarry holding chunks. A quarry whose chunk is not loaded shows its last
note. `show`, `stop` and `start` load the quarry's chunk for the moment they need. `/da quarry` alone lists these.

| Command | Op | What it does | Old forms that still work |
|---|---|---|---|
| `/da quarry list [<player>]` | yes | every quarry, or one player's: owner, position, state, progress (percent, blocks mined) and power a tick | |
| `/da quarry show <dimension> <pos>` | yes | one quarry: state, area, heads, modules, the chunk being mined, storage fill, progress, power and its last problem | |
| `/da quarry stop <dimension> <pos>` | yes | press its Stop for the owner: it pauses and keeps the job | |
| `/da quarry start <dimension> <pos>` | yes | press its Start: it carries on with the job | |

## Machine owners (#546)

For when a player has left the server and their machines stay locked to them. `<pos>` is in the dimension the command
runs in. Changing works on the machines that keep an owner for their settings: Crystal Quarry, Compact Generator, Mob
Grinder, Soul Spawner, Rift Tank, Enchanter, Disenchanter, Repair Station and Trophy Pedestal. A Rift Crystal belongs
to its channel's owner: use `/rift set <channel> owner <player>`. Other owned DA blocks keep the owner who placed them.

| Command | Op | What it does | Old forms that still work |
|---|---|---|---|
| `/da owner <pos>` | yes | who owns the DA block there, or "no owner" | |
| `/da owner <pos> <player>` | yes | hand the machine to another player | |
| `/da owner <pos> clear` | yes | remove the owner; the next player who changes a setting claims it | |

## Ward Crystals (#547)

For a Ward left by a player who has gone. The list holds loaded Ward Crystals and every crystal the server has seen
since #547 (a saved list); `show`, `off` and `on` load the crystal's chunk for a moment if needed. Off and on set the
crystal's redstone control to Always off / Always on, so the owner sees why on its screen. Wards have no list of
trusted players: `show` says who may change it (the owner, or the owner's team).

| Command | Op | What it does | Old forms that still work |
|---|---|---|---|
| `/da ward list [<player>]` | yes | every known Ward Crystal: owner, dimension, position, area size, on or off, power; click a row to show it | |
| `/da ward show <dimension> <pos>` | yes | one Ward: area corners, who may change it, state, power and settings | |
| `/da ward off <dimension> <pos>` | yes | switch the Ward off (it stays placed) | |
| `/da ward on <dimension> <pos>` | yes | switch it back on | |

## Celestial Manipulators (#548)

A Celestial Manipulator can lock the weather and change how fast the day runs for the whole server, and only one
block holds each at a time. The list shows loaded blocks (a block holds neither while its chunk is not loaded) and
any claim left from a crash. A clear is shown to the other ops and written on the celestial audit log line.

| Command | Op | What it does | Old forms that still work |
|---|---|---|---|
| `/da celestial` | yes | every Celestial Manipulator set to lock the weather or change time speed: owner, dimension, position, weather lock, time speed; click a row to clear it | |
| `/da celestial clear` | yes | clear the weather lock and set time speed back to normal on all of them | |
| `/da celestial clear <dimension> <pos>` | yes | the same for one block | |

## Retrogen (#549)

Retrogen puts Draconium ore into chunks made before Draconic Evolution was added. It has no switch: it works when
Draconic Evolution's ore features are there.

| Command | Op | What it does | Old forms that still work |
|---|---|---|---|
| `/da retrogen` | yes | is retrogen working, chunks done, chunks waiting, this run's counts, and the dimension of the last chunk it worked on (no coordinates) | |
| `/da retrogen show` | yes | the same, with the last chunk's place | |

## Crystal Companions (#613)

The world keeps a list of every Crystal Companion id, so a copy of one is refused. These commands fix the two cases
the list can't fix by itself: a companion whose newest item, core or seed was lost (outside the void), and a creature
restored from an old world backup, which the list counts as an old copy (it can't be picked up and leaves no core).
Neither can ever make two of one companion: a holder the command did not see (in a chest, a machine, an offline
player's inventory or an unloaded chunk) becomes an old copy. A clear or adopt is shown to the other ops and written
to the server log.

| Command | Op | What it does | Old forms that still work |
|---|---|---|---|
| `/da companion list [<player>]` | yes | a player's companions on the list (by name or id; all with none): name if loaded, owner, where it is (out, item, core, seed, gone, cleared), its number, where it was last seen, its id; click a row to clear it | |
| `/da companion clear <id>` | yes | clear a lost companion's id, so an older item, core or seed of it works again; refused while its newest holder is found (out in a loaded chunk, dropped there, in an online player's inventory or ender chest, or kept from the void) | |
| `/da companion adopt [<id>]` | yes | make a companion that the list counts as an old copy the real one again: the one you look at within 8 blocks (or the nearest), or the loaded one with that id; refused while another one with that id is out or its newer holder is found | |
