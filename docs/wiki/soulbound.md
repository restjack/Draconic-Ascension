# Soulbound Module (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `soulbound`, **off** by
default until Eli's in-game test. The full in-game page is
`assets/draconicevolution/guides/draconicevolution/guide/equipment/soulbound.md`. Numbers are the defaults in
`config/draconicascension-soulbound.toml` (server config).

## What it does

A Wyvern-tier Draconic module (1x1, one per piece). Install it in any Wyvern, Draconic or Chaotic piece with a module
grid (armour, chestpiece, tools, weapons, the Draconic Scythe). When you die, that piece is taken out of your inventory
before anything drops, so it never lands on the ground or in a grave. When you respawn it comes back in the same slot
(a piece from a Curios slot comes back into your inventory; if the slot is taken, it goes to any free slot, else at
your feet).

- **Cost:** 4,000,000 OP from the piece itself each time it keeps it. A piece holding less drops as usual, and chat
  says so.
- **Cancelled deaths cost nothing:** an Undying module or a totem stops the death before Soulbound looks. If another
  mod cancels the death after Soulbound took the pieces, they come back at the end of that tick with their OP.
- **keepInventory on:** it does nothing (you keep everything anyway).
- **`/kill`:** a death like any other: kept and paid for.
- **End exit portal:** not a death: nothing is taken.
- **Logging out while dead:** the pieces are saved with you and come back when you respawn.
- **Machines' fake players** (deployers, turtles) never respawn, so their soulbound gear drops.

## Recipe

Shaped crafting (needs `soulbound = true` in `[features]` of `config/draconicascension-common.toml`, then `/reload`):

```
I E I      I = Draconium Ingot      E = Echo Shard
C M C      C = Draconium Core       M = Module Core
I T I      T = Totem of Undying
```

## Config

`config/draconicascension-soulbound.toml` (server config):

| Key | Default | What |
|---|---|---|
| `enabled` | `true` | Master switch: false = soulbound pieces drop like anything else |
| `opPerTrigger` | `4000000` | OP taken from the piece each time it is kept |
| `keepWithoutPower` | `false` | Keep a piece with too little OP anyway (drained to 0) |
| `features.soulbound` | `false` | Recipe on (`config/draconicascension-common.toml`) |

## Site card

`site/` on `main` is older than gh-pages (issue #5 resyncs it). Once issue #5 is merged, replace the "wip" Soulbound card
in `site/index.html` and `site/block.html` (both, they must stay identical) with this one. Keep it in the "Not
craftable yet" page's `cards` list while the switch is off.

```js
  { cat: "Gear", st: "wip", name: "Soulbound module", chips: ["Wyvern", "switch: soulbound", "off by default"], what: "Not craftable yet on most servers. A 1x1 Wyvern module for any Wyvern, Draconic or Chaotic piece with a module grid (one per piece). When you die, the piece is taken out before anything drops, so it never lands on the ground or in a grave, and it comes back in the same slot when you respawn (from a Curios slot: into your inventory). Each time costs 4,000,000 OP from the piece; one holding less drops as usual.", use: "Server owners can try it: set soulbound = true in [features] of config/draconicascension-common.toml and run /reload.", recipe: "Shaped crafting: Draconium Ingots in the corners, an Echo Shard on top, a Totem of Undying below, two Draconium Cores either side of a Module Core.", tips: ["A death an Undying module or a totem stops costs nothing. If another mod cancels the death after Soulbound took the pieces, they come back at once with their OP.", "With keepInventory on it does nothing.", "/kill counts as a death; leaving the End through the exit portal does not.", "Log out while dead: the pieces come back when you respawn.", "Machines' fake players (deployers, turtles) never respawn, so their soulbound gear drops."], cfg: C("config/draconicascension-soulbound.toml (server config)", ["enabled", "true", "Master switch: false = soulbound pieces drop"], ["opPerTrigger", "4000000", "OP taken from the piece each time"], ["keepWithoutPower", "false", "Keep a piece with too little OP (drained to 0)"], ["features.soulbound", "false", "Recipe on (config/draconicascension-common.toml)"]) },
```
