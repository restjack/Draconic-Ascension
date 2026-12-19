# Shield Gauntlet (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `shieldGauntlet` (on by
default); the full in-game page is `assets/draconicevolution/guides/draconicevolution/guide/equipment/shield_gauntlet.md`.
Numbers are the defaults in `[shieldGauntlet]` of `config/draconicascension-server.toml`.

## What it does

An **area shield**, worn in a Curios hands slot or held in the off hand. While it has energy, hostile mobs can't come
inside a sphere around the wearer, and projectiles and thrown items stop at its edge. It can be planted as a base
defence, it takes falls and short lava dips for the wearer, and it charges from the Rift network or worn Draconic armor.

| Tier | Radius | Holds | Standby | Active (4 s after a hit) |
|---|---|---|---|---|
| Drake | 2 blocks | 500k OP | 10 OP/t | 400 OP/t |
| Wyvern | 3 blocks | 2M OP | 20 OP/t | 1,000 OP/t |
| Draconic | 5 blocks | 8M OP | 40 OP/t | 2,500 OP/t |
| Chaotic | 8 blocks | 32M OP | 80 OP/t | 6,000 OP/t |

- No energy, no shield. Only one gauntlet works at a time: the highest tier that has charge.
- Curios stays optional: the gauntlet reaches the hands slot through Brandon's Core, so Draconic Ascension needs no
  Curios. Without Curios, hold it in the off hand.
- Other players and their shots pass, unless the server turns on `worksInPvp` (then only where PvP and teams allow).
  Players are never pushed. Bosses (`#c:bosses`) and Draconic's Chaos Guardian, its wither and its shots pass
  (`blockList`).
- A pick-up arrow or trident a player shot drops as an item at the edge; other projectiles are removed without their
  hit (no explosion, no splash).

## Keys

In Options, Controls, Key Binds, group Draconic Ascension. Pulse and plant only send anything while a gauntlet is worn.

| Key | Default | Does |
|---|---|---|
| Shield Gauntlet: knockback pulse | G | the pulse |
| Shield Gauntlet: open settings | Alt+G | the settings screen for the worn gauntlet, else the one in the main hand (right-click with it in the main hand opens it too) |
| Shield Gauntlet: plant or pick up the dome | Alt+P | the planted dome |

## Settings (#506)

Saved per gauntlet (`shield_options`; reflect and who passes keep `shield_reflect` and `shield_friends`). The screen
sends them to the server (`shield_settings`), which checks them: the size is kept between 1 and the tier's radius.

- **On**: off means no shield and no drain.
- **Size**: 1 up to the tier's radius; drain scales with (size / full size) squared, never up. Full size is kept as
  "full", so it follows the server's `radius`.
