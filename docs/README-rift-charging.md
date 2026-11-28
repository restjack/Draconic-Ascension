## Rift charging (DA 1.4.0)

Wireless charging for players, on top of the Rift channel system. Every number below is a starting value in the
**server config** `world/serverconfig/draconicascension-rift-charging.toml`.

### Rift Charger

A block in three tiers. It charges the players whose **Binding Card** is inside it.

| Tier | Reach | Dimensions | Card slots | Per card | Total |
|---|---|---|---|---|---|
| Wyvern | 32 blocks | Same | 2 | 64k OP/t | 128k OP/t |
| Draconic | Whole dimension | Same | 6 | 1M OP/t | 4M OP/t |
| Chaotic | Anywhere | Any, with a Dimensional card | 12 | 16M OP/t | 64M OP/t |

- **Power:** cables next to it, a battery or capacitor in its **battery slot**, or a **Rift channel** it draws from
  (picked in its screen). Its **charge slot** charges any item put in it.
- **Cost:** a charging fee (10%) on power from its own buffer; power drawn live from a channel pays the channel's own
  fee instead, never both. Plus a small upkeep (64 OP/t) per active card, even when nothing needs power.
- **Owner controls:** which cards it accepts (only mine / my team / anyone), whether Dimensional cards are allowed, a
  rate limit per card, a player priority per card (who is served first when it runs short), a name, and
  "show location to bound players".
- **Highlight** button outlines the charger in the world for 30 s.
- Crafted with fusion (Wyvern from a Wyvern Wireless Crystal; each tier upgrades the one below). Breaking it keeps its
  settings on the item, and the fusion upgrade carries them over. Cards and slot items drop.
- Others can't open your charger, but they can **put their own bound card in** (right-click the charger with it) and
  **take theirs back** (sneak + right-click with an empty hand), if you accept their cards.

### Binding Cards

- **Right-click** a blank card to bind it to yourself. **Right-click another player** with it to ask them: they get an
  [Accept] / [Decline] message in chat.
- **Local** cards work within the charger's reach. **Dimensional** cards (fusion from a Local card) also work from
  other dimensions in a Chaotic charger, for an extra 15% fee.
- **Copies:** craft a bound card with blank cards of the same kind; you get that many copies and keep the original.
  All copies share one hidden code.
- **Revoke all my cards** (charging page) turns off every card and copy bound to you so far.

### Backup power

One card can sit in several chargers. Each card slot is **Primary** or **Backup** with a priority number. Once a tick
the server picks the best online Primary that has power; Backups only cover what is missing when the Primary is
offline, empty or can't keep up. Only the charger that actually sends power pays the fee.
You get a chat message when charging switches to a backup ("Charging switched to backup (Nether base)") and back; the
charger's owner is told too when it is someone else.

### Charging page (key K)

- Turn groups on or off: Armor, Curios, Offhand, Hotbar, Main inventory.
- **Pin** slots: click slots in the grid; with pins set, only pinned slots charge.
- **Charging order:** armor first, Curios first, held items first, or inventory first.
- **Only charge below X%**, **skip batteries and capacitors** (on by default; a server can force it on), **pause all**.
- **Charger list:** every charger holding your card with its state (Active / Standby / Offline / No power / Too far /
  Revoked / Refused), which one charges you now, Primary / Backup and priority (click to change), and a **Locate** eye.
  You see where a charger is only if you own it, share its team, or its owner allows it; otherwise just its dimension.

### Rift Link module

A Draconic chestpiece module (Wyvern, Draconic, Chaotic) that charges you straight from a Rift channel, with no
charger or card. Pick the channel on the charging page. Wyvern works within 256 blocks of the channel's nearest
crystal, Draconic anywhere in a dimension the channel has a crystal in, Chaotic from any dimension. Higher tiers
deliver more (32k / 512k / 8M OP/t) for a lower overhead (20% / 12% / 6%), plus a small upkeep while linked.
Chargers come first; the module covers what they can't.

### Curios

Optional. With Curios installed, Curios slots can be charged and pinned, and a Rift Link chestpiece worn in a Curios
slot counts.
