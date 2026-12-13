# Rift Magnet (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `gadgets` (shared with the
Compact Energy Core, on by default); the full in-game page is
`assets/draconicevolution/guides/draconicevolution/guide/energy_network/rift_magnet.md`. Numbers are the defaults in
`[riftMagnet]` of `config/draconicascension-common.toml`.

## What it is

Pulls dropped items and XP orbs from a box around it into an 18-slot buffer and an XP tank.

| Tier | Reach | XP tank | Energy buffer | Upkeep (full box) |
|---|---|---|---|---|
| Drake | 4 blocks | 10,000 points | 250k OP | 128 OP/t |
| Wyvern | 8 blocks | 50,000 points | 1M OP | 256 OP/t |
| Draconic | 16 blocks | 250,000 points | 4M OP | 1,024 OP/t |
| Chaotic | 32 blocks | 1,500,000 points | 16M OP | 3,072 OP/t |

## Area box

- Set like the Field Crystal's: **Rad** (radius) and **Off** (offset) for X, Y and Z, with -/+ buttons (Shift: 10 at a
  time) or a typed number. No edge of the box may be more than the tier's reach from the magnet. A new magnet starts with
  the full cube.
- **Settings** side tab: **Copy** / **Paste** move a box between magnets, **Reset** goes back to the full cube, and
  **Show area** draws the box's outline in the world and sends the antenna's pulses out to its edge. With Show area off,
  neither shows.
- A magnet saved before the box existed keeps its old range as a cube.

## Power

- **Upkeep** every tick while it runs, plus **200 OP per item** and **100 OP per XP point** pulled in. The upkeep is
  256 OP/t times the tier (Drake 1/2, Wyvern 1, Draconic 2, Chaotic 3) times the reach / 8 (at least 1), for the full
  box. A smaller box pays its share of the full cube's volume (at least 1 OP/t). Switched off, or stopped by redstone,
  it pays nothing.
- Power comes from a cable on any face (OP or FE), from up to 4 Draconic relay, wireless or I/O crystals linked to it
  with the **Crystal Binder**, or from a **Rift channel** picked on its screen (the list shows the channels you may draw
  from). Channel power counts the magnet as a Rift crystal of its own tier for reach and fees.
- Nothing can take energy back out of it.

## Filter

Off, allow list or deny list. Type an item id (`minecraft:cobblestone`), a whole mod (`@create`) or an item tag
(`#c:ores`). The hand button adds the item in your main hand; right-click it to pick the item's mod or one of its tags
instead, Shift-click adds its mod. Up to 32 entries.

## Items and XP

- **Pull items** and **Pull XP** switch each part on or off.
- **XP:** the shared XP panel takes levels from the tank or stores yours in it (click 1 level, Shift 10, Ctrl all).
  Pumps and pipes can pull it as liquid XP (20 mB per point) when another mod adds a liquid XP in the `c:experience`
  tag.
- **Output:** set sides to **Out** in the **Sides** side tab and the buffer goes into the chest or pipe there (up to 64
  items per side every half second). Hoppers and pipes may also take from any side. **Take the buffer** moves it into
  your inventory.
- Items a player threw in the last 3 seconds are left alone, so you can drop things next to it.

## Claims and wards

The server key `respectClaims` (on by default) decides for every magnet; there is no switch on the magnet. On: it leaves
items and XP alone in another team's FTB Chunks claim or active Ward Crystal area, and a magnet with no owner leaves
every claimed or warded chunk alone. The Info window says the rule; when the server turns it off, the status box says
"Claims not checked".

## Control, comparator, status

- **Control** side tab: Always on, With signal, Without signal or Always off. The **Magnet on** switch on the screen
  turns it off as well.
- **Comparator:** how full the item buffer is (slots used), not the XP tank.
- The status box (and Jade) says what it is doing: pulling, buffer full, switched off, stopped by redstone, or no power.
- Only the owner, the owner's team or an operator can change it. A magnet with no owner goes to the first player who
  changes it.

## Breaking and upgrading

Breaking it keeps the settings, XP and energy on the item; the item buffer drops. The Fusion upgrade (the tier below as
the catalyst) keeps all of it too.

## Recipes

| Tier | How |
|---|---|
| Drake | Crafting table: Draconic's Magnet in the middle, a Draconium Core on each side, Draconium Ingots in the corners, Hoppers above and below |
| Wyvern | Fusion on the Drake magnet: 2 Wyvern Cores, 1 Wyvern Energy Core, 2 Hoppers, 1 Eye of Ender |
| Draconic | Fusion on the Wyvern magnet: 2 Awakened Cores, 2 Draconic Energy Cores, 2 Nether Stars |
| Chaotic | Fusion on the Draconic magnet: 2 Chaotic Cores, 2 Chaotic Energy Cores, 2 Large Chaos Fragments |

## ComputerCraft

With CC: Tweaked installed it is a `rift_magnet` peripheral: state, on / off, the box (`setBox` takes radius X, Y, Z and
an optional offset; `setRange` sets a cube), energy, XP, buffer, stats, filter, and Rift channels as the magnet's owner
sees them. The method list is on the [ComputerCraft](computercraft.md) page.

## Config

In `config/draconicascension-common.toml`. Changes apply when the file is saved, except `energyBuffer` (world or server
restart). On a server, players see the server's numbers in tooltips.

Per tier (`[riftMagnet.drake]` to `[riftMagnet.chaotic]`):

| Key | Drake | Wyvern | Draconic | Chaotic |
|---|---|---|---|---|
| `range` | 4 | 8 | 16 | 32 |
| `xpTank` | 10,000 | 50,000 | 250,000 | 1,500,000 |
| `energyBuffer` | 250,000 | 1,000,000 | 4,000,000 | 16,000,000 |

Shared (`[riftMagnet]`):

| Key | Default | What |
|---|---|---|
| `upkeepPerTick` | 256 | Upkeep base, see Power |
| `opPerItem` | 200 | OP per item pulled in |
| `opPerXp` | 100 | OP per XP point pulled in |
| `throwDelayTicks` | 60 | Ticks (3 s) before a thrown item may be pulled |
| `pullIntervalTicks` | 5 | Ticks between pulls |
| `respectClaims` | true | Leave other teams' claims and wards alone |
