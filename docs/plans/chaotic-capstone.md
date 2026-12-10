# Chaotic capstone: the Rift Nexus (#12)

Status: part 1 built on `ui/12-chaotic-capstone`, behind the feature switch `riftNexus` (off). The owner said go on
2026-12-10 and to pick the suggested answer for every open question; the picks are listed at the end.

## Goal

Most DA features end at a Chaotic tier with bigger numbers. The capstone is one endgame block that pulls the mod
together and gives a goal: the **Chaotic Rift Nexus**. While it runs and its upkeep is paid, every dimension's Rift
networks of its owner (and the owner's team) act as one: power, Vaults and Tanks reach across dimensions as if they
were all in the same world.

## What exists today (the limits the Nexus lifts)

| Network | Today, across dimensions | Code |
|---|---|---|
| Rift power | Only Chaotic (and Creative) crystals cross; lower tiers need the Dimensional Upgrade (fee x1.5). | `RiftLogic.reaches`, `RiftLogic.feePct` |
| Vaults (Tablet) | A tablet opens a vault in another dimension only at Chaotic reach, for 4x the open cost. | `RiftTabletLogic.tabletRefusal`, `cost` |
| Vaults (Terminal) | Only channels with a vault in the terminal's own dimension. | `RiftTabletLogic.terminalRefusal` |
| Tanks | Drake and Wyvern tank channels are split per dimension; Draconic and Chaotic tanks pay OP per mB away from the channel's home dimension. | `TankTile.channelKey`, `TankTile.away` |

## What it does (part 1)

While **linked** (switch on, link turned on, upkeep paid this second):

1. **Power.** Every Rift channel owned by the Nexus owner, or owned by the owner's team, reaches across dimensions
   at every tier, with no Dimensional Upgrade. A pair in two dimensions pays the normal cross-dimension fee (8%,
   times the tier factor), never the upgrade's x1.5. Reach inside one dimension is unchanged.
2. **Vaults.** The owner and the owner's team open their vaults in other dimensions from any Vault Tablet tier for
   the same-dimension cost, and a Vault Terminal lists and opens them in every dimension. "Their vaults" = Personal
   channels of a covered player, Team channels of a covered team, and Public channels opened by a covered player.
3. **Tanks.** Draconic and Chaotic tanks on a covered channel pay no OP per mB away from home.

Not in part 1 (follow-ups): joining the split Drake / Wyvern tank stores of each dimension into one (that would move
which store a tank sees, so it needs its own migration plan); Rift Chargers' Link Cards; a Monitor / Network Map line.

## Block, not multiblock

One block, `draconicascension:chaotic_rift_nexus` ("Chaotic Rift Nexus"). A multiblock adds a structure check to
every load and a lot of art for little gain; one block is cheap, easy to move and easy to test. It is the only tier
(the capstone is Chaotic by definition), so no tier family.

## Cost

Fusion, Chaotic tech level, 2,000,000,000 OP (Draconic's fusion cap; the Chaotic Rift Crystal costs the same):

- Catalyst: **Chaotic Rift Crystal** (ties it to the Rift).
- Ingredients: 2 Chaotic Cores, 2 **Chaos Shards**, 2 Large Chaos Fragments, 1 Dragon Heart.

The **Guardian gate** is the Chaos Shard: the only reward of the Chaos Guardian fight (from the Chaos Crystal broken
after the kill). The Chaos Crop can grow more, but its seeds need Large Chaos Fragments, so a kill comes first.

## Upkeep and buffer

- Upkeep **250,000 OP/t** (5M OP a second) while linked. That is far above any other DA block (a Chaotic Link Card
  is 4,000 OP/t) and needs a Reactor or a large generator farm: the "large OP upkeep" of the issue.
- Buffer **300,000,000 OP** (one minute of upkeep). Filled through any side (OP or FE), e.g. by a Rift Crystal set to
  Out next to it, a Compact Energy Core, or cables.
- Paid once a second: 20 x upkeep is taken at once; no work at all in the other 19 ticks.
- All three numbers are server config (`[riftNexus]` in `draconicascension-server.toml`).

## When the upkeep fails (no data loss, ever)

- The buffer holds less than one second of upkeep: the Nexus **pauses**. It takes nothing, the link drops at once,
  and every network goes back to its normal rules. Nothing is moved, deleted or re-keyed: channels, members, vault
  items, tank fluids, tablet pairs and the Nexus's own OP all stay. A vault in another dimension simply can't be
  opened from afar until the link is back; its items are still there.
- It **starts again by itself** once the buffer holds 5 seconds of upkeep (no flapping on the edge).
- The link state is never saved. After a restart or a chunk load the Nexus decides again within a second.
- Broken: the block keeps its OP in the item (like other DA machines); the link drops.

## Team rules

- The placer is the owner (the shared owner model, `team.Owned`). Owner, team and operators may change it.
- It covers the owner's own channels and the channels of the owner's team (FTB Teams, a scoreboard team or a /rift
  party, as `RiftTeams` decides). A teammate's personal channels are not covered: they build their own.
- One working Nexus per owner. A second one of the same owner shows "Standby" and takes no upkeep; it takes over if the
  first stops.
- The link only runs while the Nexus's chunk is loaded. The guide says how to keep it loaded (a Rift Crystal with
  chunk loading in the same chunk). It does not load chunks itself (pick 5).

## Performance

- No world walks. Each loaded Nexus does its upkeep once a second and puts one entry into a small static list
  (`NexusLinks`, owner + team + place), removed when it pauses, breaks or unloads, cleared on server stop.
- The checks in the Rift engine, the vault remote and tanks are a look-up in that list (a handful of entries) once per
  channel per plan, never per block.
- The screen's counts (covered power / vault / tank channels) are counted once every 5 seconds while linked, over the
  saved channel lists, not the world.

## Screen (flat look, style guide 1b)

Title only; energy bar on the left; a **Link** switch (On / Off: off pauses it by hand and takes no upkeep); a stats
card (`StatRows`): upkeep, the buffer lasts, covers (owner, team), power / vault / tank channels covered; the soft
status box (Linked, Paused: no power, Standby, Off, Switch off on this server). Side column: Settings (theme) and Info
(owner, upkeep, resume rule, what it covers, Guide). No slots, so no inventory.

## Feature switch

`riftNexus` in `[features]`, **off**. Off: the recipe doesn't load, and a placed Nexus does nothing (status "Switched
off on this server"), takes no upkeep and links nothing. Old saves: nothing of theirs changes (a new block, and the
networks' rules only change while a Nexus is linked).

## Where it shows

Jade (state, OP, upkeep, owner), JEI info page, GuideME page `endgame/rift_nexus.md` (+ the Endgame table row),
an invisible quest in the Draconic Ascension chapter, wiki `docs/wiki/rift-nexus.md`, screen export shots.

## Tests

- Unit: `NexusLogicTest` (state choice, resume rule, upkeep maths, who is covered), `RiftLogic` linked fees and reach.
- GameTests (`NexusGameTests`): linking two dimensions' channels (a Drake channel's Overworld and Nether ends reach
  each other only while linked), upkeep drain (OP taken once a second), upkeep failure (link pauses, channel, members
  and OP kept, starts again when fed), switch off (no link, no drain).

