## Rift charging (DA 1.4.0)

(Same text as the Rift charging section of the main README.)

Wireless charging for players, on top of the Rift channel system. Every number below is a starting value in the
**server config** `world/serverconfig/draconicascension-rift-charging.toml`.

### Rift Charger

A pad in four tiers. Each tier keeps what the tiers below it can do.

| Tier | Charges | Per player | Total | Link Cards |
|---|---|---|---|---|
| Basic | Players standing on the pad | 32k OP/t | 32k OP/t | - |
| Wyvern | + everyone allowed inside its area (box up to 8 blocks out) | 64k OP/t | 128k OP/t | - |
| Draconic | + players with a paired Link Card, whole dimension (area up to 16) | 1M OP/t | 4M OP/t | up to 8 |
| Chaotic | + players with a paired Link Card, any dimension (area up to 32) | 16M OP/t | 64M OP/t | up to 32 |

- **Power:** cables next to it, a battery or capacitor in its **discharge slot**, or a **Rift channel** it draws from
  (picked in its screen). Its **charge slot** charges any item put in it.
- **Cost:** a charging fee (10%) on power from its own buffer; power drawn live from a channel pays the channel's own
  fee instead, never both. Charging across dimensions (Chaotic) adds 15%. Pad and area charging need no card and no
  upkeep. Each paired Link Card costs **upkeep** while its owner is online: 1,000 OP/t (Draconic), 4,000 OP/t (Chaotic).
- **Area** (Wyvern and up): radius and offset per axis like the Rift Magnet, copy / paste / reset. A new charger starts
  at 4 blocks out on every side. "Show area" draws it in the world.
- **Who it charges:** the owner picks only me / my team / anyone. That applies to the pad, the area and pairing.
- Crafted: Basic on a crafting table; Wyvern, Draconic and Chaotic by fusion, each upgrading the tier below. Breaking it
  keeps its settings on the item, and the fusion upgrade carries them over.

### Link Card

- Personal, like Powah's binding card: **right-click the air** to bind a blank card to yourself. A card bound to
  someone else only tells you whose it is.
- **Pair it:** right-click a Draconic or Chaotic charger with your card (a blank one binds to you first). The card stays
  in your inventory or a Curios slot and charges you while you carry it. Pairing at another charger moves it there.
- The tooltip shows who it belongs to and where it is paired.
- The charger's screen lists every paired card: owner, Charging / Ready / Not carried / Offline, OP/t in the last
  second, Primary / Backup and priority, and **Revoke** (that card must be paired again).

### Backup power

You can be charged by several chargers: pads and areas you stand in, plus the charger your card is paired at. Your
paired charger is your Primary; others act as Backups and only cover what is missing. Only the charger that actually
sends power pays the fee. You get a chat message when charging switches to a backup and back.

### Charging page (key K)

- Turn groups on or off: Armor, Curios, Offhand, Hotbar, Main inventory.
- **Pin** slots: click slots in the grid; with pins set, only pinned slots charge.
- **Charging order:** armor first, Curios first, held items first, or inventory first.
- **Only charge below X%**, **skip batteries and capacitors** (on by default; a server can force it on), **pause all**.
- **Charger list:** the chargers your cards are paired with and their state (Active / Standby / Offline / No power /
  Not carried / Refused), which one charges you now, and a **Locate** eye. You see where a charger is only if you own
  it, share its team, or its owner allows it; otherwise just its dimension.
- **Revoke all my cards** turns off every Link Card bound to you so far.

### Curios

Optional. With Curios installed, Curios slots can be charged and pinned, and a Link Card in a Curios slot counts.

The old Binding Cards became Link Cards. The Rift Link chestpiece module was retired: it no longer works, so take it
out of your chestpiece.

