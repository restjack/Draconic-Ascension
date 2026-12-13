---
navigation:
  title: "Rift Charger"
  parent: energy_network/index.md
  icon: draconicascension:wyvern_rift_charger
  position: 14
item_ids:
  - draconicascension:drake_rift_charger
  - draconicascension:wyvern_rift_charger
  - draconicascension:draconic_rift_charger
  - draconicascension:chaotic_rift_charger
  - draconicascension:creative_rift_charger
  - draconicascension:rift_link_card
---

# Rift Charger

The **Rift Charger** is an upgraded **Energy Transfuser**: the Drake charger is crafted from one. Like the Transfuser it charges items in its slots; it also charges players' armour, tools and Curios. Four tiers; each one keeps what the tiers below it do.

**Drake**: charges a player standing on the pad. **Wyvern**: also everyone allowed inside its **area**, a box you set like the Rift Magnet's (up to 8 blocks out; Draconic 16, Chaotic 32). **Draconic**: also players carrying a paired **Link Card**, anywhere in the same dimension. **Chaotic**: also from any dimension.

**Item slots**: four, as on the Energy Transfuser. Click the button above a slot to set it to **Charge** (the charger charges the item) or **Discharge** (the item's power fills the charger: batteries, capacitors, also DE tools and armour). Pipes and hoppers can put items in and take them out once done (full in a charge slot, empty in a discharge slot).

Power comes from a Draconic relay, wireless or I/O crystal linked to it with the **Crystal Binder** (up to 4 links), cables next to it, items in its discharge slots, or a Rift channel you pick in its screen.

**Fees** follow the Rift channel rule: power from the charger's own buffer pays one Rift hop from the charger to the player (lower at higher tiers), and power drawn live from a channel pays the channel's own fee. A player in another dimension pays the cross-dimension hop. The screen's status box shows the fee. (A server can switch back to the old flat fee in the config.)

Pad and area need no card and no upkeep. Each paired Link Card costs upkeep while its owner is online: 1,000 OP/t (Draconic) or 4,000 OP/t (Chaotic). A Draconic charger holds up to 8 cards, a Chaotic one 32.

**Link Card**: right-click the air to bind a blank card to yourself. Right-click a Draconic or Chaotic charger with it to pair it there. Keep it in your inventory or a Curios slot: it charges only you. Pairing at another charger moves it there.

The charger's screen lists every paired card with its owner, its state and a **Revoke** button; a revoked card must be paired again. Only the owner's team sees the cards; anyone else sees how many there are. The owner picks who it charges: **Personal** (only them), **Team** or **Public** (anyone).

Each card is a **Primary** or a **Backup** with a failover priority (0 to 9): Primaries are tried before Backups, then **higher numbers first**. When your charging switches to a Backup, comes back to the Primary or stops, you get an alert (a chat line and a toast).

**Control**: the Control tab in the side column (Always on, With signal, Without signal, Always off). While it stops the charger, it charges no players and no items in Charge slots (Discharge slots still fill it), and pays no card upkeep. A computer (CC: Tweaked) can read and set it.

Press **K**, or the **My charging page** button on the charger's screen, for your charging page: which groups charge (armour, Curios, held items, inventory), pinned slots, the order, only below X%, skip batteries, pause, and the chargers your cards are paired with.

## Creative Rift Charger

The **Creative Rift Charger** is for testing. It has no recipe and charges for free: no power, no fee and no card upkeep, with the Chaotic reach and rates.

<Recipe id="draconicascension:rift_charging/drake_rift_charger" fallbackText="This recipe is switched off on this server." />

<Recipe id="draconicascension:rift_charging/rift_link_card" fallbackText="This recipe is switched off on this server." />
