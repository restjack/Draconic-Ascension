# Weave design card and saved designs (#318)

Status: **built** (branch `ui/318-design-card`), not seen in game yet. Split from #81 (plan `weave-next.md`).

## Goal

1. A **Weave Design Card** item: one Weave design on a card, to hand to a team mate (or keep in a chest).
2. A **named list of designs** on the Crystal Binder ("Saved designs"), so a player keeps several designs at once.

Designs themselves do not change: the same tag as the Binder's (`WeaveTile.copyDesign`, version 2 with the player's
facing `pf` from #319). A card or list entry holds that tag as it is, plus its name (`dn`). Version 1 designs (copied
before #319, no `pf`) still paste to the same world sides. Weave energy is local only (#228); a design still stores its
energy sides as settings, like the other types.

## The card

- Item `weave_design_card` ("Weave Design Card"), stacks to 16. A blank card has no data; a written card has the
  `draconicascension:weave_design` component (the same component as the Binder's design, so the design tooltip, the
  Paste button and the copy rules are shared). Its look changes when written (item model `has_component`).
- **Write a card:**
  - Sneak + right-click a Weave I/O or Tap with the card: copies that crystal's design onto it (like the Binder's
    sneak-click, without the link). Another team's crystal is refused, as on the Binder.
  - **Copy** in the crystal's Settings, with a card in either hand: the design goes onto the card instead of the Binder.
  - **To card** in the Saved designs window: the picked saved design onto a card (a blank one first, else the card in
    your hand).
  - A stack of blank cards: one card is written and given back to you; the rest stay blank.
- **Read a card:**
  - **Paste** in a crystal's Settings uses a design card in either hand first, else the Binder's design (as before).
  - **From card** in the Saved designs window adds the card's design to the Binder's list, under the card's name.
- **Copy a card in a crafting grid:** one written card plus 1 to 8 blank cards make that many copies; the written
  card stays (like copying a written book). Recipe type `draconicascension:weave_design_copy`, behind `crystalWeave`.
- Sneak + right-click the air with a written card wipes it (blank again).

## Saved designs (the named list)

- Stored on the **Crystal Binder** in a new item component `draconicascension:weave_designs`: a list (`l`) of design
  tags, each with its name (`dn`). Up to **8** designs. The Binder's own current design (`weave_design`) is not touched,
  so Binders from before this change keep their design; the list starts empty.
- Sneak + right-click the air with the Binder clears its saved crystal, thread copy and current design, as before, but
  **not** the saved designs list (a misclick would lose all eight).
- Names: up to **24** characters (control and formatting characters dropped). An empty name takes the design's network
  name, else "Design 1", "Design 2", ... Saving under a name already on the list (any case) replaces that design;
  renaming onto another design's name is refused.
- Server rules in plain Java: `weave/WeaveDesignCard` (names, list add / replace / rename / delete, the card's data);
  the actions in `WeaveTile` (`lsave`, `lpaste`, `lren`, `ldel`, `lcard`, `lfrom`). Each action that names a row also
  sends the row's name, so a click on a list that changed meanwhile does nothing.

## Screen

The Weave screen's Settings window, Design section (I/O and Tap), gets a second row: a **Saved designs** button (menu
caret) and the count ("3 / 8"). It opens a window (`AnchorPopup`) over the screen:

- the list: `FlatButton.box` with up to 8 `FlatRow` rows (14 px, as the Rift Tank's menus), each the design's name; the
  tooltip adds its sides and threads and the block it was copied from. Click picks a row. Empty: a grey line saying how
  to save one.
- a name field (`FlatButton.field`, 24 characters) and **Save** (this crystal's design, under the typed name);
- **Paste**, **Rename** (to the typed name), **Delete** for the picked row;
- **To card**, **From card**.

Every control has a tooltip, every click a status message (action bar from the server). Shared flat parts only
(`FlatButton`, `FlatRow`, `ListColours` through them), per `docs/ui/STYLE-GUIDE.md` 1b.

## Feature switch

`crystalWeave` gates the recipes (the card and the copy recipe), like every Weave item. The quest is invisible while the
switch is off.

## Recipes

- Weave Design Card x4: shapeless, Draconium Ingot, 2 Paper, Redstone Dust.
- Copying: shapeless, one written card and 1 to 8 blank cards (special recipe, above).

## Other parts

- Art: our own, the Weave card art (steel card, contacts) recoloured: a blank card has no gem, a written card a violet
  gem and grid lines (`tools/make_weave_design_card.py`, plain Python through `pngio`, no Pillow).
- Lang: item name, tooltips with `KeyHints`, messages, screen words, JEI info (`weave_design_card`).
- Guide: the Designs section of the Crystal Weave page gets "Design cards" and "Saved designs"; the card in its `item_ids`
  and its recipe.
- Quest: "Weave Design Card" after the Drake Weave I/O quest, invisible while the switch is off.
- Tab order: `weave_design_card` after the Weave Upgrade Kit.

## Tests

- `WeaveDesignCardTest` (unit): the card's data round trip for version 1 and 2 designs (every key kept, `pf` kept or
  still missing, so the player turn stays 0 for version 1), names (cut, cleaned, defaults), the list (add, replace by
  name, full at 8, rename, rename onto a taken name, delete, a stale row), a newer version refused.
- `WeaveDesignCardGameTests`: sneak-click writes a card from a stack of blanks (one card written, the rest stay blank);
  player A writes a card, player B pastes it on B's own crystal from the Settings (sides and colours land); the Binder's
  saved designs: save, rename, paste from a row, delete, a ninth refused; To card / From card; the copy recipe.

## Picked for the owner

| Question | Picked | Other options |
|---|---|---|
| Card written / read how | Both ways: a crystal or the Binder's list to a card, and a card to a crystal (Paste) or to the list (From card) | Card only from the Binder; card only from a crystal |
| One design or a list on a card | One design per card (simple to hand over; a list stays on the Binder) | A card holding a whole list |
| Name length | 24 characters | 16; 32 (the network name's limit) |
| Copying a card | Crafting: written card + blank cards, the written one stays | No crafting copy (write each card by hand) |
| Where the list lives, how many | On the Binder (`weave_designs`), 8 designs | A list per player on the server; in the crystal's Settings only |
| Same name saved again | Replaces that design | Refuse; add a second one with the same name |
| Sneak + air on the Binder | Does not clear the saved list | Clears it too |
| Paste source when both are carried | A design card in a hand first, else the Binder | Binder first; a choice in the screen |
| Card recipe | Draconium Ingot, 2 Paper, Redstone: 4 cards | Paper and redstone only |
