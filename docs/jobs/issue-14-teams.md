# Issue #14: Teams work the same in every feature

Branch `job/issue-14-teams`, from `main` (2026-12-06).

## Goal

The Rift Vault has Public / Team / Personal scope. Every other owned block should follow the same owner and team
rules, use the same words and say the same thing when a player is blocked, so multiplayer feels the same everywhere.

## Scope

1. Audit every owned block: who can open it, use it, change its settings and break it, and whether ops bypass.
2. One shared access helper, every feature on it, one wording (Personal / Team / Public).
3. One set of lang keys for the "blocked" line.
4. Unit tests for the helper, GameTests for owner / teammate / stranger / op on the real blocks.

## The model (after this job)

`dev.restjack.draconicascension.team`:

- `TeamRules`: the pure rules and the `Scope` enum (Personal 0, Team 1, Public 2: the order the Rift Charger,
  Dislocator Pedestal and Rift channels already save). No Minecraft classes, so logic classes and unit tests use it.
- `TeamAccess`: the server side. `mayEdit(owner, player)` (settings), `seesAll` (names and positions),
  `allows(scope, owner, player, opsPass)` (use), `sameTeam`, `isOp`, and the shared lines `blocked(name)`,
  `blockedPersonal(name)`, `blocked(scope, name)`, `opsOnly()`.
- `Owned`: every owned block entity says who owns it (`accessOwner`, `accessOwnerName`) and its settings rule
  (`allowsEdit`).
- `TeamProtection` + `TeamConfig`: the optional break rule (`config/draconicascension-teams.toml`, off by default).

Who is on a team still comes from `RiftTeams`, in this order: FTB Teams when installed, else the vanilla scoreboard
team, else the built-in `/rift party` list. Ops are permission level 2 (the same check as the `/rift` admin commands).
`RiftTeams.mayEdit` / `seesAll` and `RiftLogic.mayEdit` stay as one-line delegates, so other branches that call them
keep working.

The rules:

- **Settings**: the owner, the owner's team, or an op. A block nobody owns yet (placed by a machine, a command or an
  old save) is open, and the first editor claims it.
