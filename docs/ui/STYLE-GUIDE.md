# DA screen style guide and word list

The one place every DA screen, Jade line, tooltip and chat message is checked against (#143, part of #65). Later
issues follow this file instead of deciding again. If something here is wrong or missing, change this file in the same
PR and say so in the PR.

- **Owner rules** (same icon per action, side buttons, inventory stays, keep art, shown-name-only renames, no tier
  renumbering, nothing lost on load, ...): [UI-REVIEW-2026-12.md, "Rules decided by the owner"](UI-REVIEW-2026-12.md#rules-decided-by-the-owner).
  They apply to everything below.
- **Earlier rule, still in force**: [STYLE-CHECK.md](STYLE-CHECK.md) (fits 320x240, tooltip on every control, status
  message on every click, toggles green / grey + red corner, no cut-off or shrunk text). Shared code today:
  `ScreenKit` (theme / info / loading messages) and `GadgetView` (toggle, cycle button, status box, colours); shared parts go in the `dev.restjack.draconicascension.ui` package, one class per part (#144, table in
  [UI-REVIEW-2026-12.md](UI-REVIEW-2026-12.md#shared-parts-to-build-first)).
- **Open** items are marked *Open* and name the issue that decides them. Do not decide them in a code PR.

Issue numbers point to the decision. "Proposed" means this guide picked a value nobody has ruled on yet; the shared-part
issue may change it, then updates this file.

---

## 1. Look

### Window and spacing

| What | Rule |
|---|---|
| Size | Fits **320x240** (GUI scale 3 on 1080p). Only exception: the Rift Vault (sized from its channel, scrolls). |
| Margin | 4 px between the window edge and any content. |
| Buttons | 16x16 icon buttons; 2 px gap between buttons in a row (proposed). |
| Text | One line = 9 px, never scaled down. Font: Minecraft's pixel font, or the smooth font (Roboto) while the client option **Smooth screen text** (`[screens] smoothText`, on by default, #79). Every screen extends `ui.DaScreen` / `ui.DaContainerScreen` (vanilla screens take `UiFont.current()` in their constructor) and measures with the screen's font, never `Minecraft.getInstance().font` (`SmoothTextTest`). A text in a fixed-width spot that does not trim must fit in both fonts (`ScreenTextFitTest`). Icon characters (✔ ⌛ ✖ ✕ ○ ★ ☆ ⌂ ⟳ arrows ◀ ▶ ▲ ▾ ■ ◆ ◇ ⌕ ✎ •) come from DA's own glyph sheet in both fonts (#568): white art made by `tools/make_font_icons.py` (one sheet per GUI scale, `textures/font/icons_<8 N>.png`), the first provider of every `font/ui*.json` and `font/pixel*.json`; with smooth text off a DA screen draws `font/pixel_N.json`, the game's letters plus the sheet. A new icon character goes into that script (`FontIconsTest` fails on one used in en_us.json or code that the sheet lacks). The smooth font skips `+ × ± ∞ −`, and a "-" / "+" / "x" button label goes through `UiFont.pixel`. Too long = trim with "..." and the full text in the tooltip (#103). Code: `Texts.trim` in the `ui` package (pixel trim with the font; logic in the plain `TextTrim`, `TextTrimTest`); `Texts.fullIfTrimmed` gives the tooltip line where a tooltip lacks the full text. No screen trims on its own (the test fails on `plainSubstrByWidth`). |
| Lists | Columns wide enough for normal values; a trimmed cell shows its full text on hover (#103). Two name columns side by side share their room by the longest text in each (`Texts.splitRight`), as in the Rift Crystal channel list. |
| Panel colours | Brandon's Core theme only: `Palette.BG` for the window, `Palette.SubItem` for boxes (status box). Sunken list, graph and stats boxes use `ui.ListColours` (#177): `bg` / `edge` / `text` / `dim` / `value` / `hover`, and `ListColours.on(colour)` for a screen's own accent text on them (as given on dark, darkened on light). No hard-coded panel or list colours, so light and dark both work (`ListColoursTest`). |
| Tier colours | One screen palette, `ui.TierColours` (#251): Drake blue, Wyvern purple, Draconic orange, Chaotic red. `argb` for bars, edges and fills, `lite` for highlights, `text(tier, dark)` for tier text that reads in both themes. The Crystal Network Map, Catalyst, Rift list and Rift Vault all use it (`TierPaletteTest`). World models keep their own look colours. |
| Theme | Light / dark is Brandon's Core's shared client theme. The toggle lives in **Settings** (#86, #100); one choice applies to every DA screen. Other choices that apply to every DA screen go in the client file's `[screens]` section (`ScreenConfig`, #130), never per block. |
| Text colours | Plain text: the palette's text colour. Secondary / hint text: grey (`GadgetView.dim()`: `0xFF909090` dark, `0xFF505050` light). Values: aqua on dark, dark blue on light (`GadgetView.value()`). |

### Header

**Title only** (#100). No theme toggle, no "i", no "?", no output numbers (those go to the status box or Info).

### Side buttons (#86)

A column of 18 px buttons in a tab on the window's right edge (`ui.SideButtons`), in the Rift Vault's look: vanilla's
button sprite, a 12 px icon, a green edge while lit (its page or window is open, or it is running). Buttons sit 1 px
apart; a hidden one takes no place. Same order on every screen; a screen shows only the buttons it has. First done on
the Rift Crystal (owner check 2026-12-08); `tools/button_map.py` maps every screen's buttons and where they go.

| Order | Button | Holds |
|---|---|---|
| 1 | **Sides** | The in / out picker in a window (`SidesPopup`). One name everywhere (not "Push" or "Automation"). |
| 2 | **Control** (on / off + redstone, #482), **Redstone output** | Control: click opens the Control panel beside the column (modes, state, signal; keys 1-9, Esc), right-click = next mode, Shift + right-click = back; red only while it waits for redstone. Redstone output: click = next, right-click = back. |
| 3 | **Locate** | The eye, 30 s. Only on blocks you look for from afar. |
| 4 | Block actions | The block's own one-click actions (Vault sort / deposit / search, Rift surge). |
| 5 | **Settings** | Copy / paste / reset settings; light / dark theme (one for every screen); looks-only toggles (Beams, Show flows, Show area, Power arcs, Sound); rarely used options; a **Permissions** section (Owner / Team / Public, locks, who may use it). The gear is the Vault's, same tint. |
| 6 | **Info** | What the block does, its numbers (reach, rate cap, buffer, fees, tier rate, dimension rule, owner), the Guide button. Replaces the "i", the "?" and Brandon's Core's info panel. The one exception is the Rift Vault: it has no Info button; its Controls card is on its settings page (#130). |

A screen with pages shows Settings and Info as pages (the Rift Crystal); one without opens them as a window over the
screen. A second click on a lit Settings / Info goes back. Both windows sit under the block window's title band, never
over the title (Info #275, Settings #283; `InfoScroll.top`).

### Tabs

The tab row holds **pages only**. Toggles, Beams, Locate and redstone never sit in the tab row (#112). One icon per tab
type on every screen (section 2).

### Hotkeys (#130)

- Every DA hotkey sits in one **Draconic Ascension** group in Options, Controls, Key Binds (`ui.DAKeys.CATEGORY`).
  A name reads "Thing: what it does": the thing it works on, a colon, then what it does in lower case ("Portal
  Tablet: open the tablet", #452). A binding is saved by the key's own name, so moving groups keeps it.
- The eleven keys and their defaults (#452; checked against JEI, Jade, FTB Chunks, Draconic Evolution and common
  minimaps, none changed):

  | Name in Controls | Default |
  |---|---|
  | Vault Tablet: open or close the list | Alt+V |
  | Laser Drill: settings strip (hold) | V |
  | Rift Charging: open your charging page | K |
  | Portal Tablet: quick wheel (hold) | ` (the key left of 1) |
  | Portal Tablet: open the tablet | Alt+T |
  | Portal Tablet: open a portal Back | Alt+B |
  | Portal Tablet: open a portal home (Recall) | Alt+H |
  | Shield Gauntlet: knockback pulse (#500) | G |
  | Shield Gauntlet: open settings (#500, #506) | Alt+G (J would clash with map mods) |
  | Shield Gauntlet: plant or pick up the dome (#500 step 3) | Alt+P (Ctrl+G would go off while sprinting) |
  | Shield Gauntlet: chrono burst on the block you look at (#513) | Alt+R (R is free in vanilla; Alt+G is the settings) |

- A new key: its `new KeyMapping(...)` on one line in the form the others use, `DAKeys.CATEGORY`, a lang line in the
  form above, a default no other DA key has (or unbound where a clash with a common mod is likely), and a row here.
  `DAKeysTest` checks the group, the lang line and the name form, that no two DA keys share a default, and the count
  (update it with the table).
- Keys that only work inside one screen (1-0 on the Portal Pedestal, Esc) stay fixed; the screen's Info lists them with
  its hidden clicks (the Rift Vault: the **Controls** card on its settings page). Show a rebindable key as bound
  (`getTranslatedKeyMessage`), never as a fixed "Alt+V".

### Status box (#101)

| Rule | |
|---|---|
| Where | Bottom of the screen, `Palette.SubItem` box (`ui.StatusBox` on vanilla screens, `GadgetView.statusBox` and each screen's own box on Brandon's Core screens). The box always shows (it holds the state). Screens that show click messages as pop-ups (the Rift Vault) follow one DA-wide client choice, `[screens] messages`: Pop-up, Line or Both (`ui.MessageStyle`, `ScreenConfig`; one of the two always shows, #130). |
| Code | `ui.StatusState` (working / waiting / stopped, the colours below) and `ui.StatusLine` (state + lang key + arguments; a server that knows the reason sends it as "ss", "sk", "sa"). Screens colour the state line with `StatusBox.paint` / `StatusBox.colour`. Each block's state codes map to a state in its plain logic class (`RiftLogic.statusState`, `MagnetLogic.statusState`, `PedestalLogic.summary`, `GrinderLogic.statusState` on its `ST_*` codes, `FusionStatus.state`, ...), with unit tests (#101). A Brandon's Core tile syncs its state id like the Rift Crystal's "ss" (Fusion Conductor, #156). On / off words (Fusion Conductor's Auto / Push / Power) use `StatusState.on` colours, never raw GREEN / RED. |
| What | **State only.** No page name ("Links page"), nothing the screen already shows elsewhere, no repeat of the toggles. |
| Wording | State first, reason in brackets: "Buffer empty (nothing feeds it)", "Needs 4 free Wyvern+ injectors, has 2". |
| Clicks | Every click puts a short message on the top line for 2 s ("Locate on for 30 s", "Copied settings"). Before the first server data: `ScreenKit.loading()`. |
| Colours | **Green = working, amber = waiting, red = stopped.** Never colour alone (#102): the line starts with the state's icon, **✔ working, ⌛ waiting, ✖ stopped** (`StatusState.icon`, lang `ui.draconicascension.status.icon.*`); the words "Working / Waiting / Stopped" are for tooltips. `StatusBox.paint` adds the icon; hand-drawn text uses `StatusBox.prefixed` with `StatusBox.argb`; a word that itself names the state (On / Off) uses `StatusBox.word`. `StatusColourTest` fails on a state colour used without them. |

Status colours (readable on both themes):

| State | Dark theme | Light theme |
|---|---|---|
| Working | `GREEN` | `DARK_GREEN` |
| Waiting | `GOLD` | darker amber `0xB06000` (`GOLD` is too pale on light grey; check in game) |
| Stopped | `RED` | `DARK_RED` |

(Green and red are `GadgetView.good()` today.)

Never colour alone (#102), outside the status box too: a list row's state is a word ("Online", "Charging") with the
state's icon in front when it is in a state colour (#179: Rift Charger card rows and Charging page rows, through
`StatusBox.prefixed` and `StatusBox.onList`; #210: a Charging page charger on standby has nothing wrong and shows a grey ○ instead of the hourglass), or the state's icon (the Crystal Network Monitor's alert rows: ✖ problem, ⌛ warning, grey square for a note); a picked list
row has a tick (✓) as well as its green fill; toggles have the red corner when off; Jade state lines use
`StatusBox.paint` like the screen.

### Toggles

One style everywhere (#115; owner confirmed the house style 2026-12-05):

- **On**: green fill (`0xB040C040`) behind the icon.
- **Off**: icon dimmed (`0x90202020` over it) plus a 4x4 red corner (`0xFFD03030`) bottom right.
- Code: `UiIcons.Client.toggleLook` (icon buttons), `wordLook` (worded buttons: the same green, lighter `0x7040C040`
  because it lies over the word, and the red corner when off, no dim), `paint` for hand-drawn ones (#115).
- **Pick-one** (radio) buttons: the picked one is "on", the others "off".
- Labelled switches (icon + word, or a switch list) follow the same on / off colours.
- Tooltip says the name, then **On** / **Off** in green / red, then what it does (`GadgetView.toggleTip`).
- Only exception: the Rift Vault's Pin button lights in the tier colour.

A button that does one thing (Locate, Copy) is a plain icon button, not a toggle. A button that steps through modes
(a redstone output) is a cycle button: click = next, right-click = back, the icon shows the current mode. The
Control tab is the one exception: click opens its panel, right-click = next, Shift + right-click = back (#482).

### Energy bar

- Brandon's Core energy bar (`createEnergyBar`), as all 13 screens with energy use today.
- Tooltip: **Stored: 1.23M / 4M OP**, then the full numbers, then **In** / **Out** rates in OP/t (section 3).
- A Battery / Upgrade slot sits right under the bar, labelled (section 3, "Slots").

### Crystal status glow (#97)

- A crystal keeps its tier colour in every state, the same as the item. Never recolour the crystal for status.
- Status shows as a small glow in its core: **steady** while it runs, **pulsing amber** while its power is low,
  **none** while it is off. Jade says the same in words (the status line, #138).
- Items never glow: they show the placed crystal's idle look.
- Code: `client/StatusGlow` (one state-to-glow mapping per crystal, and the drawing). Blocks that use no power
  (Solar, Crystal Network Monitor, Weave) only glow steady or not at all.

### Scrollbars

- Brandon's Core `vanillaScrollBar`; the mouse wheel scrolls the list under the cursor.
- Dragging a scrollbar gives no status message (Brandon's slider has no click hook; allowed exception in STYLE-CHECK).
- Flat screens (section 1b, the Rift Vault first) use `FlatButton.scrollBar`: a 2 px bar, no track, dragged like `vanillaScrollBar`,
  and not drawn while the list fits (#253). The bar sits inside its list frame at the right edge (4 px wide, 1 px in), and
  the rows leave room for it (Ward Spawns #280; Ward Wards and the Rift Charger's paired list #283).

### Sounds (#140)

One set, all vanilla (`ui.UiSounds`; full list and volumes in [SOUNDS.md](SOUNDS.md)):

- **Click**: the vanilla UI click at pitch 1 on every press, as Brandon's Core's buttons play it. DA's own rows, cells
  and toggles call `UiSounds.Client.click()`. Clicks on empty space or a header stay silent (the status line answers).
- **Alarm**: one low note-block bell (volume 1, pitch 0.6) for the alert Sound way, its Test and the Monitor's Bell (was the Rift Meter's).
- **Repeats**: a sound tied to fast work plays at most once per `UiSounds.MACHINE_GAP_TICKS` (half a second); a block
  alarm at most once per `ALARM_GAP_TICKS` (2 s).
- No new sound files; a new sound reuses a vanilla, Brandon's Core or existing DA sound event.

### Player inventory

Every screen with any item slot shows the player inventory (owner rule 3). Never remove it to save space.

---

## 1b. Flat look (Weave screens; every screen in #196)

The Weave I/O, Tap and Relay screens use a flat look in place of Brandon's Core's raised bevels. It is the look every
DA block screen moves to in #196. Until a screen is moved it keeps section 1. Worked example: `gadget/client/WeaveView.java`.

### Turning it on

- A `GadgetView` returns `true` from `flat()`. That swaps the frame, side column, popups, text fields and Settings rows
  for the flat parts below. A screen moves as a whole: no screen mixes bevelled and flat parts.
- The window itself is flat too (#241): a flat screen returns `FlatWindow.root(gui)` from `createRootElement` (a
  `GadgetView` does it on `flat()`) and builds its side column with `SideButtons.of(...).flat(true)`, so neither the
  window nor the side tab uses Brandon's Core's bevelled `background_dynamic`. `FlatWindowTest` checks it.
- Build every control from the shared parts in `ui/`: `FlatButton`, `SegmentStrip`, `StatusBox.soft` /
  `GadgetView.softStatusBox`, `ListColours`. A screen never draws its own button, pill or frame.

### Parts

| Part | Use | Code |
|------|-----|------|
| Button | Fill with 2 px rounded corners (one cut pixel and a step) and a 1 px edge. Lighter on hover, darker while pressed. Label centred, full size, no shadow. | `FlatButton.create(parent, label)` |
| Button with icon | A 7 px HD glyph in front of the label: funnel for Filter, gauge for Speed, dots for More, a caret after the label when it opens a list. | `FlatButton.create(parent, label, FlatButton.FUNNEL)`, `FlatButton.menu(...)` |
| Icon button | One 16 px HD sprite, nothing else: side column, corner bars. Always with a tooltip naming it. | `FlatButton.icon(parent, () -> FlatButton.hdSprite("info"))` |
| Tab | Only the open tab has a fill, with a coloured line under it. The others are plain text. | `FlatButton.tab(parent, label, lineColour)` |
| Mode pill | One rounded pill for choices that exclude each other (Off / In / Out / Both). The picked part is filled: in its channel colour when it has one, else blue `#5568C8` with white text. Thin dividers between the others. Parts that can't be picked are greyed, with the reason in the tooltip. | `SegmentStrip` |
| Colour swatch | A rounded box in the colour, white edge on hover. | `FlatButton.swatch(parent, rgb)` |
| Window / popup | Soft rounded panel, 1 px edge, a faint line under the title band, a centred HD close X with a soft red hover. | `FlatButton.frame`, `FlatButton.close`; the screen's own window `FlatWindow.root` |
| Text field | Light field with a soft edge (dark in dark mode). Value in the shared text colour, no shadow (#278). | `FlatButton.field(...)`, `FlatButton.flatField(parent)` for a plain one (#283), or `FlatButton.flatten(...)` for a field made elsewhere |
| Status box | A soft panel tinted toward the state's colour (green Working, gold Waiting, red Stopped), with a thin bar in that colour. Line 1 is the state, line 2 the counts. Text starts 3 px clear of the bar (`StatusBox.SOFT_TEXT_X`, #280); plain words after the state take the box's text colour (`StatusBox.detail`), not a list grey. Every text on the box reads at 4.5:1 or more (#283): the dark theme's box is a little darker (`SoftTint.DARK_SHADE`), and a state colour that does not read on its tint is drawn lighter (dark theme) or darker (light), same hue (`StatusBox.softText` / `softColour`, `SoftTintTest`); the bar keeps the plain state colour. | `softStatusBox(root, x, y, w, summary, second)` |
| Card | A group of controls or numbers inside a window: the card fill, rounded, a faint edge; its heading on the top row. | `FlatButton.card(r, x, y, w, h, title)` |
| Stats card | Numbers as rows: the name on the left in grey, the value on the right, so values line up in both fonts. | `StatRows` (#212) |
| Lists | `ListColours` background and edge; the picked row lavender with a green bar on its left, hover a light grey. Scroll bar: a 2 px bar in the edge colour, no track. | `ListColours`, section "Scrollbars" |
| List or info box | A rounded box in the `ListColours` fill and edge. | `FlatButton.box(parent)` |
| Switch | An on / off switch (blue with the knob right when on); in Settings with its name beside it. Every on / off setting in a flat Settings window is this switch, never a 16 px icon toggle (#248; `SettingsSwitchTest`). A pick-one there is a `SegmentStrip` with a name before it (who may use it, comparator output). | `FlatButton.switchButton`, `SidePanel.flatToggleRow` |
| Tick box | Blue with a white tick when ticked, a light field box when not (never a black square). | `FlatButton.checkBox` |
| Info window | Three parts (#256): what the block does (the text), its numbers (a stats card under the text, `SidePanel#stats`; never "Label: value" text lines, #272, `InfoStatsTest`), and a **Guide** row at the bottom (the guide icon and "Guide"; opens the block's page in the Draconic guide, `SidePanel#guide`, pages in `GuidePages`; the Rift screens' own Guide button asks the same way, #272). Grows to its text and card in both fonts, so nothing is cut (#204): past the block window up to the screen's height; what is still taller scrolls with the flat bar and the mouse wheel (#232); the Guide row stays put. Sits under the block window's title band, never over the title (#275, `InfoScroll.BAND`). `InfoPartsTest` checks every Info window has the Guide button and is built by `SidePanel#info`; `InfoScrollTest` checks the box never covers the title. | `SidePanel#info`, `InfoScroll`, `GuidePages`, `GuideNet` |
| List row | A clickable row of a pick list: picked lavender with the green bar, hover grey, grey text when it can't be picked (#213). | `FlatRow.create` |
| Progress bar | A thin sunken track with a rounded fill (a craft's progress under the status box, #213). | `FlatBar.create` |
| Entity filter | Brandon's Core's filter in the list colours, plain text buttons, mob ids green / red for both themes (#213). | `FlatEntityFilter.skin` |
| Tall status box | A 34 px status box lets a long state wrap over two rows, with the counts on the third (#213). | `SoftStatus.create`, 34 px high |
| Drop-down picker | A menu button with the picked name and a caret opens a list window under it: a search box (every typed word in the name, id or mod), then 14 px list rows, the picked one lavender; rows that can't be picked are grey with a short note on the right and the reason in the tooltip. Enter picks the first match, Esc closes, the wheel scrolls (#433). | `DropPicker`, `PickSearch` |

### Colours

Light mode (dark mode in brackets). Use the code's constants rather than typing these values.

- Button fill `#EBEDF4` (`#3A3C4A`), hover `#FAFBFE` (`#474A5A`), pressed `#D3D6E4` (`#2A2C36`), edge `#8E93AE` (`#5C6072`).
- Text `#2E3142` (`#E8E9F0`); greyed `#A4A7B6` (`#7C7F8E`).
- Picked / on: `#5568C8`, edge `#3F50A8`, white text. A part tied to a channel takes the channel's colour instead, with text in
  black or white, whichever reads better (`SidesScene.ink`).
- No pure black outlines and no bevel shading on flat parts.
- Text drawn with vanilla calls (`g.text`) takes its theme colour from `TextInk` (#231): Brandon's Core's `Palette` text
  colours have no alpha, and vanilla skips text with alpha 0. `TextInkTest` checks it.

### Spacing and layout

- One grid: 4–6 px between groups, 2 px between parts of one group (a pill and its chips).
- List rows 18 px or more. Two lines (a name over a dim second line) only when both say something. An empty side is
  one line: "Up", then a dim "Empty". A block that can't take the type reads "Grass Block · no items". Never repeat a word
  on a row ("nothing … nothing").
- Make the window taller rather than scroll a short fixed list (the Weave screen is 240 px so all six sides fit).
- Text stays full size (section 1, "Text"). Rows and buttons grow to fit their words; text never shrinks to fit.
- The block-wide settings (name, look, comparator colour, lock) live in the Settings window, not on the main page. The main
  page is for what the player changes often.

### Icons

- Flat-look icons are HD sprites: 16 px PNGs in `textures/gui/ui/hd/`, drawn at 8 px for glyphs (sharp at GUI scale 2) or
  16 px for icon buttons. Own art only, made by `tools/make_hd_icons.py` (needs Pillow; its files stay as they are) and
  `tools/make_hd_sprites.py` (plain Python, #569): add new ones to the second, never hand-edit the PNGs.
- A control is never a text character (#569): page arrows, search, sort caret and direction, rename, remove and the
  "no side" cross draw HD glyphs (`FlatButton.ARROW_LEFT` / `ARROW_RIGHT` / `SEARCH` / `PENCIL` / `CARET` /
  `ARROW_UP` / `ARROW_DOWN`, `FlatButton.cross`; a glyph-only button is `FlatButton.create(parent, null, glyph)`).
  A colour key drawn on a screen is a small swatch (`FlatButton.swatchBox`), not a "■" (`GlyphButtonsTest`).
- A block's own coloured icons are redrawn in the HD style into an `hd/` folder beside the old art, which stays in
  the jar: the Rift Charger's are in `rift_charge/hd/` (`ChargeIcons`, 24 px drawn at 12; empty-slot hints 32 px).
- Icon characters in text (status icons, stars, arrows) are font glyphs from `tools/make_font_icons.py`, not sprites:
  same white art, sharp at every GUI scale (#568). A button's icon is still a sprite.
- Glyph sprites are white art tinted to the text colour, also on icon buttons (pencil, close, Fit); list a new one in
  `ui/GlyphSprites` (#234). Coloured icons (info, theme, lock) are drawn as they are.
- An icon means one thing on every screen (section 2). An icon button always has a tooltip.

### 3D side view

- Starts at a 3/4 view and fits the block and its six neighbours. The neighbours are a little dimmer than the block.
- Hovering a face lightens it and names it ("East · Chest"). The picked face glows in its channel colour; no dashed debug boxes.
- The view does not move by itself. Turning it to the row under the mouse is off by default; a corner button turns it on.
  Clicking a row may turn the view to that side, smoothly.
- Corner buttons sit in one small bar with HD icons and tooltips: Reset view, Show neighbours, Fit, Follow the list.
- Compass letters (N / E / S / W) stay clear of the corner buttons. The "Drag to turn · click a face" hint fades after
  the first drag or click.
- One view everywhere (#564, `SidesStage`): the same backdrop, floor, corner bar, name tag and legend on every In / Out
  screen, the Quarry's multiblock (`MultiblockSides`) included; only a 1 px edge in the block's theme colour changes. A
  corner button that does nothing on a view (Beams and Follow on the Quarry) is greyed and says so.
- Sizes (`SidesLayout`): `INLINE` (104 px) on a screen (Solar Crystal, Compact Core, Weave I/O and Tap, Quarry Sides
  tab), `WINDOW` (150 px) in the Sides window; a bigger flat drawing (the Vault's 112 px art) sets the square.
- Per-screen behaviour stays an option, not a look: `fromFront` (the Vault), `select` (Weave I/O, Tap face pick),
  `noLegend` (Weave: faces show channel colours), `pointedBy` (a screen's own list).
- The flat drawing (`SidesIso`) stays as the fallback for remote screens, an unloaded or far block and the `sides3d`
  setting off; it sits in the same framed square with the same colours and legend.

### Moving a screen (#196 checklist)

1. Return `true` from `flat()`. Swap every `tk.createFlat3DButton` / bevelled toggle for `FlatButton`, and mode buttons for
   a `SegmentStrip`.
2. Status box becomes `softStatusBox`; Settings rows, fields and popups come from `flat()` for free.
3. Lay out on the grid above; move block-wide settings into the Settings window.
4. Check both themes (light / dark), both fonts (smooth and pixel), GUI scale 2 and 3: nothing clipped, nothing trimmed
   that has room.
5. Run the tests (`SmoothTextTest`, `ScreenTextFitTest`, `LangKeysTest`, the KeyHints check), then an in-game look; tick
   the screen on #196.

## 2. Icons

One sprite per action and per tab type, in **one shared sheet** (#115, #94, done): `textures/gui/ui/<name>.png`, made
from DA's own art by `tools/make_ui_icon_sheet.py` (Info is Brandon's Core's "i"). Code: `ui.UiIcons`, one entry per
icon with the old sprites it replaces and its shared name (`ui.draconicascension.icon.*`). A screen names an icon only
through `UiIcons` (`UiIcons.X.sprite()`, or `UiIcons.Client.material` / `getter`); `UiIconsTest` fails on a screen
that names a `ui/` sprite or a replaced one itself, or draws the on / off colours by hand. New screens use it too.
On / off is drawn by the toggle style above, so a toggle needs **one** sprite, not two. The old files stay (owner
rule 4). Every button and tab, screen by screen, and the block-only icons that stay: [ICONS.md](ICONS.md).

### Actions

| Action | Shared sprite | Replaces | Notes |
|---|---|---|---|
| Info | `bc:info_panel` (Brandon's Core "i") | | side button |
| Settings | `ui/settings` (the Vault's gear, 24 px) | `gadget/settings`, `rift_vault/icon_settings` | side button, Settings tabs (tinted on the side column and Vault) |
| Guide | `ui/guide` | `rift/help` | the Info page's guide button |
| Permissions | `ui/permissions` | `rift/key` | side button / Permissions section (#86), not used yet |
| Lock | `ui/lock` | `ward_crystal/lock` | team lock |
| Redstone (opens a page) | `ui/redstone` | `gadget/redstone` | a button that opens a redstone page or picker |
| Control (on / off + redstone) | `ui/control_on`, `ui/control_with`, `ui/control_without`, `ui/control_off`; `ui/redstone_pulse` for Pulse | `ui/redstone_always`, `_high`, `_low`, `_never` (#488), `field_crystal/red_0..2`, `ward_crystal/red_0..2` | Control side tab and the panel's mode rows, icon = mode (#98, #482, #488) |
| Redstone output | `ui/redstone_output` | `rift/alarm_redstone` | output steps / picker (#98, #148); the Network Monitor keeps its own mode icons `catalyst/red_0..2` |
| Locate | `ui/locate` (eye), `ui/locate_small` (rows) | `gadget/locate`, `field_crystal/locate_small`, `ward_crystal/locate`, `rift_charge/locate`, `rift_vault/icon_ping`, `rift_charge/highlight` | #91: `LocateButton` |
| Power on / off | `ui/power` (lightning) | `gadget/power` | toggle; matches the guide's "lightning button" (#114) |
| Auto | `ui/auto` | | toggle |
| Pause | `ui/pause` | `rift_charge/pause` | toggle (Rift charge page) |
| Push output | `ui/push` | `gadget/push`, `rift/face_push` | toggle |
| Pull input | `ui/pull` | `rift/face_pull` | toggle |
| Copy settings | `ui/copy` | `rift_vault/icon_copy`, `ward_crystal/copy` | in Settings |
| Paste settings | `ui/paste` | `rift_vault/icon_paste`, `ward_crystal/paste` | in Settings |
| Reset settings | `ui/reset` | `rift_vault/icon_reset`, `rift_charge/reset`, `ward_crystal/reset_all` | in Settings |
| Beams (looks only) | `ui/beams` | Solar / Rift beam toggles (`rift/meter_flow` stays the Rift meter's) | in Settings (#86) |
| Show flows in the world | `ui/overlay` | `catalyst/overlay` | in Settings |
| Show area | `ui/area` | `gadget/area`, `field_crystal/area` | in Settings |
| Recipe lock | | Conductor ghost slot | label "Recipe: any" / "Locked: item" (#114, done: two-line label beside the slot) |
| Injector stack mode | `ui/stack` | | icon instead of the number; the word beside it says "1 item" / "Stack" (#114, done) |
| Sides (open picker) | `ui/sides` | Solar letters | `SidesPopup` (#87, done) |
| Side state: off / in / out / both | `ui/side_off`, `ui/side_in`, `ui/side_out`, `ui/side_both` | `gadget/side_*`, `rift/face_off` | same state = same icon on every block (#87); the picker draws the state as an arrow in its colour (section 3, "Sides"); the sprites are for buttons |
| Minus / plus | `ui/minus`, `ui/plus` | `rift/minus`, `rift/plus` | number input (section 4) |
| Add / clear | `ui/add`, `ui/clear` | `gadget/add`, `gadget/clear`, `ward_crystal/clear` | |
| Invert | `ui/invert` | `gadget/invert` | filter, Sensor |
| Search / sort | `ui/search`, `ui/sort` | `rift_vault/icon_search`, `icon_sort` | Vault (tinted) |
| Pin / unpin, favourite | `ui/pin`, `ui/unpin`, `ui/fav` | `rift_charge/pin`, `unpin`, `gadget/fav` | |
| Back / previous / next | `ui/back`, `ui/prev`, `ui/next` | `gadget/back`, `rift_charge/prev`, `next` | previous / next for pages, back for "go back" |
| Refresh / sync | `ui/refresh` | `gadget/sync` | |
| Channel / no channel | `ui/channel`, `ui/no_channel` | `rift_charge/channel`, `rift_charge/no_channel` | channel button on blocks that use a channel |
| New / rename / delete / leave / colour (channel) | `ui/new`, `ui/rename`, `ui/delete`, `ui/leave`, `ui/colour` | `rift/ch_*` | channel screen (#93) |
| Chat waypoint | `ui/waypoint` | | part of Locate (#91); the Ward's JourneyMap option keeps `ward_crystal/jm` |
| Take XP / take levels | `ui/xp`, `ui/xp_level` | `gadget/take_xp`, `take_level` | XP panel (#125) uses word buttons **Take** / **Store** since #125 |
| Graph | `ui/graph` | `rift/graph` | a chart over time |
| Scope: Public / Team / Personal | `ui/scope_public`, `ui/scope_team`, `ui/scope_personal` | `rift/vis_*`, `rift_charge/accept_0..2`, `ward_crystal/share_0..1` | `UiIcons.scope(0 / 1 / 2)`; the Ward's old "Team views" art `share_2` is kept but unused (#252) |
| Battery slot / Upgrade slot | `ui/slot_battery`, `ui/slot_upgrade` | unlabelled grid icon | slot background, `SlotRole` (#112 done, #124) |

### Tab types

| Tab type | Shared sprite | Replaces |
|---|---|---|
| Power / energy | `ui/tab_power` | `ward_crystal/tab_power`, Pedestal `gadget/power`, Solar's sunflower |
| Channel | `ui/tab_channel` | `rift/tab_channel` |
| Flow | `ui/tab_flow` | `rift/tab_sides` (the Sides art is the Sides button's now) |
| Network | `ui/tab_network` | `rift/tab_network`, `catalyst/graph` (the Network Monitor's Graph tab, now named Network) |
| Machines | `ui/tab_machines` | `catalyst/machines` |
| Alerts | `ui/tab_alerts` | `catalyst/alerts` |
| Stats | `ui/tab_stats` | `ward_crystal/tab_stats` |
| Map | `ui/tab_map` | `ward_crystal/tab_map` |
| Rules / filter | `ui/tab_rules` | `ward_crystal/tab_rules` |
| Points / portals | `ui/tab_points`, `ui/tab_portals` | `gadget/points`, `gadget/portals` |
| Settings | `ui/settings` | `gadget/settings` (Portal Pedestal, Portal Tablet) |
| Redstone (page) | `ui/redstone` | Core Monitor "Redstone" (a side button since #86) |
| Extras | none: the page goes away, its contents move to Settings (#86) | `rift/tab_extras` |

Block-only pages (Void, Wards, Spawns, Crystals, Pylons, ...) keep their own icon; a second block that gets the same
kind of page moves it to the shared sheet. The tab tooltip's first line is the tab type's name from this table, the
same on every screen (`UiIconsTest.tabsUseTheSharedNames`).

---

## 3. Word list

Use these words on screens, tooltips, Jade, chat, the guide, JEI, quests and the wiki. "Stop using" words are listed at
the end with what replaces them.

### Flow (#92)

| Meaning | Word | Example |
|---|---|---|
| Total moved so far | **Sent** / **Received** | "Sent 1.2M · Received 800k OP" |
| Live rate | **In** / **Out** | "In 4.1k OP/t · Out 3.9k OP/t" |

Applies to every screen and Jade line. "Got", "Recv", "Sending" (as a total) go. Done in #92; `FlowWordsTest` fails on
"got" or "recv" anywhere in `en_us.json`, and on sent / received / sending in an OP/t line.

### Redstone control: what an incoming signal does (#98)

| Mode | Shown words | Replaces today |
|---|---|---|
| Ignore redstone | **Always on** | Ignore, Ignored (always on), Ignore redstone |
| Run with a signal | **With signal** | Signal, On with a signal, Run while powered, Run when powered |
| Run without a signal | **Without signal** | No signal, On without a signal, Run while not powered, Stop when powered |
| Never run | **Always off** | (Compact Generator and Mob Grinder before #98; every block since) |
| One job per pulse (optional) | **Pulse** | One craft per pulse (Conductor) |

Old saved modes map to the nearest new one (owner rule 7); check each block's meaning when mapping.
Only blocks that run one job at a time offer Pulse. The modes are picked on the Control tab and panel (#482: click
opens the panel, right-click = next, Shift + right-click = back). Jade and the status box use the
same words; "RS:" as a label goes (write "Redstone:").

Built in #98: `ui.RedstoneControl` (modes, saved ints, words; plain Java) and `ui.RedstoneButton` (the button,
tooltip, status line and Jade line); since #482 the side tab and its panel are `ui.ControlPanel` (state, why and
signal lines, `ControlPanel.idleLine` for the status line). Every block with redstone control uses them: Field, Ward,
Solar and Rift Crystals, Rift devices, Compact Core, Rift Magnet, Compact Generator, Mob Grinder, Fusion Conductor (the
only one with Pulse), Soul Spawner (#227: Always on / With signal / Without signal only, `SpawnerLogic.REDSTONE`),
Enchanter (#435), Repair Station, Celestial Manipulator (its own modes, below), and since #487 Rift Charger, Weave I/O
and Weave Tap. Player-facing list: `docs/wiki/control-tab.md`. Saved ints keep their meaning: 0 Always on, 1 With signal, 2 Without signal on every block; Always off is the
new 3, except on the Conductor, whose 3 stays Pulse and Always off is 4. Tooltip: "Redstone", the mode in gold, the
block's own note in grey, then the key hints. Jade shows "Redstone: <mode>" when it is not Always on. The icons
`ui/control_on`, `ui/control_with`, `ui/control_without`, `ui/control_off` (power sign, lit torch, unlit torch, crossed
power sign; `UiIcons.CONTROL_*`) are the shared set on the tab and the panel's rows since #488; Pulse keeps
`ui/redstone_pulse`. The first set, `ui/redstone_always`, `_high`, `_low`, `_never` (#115), is no longer drawn; the
files stay (owner rule 4). A block may add its **own modes** (#122): `RedstoneControl.withOwn` mixes shared modes and
the block's `RedstoneControl.Extra` entries (id, word, info line); saved ints keep their place, code 0 is the default
(Always on, or the block's own "redstone does nothing"), the cycle shows the default, then the shared modes, then the
block's own. Its own modes have no shared icon, so the button shows the word (`RedstoneButton.createWorded`); Jade uses
`RedstoneButton.jadeLine(control, code)`, hidden for code 0. First user: the Celestial Manipulator, **Off / Pulse /
Strength / Night**: its default is called Off, not Always on, because the block does nothing on its own; Pulse is
the shared mode. Its
Strength mode shows the signal for each action under the action buttons (1-10, 11-15 = Stop).

### Redstone output: what the block gives out (#98)

A separate picker from redstone control. Pattern:

- First option is always **Off**.
- A 0-15 strength: **"<thing> level"** (Fill level).
- On / off: **"On while <state>"** or **"On below <limit>"** (On while full, On while draining, On below alarm).
- The Monitor's list is the model: **Off / Fill level / On below alarm / On while full / On while draining / On while the alarm rings** (the last since #107).
- Comparator notes say what is read: "Comparator: fill level". Say when the comparator reads before Invert (Sensor, #118).
- One meaning per block. The Celestial Manipulator reads fill level only since #122 (it used to read 15 while a skip
  ran); a running skip shows on its screen, status box and Jade.

Sensor and Monitor output words follow this pattern when #98 / #107 / #118 build them. The Crystal Network Monitor
already uses it (#113): **Off / On below 20% charge / On while there are warnings**, saved ints 0 / 1 / 2 unchanged; its
screen message is "Redstone output: <mode>" like the Core Monitor's. The shared picker (`ui.RedstoneOutput`) is #148.

Built in #123: `ui.RedstoneOutput` (plain Java: options with Off first, saved ints per block, `load` for broken saves,
`level` / `on` for the strength; `own` makes a block's own option such as "On while there are warnings") and
`ui.RedstoneOutputPicker` (the words, the tooltip "Redstone output", the option in gold, its info line, then the key
hint; the status line "Redstone output: Fill level"; "Signal now: 12"; a worded cycle button for screens with no
room, click = next, right-click = back). First user: the Core Monitor's **Redstone** page, one pick-one row per
option and the picked option's info with "Signal now". The other blocks move onto it in #148.

Moved in #148 (saved numbers keep their meaning):

| Block | Options (saved ints) | Look |
|---|---|---|
| Crystal Network Monitor | Off 0, On below 20% charge 1, On while there are warnings 2 (`CatalystLogic.OUTPUT`) | its cycle button (sprites `catalyst/red_0..2` until `ui/redstone_output` exists); comparator note in the tooltip |
| Rift Meter alarm | merged into the Monitor's list as **On while the alarm rings** (#107; an old Meter's `rso` loads as it) | the Monitor's Redstone page |
| Portal Pedestal | On while a portal is loading or open (`PedestalLogic.OUTPUT`, nothing to set, not saved) | info button: "Redstone output" and `RedstoneOutputPicker.fixed` tooltip with the comparator line |
| Sensor | no picker: the strength follows the watch | the output number's tooltip says "Redstone output", "Signal now: 12" and, Draconic+, "The comparator reads the value before Invert" |

The Celestial Manipulator's redstone (Off / Pulse / Strength / Night) picks an action, not an output: it stays on
`RedstoneControl`.

### Alerts (#123)

Every block that sends alerts (Core Monitor today; the Monitor merge #107, the Rift Meter's chat #96 and the Crystal
Network Monitor #113 next) uses the same model, `ui.Alerts` (plain Java) and `ui.AlertSender` (server):

- **Ways**: **Chat message**, **Toast**, **Sound**, and **Also to my team**. Each is a toggle with a **Test** button
  beside it. Test sends a sample marked [TEST] to the clicking player only; Team's Test lists who of the team is
  online to get them. Switching a way on no longer sends a test by itself.
- **Who**: the owner when online; with Team on, every online player of the owner's team (the same team rule as
  settings: FTB Teams, scoreboard team or `/rift party`).
- **When**: each watched condition alerts once when it turns bad, not again until it was fine in between, and never on
  the first check after a load (`Alerts.Edge`).
- **Lines**: chat "[Core Monitor] Main core: Below 10% (now 8.5%)" (block name, what it watches, what happened);
  toast title = what it watches. Words: `ui.draconicascension.alerts.*`; each block's "what happened" is its own key.
- Saved as one int of bits (chat 1, toast 2, sound 4, team 8: the Core Monitor's own bits, so saves keep them); new
  blocks start with chat + toast.
- Owner rule 13 (notifications that reach other players are off by default): Team starts off.

### Chat and action-bar messages (#133)

Every chat and action-bar line, its colour and who gets it: [MESSAGES.md](MESSAGES.md). In short: the **action bar**
for short feedback on what you just did; **chat** only for what is worth keeping, starting "[Block name] ..." like
the alerts; one colour set with the command replies (`ui.Feedback.Kind`: info light purple, rows grey, done green,
nothing changed / warning gold, refused red); nothing reaches other players unless switched on (owner rule 13).

### Sides (#87)

One picker on every block with side settings: the Rift Vault's drawing. An isometric box seen from the front-right,
one arrow per side, the side's name beside it; hidden sides (Back, Left, Bottom) dashed. Click an arrow, a name or a
face: next state; right-click: back. Where there is room the list of the six sides and a legend sit beside it.

| State | Word | Arrow | Colour | Replaces today |
|---|---|---|---|---|
| Nothing in or out | **Off** | grey cross | grey | Off, No push |
| Goes into the block | **In** | points into the box | blue | Pull, Input, Insert |
| The block gives out | **Out** | points away | orange | Push, Output, Extract, Sends power |
| Both ways | **Both** | both ways | green | Both |

- Cycle order is always Off, In, Out, Both (states a block does not offer are skipped).
- Saved ints keep their meaning per block (`ui.SideControl` tables: `VAULT`, `RIFT`, `CORE`, `OUT_ONLY`); nothing in a
  save changes.
- Tooltip: the side's name, then "<word>: <what it does on this block>" in gold, then a "Next to" line where the block
  knows it, the block's note in grey, then the key hints. Click message: "North side: Out".
- Names: world sides **Up, Down, North, South, West, East** (letters U D N S W E); blocks that save from their front
  (the Vault) use **Front, Back, Left, Right, Top, Bottom** with the compass letter beside it. A block with no front is
  drawn as the player sees it: the side facing the player is the Front of the drawing.
- Flat drawing sizes: `SidesIso.VAULT` (112 px, full names), `MEDIUM` (92 px), `SMALL` (66 px, letters only); it is
  drawn in the middle of the view's square (`SidesLayout`, #564).
- Each side's name sits clear of its arrow (#208): 5 px past the arrow's end (its cross or head) and inside the
  drawing; where a wide name is pushed back toward the box, the arrow ends short of it. `SidesIsoTest` checks the gap.
- No room on a screen: a **Sides** button (`ui/sides`) opens the picker in a window over the screen (`SidesPopup`;
  the Rift Magnet). Its tooltip lists the sides that are not Off.
- Code: `SideControl` (states, saved ints, words; plain Java), `SideFrame` (world and relative sides), `SidesIso`
  (the drawing's geometry), `SidesPicker` (drawing, list, legend, tooltip, clicks), `SidesPopup`, `SideRowFit` (#288: the
  list rows' columns; a row's detail starts after the widest name and ends a gap before the "!" column and the widest
  word, so a long detail is cut with "..." at the same place on every row). Users: Rift Vault,
  Rift Crystal (and the Creative / Void crystal), Compact Energy Core, Solar Crystal, Rift Magnet, Compact Generator (#117, `SidesPopup`).
- Stop using for a side state: Push, Pull, Input, Output, Push faces, Output faces, "Sends power".
- **Select mode** (#185, `SidesPicker.select`, plain rules in `SideSelect`): on a block whose sides each hold several
  settings (the Weave I/O and Weave Tap), a click on a face or a row picks that side and the screen shows its settings
  in a panel under the view; the picked side has a green outline and a green bar on its list row. A face that carries
  several kinds shows one state: Off, In, Out, or Both when they differ.

### Locate (#91)

- Word: **Locate**. Eye icon (`ui/locate`, rows `ui/locate_small`) on every row and block; click the eye or the row.
- **30 s**, click again to stop; also puts the position in chat as a JourneyMap waypoint. One colour (purple) on every
  screen; the lit eye sits on a purple box.
- Messages: "Locating <name> for 30 s" / "Locate off". Hint: "Click: Locate (30 s)" / "Click: stop locating".
- Tooltip: "Locate", the screen's own line if any, "Shows it through walls for 30 s and puts it in chat as a map
  waypoint", then the hint.
- Code: `LocateButton` in the `ui` package (`click`, `isOn`, `hint`, `tooltip`, `drawEye`, `create`); the world side is
  `LocateMarks`, the time and waypoint text `LocateWaypoint` (plain Java). `LocateTest` fails on Ping / Highlight in
  the lang file and on a screen that sets its own marks.
- List rows (the Rift Vault's vault list, #130): the row eye (`drawEye`) at the row's end; a click on the eye or the row.
- Stop using: Ping, Pinging, Highlight, Highlighted, "show location".

### Who: scope and permissions

| Word | Means |
|---|---|
| **Public** | anyone |
| **Team** | you and your team |
| **Personal** | only you |
| **Owner** | the player who placed / owns it |
| **Team lock** | on: only the owner, their team and operators may use it (Celestial Manipulator) |
| **Owner lock** | on: only the owner and operators may change it, even with team sharing (Ward Crystal, Crystal Weave) |
| **Operator** / **op** | a player with permission level 2; passes settings everywhere, use only where the block says so |

Same three scope words on vaults, Rift channels, the Rift Charger, the Ward and the Portal Pedestal (#130). The Ward's
label is **Scope** too; it says who may change it (anyone may look), so Public is greyed there (#252).
Stop using "Private" (the `/rift set ... visibility` command takes `personal`; `private` still works, #135).
Who counts as team, ally or op, and every block's rules: [TEAMS.md](TEAMS.md) (#135).

### Slots

| Label | When |
|---|---|
| **Battery** | the slot's item is drained as a power source (Portal Pedestal's Power page, done in #124; Mob Grinder, #126) |
| **Upgrade** | the slot's item multiplies something (Solar Crystal #112, Fusion Conductor #114) |

Shared label and icon; the tooltip says the effect on this block ("Upgrade: bigger buffer"). Code: `ui.SlotRole` (lang keys
`ui.draconicascension.slot.*`, empty-slot icons `ui/slot_battery`, `ui/slot_upgrade`; made by `tools/make_ui_slot_icons.py`;
first used on the Solar Crystal, #112). "Capacitor" stays the
item's name, never the slot's label.

### Numbers and units (#99)

- **Up to 3 significant digits**, no trailing zeros: 999, 1.2k, 4.1k (not 4.10k), 12.5k, 125k, 1.25M, 4M.
- Suffixes: k, M, G, T, P (#99; E only past 1000P, the top of a long). Rounded half up, so 999,500 shows 1M.
- One formatter: `ui/NumberFormat` (`shortNum`, `full`, `op`, `opt`, `fullOp`, `fullOpt`, `duration`, `durationShort`,
  `durationTicks`, `seconds`, `percent`).
  No per-block number helpers.
- The full value, with thousands commas, in the tooltip: "4,100 RF".
- Energy: one unit for amounts, the same unit **/t** for rates, everywhere. Which unit is the player's choice (#301):
  **RF** / **RF/t** by default, **OP** / **OP/t** with `[units] energyUnit = "OP"` in the client config. The same energy
  at 1:1; Draconic Evolution's own screens keep OP. A per-second rate (rare; the Weave's per-move lines) is RF/s / OP/s.
  - Lang values never write the unit: `{E}` (amount), `{E/t}` (rate), `{E/s}` (per second), filled in when the text
    is shown (`ui/EnergyUnit`, `ui/UnitLanguage`). Code uses `NumberFormat.op` / `opt` / `fullOp` / `fullOpt`, or
    `amountUnit()` / `rateUnit()` for a bare unit. Server messages send numbers and a lang line with the token, never
    a finished unit string. `EnergyUnitTest` fails on OP, RF or FE in en_us.json (allow list: prose about DE's own OP).
  - One exception, a player choice (owner, #99 / #123): the Core Monitor's unit picker **Mine / OP / RF / FE / J**
    (Mine = the viewer's own Draconic Evolution setting); new monitors start on **OP**, placed ones keep their saved
    choice.
- Time (#146): `NumberFormat.duration`, up to two units with a space before each: "30 s", "1 min 30 s", "5 min",
  "3 h 5 min", "2 h", "2 d 4 h". `durationShort` gives one unit for tight spots (list columns, "~" guesses): "5 min",
  "3 h". `durationTicks` takes ticks and rounds up, so a countdown never shows "0 s" while it runs. `seconds` is for
  short settings in ticks: "0.25 s", "2.5 s". Lang lines take the whole time as one `%s` ("Cooldown: %s"), never
  "%s s". A time of day stays "09:24". `DurationGuardTest` fails on a hand-rolled time in code or lang.
- Item counts on slots (#236, #277): `ui/SlotCount`. Vanilla's look on both themes: white with vanilla's dark shadow
  (1 px right and down), so a count reads over dark items on the light theme too. A count takes at most 17 px in
  Minecraft's font, so the counts of two slots keep a 1 px gap. From 100 a count is cut down, never rounded up: "256"
  shows ".2k", "999" ".9k", "1,999" "1k", "85,156" "85k", "654,321" ".6M". The tooltip has the exact number. A
  drag-split count stays vanilla's yellow. #277 replaces the #236 rule (0-999 in full, shadow straight down) and #237's
  dark count on the light theme.
- Percent: "45%".
- Counts (#254): never "link(s)". A lang line with a count has a plain key ("%s links") and an `_one` key ("%s link"),
  picked with `ui/Plural.key(key, n)`; no English "s" added in code. A line with two counts names them instead
  ("Points: %s · Spots: %s").
- Short dimension tags (#254): **OW**, **N**, **E** (a lone "O" reads as zero in the pixel font); full names elsewhere
  ("Overworld"), never the raw id path ("overworld", "the_nether").
- Capitals: a screen writes words in sentence case ("Charging", "Tier 2 core"). Only the Core Monitor's wall display
  keeps its capitals ("CHARGING"); its screen reads the same state from `Word.screenKey()` (#254).
- `WordingTest` fails on "(s)", "OP/tick" or "OP per tick" in en_us.json, and on a fixed hotkey name (#255).
- Typed values: see section 4.

### Tooltips (#104)

```
Name of the control            (white)
State or value: On / 1.2k OP/t (green / red for On / Off)
What it does, one short line   (grey)
Click: next                    (grey; key hints last)
Right-click: back
Shift-click: steps of 10
Ctrl-click: steps of 100
```

- Key hints always in this order: **Click, Double-click, Right-click, Sneak + right-click, Shift-click,
  Shift-right-click, Ctrl-click, Ctrl+Shift-click, Scroll, Drag, Alt-click**. Only the ones that do something.
  (#104 added Double-click, Sneak + right-click, Shift-right-click and Drag, which DA already used, in the places
  shown.)
- Form: "**Key: effect**", no full stop. Spelling: "Right-click", "Shift-click" (with a hyphen). Not "Left-click",
  "Shift:", "Ctrl:", "Wheel:" or "right:".
- Not "Click for the next mode, right-click for the one before" (one hint per line instead).
- Item and block tooltips use the same form for using it in the world: "Right-click: open its screen",
  "Sneak + right-click: show flows in the world", last.
- Shared words: a cycle button says **Click: next** / **Right-click: back**; number steps say **steps of N**
  ("Shift-click: steps of 10"); finding something in the world is **Locate** (#91).
- A status line (not a tooltip) that lists several hints keeps the same form and order, joined by " · "
  ("Shift-click: a stack · Ctrl+Shift-click: all of it · Scroll: one item · Alt-click: lock a slot").
- Code: `KeyHints` in the `ui` package builds the lines (`KeyHints.cycle()`, `KeyHints.of().click(...).shiftClick(...)`;
  `ScreenKit.hints` turns them into grey tooltip lines). One lang template per key (`ui.draconicascension.key.*`,
  "Click: %s"); the effect is the screen's own lang key. `KeyHintsTest` checks this order and fails on a hand-written
  hint in `en_us.json` that is not in this form.
- **Item and block tooltips are short, details with Shift** (#447): by default only what it is and its key state
  (stored energy, charge, links, mode, saved settings). Numbers, tier limits, hints and key hints show while Shift is
  held; without Shift one grey line "Hold Shift for details" stands for them. No hint when there is nothing more; a
  single detail line shows as it is. Code: `ShiftTooltip` in the `ui` package (rule in plain `ShiftLines`; `add` short, `detail` details,
  `into` the tooltip). `ShiftTooltipTest` checks the rule and fails on an item tooltip with more lines that skips it.

### Filters (#120)

Every block with a filter uses the same editor words and typed syntax. Code: `ui/FilterList` (plain Java: syntax,
matching, the switch, the held-item choices; `FilterListTest`) and `ui/FilterEditor` (the screen words, tooltips and
messages). Each screen still draws its own rows.

- **Switch**: **Allow list** / **Deny list**, plus **Filter off** where the block has it (Rift Magnet). Stop using
  "Block list" (the Rift Vault's old word; its saved data still says `block`).
- **Count**: "3 / 32 entries"; a filter with separate item boxes says "3 / 18 items · 1 / 8 tags and mods".
- **Typed syntax** (the fallback): `minecraft:cobblestone` (bare `stone` = `minecraft:stone`), `@mod`, `#tag` (bare
  `#ores` = `#c:ores`). World filters (Sensor): a player name or `p:Name`, `e:zombie` (mob), `i:stone` (dropped item).
- **"+ held item"** button (the first way to add): Click: add it · Right-click: next choice (its mod, its tags; on the Sensor the held item as a dropped item, or a spawn egg's mob, #118) ·
  Shift-click: add its whole mod. The tooltip says what a click adds ("Adds: Tag: c:ores", "Choice 3 of 5").
- Entry names: the item's name, "Mod: create", "Tag: c:ores", "Player: Steve", "Mob: Zombie", "Dropped item: Stone";
  mods purple, tags amber.
- Messages: "Added ...", "... is already on the filter", "The filter is full (32 entries)", "Removed ...",
  "Filter cleared", "Not a filter entry: ...", "... can't go on this filter".
- Saved entries never change on load: a Rift Magnet entry saved as `#minecraft:logs` from a typed `#logs` stays.

### XP tanks (#125)

Every block with an XP tank (Mob Grinder, Rift Magnet, any later XP block) uses the same XP panel:

- **Box**: "Lv 30" (the levels the tank is worth from level 0) on the left, points "1.4k / 50k" on the right, a tank bar
  (how full, vanilla XP green on black) under them, then **Take** and **Store**.
- **Steps**: Click 1 level, Shift-click 10 levels, Ctrl-click all of it (also with Shift). Take gives levels on top of
  yours; Store puts yours in (a part level counts as one). Never more than the tank holds or has room for.
- **Tooltip**: "XP tank", "28,000 / 50,000 points", "Worth 120 levels from level 0", the liquid XP line, the comparator
  line. Button tooltips: name, what it does, the key hints.
- **Liquid XP**: "Liquid XP: 560,000 mB. Pumps and pipes can drain it (20 mB a point)." or "Liquid XP: none (needs a mod
  with a c:experience fluid)." Pumps may ask for any `c:experience` fluid; drain only, whole points.
- **Comparator line**: "Comparator: XP tank fill, 0-15" when it reads the tank (Mob Grinder), else "Comparator: <what>,
  not the XP tank" (Rift Magnet: item buffer fill).
- **Messages**: "Took 10 levels from the tank", "Stored all of it in the tank", "The XP tank is empty", "The XP tank is
  full", "You have no XP to store".
- Only players who may change the block use the tank; the server checks that and clamps the level count (at most
  10,000 a click). Saved data is unchanged (the tank is still one int of points per block).
- Code: `ui.XpMath` (plain Java: levels, take / store amounts, steps, mB, comparator; `XpMathTest`), `ui.XpPanel` (the
  box for Brandon's Core screens), `ui.XpTanks` (server: the Take / Store request and liquid XP).

### Rift channels (#93)

Every block on a Rift channel uses the same channel parts, built from the Rift Crystal's Link and Channel pages:

- **Channel list**: one row per channel: sigil in the channel's colour, name, owner or team (both trimmed, #103),
  Personal / Team / Public icon, member count. Click a row to join it.
- **Joined marker** (#85): a block is on one channel at a time, so one row is marked as joined, apart from the hover
  highlight: a green bar at its left edge and a green tick-and-"Joined" badge before the icons (the owner column gives
  way to it). Its tooltip ends "Joined: this block is on it"; every other row ends with the click hint naming the
  channel: "Click: join MyNetwork", and on the pick page's "No channel" row "Click: leave MyNetwork". Buttons that
  join or leave name the channel too ("Leave MyNetwork" on the Rift Crystal's Link page). Code: `ui.ChannelJoin`
  (plain Java, `ChannelPartsTest`). Vault channels (the Rift Vault's three colours) are not picked from a list, so
  they have no joined row: the Vault's Channel card already shows the name and colours it is on.
  Tooltip: name, "by ...", visibility, "Your role: ...", "4 members", then "Joined: ..." or the click hint.
- **Pick page**: blocks that use a channel but don't manage one (Rift Charger, Compact Core storage, Rift Vault push
  card, Rift Magnet power source, Portal Pedestal power page, #156) keep their channel button: click opens the list ("No channel" first) over the block's screen, right-click
  steps back one channel. Back or Esc changes nothing.
- **Members and roles**: the owner first, then each listed player and role. Click for the next role (Manager, Member,
  Blocked, Remove), right-click back. Only managers change roles; the owner's row never changes.
- **Make, rename, delete, roles**: only on a Rift Crystal's Channel page (one place). The Permissions side button
  (#86) takes the roles and the add / manager / remove / hand-over row later.
- **No channel log** on any screen (owner, 2026-12). Who joined, left or changed what goes to the server log only when
  the server turns on `[auditLog] riftChannels` (off by default). The same `[auditLog]` section has `celestial` (on by
  default, #122) for the Celestial Manipulator's lines.
- Code: `ui.ChannelRows` (the row the server sends, plain Java), `ui.ChannelJoin` (click words, plain Java), `ui.ChannelRoles` (role order, plain Java;
  `ChannelPartsTest`), `ui.ChannelList`, `ui.ChannelMembers`, `ui.ChannelPicker` (Brandon's Core), `AuditLog`.

### Crystal networks: one network view (#113)

- The **Crystal Network Monitor** (was Crystal Catalyst) is the one place that reads a Draconic crystal network: its
  walk (`CatalystWalk`) is the only one in DA, called only by the Monitor's tile (`NetworkMonitorFilesTest`).
- Any other view of a network shows a Monitor's data instead of walking the network itself. The Portal Tablet's
  **Network Map** (#10) lists your Monitors and shows their snapshot remotely (`CatalystNet` / `CatalystLogic`, the
  same totals, counts and alerts; strangers get the limited view, audit L6). Server side since #10: `CatalystIndex`
  (loaded Monitors), `CatalystTile.mapState()` (last snapshot, never walks), `NetworkMap` (summary, plain Java),
  `NetworkMapService` (your and your team's Monitors). The map is its own flat screen, `NetworkMapScreen`, opened from the
  Portal Tablet's side column (Map button); view maths in `MapFrame` (`docs/plans/network-map-and-guide.md`).
- Screen, Jade (`DAJadeCatalyst`) and the redstone output share one status rule, `CatalystLogic.statusState`: not
  linked or a problem alert = stopped, warnings only = waiting, else working. Rates are OP/t only (owner, #113).
- Network Map counts (#279): a map row, the status line and the Warnings tab badge read one count, the row's
  `nw` / `nb` (`NetworkMapText.split` / `badge`). On the map, `nw` also holds the link warnings the tab lists (a link to a
  block that is no crystal, a link out of range), and a network whose only warning is a link reads waiting. Grey notes
  (a chunk not loaded, a full I/O crystal) are listed but never counted. A narrow row keeps every count as icon and
  number ("61% · ✖ 1 · ⌛ 2") instead of dropping one (`NetworkMapCountsTest`).
- Alerts: the Alerts page lists live conditions (unpowered / capped machines, empty or low crystals, unloaded chunks,
  full I/O crystals, Ward Crystals low or down). Chat / toast / sound / team delivery with a TEST, like the Core
  Monitor's, comes with the shared alert model (#123, #107, #96).

### Saved settings on a broken block (#106)

Every DA block that has settings keeps them on its item when broken (pickaxe, wrench, an explosion that drops it), the
same way, and its item tooltip shows **one aqua line**: "Saved settings: 3x3x3 box · 2 filter entries", or "Saved
settings: back when placed" when there is no short summary. Stored OP keeps its own "Stored: ..." line (power handling
did not change). Code: `SavedSettings` in the `ui` package (the line, and the pattern in its doc comment).

- The item carries settings only when they differ from a new block, so untouched blocks still stack.
- The owner never travels (the placer owns it); nor do positions of other blocks (links, picked machines).
- A fusion tier upgrade carries the settings to the new tier.

| Block | Keeps settings | Notes |
|---|---|---|
| Rift Crystal, Creative Rift (Void) Crystal | yes | rejoins its channel if the placer may join |
| Rift Charger | yes | |
| Rift Magnet | yes | settings, XP, OP; the item buffer drops; since #106 an untouched one stacks |
| Compact Energy Core | yes | with OP |
| Sensor | yes | |
| Ward Crystal | yes | the chunk pattern moves with the crystal |
| Portal Pedestal | yes | its points and OP |
| Rift Vault | yes | its channel (colours) |
| Celestial Manipulator, Compact Generator, Mob Grinder | yes | with OP (and XP); the generator also its tank and Out sides (#117); the grinder also its zone, drop sides and Rift channel (#126) |
| Field Crystal | yes, since #106 | box, list mode, default cap, redstone, area / arcs, air and food; picked machines and the buffer stay behind |
| Solar Crystal | yes, since #106 | redstone, faces, beams; links and the buffer stay behind |
| Crystal Network Monitor | yes, since #106 | redstone output mode |
| Fusion Conductor | yes, since #106 | power injectors, auto-craft, push output, redstone, recipe lock (Brandon's Core way, with its OP) |
| Monitor | Rift only (#107) | watching a Rift channel: its channel and alarms (as the Rift Meter did); core kinds keep nothing (open): a screen of up to 4x4 panels, and its link lets the holder change the core's limits: needs the owner |
| Vault Terminal, Chaos Crux, Chaos Planter Feeder | no settings | OP only, as before |
| Trophy Pedestal | no | its item drops; spin on / off and the owner stay with the block (#127) |

### Jade (#105)

Jade says what the block's screen says, in a short line (about 45 characters, `JadeText.MAX_CHARS`).

- A line the screen also shows uses the **screen's lang key** (Rift flow, sides, mode, surge, Void limit; Compact
  Core faces; Mob Grinder kills; Generator fuel left; Pedestal Use words; Weave In / Out). Jade-only keys are only
  for lines no screen has.
- Shared lines (`compat.JadeLines`): **Stored: 1.23M / 4M OP (31%)**, **In 4.1k · Out 3.9k OP/t**, **Owner: name**;
  redstone through `RedstoneButton.jadeLine` ("Redstone: With signal", hidden when Always on) on every block with
  redstone control.
- Numbers: `NumberFormat.shortNum` (never the full number), times `NumberFormat.duration`. Units in the lang line.
- A flow line whose screen box gives the unit only in its header tooltip ("in OP/t") gets the unit from `NumberFormat.opt` in Jade.
- `JadeWordsTest` checks the stop-using words below in every Jade line, Jade-only copies of a screen or shared line,
  hand-written English, full numbers and units in Jade code, a redstone line on every block with redstone control,
  and unused Jade keys. Old names stay in Jade only while the block itself still has them.
- Every DA block has a provider or a reason it has none, and the same kind of info is shown the same way: one line
  order (state, stored, key values, modes and channel, redstone, then with details the owner last), and the shared
  lines carry their own colour. Table and order: [JADE.md](JADE.md) (#138); `JadeCoverageTest` and `JadeWordsTest`.

### Commands (#132)

Every DA command is listed in [COMMANDS.md](COMMANDS.md), with the old forms that still work.

- **Words**: `list` lists all of a kind, `show` shows one thing, `on` / `off` switch; other verbs say what they do
  (`set`, `delete`, `move`, `invite`, `accept`, `leave`). Values use the words above (`personal` / `team` / `public`,
  tier and dye names). A renamed form keeps the old one working, for admins and command blocks; help shows the new one.
- **Help**: a bare root (`/rift`, `/rift party`, `/rift vault`, `/da`) or `help` lists the commands the player may use;
  a command typed with parts missing says "... is not complete. Usage:" and shows its usage. Lines are clickable.
- **Tab-complete** on every argument.
- **Colours**: list / show title light purple, rows grey, a change made green, "nothing changed" and news for another
  player gold, errors red. Every error says what to do next ("No Rift channel called x. /rift list shows every
  channel's name and id."). Admin changes also go to the other ops.
- Code: `ui.CommandHelp` (plain Java: the table, help rows, usage forms; `CommandHelpTest`) and `ui.CommandFeedback`
  (the lines, help and usage commands, suggestions). A GameTest checks the real command tree against the table.

### Names (shown names only; ids and saved data stay, owner rule 5)

| Today | New name | Issue | State |
|---|---|---|---|
| Drake / Wyvern / Draconic / Chaotic Advanced Dislocator Pedestal | Drake / ... **Portal Pedestal** | #124 | done (#124) |
| Rift Terminal | **Vault Terminal** | #119 | done (#119) |
| Rift Tablet | **Vault Tablet** | #130 | done (#131; ids `*_rift_tablet` stay) |
| Rift Colour Key | **Vault Colour Key** (matches Vault Tablet, Vault Terminal, Vault Upgrade Kit) | #131 | done (#131; id `rift_colour_key` stays) |
| Draconic Scythe (family name) | **Scythe** (family); tiers stay Drake / Wyvern / Draconic / Chaotic Scythe | #131 | done (#131) |
| Crystal Catalyst | **Crystal Network Monitor** | #113 | done (#113; id `crystal_catalyst` stays) |
| Draconic Sensor (family name) | **Sensor** (family); tiers stay Drake / Wyvern / Draconic / Chaotic Sensor | #118 | done (#118) |
| Chaos Feeder | **Chaos Planter Feeder** | #119 | done (#119) |
| Creative Rift Void Crystal | **Creative Rift Crystal** in Void mode (merge) | #128 | decided |
| Dislocator Tablet / Draconic Tablet (two names before) | **Portal Tablet** | #124 | done (#124) |
| Rift Meter | merged into the **Monitor** (one block for Energy Core, Compact Core or Rift channel) | #107 | done |

Pairs: **Vault Terminal + Vault Tablet** open vaults; **Portal Pedestal + Portal Tablet** open portals.

Block wording already decided elsewhere (follow it there): Celestial "Weather lock" (#122); Solar Crystal "Lasts N
nights", "Night output", "Still to come tonight", "Noon output (Drake)" (#112); Mob Grinder "Drake (DE's Mob Grinder)" (#126).

### Creative tabs (#379)

DA has three creative tabs, each in `TabOrder` order (#137) inside:

| Tab (id) | Name | Icon | What goes in |
|---|---|---|---|
| `draconicascension:main` | Draconic Ascension: Blocks | Chaotic Rift Crystal | Machines and other working blocks: power, machines, storage, travel |
| `draconicascension:deco` | Draconic Ascension: Deco Blocks | Chiseled Chaotic Stone | The decorative group: stone sets, walls, glass, doors, lights, trims, pipes, trophy pedestals, busts and heads, Decorative Crystals |
| `draconicascension:items` | Draconic Ascension: Items | Chaotic Scythe | Everything that isn't a block: tools, gear, kits, cards, keys, tablets |

The Blocks tab keeps the old single tab's id, so saved references and other mods' lookups still work. A new family goes
in exactly one list of `TabOrder.TAB_FAMILIES` (and one group); `TabOrderTest` and the `creative_tabs_every_item_once`
GameTest fail on an item in no tab or in two, or on a block in the Items tab.

### Stop using

| Stop | Use | Count in `en_us.json` (2026-12-07) |
|---|---|---|
| Got, got (flow) | Received (total) / In (rate) | 0 (#92, checked by a test) |
| Recv | Received | 0 (#92, checked by a test) |
| Sending (as a total) | Sent | 0 (#92) |
| Ping, Pinging | Locate | 0 (#91, checked by a test) |
| Highlight, Highlighted (find a block) | Locate | 0 (#91, checked by a test) |
| Bound (a Link Card's tie to a Rift Charger) | Paired: a card is paired with a charger, paired players. A card is still "bound to" its owner (the player). | 0 for chargers (#248, checked by `SettingsSwitchTest`) |
| Ignore / Ignored (redstone) | Always on | 11 (some are not redstone: check) |
| Signal / No signal, Run when / while (not) powered, Stop when powered, On with / without a signal | With signal / Without signal | several per block |
| RS: | Redstone: | 6 |
| Private | Personal | 0 (only in key names) |
| OP, OP/t, OP/s, RF, FE written in a lang value | `{E}`, `{E/t}`, `{E/s}` (#301) | 0 (checked by `EnergyUnitTest`) |
| Capacitor (as a slot label) | Battery / Upgrade | 10 uses of "Capacitor": check which are labels |
| Crystal Catalyst, Rift Terminal, Rift Tablet, Advanced Dislocator Pedestal, Chaos Feeder, Draconic Sensor (family), Rift Colour Key, Draconic Scythe (family) | the new names above (counts 2026-12-08) | 0 (#113, checked by `LangKeysTest`), 0 (#119, checked by `LangKeysTest`), 0 (#131, checked by `LangKeysTest`), 0 (#124, checked by `PedestalFilesTest`), 0 (#119, checked by `LangKeysTest`), 1 (the Draconic tier's own name, kept; #118), 0 (#131, checked by `LangKeysTest`), 1 (the Draconic tier's own name, kept; #131) |

A lang check test that fails on these words is optional in #143 and left out: it only makes sense once the renames land
(Phase 4). The table above is its list.

The one place old names stay on purpose: JEI search aliases (`jei.draconicascension.alias.*`, `compat.OldNames`, #137),
so a player who searches JEI for "Crystal Catalyst" or "Rift Tablet" still finds the block. The tests above skip those
lines. They go after two releases.

---

## 4. Number input (#88)

Same on every block:

| Input | Energy and other numbers | Item counts (e.g. Conductor batch) |
|---|---|---|
| Click | 1 | 1 |
| Shift-click | 10 | 16 |
| Ctrl-click | 100 | 64 |
| Ctrl+Shift-click | 1000 | jump to the max (on +) / the min (on -) (owner, 2026-12-07) |

- Left-click on + / - steps up / down. The tooltip on - / + lists the steps (format in section 3): "Click: steps of 1",
  ..., "Ctrl+Shift-click: steps of 1000" (item counts: "Ctrl+Shift-click: to the max" / "to the min").
- Every step stops at the setting's min / max. The server still checks every value it receives.
- Click the number to **type** an exact value; min / max checked, out-of-range snaps to the limit with a status message
  ("1000 is out of range: set to 32"). A text that can't be read changes nothing ("Can't read ...").
- Typed values follow the Creative Rift Void Crystal's input (#128): "2.5M", "10k", "1,000", "64", "-5", case-insensitive
  suffixes k M G T P E; "max" and "min"; **Unlimited** (also "inf", "∞") where the value has no cap.
- Unit-aware steps (#88): an OP/t setting steps in **1k OP/t** (Click 1k, Shift 10k, Ctrl 100k, Ctrl+Shift 1M OP/t):
  the Rift Crystal's rate limit and the Rift Meter's flow alarm. Big values are typed.
- Code: `ui.NumberInput` (plain Java: steps, clamp, typed values, key hints; `NumberInputTest`) and `ui.NumberBox`
  (the typed-value box for Brandon's Core screens, the held keys, the shared status lines). The Creative Rift Crystal's
  Void limit is a `NumberBox` too (`RiftLogic.VOID_INPUT`, #128).
- Built in #88 on: Field Crystal, Rift Magnet and Rift Charger area (steps and a type box per axis), Rift Crystal
  rate limit and priority (steps and a type box), Rift Crystal core reserve / emergency, Rift Meter store-low and flow
  alarms (steps), Fusion Conductor batch (item steps), Celestial Manipulator days (steps and a type box since #122).
- Sensor (#118): hours, range, scan time, On at and Full at (steps and a type box; the screen sends the new value,
  the server clamps it). Hours also take "06:00"; the scan time shows seconds and takes "2.5", "2.5 s" or "50 ticks"
  (`SensorLogic.typedHour` / `typedInterval`, `NumberBox.create` with a reader).

### Box area (#109)

Every block that works on a box near it uses the same picker: Field Crystal, Rift Charger, Rift Magnet, and any new
box-area block (the Mob Grinder zone, done in #126). The Ward Crystal's chunk map is not a box and stays.

- **Rows**: an axis header "X  17" (blocks across), then **Rad** (radius: 2r+1 across, 0 is one block thick) and
  **Off** (offset: moves the centre; +X east, +Y up, +Z south), each "-" [value] "+" per axis with the number input
  steps and type box above.
- **Limits**, shown the same way in every row tooltip: per axis ("This tier: radius up to 8 (17 across), offset up to
  ±16", the Field Crystal) or by reach ("This tier: reach 16. No edge goes further; a bigger area moves back toward the
  block if it has to.", the Rift Charger and Rift Magnet). The server clamps with the same rule.
- **Copy area / Paste area / Reset area** where the screen has room (Rift Charger, Rift Magnet): one copied area for
  every box-area block; a paste is cut down to fit this block.
- **Outline in the world**: only while **Show area** is on (#166); opening the screen alone draws nothing.
  Solid lines 2.5 px wide in the block's tier colour (Drake blue, Wyvern purple, Draconic orange, Chaotic red).
- **Anchors**: centred on the block, or **front of face** (the box sits in front of a face and touches it at offset 0;
  for the Mob Grinder, #126).
- Code: `ui.BoxPicker` (plain Java: limits, anchors, box, sizes; `BoxPickerTest`), `ui.BoxArea` (the rows, words,
  messages and Copy / Paste / Reset for Brandon's Core screens), `ui.BoxOutline` (when and how the outline draws).
  Saved data is unchanged: radius[3] and offset[3] per block.

## 5. Break time and blast resistance (#142)

Hardness / resistance per tier (Drake / Wyvern / Draconic / Chaotic). One shared table in code with a test (#142).

| Family | Blocks | Hardness | Resistance |
|---|---|---|---|
| **Crystals** | Rift, Field, Ward, Solar | 3 / 5 / 8 / 12 | 8 / 16 / 32 / 64 |
| **Machines and storage** | Compact Generator, Compact Core, Rift Magnet, Mob Grinder, Celestial, Portal Pedestal, Rift Vault, Rift Charger, Sensor | 5 / 8 / 12 / 20 | 16 / 32 / 64 / 1200 (Chaotic blast-proof) |
| **Rift Vault** (the one exception, #147) | every Rift Vault tier | 5 / 8 / 12 / 20 (machine row) | 1200 / 1200 / 1200 / 1200 (blast-proof on every tier) |
| **Untiered machines** | Crystal Network Monitor, Vault Terminal, Monitor (was Core Monitor and Rift Meter, #107) | 8 (Wyvern row) | 32 |
| Own values | Chaos Crux (20), Chaos Summoning Crystal (3), Fusion Conductor (20, DE's hardened-machine values, #147) | unchanged | unchanged |
| Decorative | lights etc. | unchanged, same for every colour | |
| Creative | every creative block | Chaotic row | Chaotic row |

- New Drake tiers (#116 Compact Core, #121 Rift Magnet) use the Drake row.
- **Every tiered block needs a pickaxe to drop**, crystals included (`mineable/pickaxe` tag).
- **Rift Vaults stay blast-proof on every tier** (#147): the one exception to the table. Hardness follows the machine
  row; blast resistance is 1200 on every tier, so a vault and its items are never blown up.
- **Untiered machines need a pickaxe to drop** too (#147): Crystal Network Monitor, Vault Terminal, Monitor (#107).
- **Fusion Conductor keeps DE's values** (hardness 20, resistance 600, pickaxe): it sits among DE's Fusion Injectors and
  should break like them (#147).

---

## 6. Checklist for a screen PR

- [ ] Fits 320x240, 4 px margin, no scaled text, trimmed text has a tooltip.
- [ ] Extends `DaScreen` / `DaContainerScreen`; fixed-width texts fit in both fonts (`ScreenTextFitTest`).
- [ ] Header = title only; Info / Settings / Permissions side buttons as needed; tabs = pages only.
- [ ] Status box: state only, green / amber / red + a word, a message on every click.
- [ ] Toggles green / grey + red corner (`UiIcons.Client`); icons from the shared sheet (`UiIcons`, [ICONS.md](ICONS.md)).
- [ ] Words from section 3 (flow, redstone, Locate, scope, slots, numbers, names); Jade says the same.
- [ ] Tooltips in the section 3 format; number inputs as section 4.
- [ ] Player inventory kept if the block takes any item.
- [ ] Clicks through Brandon's Core buttons or `UiSounds.Client.click()`; no own click or bell sounds (#140).
- [ ] Before / after screen export in the PR.
