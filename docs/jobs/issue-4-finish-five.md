# Issue #4: finish five features, server check and art

Features: `compactGenerator`, `guardianRespawn` (Chaos Summoning Crystal), `celestial`, `mobGrinder`, `drakeGear`, all at
90% after job 23 (`docs/jobs/23-finish-five.md`). Branch `job/issue-4-finish-five` off `main` 914901d.

## Goal and scope

The issue has three boxes:

1. **Multiplayer server check.** Only Eli can do the in-game test. This job does the code side: look for client/server
   split risks, fix them, add test coverage, and write the checklist below. The box stays open until Eli's test.
2. **Art pass.** Issue #70 owns the Draconic-based models and textures of the Compact Generator, Mob Grinder, Celestial
   Manipulator, Chaos Crux, Chaos Feeder and Chaos Summoning Crystal, including their tier trims and inventory icons.
   This job does the rest: Drake gear (icons, held and worn 3D model skins) and any first-pass GUI pieces.
3. **Wiki pages.** Issue #5's branch rewrote the five site cards. This job only checks them against its changes and
   does not edit `site/`.

## Box 1: what the code check found

Checked in each package: client classes named from common code, config type and sync, packets and their server checks,
tooltips, Jade and JEI text.

Already sound (no change):
- All five configs are SERVER configs (`config/draconicascension-*.toml`), synced to players on login and reload.
  Generator, grinder and celestial keep a `Tuning` snapshot that is rebuilt on load and reload and reset to the
  defaults on unload; the Drake config is read live with a default fallback before it loads.
- Block tooltips and screens read `tuning()` (the synced numbers). Jade lines are built on the server
  (`appendServerData`) and only formatted on the client.
- No custom network payloads in these features. Screen actions go through Brandon's Core tile packets; every server
  handler checks the owner / team / op rule before changing anything (generator mode, grinder settings, XP and filter,
  celestial actions and settings).
- Client code is only in `client/` packages, registered inside the `Dist.CLIENT` block of `DraconicAscension`.
- The Generator's fluid fuel data map is synced (optional for clients). The Celestial time speed uses the vanilla world
  clock rate, which the server syncs.
- Placed blocks resize their OP buffer and tank to the current config on their next tick, so a reload applies.

Fixed:
- **JEI showed fixed numbers.** JEI's info pages are lang text, so the Compact Generator page (512 / 2,048 / 8,192 /
  32,768 OP/t) and the Drake gear page (1M / 2M OP) showed the defaults even on a server with other numbers. Both now
  say "by default" and point to the tooltip, which shows the server's numbers.
- **Drake Chestpiece attribute cache.** The cached armour modifiers sat in four separate fields; in single player the
  client and the server thread both build them, so one could see the other's half-written cache. Now one immutable
  object in a volatile field.
- **Grinder config reload** skipped the "is it loaded" check the other four have; added.
- Code comments that still said `serverconfig/` now say `config/` (NeoForge 26.1).

Tests: `DistSafetyTest` now has four checks: no client class named in the five packages or their four Jade providers;
the five packages' `client/` classes only named inside the `Dist.CLIENT` block; each package registers exactly one
config and it is SERVER; any OP number on the five JEI info pages says "by default".

## Box 2: art

Checked what is still first-pass outside #70:
- **Drake gear icons** were Draconic's Wyvern 2D icons with the purple moved to blue (`tools/make_redesign_items.py`,
  pick D3). Those are Draconic pixels, so they had to go.
- **Drake gear 3D skins** (`draconicevolution:textures/item/equipment/draconium_*.png`, read by Draconic's models for
  the held tools and the worn chestpiece) were noise placeholders with no script.
- **Bow drawing frames** (`drake_bow_pulling_0..2`) had no script either.
- Compact Generator, Mob Grinder and Celestial screens use Brandon's Core's themed GUI kit (`ScreenKit` style), like
  every DA screen: no first-pass GUI textures of their own. Their tier stripes, plinths and block-item icons are #70's
  ("tiered trims", "item models and inventory icons"). The Chaos Summoning Crystal is a block item drawn from its block
  model, also #70. So there is nothing else outside #70 to draw.

Done: `tools/make_drake_gear_art.py` (plain Python, no PIL) draws the four icons, the three bow drawing frames, the four
32x32 model skins and the shader fallback. Only the UV layout of Draconic's `.obj` models is read (from the Draconic jar
in `libs/`), to know where each model part sits on the skin; no Draconic or pack pixels. Mockup:
`docs/mockups/drake-gear-art.html` (options A, B, C). `tools/make_redesign_items.py` no longer has the D3 step.
`DrakeGearFilesTest.artSizes` checks the sizes.

