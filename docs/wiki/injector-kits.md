# Injector Upgrade Kits (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Feature switch `injectorKits`, **on** by
default since 1.9.1. The full in-game page is
`assets/draconicevolution/guides/draconicevolution/guide/fusion_crafting/injector_kits.md`. The kits have no settings of
their own; only the recipe switch.

## What it does

An Injector Upgrade Kit raises a placed Draconic Evolution **Fusion Crafting Injector** one tier without breaking it:
right-click the injector with the kit. The injector keeps the way it faces, the item in it and its single item / stack
mode. The kit is used up (not in creative).

One kit per step, named by the tier it makes:

| Kit | Takes | Makes | Fusion catalyst | Injectors needed | OP |
|---|---|---|---|---|---|
| Wyvern | Drake injector | Wyvern | Draconium Core | Drake | 32k |
| Draconic | Wyvern injector | Draconic | Wyvern Core | Wyvern | 256k |
| Chaotic | Draconic injector | Chaotic | Awakened Core | Draconic | 8M |

The Drake step is Draconic Evolution's own **Drake Fusion Crafting Injector**, crafted as normal; there is no kit below
the Wyvern one.

Each kit costs the parts of Draconic's own injector upgrade recipe for that step, plus the core as the catalyst.

- **Wrong tier:** a kit only takes the tier just below it. On any other injector it does nothing and is not used up;
  the action bar says why ("already Wyvern or higher", "upgrade this one to Wyvern first").
- **Crafting:** while the injector's core is crafting the kit waits ("wait until the craft is done"). The craft is not
  cancelled and the item stays.
- **The core** sees the new injector at once.
- **Claims:** a kit works only where you could use the injector (claim mods and spawn protection apply). Adventure mode
  can't use it.

## Recipes

Fusion (on by default since 1.9.1; to turn them off set `injectorKits = false` in `[features]` of
`config/draconicascension-common.toml`, then `/reload`):

- **Wyvern kit:** Draconium Core catalyst; Wyvern Core, 2 Draconium Cores, Draconium Block, 4 Diamonds.
- **Draconic kit:** Wyvern Core catalyst; 2 Wyvern Cores, Awakened Draconium Block, 4 Diamonds.
- **Chaotic kit:** Awakened Core catalyst; 4 Large Chaos Fragments, Dragon Heart, 4 Diamonds.

## Config

| Key | Default | What |
|---|---|---|
| `features.injectorKits` | `true` | Recipes on (`config/draconicascension-common.toml`) |

## Site card

`site/` on `main` is older than gh-pages (issue #5 resyncs it). Once issue #5 is merged, replace the "wip" Injector
Upgrade Kits card in `site/index.html` and `site/block.html` (both, they must stay identical) with this one.

```js
  { cat: "Gear", st: "changing", name: "Injector Upgrade Kits", chips: ["Wyvern / Draconic / Chaotic", "switch: injectorKits", "on by default"], what: "Right-click a placed Fusion Crafting Injector to raise it one tier without breaking it. It keeps its facing, the item in it and its single item / stack mode; the kit is used up. One kit per step: Wyvern (Drake to Wyvern), Draconic (Wyvern to Draconic), Chaotic (Draconic to Chaotic).", use: "Server owners can switch it off: set injectorKits = false in [features] of config/draconicascension-common.toml and run /reload.", recipe: "Fusion, the parts of Draconic's own injector upgrade plus a core as the catalyst: Wyvern kit on a Draconium Core (32k OP), Draconic kit on a Wyvern Core (256k OP), Chaotic kit on an Awakened Core (8M OP, a Dragon Egg).", tips: ["A kit only takes the tier just below it. On any other injector it does nothing and is not used up.", "While the core is crafting the kit waits; the craft is not cancelled.", "The core sees the new injector at once.", "Claim protection applies; adventure mode can't use a kit. Creative mode keeps the kit."], cfg: C("config/draconicascension-common.toml", ["features.injectorKits", "false", "Recipes on (then /reload)"]) },
```
