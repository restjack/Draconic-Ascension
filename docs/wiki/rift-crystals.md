# Rift Crystals (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `rift`; the full in-game
pages are `assets/draconicevolution/guides/draconicevolution/guide/energy_network/rift_crystal.md`, `rift_channels.md`
and `rift_network.md`. Numbers are the defaults in `[rift]` of `config/draconicascension-common.toml`.

## Rift Crystals

A Rift Crystal moves OP without wires over a **channel**. A channel belongs to a player or a team and lives on the
server, not in a block. Every block on it is listed on its **Network** page.

| Tier | Rate cap | Reach | Crosses dimensions | Fee multiplier | Links (Crystal Binder) |
|---|---|---|---|---|---|
| Drake | 4,096 OP/t | 500 blocks | with the upgrade | x1 | 8 |
| Wyvern | 256k OP/t | 2,000 blocks | with the upgrade | x0.75 | 16 |
| Draconic | 8M OP/t | the whole dimension | with the upgrade | x0.5 | 32 |
| Chaotic | 128M OP/t | anywhere | yes | x0.25 | 64 |
| Creative | no real cap | anywhere | yes | free | 64 |

- Drake is crafted. Wyvern, Draconic and Chaotic are made by Fusion from the tier below; the settings carry over.
- A crystal's buffer holds 2 ticks of its rate (`bufferTicks`), so a Drake holds 8,192 OP. The channel's real store is
  a Compact Energy Core (below).

### Creative Rift Crystal

For pack makers and testing; no recipe, no fee, Chaotic reach. Its **Creative** page has a **Source / Void** switch.

- **Source**: endless power. As an input it fills its channel; its Out sides feed the blocks next to it.
- **Void**: an energy trash can. It destroys every OP it gets: as an output on its channel, from cables or blocks on its
  In sides (all sides when none is set), and from Draconic crystals linked to it. It also works without a channel.
- Void intake limit: a preset (1k to 1G OP/t, or Unlimited) or a typed value (`2.5M`, `10k`). The page shows the intake
  now, the 10 s average, the peak and the total destroyed (peak and total can be reset). A comparator reads the intake.
- An old Creative Rift Void Crystal loads as this crystal in Void mode, with its settings.

## Watching a channel: the Monitor

The Rift Meter is gone: the **Monitor** watches a Rift channel now, and old Meters became Monitors set to their channel,
with their alarms. On a channel it shows the store, flow and members online; a comparator reads the store, the flow out
or the members online (you pick). Its alarm rings (chat, toast, sound, bell, redstone) when the store runs low, the
flow out drops below a set amount, a member is offline or no source is left; "Someone joined" is an extra alert. See
the Monitor page (`energy_core/core_monitor.md`).

## Compact Energy Core as the channel store

Turn on **Channel storage** in a Compact Energy Core's screen and pick a channel: the core becomes that channel's store
(see the Compact Energy Core card).

## Rift Dimensional Upgrade

Crafted. Right-click a placed Drake, Wyvern or Draconic crystal with it (you must be able to edit the crystal) so it
can cross dimensions. Used up. Its cross-dimension fee is x1.5 (`upgradeMultiplier`).

## Look

- The crystal floats above its slab in its tier colour (Drake cyan, Wyvern violet, Draconic orange, Chaotic red,
  Creative pink), with soft light veins in that colour drifting slowly up it. "Animated crystals" in
  `draconicascension-client.toml` turns this off for slow computers or shader packs.
- A **portal ring** floats just above it, tilted and slowly turning: a graphite rail with a glowing cyan channel around
  an End-portal starfield. The starfield takes the channel colour and turns faster and brighter with flow; idle it is
  dim and slow.
- While power moves, a beam drawn like Draconic's crystal beam runs from the crystal into the centre of the ring, in the
  channel colour, brighter and wider with flow (8 steps). Thinner beams link crystals on the same channel within 48
  blocks. The **Sky beam** switch on the Settings page turns the crystal-to-ring beam off; the ring stays.
- A small glow in the crystal's core shows its state: steady while it runs, pulsing amber when it is short of power,
  none when it is off.
- Seen up to 128 blocks away.

## How channels work

- **Mode** (Link page): **Input** sends into the channel, **Output** takes from it, **Send + Receive** does both. Send +
  Receive sends what is above half its buffer and fills up to half, so two of them never ping-pong. Only the crystal's
  owner, their team or an op can move it to another channel.
