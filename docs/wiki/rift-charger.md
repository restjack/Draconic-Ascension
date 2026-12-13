# Rift Charger and Link Card (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `riftCharging`; the full
in-game page is `assets/draconicevolution/guides/draconicevolution/guide/energy_network/rift_charger.md`. Numbers are
the defaults in `[riftCharging]` of `config/draconicascension-server.toml` (a copy in `<world>/serverconfig/` overrides
it for that world).

## Rift Charger

Wireless charging for players, on top of the Rift channels. Four tiers; each keeps what the tiers below it do.

| Tier | Charges | Per player | Total | Buffer | Area reach | Link Cards |
|---|---|---|---|---|---|---|
| Drake | players standing on the pad | 32k OP/t | 32k OP/t | 1M OP | - | - |
| Wyvern | + everyone allowed inside its area | 64k OP/t | 128k OP/t | 4M OP | 8 blocks | - |
| Draconic | + players with a paired Link Card, same dimension | 1M OP/t | 4M OP/t | 64M OP | 16 blocks | 8 |
| Chaotic | + players with a paired Link Card, any dimension | 16M OP/t | 64M OP/t | 1G OP | 32 blocks | 32 |

- **Crafting**: the Drake charger is crafted from DE's **Energy Transfuser**; Wyvern, Draconic and Chaotic by Fusion,
  each from the tier below. Breaking it keeps its settings on the item, and the Fusion upgrade carries them over.
- **Creative Rift Charger**: no recipe; Chaotic reach and rates, and it charges for free (no power, no fee, no upkeep).
- **Item slots**: four, as on the Transfuser. Each is set to **Charge** (the charger charges the item) or **Discharge**
  (the item's power fills the charger). Pipes and hoppers put items in and take them out when done. Each slot moves up
  to the tier's per-player rate (`itemSlotRate`).
- **Power**: Draconic relay, wireless or I/O crystals linked with the Crystal Binder (up to 4 links), cables next to it,
  items in its discharge slots, or a **Rift channel** picked in its screen.
- **Fee**: the Rift channel rule (`feeModel = RIFT`). Power from its own buffer pays one Rift hop from the charger to
  the player at the charger's tier, so higher tiers pay less; the `playerCharge` multiplier (x1.5, in `[rift.fee]` of
  `draconicascension-common.toml`) applies. Power drawn live from a channel pays the channel's own fee. A player in
  another dimension pays the cross-dimension hop. The screen's status box shows the fee. `feeModel = FLAT` brings back
  the old 10% (+15% across dimensions).
- **Upkeep**: pad and area need no card and no upkeep. Each paired Link Card costs upkeep while its owner is online:
  1,000 OP/t (Draconic) or 4,000 OP/t (Chaotic).
- **Area** (Wyvern and up): a box set with radius and offset per axis, like the Rift Magnet, with copy, paste and reset.
  A new charger starts 4 blocks out on every side. **Show area** outlines it in the world.
- **Who may charge**: Personal (only the owner), Team or Public. It applies to the pad, the area and paired cards.
- **Control tab**: Always on, With signal, Without signal, Always off. When off it charges nobody and no item and pays
  no upkeep; cables and discharge slots still fill it.
- The owner can name it (the name shows in alerts and players' charger lists) and choose whether paired players outside
  the team see where it is.

## Link Card

- Personal: **right-click the air** to bind a blank card to yourself. A card bound to someone else only tells you whose
  it is.
- **Pair it**: right-click a Draconic or Chaotic charger with it (a blank card binds to you first). Keep it anywhere in
  your inventory or in a Curios slot: it charges only you. Pairing at another charger moves it there.
- The tooltip shows whose it is, its code and where it is paired.
- The charger's screen lists every paired card: owner, state (Charging, Ready, Not carried, Offline, Refused), OP/t in
  the last second, Primary or Backup with its failover priority, and **Revoke** (that card must be paired again).

## Backup power

Several chargers can reach you: pads and areas you stand in, and every charger your card is paired at. Each card is a
**Primary** or a **Backup** with a failover priority (0 to 9). Primaries are tried before Backups, then higher numbers
first; Backups only cover what the Primary can't. Only the charger that sends pays the fee. When your charging switches
to a backup, comes back or stops, you get a chat line and a toast (the charger's owner too, if the server turns on
`alertChargerOwner`).

## Charging page (key K)

Press **K**, or **My charging page** on a charger's screen.

- Groups on or off: Armor, Curios, Offhand, Hotbar, Main inventory.
- **Pin** slots by clicking them in the grid; with pins set, only pinned slots charge.
- **Charging order**: armor first, Curios first, held items first, or inventory first.
- **Only charge below X%**, **Skip batteries** (batteries and capacitors; on by default, a server can force it with
  `forceSkipBatteries`), **Pause all** (card upkeep still runs).
- **Your chargers**: each charger your cards are paired with, its state (Active, Standby, Offline, No power, Out of
  reach, Card refused, Card not carried), Primary / Backup, priority and a **Locate** eye. You see where a charger is
  only if you own it, share its team, or its owner allows it; otherwise just its dimension.
- **Revoke all my cards** stops every Link Card bound to you so far.

## Curios

Optional. With Curios installed, Curios slots can be charged and pinned, and a Link Card in a Curios slot counts.