The worn layer: the chestpiece is worn as Draconic's 3D model with the same skin; the vanilla armour layer is switched
off for it (`DummyHumanoidModel` render properties), so there is no separate armour layer texture to draw.

## Box 3: wiki

`origin/job/issue-5-wiki-fixes:site/block.html` (the cards are in `block.html`; `index.html` only links them). One text
is out of date after this job, in the Drake gear card:

- Now: "Held as Draconic's 3D models with a Drake glow, with Drake-blue icons in screens."
- Should be: "Held and worn as Draconic's 3D models in our own graphite and Drake-blue skin, with matching icons in
  screens."

The other four cards make no claim that this job changes (their config paths already say `config/`).

## Server checklist for Eli (AMP server, with a second player if possible)

1. Join the server with the new jar. No disconnect or "mismatched" error at login.
2. On the server, change one number in each of `config/draconicascension-generator.toml` (Drake `outputPerTick`),
   `-grinder.toml` (Wyvern `looting`), `-celestial.toml` (Wyvern `weatherCost`), `-drake-gear.toml`
   (`pickaxe.miningSpeed`) and `-guardian.toml` (`cooldownHours`). Rejoin.
3. Hover each tier's Compact Generator, Mob Grinder and Celestial Manipulator in JEI or the inventory: the tooltip
   shows the server's new numbers, not the defaults. Open each block's screen: the info lines match too.
4. JEI info page of the Compact Generator and the Drake gear: the numbers say "by default".
5. Compact Generator: place one, change its mode and redstone setting, burn fuel (an item tier and a fluid tier). The
   flame gauge, tank and OP bar move; a second player who is not on your team can't change the mode.
6. Mob Grinder: place one, change zone size, "Show area", item and XP toggles, the filter; take XP out. All stick after
   closing and reopening; the other player can't change them. Leave the area or restart: OP and XP are still there.
7. Celestial Manipulator: run clear / rain / storm and a skip from the screen; Draconic weather lock; Chaotic time speed
   (sky moves smoothly for both players, back to 1x when broken). The chat notice reaches both players.
8. Chaos Summoning Crystal: run the ritual on a beaten island. Beams and the new Chaos Crystal show for both players;
   the Jade line shows the cooldown left; the other player sees the same.
9. Drake gear: fuse each piece, mine with the pickaxe (no ghost blocks, the speed matches the changed config), hit with
   the sword, shoot the bow, wear the chestpiece. The attribute tooltip shows the server's armour numbers. Upgrade one
   to Wyvern.
10. Drake gear look: icons in the inventory, held in first and third person, worn by you and seen on the other player.
    The bow's icon changes while drawing.
11. Server log: no errors from `draconicascension` while doing all of the above.

## Balance numbers

None changed. The five features' numbers stay as in job 23 (`docs/jobs/23-finish-five.md`, all in the server configs).

## Decided (Tower, 2026-12-05, needs Eli review)

- **Art option A, "Graphite and Drake blue"**: dark graphite metal with Drake-blue trims, edges and gem, so a Drake
  piece reads as a Netherite piece that took a Draconium Core. B (all Drake blue) is too close to the Rift Crystal and
  vault blues; C (navy with glow lines) is hard to read at 16x16. Change `pick` in the script's `OPTIONS` and rerun.
- Shapes follow the vanilla icon layout (diagonal tools, bow bulging up-right, front-on chestpiece) so they sit well
  next to Netherite and Wyvern gear in an inventory.
- Skins: each model part is painted by its UV island: body metal with a Drake-blue rim, grip bands on handles, light
  blue trim on the sword's hilt and bauble and the chestpiece chevrons. Gem, trace and blade edge stay Draconic's
  shader colour; their fallback skin is a plain Drake-blue swirl.
- The script reads only UV coordinates from Draconic's `.obj` files (geometry, not art). Without a Draconic jar or
  checkout it still runs and paints each skin as plain metal.
- FEATURES.md: point 3 is **N** for the four blocks (Draconic's models or textures, own art is #70) and stays **?** for
  Drake gear (own art now, not seen in game). Point 5 stays **?** for all five until Eli's server test. No % changes.
- JEI pages keep fixed text with "by default" rather than building the text from the config: JEI builds its pages
  once and the tooltip already shows the live numbers.