- **Power in and out**: link the crystal into a Draconic crystal network with the Crystal Binder, like a relay of its
  tier. Or open **Sides** and set each side to Off, In (takes power from the block there) or Out (gives power to it).
  An Energy Core or pylon next to it works like any other block on a side.
- **Claims**: an input crystal refuses a Draconic network that draws from blocks in another team's FTB claim.
- **Fee**: 2% next door, plus 0.5% per 1,000 blocks, at most 6% in one dimension; 8% across dimensions (x1.5 with the
  upgrade). Then times the tier multiplier, the average of the two crystals (a Creative crystal at either end makes it
  free). Surge adds 4%. Fees are spent, so a loop of crystals always loses power. A server can use a flat fee instead
  (`model = FLAT`: 100 OP/t in one dimension, 400 OP/t across, per sending pair).
- **Balancing** (per channel): Priority, Round-robin, Fill evenly or Lowest % first. **Priority** (-99 to 99, Flow
  page) fills higher numbers first; it counts only with Priority balancing, and always among Overflow outputs. An
  **Overflow** output only gets what is left. Several inputs are drained evenly. The channel store feeds outputs only
  after the crystals run dry, and what the crystals have left fills the store.
- **Visibility and roles**: Personal (owner and the allow list), Team (the owner's team too) or Public (anyone joins).
  Roles: Owner, Manager, Member; **Blocked** keeps one player off, even on a Team or Public channel. At most 256 players
  with a role per channel. A player may own 8 channels, a team 16.
- **Teams**: FTB Teams if installed, else your vanilla scoreboard team, else `/rift party`. A crystal whose owner loses
  access (for example leaves the team) stops and keeps its settings.
- **Settings follow the crystal**: breaking it or upgrading it by Fusion keeps its settings; placed again, it rejoins
  its channel. Copy, Paste and Reset are on the Settings page; Shift-right-click with an empty hand also resets.
- **Extras**:
  - **Surge** (side button): x2 rate for 10 s at +4% fee, then a 60 s cooldown.
  - **Keep chunk loaded** (Settings page): 5,000 OP/t from the crystal's buffer, paid once a second, so the buffer must
    hold 100,000 OP (not a Drake). Free where a Ward Crystal already loads the chunk. At most 16 chunks per player
    (`chunkLoadingPerPlayer`).
- **Redstone and comparators**: the shared **Control** tab: Always on, With signal, Without signal, Always off. A stopped
  crystal says "Off" or "Waiting for redstone". A comparator reads the buffer fill or the flow (Settings page).
- **Alerts**: put a Monitor on the channel (above). Crystals send no chat alerts.
- **Safety**: the engine has a work limit per server tick (4,000) and puts a channel that moved nothing for 40 ticks to
  sleep (checked once a second). An unloaded crystal is offline and its power stays in it. Power that can't be
  delivered goes back to its source. Saved data has a version number. A server can log who joined, left or changed a
  channel (`[auditLog] riftChannels`, off by default); there is no channel log on screen.

## Commands

`/rift help` lists the commands you may use. Full list, with the old forms that still work:
[COMMANDS.md](../ui/COMMANDS.md).

| Command | Who | What |
|---|---|---|
| `/rift stats` | op | server load per channel |
| `/rift list`, `/rift show <channel>` | op | every channel; one channel's owner, visibility, flow, store and members |
| `/rift set <channel> owner\|visibility\|name ...`, `/rift delete <channel>` | op | change or delete a channel |
| `/rift prune <channel>` | op | drop members whose block is not loaded now (real blocks join again when their chunk loads) |
| `/rift party create\|invite\|accept\|leave\|show` | anyone | the built-in team list, only without FTB Teams or a scoreboard team; an invite lasts 5 minutes |

## For pack makers and other mods

- `dev.restjack.draconicascension.rift.api.RiftApi.channels()`: draw from and feed a channel (the fee is applied for
  you), view one channel, list the channels a player may see or every channel, check who may draw or feed, and read the
  last 60 s of flow.
- Events on the NeoForge bus, on the server thread: `RiftEvent$ChannelCreated`, `$ChannelRemoved`, `$Membership`,
  `$CrystalState`, `$Flow` (once a second per channel that moved power) and `$ChannelLow` (reason `source` or `dry`).
  In KubeJS:
  `NativeEvents.onEvent('dev.restjack.draconicascension.rift.api.RiftEvent$ChannelLow', e => ...)`.