- **Looking**: the same people see names, positions and lists; others get counts and status.
- **Use**, where a block has a choice: Personal (owner), Team (owner's team too), Public (anyone).
- **Break**: anyone, and claim or protection mods decide (as before). With `protectOwnedBlocks = true`: only who may
  change settings (owner, team, op).

## Audit (before -> after)

"Team" means the owner's team. "Changed" cells are what this job changed; everything else was already so.

| Block | Open the screen | Use | Change settings | Break | Ops bypass |
|---|---|---|---|---|---|
| Rift Vault (reference) | per scope | Personal / Team / Public | owner, team (scope: owner or op) | anyone | yes |
| Rift Crystal, Rift Meter | anyone (strangers see name and colour only) | channel scope Personal / Team / Public + allow list | owner, team, channel manager, op; moving channels: owner, team, op | anyone (switch: owner, team, op) | yes (as Manager) |
| Rift Charger | owner, team, op | "who it charges": Personal / Team / Public. **Changed**: team was FTB Teams only, now the shared team source | owner, team, op | anyone (switch) | settings yes; charging no. **Changed**: ops now see charger locations in the K page |
| Ward Crystal | anyone (other teams' wards hide position) | (protection, no use) | owner; team when Sharing is Team and the Owner lock is off; op. **Changed**: team was FTB Teams only | anyone (switch) | yes. **Changed**: ops may now change Sharing and the Owner lock (was owner only) |
| Field Crystal | anyone (read only) | (powers players around it) | owner, team, op | anyone (switch) | yes |
| Solar Crystal | owner, team, op (no screen for others) | - | owner, team, op | anyone (switch) | yes |
| Dislocator Pedestal | anyone (wheel says it can't be used) | Personal / Team (default) / Public. **Changed**: an op who is online may use any pedestal | owner, team, op | anyone (switch) | yes (use: **changed**) |
| Dislocator Tablet | its holder (item) | party portal: opener and their team | sync with a pedestal: the pedestal's settings rule | (item) | no (party portal) |
| Celestial Manipulator | anyone (menu) | server rule per tier: Public / Team / Operators only; the Team lock makes Public Team | Team lock: owner, team, op, single-player host | anyone (switch) | yes |
| Mob Grinder | anyone (menu) | - | owner, team, op; unowned is claimed | anyone (switch) | yes |
| Compact Generator | anyone (menu) | - | owner, team, op; unowned is claimed | anyone (switch) | yes |
| Draconic Sensor | anyone (read only; issue #9 hides names and the core from others) | - | owner, team, op | anyone (switch) | yes |
| Rift Magnet | anyone (read only) | (pulls items; skips other teams' claims and wards. **Changed**: ward owner's team from the shared source) | owner, team, op | anyone (switch) | yes |
| Compact Energy Core | anyone (read only) | - | owner, team, op | anyone (switch) | yes |
| Crystal Catalyst | anyone (counts only for others) | - | owner, team, op | anyone (switch) | yes |
| Fusion Conductor | anyone (menu) | - | owner, team, op. **Changed**: team from the shared source (was Draconic's TeamUtils + scoreboard) | anyone (switch) | yes |
| Core Monitor | anyone (menu) | - | **Changed**: owner, team, op (was owner and op only) | anyone (switch) | yes |

## Wording

| Where | Before | After |
|---|---|---|
| Rift channel visibility | Private / Team / Public | Personal / Team / Public |
| Dislocator Pedestal "Who can use it" (screen and Jade) | Private / Team / Public; Jade: owner only / owner's team / anyone | Personal / Team / Public |
| Rift Charger "Who may charge" | Only mine / My team / Anyone | Personal / Team / Public |
| Ward Crystal "Sharing (FTB Teams)" | Private / Team edits / Team views | "Sharing": Personal / Team / Team views |
| Celestial Manipulator rule | Anyone / Owner, team, operators / Operators only | Public / Team / Operators only |
| Celestial Manipulator toggle | Owner lock | Team lock (it always let the team in) |

Blocked lines, one set of keys (`msg.draconicascension.access.*`):

| Key | Text |
|---|---|
| `access.team` | This belongs to %s's team. |
| `access.personal` | This belongs to %s. |
| `access.ops` | Only operators can use this. |
| `access.someone` | the owner (when no name is saved) |

Every server-side refusal for settings now sends `access.team` (Field, Solar, Rift crystals, chargers, pedestals,
sensors, magnets, Compact Cores, Catalysts, Grinders, Generators, Fusion Conductors, Core Monitors, Celestial
Manipulators); a Personal pedestal or a Ward on Personal / Team views / Owner lock sends `access.personal`; a
Celestial on Operators only sends `access.ops`. Screens that refuse on their own (Field Crystal, Magnet, Compact Core,
Pedestal, Charger, Ward) call the same `TeamAccess.blocked`. Screen keys that are still built from a server code at run
time (`err.no_edit` and friends) stay, with the same words; `TeamWordingTest` checks they match.

## Config

`config/draconicascension-teams.toml` (server config, new):

| Key | Default | What |
|---|---|---|
| `teams.protectOwnedBlocks` | false | true: only the owner, their team or an op may break an owned DA block (the wrench pick-up too). |

No balance numbers in this job.

## Tests

- Unit: `TeamAccessTest` (the pure rules; the charger's accept, the pedestal's access, the Celestial rules and the Ward
  sharing for owner / teammate / stranger / op; the saved scope order), `TeamWordingTest` (the shared lines, the old
  keys use the same words, every scope picker says Personal / Team / Public).
- GameTests (`TeamGameTests`, 18): each of 14 owned blocks placed through its item by a FakePlayer: owner, teammate
  and op may change it, a stranger may not; the break switch off / on. Plus pedestal use (Team default), Celestial
  Team lock, the grinder's own setting path, and an unowned grinder claimed by its first editor. The team is a
  `/rift party` (FTB Teams is not on the GameTest server); the op is a FakePlayer with game-master permissions.

## Decided (Tower, 2026-12-05, needs Eli review)

1. The helper lives in a new `team` package (`TeamRules`, `TeamAccess`, `Owned`). `RiftTeams` stays the team source;
   its `mayEdit` / `seesAll` and `RiftLogic.mayEdit` are now one-line delegates (kept for other branches).
2. One team source everywhere: the Ward Crystal, the Rift Charger's "who it charges" and location privacy, the Rift
   Magnet's foreign-ward check and the Fusion Conductor used FTB Teams only (or Draconic's TeamUtils); now FTB Teams,
   then a scoreboard team, then a `/rift party`. Without FTB Teams, scoreboard teams and parties now count there.
   FTB Chunks claims are still checked against FTB teams (claims only exist with FTB).
3. Core Monitor: the owner's team may now change it (it was the only owned block where the team could not).
4. Ops: may now change a Ward's Sharing and Owner lock, see charger locations on the K page, and use any Dislocator
   Pedestal while online. Not changed: who a Rift Charger charges (an op is not charged by a stranger's Personal pad)
   and the tablet's party portal.
5. Who may open a screen is left per block (most are read-only to anyone; the Rift Charger and Solar Crystal refuse
   strangers at the screen). Changing that would lock blocks that were open, so it stays.
6. Wording only changes labels; saved values (0 / 1 / 2) and every save format are unchanged, so no migration.
7. The Ward keeps its third setting "Team views" (look only) and the Owner lock; they have no match elsewhere.
8. Breaking: behind `protectOwnedBlocks`, off by default. When on, the breaker must be the owner, their team or an op
   (the Ward's Sharing and a Rift crystal's channel managers don't count). The Rift Vault is not covered: its items live
   on the channel, so breaking a vault opens nothing.
9. Old message keys that are now unused were removed (`machine.not_owner`, `solar_crystal.not_owner`,
   `celestial.locked`, `celestial.ops_only`, `ward_crystal.reset_denied`, the Fusion Conductor's `not_owner`). The
   Rift Vault's own lock lines keep their keys but read the same ("This belongs to team %s." / "This belongs to %s.").
10. The Draconic Sensor's screen still calls `RiftTeams.mayEdit` in one line (the same rule) to keep the merge with
    `job/issue-9-sensor` easy.
11. The Compact Core and Core Monitor are not in the GameTests (no block item that sets an owner on place); they use
    the same `TeamAccess.mayEdit` call as the tested blocks.

## What to test in game

1. Two players in one FTB team (or one scoreboard team, or a `/rift party`), a third outside, an op.
2. Owner places a Field Crystal, Mob Grinder, Sensor and Pedestal. Teammate changes a setting: works. Stranger: the
   red line "This belongs to <owner>'s team." Op: works.
3. Pedestal set to Personal: the teammate walks into a portal and gets "This belongs to <owner>."
4. Ward Crystal with Sharing = Team, no FTB Teams, players in one scoreboard team: the teammate can paint chunks.
5. Rift Charger: the picker reads Personal / Team / Public; Team charges a scoreboard / party teammate.
6. Core Monitor: the owner's teammate can now change it.
7. Celestial Manipulator: the toggle reads "Team lock"; on, a stranger gets the red line.
8. Set `protectOwnedBlocks = true`: a stranger can't break an owned block (or wrench it); the teammate can.
