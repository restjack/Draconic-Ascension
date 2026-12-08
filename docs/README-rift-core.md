## Rift (DA 1.4.0): wireless power over channels

Rift moves OP over long distances on **channels**. A channel belongs to a player or a team and lives on the server, not in a block. Every block on it is listed on its **Network** page.

### Blocks and items

| Block / item | What it does |
|---|---|
| **Drake Rift Crystal** | The cheap way in: 4k OP/t, 500 blocks, same dimension. Crafted. (Called the Rift Gate in the first test builds; placed Gates turn into Drake crystals.) |
| **Wyvern / Draconic / Chaotic Rift Crystal** | 256k / 8M / 128M OP/t. Reach: 2,000 blocks / the whole dimension / anywhere. Only Chaotic crosses dimensions by itself. Made by Fusion: Drake → Wyvern → Draconic → Chaotic. Settings carry over. |
| **Creative Rift Crystal** | For pack makers and testing; no recipe. Its **Creative** page has a **Source / Void** switch. Source: unlimited power, no fee. Void: an energy trash can that destroys every OP it receives, as an output on its channel, from cables or blocks on its In sides (all of them by default), and from Draconic crystals linked to it; it also works without a channel. Its intake limit is a preset (1k to 1G OP/t, or Unlimited) or a typed value (`2.5M`, `10k`). The page shows intake now, the 10 s average, the peak and the total destroyed (both can be reset). The comparator reads the intake. (The Creative Rift Void Crystal became the Creative Rift Crystal in Void mode in #128; placed ones keep their settings.) |
| **Rift Meter** | Shows the channel's flow, store and members; a comparator reads the value you pick. Its alarm gives redstone (and a bell if you want) when the store is low, a member is offline, no source is left or the flow drops below a set amount. |
| **Compact Energy Core: Channel storage** | Switch it on in a core's screen and pick a channel: the core becomes that channel's store. Spare channel power fills it; Output crystals draw from it when no Input crystal is sending. |
| **Rift Dimensional Upgrade** | Right-click a Drake, Wyvern or Draconic crystal so it can cross dimensions, at a higher fee. |

### Look

Each crystal has a **portal ring** floating about a block above it, tilted and slowly turning: a Draconium rim around an End-portal starfield. While power moves, the starfield takes the channel colour and turns faster. When idle it is dim and slow. A beam drawn like Draconic's own crystal energy beam runs from the crystal into the centre of the ring and ends there. It is in the channel colour, brighter and wider with flow (8 steps). Thinner beams of the same kind link crystals on the same channel within 48 blocks. The **Sky beam** toggle on the Extras page turns off the crystal-to-ring beam, but the ring stays.

### How it works

- **Mode.** Input sends into the channel, Output takes from it, and Send + Receive does both. Send + Receive sends what is above half its buffer and fills up to half, so two of them never ping-pong.
- **Power in and out.** Link a crystal into a Draconic crystal network with the Crystal Binder, like a relay crystal (it takes as many links as a relay of its tier: 8 / 16 / 32 / 64). The Charger and Magnet also link straight to relay, wireless and I/O crystals (up to 4 links). Or set each side to Off, In (takes power from the block there) or Out (gives power to it) in the Sides picker. Cables only connect on In and Out sides.
- **Permission check.** An input crystal refuses a Draconic network that draws from blocks in another team's FTB claim.
- **Fee.** 2% next door, plus 0.5% per 1000 blocks up to 6%, and 8% across dimensions (x1.5 with the upgrade), then scaled by tier: Drake x1, Wyvern x0.75, Draconic x0.5, Chaotic x0.25, Creative free; a transfer pays the average of its two crystals. Server config can switch to a flat OP per tick instead. Fees are spent, so a loop of crystals always loses power.
- **Balancing.** Each channel picks Priority, Round-robin, Fill evenly or Lowest % first. An Overflow output only gets what is left. Several inputs are drained evenly.
- **Visibility and roles.** Visibility is Private (owner + allow list), Team or Public (anyone joins). Roles are Owner, Manager and Member; Blocked keeps one player off, even on a Team or Public channel.
- **Teams.** Teams come from FTB Teams if installed, else your vanilla scoreboard team, else `/rift party`. If a player leaves a team, their crystals stop and keep their settings.
- **Settings follow the crystal.** Breaking or Fusion-upgrading a crystal keeps its settings. Placed again, it rejoins its channel. Copy, Paste and Reset are on the Extras page; Shift-right-click with an empty hand also resets.
- **Extras.**
  - **Surge**: x2 rate for 10 s at +4% fee, then a 60 s cooldown.
  - **Chunk loading**: keeps the crystal's own chunk loaded for 5k OP/t. It is free where a Ward Crystal already loads that chunk.
  - **Sky beam**: the beam from the crystal into its portal ring, in the channel colour, brighter with more flow.
  - An Energy Core or pylon next to the crystal is filled and drawn freely, like any block on an In or Out side (the Reserve / Emergency limits were removed in #95).
- **Comparators.** Every Rift block has redstone control (ignore / with signal / without) and a comparator output.
- **Alerts.** A Rift Meter on the channel rings and gives a redstone signal when a member goes offline, the source is lost or the store runs low. (The crystal's chat alerts were removed in #95; chat from the Meter comes later, #96.)
- **Safety.** The engine handles one record per channel per tick, has a work limit per tick, and puts idle channels to sleep. An unloaded crystal is offline, and its power stays in it. A failed delivery goes back to the source. Saved data has a version number.

### Commands

`/rift help` lists the commands you may use. The full list, with the old forms that still work: [docs/ui/COMMANDS.md](ui/COMMANDS.md).

- `/rift stats` (admin): server load per channel.
- `/rift list`, `/rift show <channel>` (admin).
- `/rift set <channel> owner|visibility|name`, `/rift delete <channel>` (admin).
- `/rift party create|invite|accept|leave|show`: the built-in team list, used only without FTB Teams or a scoreboard team. `invite` sends an invite, and the player joins with `/rift party accept <leader>` within 5 minutes.
- `/rift prune <channel>` (ops): removes members whose block is not loaded. Real blocks join again when their chunk loads.

### For pack makers and other mods

- `dev.restjack.draconicascension.rift.api.RiftApi.channels()` lets other mods draw, feed, view and list channels and read their history.
- Events are posted on the NeoForge bus (`RiftEvent$ChannelCreated`, `$ChannelRemoved`, `$Membership`, `$CrystalState`, `$Flow`, `$ChannelLow`). In KubeJS:
  `NativeEvents.onEvent('dev.restjack.draconicascension.rift.api.RiftEvent$ChannelLow', e => ...)`.

Every number is in `[rift]` in `config/draconicascension-common.toml`. The guide pages are in the Draconic guide under Energy Transport, and the "?" button on every Rift screen opens them.
