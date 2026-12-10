# Energy unit: RF or OP (#301)

Players know RF/t better than OP/t, and the two are the same energy at 1:1. A client option, **on by default**, shows
every energy unit in DA's own text as RF (RF, RF/t, RF/s) instead of OP. Option off: today's OP text.

## The switch

Not a feature switch (nothing is added or removed in the world): the client option is the switch.
`config/draconicascension-client.toml`, `[units] energyUnit = "RF"` (or `"OP"`), also in Mods, Draconic Ascension,
Config, Units. The option's comment is its tooltip there.

## How the unit gets into the text

- One source: `ui/NumberFormat` holds the current unit (`ui/EnergyUnit`: RF or OP). `op`, `opt`, `fullOp`, `fullOpt`,
  `amountUnit`, `rateUnit` use it; so do the Jade helpers (`DAJadeGadgets.op`, `RiftJade.opt`), which call them.
- Lang values never write the unit. They write a token: `{E}` (amount), `{E/t}` (rate per tick), `{E/s}` (per second).
  About 250 values changed from "OP" to a token; no call site changed its arguments.
- `ui/UnitLanguage` wraps the game's language and fills the tokens of DA's own keys in as the text is shown. Draconic
  Evolution's and other mods' keys pass through as they are. `client/EnergyLanguage` checks once a client tick: it sets
  `NumberFormat`'s unit from the option and wraps the language again after a resource reload or a change of the option
  (a new wrapper also clears Minecraft's per-language text caches, so the change shows at once). Minecraft's `I18n`
  keeps its own copy of the language; it is pointed at the wrapper too.
- Server messages: a translatable chat line is filled in on the player's game, so it follows that player's choice.
  The two lines that were built with a finished unit on the server (`/rift list` and `/rift show`) now send plain
  numbers and carry the token in their lang line. A dedicated server wraps its own language with the default (RF), for
  the text it prints itself (its console).
- `NumberInput` step hints take the token as their suffix (`" {E/t}"`), so the Monitor's, Rift crystal's and void's
  steps say "1k RF/t".
- `EnergyUnitTest`: no en_us value writes OP, RF or FE (allow list: prose about DE's own OP); every token is one of the
  three; tokens only in DA keys; `NumberFormat` and the step hints follow the unit.

## What does not change

- Draconic Evolution's own screens, items and HUD text: OP.
- The Core Monitor's unit picker (Mine / OP / RF / FE / J): a per-monitor choice, as before.
- Saved data: nothing is saved by this option except the client file, so there is no migration.

## Picked for the owner

| Question | Picked | Other options |
|---|---|---|
| How lang lines get the unit | A token (`{E}`, `{E/t}`, `{E/s}`) filled in by DA's language layer | A `%s` unit argument on every line (about 250 call sites, and server lines could only carry the server's choice) |
| Where the option lives | New `[units]` section, `energyUnit = RF / OP`, in the client file | `[screens]` (but it also covers Jade and chat) |
| Option tooltip | The config comment (no `.tooltip` lang key, since lang values never name a unit) | A lang tooltip with an allow-list entry |
| Static guide pages | Keep OP (they are part of Draconic's guide, beside its own OP pages); one line on the DA index page says DA's text shows RF by default and where to switch | Rewrite the pages to RF; a GuideME tag that follows the option |
| Config file comments (common and server files; also the tooltips of those options in the Mods list) | Keep OP: the files are shared by server owners and can't follow one player's choice. Option names in the config screen follow it | `.tooltip` lang keys with tokens for the ~80 options that name OP |
| Quest text (the FTB Quests chapters DA installs; 115 OP in DA's chapter) | Keep OP: FTB Quests' own lang files, static like the guide | Rewrite them to RF |
| New Core Monitors | Still start on OP (STYLE-GUIDE, #123) | Start on the player's energy unit |
| JEI info pages | Follow the option; after a change, on the next world join (JEI builds them when it loads) | Ask JEI to reload on a change |
| Prose about DE's energy ("DE's OP or Forge Energy" on the Weave Info page) | Keeps OP (allow list) | Reword without a unit |
| A dedicated server's console | Fills tokens with RF | Leave the tokens raw |
