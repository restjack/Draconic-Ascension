# Owners and teams (#135)

Every DA block and item that has an owner, and who may do what with it. Part of #65 (one UI style). The words are in
[STYLE-GUIDE.md, "Who: scope and permissions"](STYLE-GUIDE.md#who-scope-and-permissions).

## The one check

`team.TeamAccess.who(owner, player)` works out once who a player is to an owner, as a `team.TeamRules.Who`:

| Field | Means |
|---|---|
| `unowned` | nobody owns it yet (placed by a machine, a command or an old save) |
| `owner` | the player is the owner |
| `team` | the owner, or the owner's team |
| `ally` | an FTB Teams ally of the owner's team (only with FTB Teams installed) |
| `op` | an operator (permission level 2; the Celestial Manipulator also counts the single-player host). Offline checks never count ops |

**Team** is, in this order: the FTB Teams party when FTB Teams is installed; else the vanilla scoreboard team; else the
built-in `/rift party` list (`rift.RiftTeams`). With FTB Teams, `/rift party` is ignored.

The rules asked of a `Who`:

| Rule | Who passes | Used for |
|---|---|---|
| `mayEdit()` | op, nobody owns it, owner, owner's team | settings on every owned block; also who sees names and positions (`seesAll`); breaking with `protectOwnedBlocks` on |
| `allows(scope, opsPass)` | **Personal**: owner. **Team**: owner and team. **Public**: anyone. Ops only where the block says so. Nobody owns it: anyone | who may use a block (charger, pedestal, Celestial Manipulator) |
| `member()` | owner, owner's team (not ops, not allies) | "your team's" lists, party portals, Rift members |
| `friend()` | owner, owner's team, FTB allies (not ops; never with no owner) | getting past a ward's player-teleport lock at a portal landing |

Refusal lines are shared too: `msg.draconicascension.access.*` ("This belongs to Alex's team.", "This belongs to
Alex.", "Only operators can use this."). Unit tests: `TeamAccessTest`, `TeamWhoTest`; GameTests: `TeamGameTests`.

## Every owned block and item

Settings = changing anything on the block. "Shared rule" = `mayEdit()` above.

| Block / item | Owner is | Settings | Use / who it serves | Looking | Extra rules |
|---|---|---|---|---|---|
| Ward Crystal | the placer | owner and ops always; the team only with **Scope: Team** and **Owner lock** off | protects its chunks for everyone | other teams' wards show no position or owner | **Scope**: Team / Personal (Public greyed; the old "Team views" worked like Personal and now shows as it, #252); **Owner lock**; the team may copy settings; portals land past its teleport lock for `friend()` |
| Field Crystal | the placer | shared rule | | | |
| Solar Crystal | the placer | shared rule | | | |
| Rift Crystal | the placer | shared rule, or a **Manager** of its channel | the channel's scope **Personal / Team / Public** and roles (Manager, Member, Blocked) | channel lists show yours, your team's and public ones | only the owner, team or an op moves it to another channel |
| Rift channels | the maker (Team channels: the maker's team) | owner and Managers; ops (admins) | Personal / Team / Public, then roles | | `/rift party` for servers without FTB Teams; `/rift set <channel> visibility personal\|team\|public` |
| Rift Charger | the placer | shared rule | **Personal / Team / Public**: who the pad, the area and paired cards charge (ops not passed) | its location shows to `mayEdit()`, or to all with **Show location** on | |
| Portal Pedestal | the placer | shared rule | **Personal / Team / Public**: who opens portals and walks through; an online op always may | | **Listed for my team**; landing checks claims and wards with the owner's rights for an allowed walker; FTB allies of a claim pass |
| Dislocator Tablet (party portal) | the opener | | the opener and the opener's team (`member()`) | | normal portals: the opener only |
| Celestial Manipulator | the placer | owner, team, ops, single-player host | the tier's rule (config): **Public**, **Team** or ops only; **Team lock** turns Public into Team | | ops and the single-player host always pass |
| Mob Grinder | the placer | shared rule; the first editor claims an unowned one | | | |
| Compact Generator | the placer | shared rule; the first editor claims an unowned one | | | |
| Sensor | the placer | shared rule | anyone may look | entries and names only for `mayEdit()` | |
| Rift Magnet | the placer | shared rule | | | skips another team's FTB claim or Ward Crystal (`member()`, allies do not count); with no owner it skips every claimed or warded chunk |
| Crystal Catalyst | the placer | shared rule | | crystals and machines only for `mayEdit()`; others see totals | |
| Fusion Conductor | the placer | shared rule | | | |
| Monitor (was Core Monitor and Rift Meter, #107) | the placer (#123) | shared rule; a relink keeps the owner; nobody owns it: the first linker | a Rift channel it watches: one its owner may see (not a member) | | alerts go to the owner, **Also to my team** adds the team |
| Compact Core | whoever joins it to a channel and may change it | shared rule | | | |
| Trophy Pedestal | the placer; the first to put or take claims an unowned one | shared rule (put, take, spin) | | | broken by someone outside the team: the item stays on the pedestal (#127) |
| Rift Vault, Vault Terminal, Rift Remote | the channel's key (Personal: a player; Team: the team at the time) | | **Personal / Team / Public** from the key; ops pass | other players' vaults on a Public channel show only their dimension | pipes stop when the owner leaves the team; breaking follows the channel scope |
| Crystal Weave | the placer | shared rule; **Owner lock**: owner and ops only | | `mayEdit()` sees all | being reworked; not changed by #135 |

## Breaking

`config/draconicascension-teams.toml`, `protectOwnedBlocks` (off by default): only `mayEdit()` may break an owned
block. Vaults and the Vault Terminal follow their channel's scope instead.

## Not DA teams

- The Scythe skips the swinger's team: vanilla `isAlliedTo` plus `TeamAccess.who(...).member()` for players (#161)
  and for tamed pets by their owner (#162). FTB allies are not spared.
- Commands (`/da`, `/rift` admin, `/rift vault` admin) need permission level 2, the same level as `op` above.

## The Permissions panel (#86)

The panel itself is #86 (built on the PC hub). Its words: **Personal / Team / Public**, **Team lock** (Celestial
Manipulator), **Owner lock** (Ward Crystal, Crystal Weave), **Owner: name**. #135 made the existing lang match them.
