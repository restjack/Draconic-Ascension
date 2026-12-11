# Dragon statues and heads (#372)

From the ideas list (#348, I5): decorative dragon busts and heads for Drake, Wyvern, Draconic and Chaotic, a wall-mounted
head and a standing bust per tier, that sit on the Trophy Pedestal. DA's own models and art only: nothing copied or
traced from Draconic Evolution's dragon or the vanilla Ender Dragon.

## What was built

- **Blocks:** `<tier>_dragon_bust` and `<tier>_dragon_head` (8), one class `deco/DragonStatueBlock` (a
  `HorizontalDirectionalBlock`, `wall` false / true). Four facings (the snout's side). Plain Java parts in
  `deco/DragonStatueRules`: the hit boxes per facing and which way a new one faces.
- **Look:** built in code by `tools/make_deco_statues.py` (run by `make_deco_blocks.py`; HD textures through
  `deco_hd.py`): a carved graphite dragon in the deco look. A boxy skull, a long snout with nostrils, teeth and two
  fangs, a lower jaw, brow ridges, glowing tier eyes, a crest of fins and horns of rotated segments that sweep back and
  curl up. The bust stands on a two-step plinth (Polished Stone, the capital's framed top); the head hangs on a
  shield-shaped plaque. Textures per tier: scales, horn, eye, snout front; one shared tooth texture.
  Preview: `docs/mockups/dragon-statues/dragon-statues-16x.png` (`python -I tools/make_deco_statues.py --preview`,
  drawn by a small software renderer in the same script; the real look needs the client).
- **Tiers:** the horns grow. Drake: two short horns, two crest fins. Wyvern: longer three-part horns. Draconic: longer
  still, three fins, cheek spikes, glowing horn tips. Chaotic: the longest, a second lower pair, cheek spikes, glowing
  tips.
- **Trophy Pedestal:** the pedestal already shows any item. A bust or head put on it (same right-click, same owner lock,
  same #151 carry-away) now sits on the top plate at 3/4 size instead of floating (`TrophyPedestalRules.seats`), facing
  the player who put it there. With spinning on it turns slowly, without bobbing. The facing is saved on the pedestal
  (`face`, a 2D data value); a pedestal saved before #372 has none and loads facing north. Other items float as before.
- **Data:** recipes (behind the `decorative` switch), loot (drops itself), pickaxe tag, names, JEI pages
  (`dragon_bust`, `dragon_head`), item tooltip line, tab order after the Trophy Pedestal, guide section "Dragon busts
  and heads", Jade note (decoration, no provider).
- **Showcase:** `da:deco_showcase` z 108 (a bust, a head on a brick post, a pedestal with a bust, per tier);
  `da:powered_deco` z 30 (the same).
- **Tests:** `DragonStatueTest` (boxes per facing, placing, the pedestal seat and facing rules, the files per tier, horns
  that grow), GameTests `deco_statue_*` (placing faces, a bust on a pedestal faces the player and saves it, an old save
  faces north, drops).

## Picked for the owner

| Question | Picked | Other options |
| --- | --- | --- |
| How they sit on the pedestal | Put the item on the pedestal: it sits on the top plate at 3/4 size, facing you | Place the block on top of the pedestal block (a 1 px gap, no owner lock); a separate statue pedestal |
| Names | Drake Dragon Bust, Drake Dragon Head | Dragon Statue; Wall Trophy |
| Look | Carved graphite with tier scale rims, tier horns, glowing eyes | A painted dragon in the tier colour; plain stone statue |
| Tier differences | Horns grow; cheek spikes and glowing tips from Draconic; a second pair on Chaotic | Colour only |
| Wall head placing | Needs no support (like a mob head); on a floor it stands up facing you | Must hang on a solid side and drop when it goes; a separate floor version |
| Facings | 4 | 16 like mob heads (16 models or a block entity) |
| Light | No block light; the eyes and the Draconic / Chaotic horn tips glow (emissive) | Light 4 to 7 like the other deco |
| Recipe | Head: 4 Polished Stone, the tier part, a Bone Block. Bust: a head on 3 Polished Stone Slabs | Dragon's Breath; stonecutter from Polished Stone |
| Pistons | Break them; they drop (like mob heads) | Push them |
| Strength | The deco stone's (2, blast 6), deepslate sound | Softer, like glass |
| Size on the pedestal | 3/4 of a block | Full size; 0.6 like floating items |
| Pedestal spin | Turns the statue slowly, no bob | Statues never turn |

## Left / for the client

- The look in game: model proportions, the scale texture at 16x, the eye glow, the horn curl.
- That a statue on a pedestal sits on the plate and faces the player (the item's fixed view is assumed to keep the
  model's north; if it faces away, flip `TrophyPedestalRules.seatYaw` by 180).
- The inventory icons (vanilla block view: the snout to the front right).
- HD textures are drawn (32x, 64x) but not looked at in game.

## The jaw on redstone (#377)

From the owner's in-game check of #372: a bust or head opens and shuts its mouth while it gets a redstone signal, like
the vanilla dragon head. Only the jaw moves; with no signal it is shut.

- **Floor and wall:** two new block properties, `powered` (it gets a signal) and `open` (the jaw). The signal coming on
  opens the jaw at once; a scheduled tick then swaps it every 10 ticks (`DragonStatueRules.JAW_TICKS`: half a second
  open, half shut) for as long as the signal stays. The signal going shuts it at once and the ticks stop. No signal, no
  ticks and no block entity. A wall head takes the signal like any block (from the block it hangs on only if that block
  is powered, as for a lamp).
- **Look:** a second model per statue, `<id>_open` (`make_deco_statues.py`, `open_`): the same parts, the lower jaw
  turned down 25 degrees (`JAW_OPEN`) about its hinge at the back of the snout, with its top (the inside of the mouth)
  shown. The blockstate picks it with `open=true`. The item stays shut.
- **Trophy Pedestal:** the pedestal's own signal (a new `powered` property on the pedestal; old saves load without a
  signal). The renderer draws a seated statue with the open model every other 10 ticks of the game clock while the
  pedestal has a signal (the item model's `select` on the `open` block state). Nothing new is saved or ticked.
- **Sound:** a quiet, high vanilla Ender Dragon growl (volume 0.3, pitch 1.4 to 1.6) once when the signal comes on, on
  the floor, on a wall and on a pedestal with a statue. Played on each player's computer (a block event), so each player
  can mute it: client option `dragonStatues.statueGrowl` ("Statue growl", on by default).
- **Tests:** `DragonStatueTest` (eight variants, the item's open case, the open model moves only the jaw, the jaw rules),
  GameTests `deco_statue_jaw_moves_on_redstone`, `deco_statue_wall_head_jaw_and_placing_powered`,
  `deco_statue_pedestal_signal`.

### Picked for the owner (#377)

| Question | Picked | Other options |
| --- | --- | --- |
| What moves the jaw on a pedestal | The pedestal's own redstone signal | A signal at the statue's spot above the pedestal; always shut on a pedestal |
| How it moves | Snaps between shut and open (two block models), half a second each, no block entity | A block entity renderer with a smooth swing while powered (smoother, costs a block entity per statue) |
| How far it opens | 25 degrees | 15 (subtle); 35 (wide) |
| Growl | Once when the signal comes on, quiet and high, each player can mute it | On every bite (loud with a clock); never |
