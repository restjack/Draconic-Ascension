## Rift (DA 1.4.0): wireless power over channels

Rift moves OP over long distances on **channels**. A channel belongs to a player or a team and lives on the server, not in a block. Every block on it is listed on its **Network** page.

### Blocks and items

| Block / item | What it does |
|---|---|
| **Basic Rift Crystal** | The cheap way in: 4k OP/t, 500 blocks, same dimension. Crafted. (Called the Rift Gate in the first test builds; placed Gates turn into Basic crystals.) |
| **Wyvern / Draconic / Chaotic Rift Crystal** | 256k / 8M / 128M OP/t. Reach: 2,000 blocks / the whole dimension / anywhere. Only Chaotic crosses dimensions by itself. Made by Fusion: Basic → Wyvern → Draconic → Chaotic. Settings carry over. |
| **Creative Rift Crystal** | Unlimited power, no fee. For pack makers and testing. |
| **Creative Rift Void Crystal** | A creative energy trash can for testing: it destroys every OP it receives. It takes power as an output on its channel, from cables or blocks on its pull sides (all of them by default), and from Draconic crystals linked to it. It also works without a channel. Its intake limit is a preset (1k to 1G OP/t, or Unlimited) or a typed value (`2.5M`, `10k`). Its screen shows intake now, the 10 s average, the peak and the total destroyed (both can be reset). The comparator reads the intake. It has no recipe. |
| **Rift Relay** | While online, cuts the long-distance and cross-dimension part of the channel's fee by 25%. Up to 3 relays count. |
| **Rift Cell** | The channel's own store (256M OP each). Spare power fills it, and outputs draw from it when the inputs stop. It keeps its energy when broken. |
| **Rift Alarm** | Rings a bell and gives a redstone signal when the store is low, a member is offline, or the channel has no source. |
| **Rift Meter** | Shows the channel's flow, store and members. A comparator reads the value you pick. |
| **Rift Dimensional Upgrade** | Right-click a Basic, Wyvern or Draconic crystal so it can cross dimensions, at a higher fee. |
| **Rift Keystone / Rift Key** | Issue a Key from a public channel's page. Whoever right-clicks the Key joins the channel. Revoke turns every Key off. |
| **Rift Binder** | A Crystal Binder that also opens a Rift crystal's network page from anywhere. |

### Look

Each crystal has a **portal ring** floating about a block above it, tilted and slowly turning: a Draconium rim around an End-portal starfield. While power moves, the starfield takes the channel colour and turns faster. When idle it is dim and slow. A beam drawn like Draconic's own crystal energy beam runs from the crystal into the centre of the ring and ends there. It is in the channel colour, brighter and wider with flow (8 steps). Thinner beams of the same kind link crystals on the same channel within 48 blocks. The **Sky beam** toggle on the Extras page turns off the crystal-to-ring beam, but the ring stays.

### How it works

- **Mode.** Input sends into the channel, Output takes from it, and Send + Receive does both. Send + Receive sends what is above half its buffer and fills up to half, so two of them never ping-pong.
- **Power in and out.** Link a crystal into a Draconic crystal network with the Crystal Binder, like a relay crystal. Or set each side to Push, Pull or Off. Cables only connect on push and pull sides.
- **Permission check.** An input crystal refuses a Draconic network that draws from blocks in another team's FTB claim.
- **Fee.** About 2% next door, plus 0.5% per 1000 blocks up to 6%, and 8% across dimensions (x1.5 with the upgrade). Server config can switch to a flat OP per tick instead. Fees are spent, so a loop of crystals always loses power.
- **Balancing.** Each channel picks Priority, Round-robin, Fill evenly or Lowest % first. An Overflow output only gets what is left. Several inputs are drained evenly.
- **Visibility and roles.** Visibility is Private, Team or Public. Roles are Owner, Manager, Member, Send only, Receive only and Viewer.
- **Teams.** Teams come from FTB Teams if installed, else your vanilla scoreboard team, else `/rift party`. If a player leaves a team, their crystals stop and keep their settings.
- **Settings follow the crystal.** Breaking or Fusion-upgrading a crystal keeps its settings. Placed again, it rejoins its channel. Copy, Paste and Reset are on the Extras page; Shift-right-click with an empty hand also resets.
- **Extras.**
  - **Surge**: x2 rate for 10 s at +4% fee, then a 60 s cooldown.
  - **Chunk loading**: keeps the crystal's own chunk loaded for 5k OP/t. It is free where a Ward Crystal already loads that chunk.
  - **Sky beam**: the beam from the crystal into its portal ring, in the channel colour, brighter with more flow.
  - **Energy Core**: a core or pylon next to the crystal follows Reserve (only send while the core is above X%) and Emergency (only fill it below Y%).
- **Wireless redstone.** A crystal can send its redstone signal over the channel or give out the channel's signal.
- **Comparators.** Every Rift block has redstone control (ignore / with signal / without) and a comparator output.
- **Alerts.** You get a chat line when an output runs dry, a member goes offline, the channel loses its source, or someone joins. Each player can mute each type on the Extras page.
- **Safety.** The engine handles one record per channel per tick, has a work limit per tick, and puts idle channels to sleep. An unloaded crystal is offline, and its power stays in it. A failed delivery goes back to the source. Saved data has a version number.

### Commands

- `/rift stats` (admin): server load per channel.
- `/rift list`, `/rift inspect <channel>` (admin).
- `/rift set <channel> owner|visibility|name|delete` (admin).
- `/rift party create|add|leave|list`: the built-in team list, used only without FTB Teams or a scoreboard team.

### For pack makers and other mods

- `dev.restjack.draconicascension.rift.api.RiftApi.channels()` lets other mods draw, feed, view and list channels and read their signal or history.
- Events are posted on the NeoForge bus (`RiftEvent$ChannelCreated`, `$ChannelRemoved`, `$Membership`, `$CrystalState`, `$Flow`, `$ChannelLow`, `$Signal`). In KubeJS:
  `NativeEvents.onEvent('dev.restjack.draconicascension.rift.api.RiftEvent$ChannelLow', e => ...)`.

Every number is in `config/draconicascension-rift.toml`. The guide pages are in the Draconic guide under Energy Transport, and the "?" button on every Rift screen opens them.