- **Reflect**, **who passes**, **pulse on hit** (also needs the server's `pulseOnHit`).
- **Edge damage** (server `edgeDamage` on): a hostile mob pushed out takes `edgeDamageAmount` (0.5 / 1 / 1.5 / 2) for
  `edgeCost` (2.5k / 5k / 10k / 20k OP), at most once per `edgeCooldownTicks` (20) per mob, no knockback. Never friends,
  block-listed (bosses) or passive mobs. Death message: "was zapped by ...'s shield".
- **Your dome**: Normal / Faint / Hidden, the wearer's own view (the fainter of this and the client `ownDome` wins).
- **Ground ring**: off hides the bright ground ring and fades the dome out toward the ground, for every viewer.

## Combat

- **Knockback pulse**: throws hostile and neutral mobs (wolves, bees, anything targeting the wearer) out past the edge,
  for 25k / 50k / 150k / 400k OP, then 3 s cooldown. With `pulseOnHit` (on) it also goes off when a hit wakes the shield.
- **Reflect** (Draconic and Chaotic, per gauntlet, server `reflect` on): arrows (not a player's trident), fireballs,
  wither skulls, wind charges, snowballs and llama spit fly back at the shooter as the wearer's own, for 25k / 40k OP
  each. Potions, eggs, ender pearls, bottles o' enchanting, fireworks, fishing hooks and shulker bullets are only
  stopped. Short of energy it stops instead.
- **Friends**: per gauntlet, team and pets / pets only / team only / nobody (server defaults `friendsTeam`,
  `friendsPets`). A team is FTB Teams, a scoreboard team or a `/rift party`. Friends and their shots pass and wake
  nothing.
- **Overload**: more than 5 / 10 / 20 / 40 hits within 2 s, or one hit of 6 / 12 / 24 / 48 damage or more, break the
  shield for 12 / 10 / 8 / 6 s (no drain, a faint grey dome), then it comes back by itself.
- **Low power**: one action-bar warning and a low note when the charge drops under 10%.

## Planted dome

The plant key leaves the sphere where the wearer stands; the key again picks it up.

- It guards the planted sphere, not the wearer: hits on a wearer outside it don't wake it.
- Drain: the normal standby or active drain x `plantedDrainPercent` (150%), from the worn gauntlet.
- It comes back to the wearer by itself beyond `plantRange` (32 blocks), on a dimension change, log out, death, or when
  the gauntlet is taken off. It is never saved and places no blocks; one per player.
- #509: it lasts `plantSeconds` (15 for Drake, 30 for the others), with a countdown ring on the dome and on the action bar, then
  `plantCooldownSeconds` (10) before the next. It keeps mobs inside until it ends (`trapMobs`; players with
  `trapPlayers` where PvP allows); the wearer and friends walk through.
- #509, both ways (worn or planted): blasts are held at the edge (`holdExplosions`, `blastCostPerPower`,
  `maxBlastPower`: 12.5k / 25k / 50k / 100k OP a point, over 3 / 6 / 10 / 20 breaks it, so a Drake one
  holds a creeper but not TNT), and shots from inside stop at the edge (`stopOutgoing`) unless the gauntlet's My shots pass is on.

## Falls and lava

Only while the shield is up and the wearer is inside it. Neither wakes the shield or counts toward overload.

- **Falls** (`fallCover`): fall damage is taken for `fallCostPerDamage` (20,000 OP) a point. Short of energy it takes
  what it can pay for.
- **Lava and fire** (`fireCover`): lava, fire and burning damage is taken for `fireCostPerTick` (2,000 OP) a tick of
  contact, for at most `fireCoverSeconds` (5) a contact. A contact starts again after 3 s out of the heat. When it runs
  out the action bar says so.

## Charging

The charge is receive only: chargers fill it, nothing can take energy out of it.

- **Rift charging**: a gauntlet in a Curios slot or the off hand is charged like any other worn item: a Rift Charger's
  pad, its area, or a paired Link Card. It is never counted as a battery.
- **Worn Draconic armor** (`armorTopUp`, on): once a second the gauntlet tops itself up from a worn Draconic Evolution
  chestpiece, at most what a charger could put in over that second, never taking the chestpiece under
  `armorReservePercent` (25%).
- **Energy Core**: no new link. Connect the core's crystals to a Rift Charger with the Crystal Binder, or put the power
  on a Rift channel the charger draws from; the charger then charges the gauntlet.
- **Other chargers**: Draconic's Draconium Capacitor (Charge Curios / Charge Held Items), the Energy Transfuser, a Rift
  Charger's item slots, any FE charger.

## Client settings

`[shieldGauntlet]` in `config/draconicascension-client.toml` (Mods, Draconic Ascension, Config): `ownDome` and
`otherDomes`, each NORMAL, FAINT or HIDDEN, for the dome and its hit ripples. Only the look changes.

## Recipes (Fusion)

| Tier | Catalyst | Ingredients |
|---|---|---|
| Drake (#602) | a vanilla Shield | a Draconium Core, 2 Draconium Ingots, a Netherite Ingot (2M OP, draconium level) |
| Wyvern | the Drake Shield Gauntlet | a Wyvern Core, a Wyvern Energy Core, 2 Draconium Ingots |
| Draconic | the Wyvern Shield Gauntlet | an Awakened Core, a Draconic Energy Core, 2 Awakened Draconium Ingots |
| Chaotic | the Draconic Shield Gauntlet | a Chaotic Core, a Chaotic Energy Core, 2 Large Chaos Fragments |

The Fusion upgrade keeps the charge.