## Art needs (PC hub)

Placeholder: the block uses DA's own Chaotic textures (the Chaotic Rift Rune Stone faces). Wanted: a Nexus model
(a dark pillar with a slow-turning chaos core), a "linked" glow, an item icon, the GUI is code only.

## Picked for the owner

| Question | Picked | Other options |
|---|---|---|
| 1. Block or multiblock | One block | A 3x3x3 multiblock with a core |
| 2. Guardian gate item | Chaos Shard (the fight's reward) | A new "Guardian Heart" drop added by the respawn feature; a kill counter on the player |
| 3. Upkeep / buffer | 250k OP/t, 300M OP buffer, paid once a second | 1M OP/t; upkeep per covered channel |
| 4. Cross-dimension fee while linked | Normal cross fee (8%), no upgrade x1.5 | Same-dimension fee; no fee |
| 5. Chunk loading | Not by itself | Loads its own chunk while linked |
| 6. Who it covers | Owner's and owner's team's channels | Every team member's personal channels too |
| 7. Drake / Wyvern tanks | Unchanged in part 1 | Merge per-dimension stores while linked (needs a migration) |
| 8. Several Nexuses | One working per owner, others Standby | One per team; any number |
| 9. Resume rule | Again at 5 s of upkeep in the buffer | Again at 1 s; by hand only |

## Checklist for the issue

- [x] Design (cost, upkeep, what it unlocks): this file
- [x] Block, recipe, effects (power, vaults, tanks), screen, Jade, JEI
- [x] Guide page, quest, wiki source
- [x] Config switch (`riftNexus`, off) and server numbers (`[riftNexus]`)
- [ ] In-game check and balance against the pack (upkeep vs. a Reactor)
- [ ] Final art (model, glow, icon)
- [ ] Follow-ups: Drake / Wyvern tank merge, Link Cards, Network Map line
