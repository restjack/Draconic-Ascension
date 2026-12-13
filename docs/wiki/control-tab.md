# Control tab (wiki source)

Source text for the public wiki card (gh-pages is the wiki session's job). Not a feature switch: every machine listed
below has it. In game, the guide's Getting Started page has a Control tab section and the Compact Generator page names
the tab. Words come from `ui.draconicascension.control.*` and
`ui.draconicascension.redstone.*` in the lang file; style rules in `docs/ui/STYLE-GUIDE.md` section 3, "Redstone control".

## What it does

**Control** is one shared side tab on machine screens: on / off and what an incoming redstone signal does. Its icon is
the icon of the mode picked now.

- **Left click:** opens or closes the **Control panel** beside the side column. **Right click:** next mode without
  opening it; **Shift + right click:** back.
- **In the panel:** click a row to pick it, or press **1** to **9** (row 1 is the top row). **Esc** closes the panel
  first, then the screen.
- **Red tab:** only while the control itself stops the machine (Waiting for redstone). Always off is your own choice,
  so the tab does not turn red for it.

| Mode | Icon | The machine runs |
|---|---|---|
| **Always on** | power sign | always, redstone does nothing (the default) |
| **With signal** | lit torch | only while it gets a signal |
| **Without signal** | unlit torch | only while it gets no signal |
| **Always off** | crossed power sign | never |
| **Pulse** (Fusion Conductor only) | its own pulse icon | one job per pulse |

The Celestial Manipulator has its own rows instead: **Off** (its default), **Pulse**, **Strength** and **Night**.

## The panel's state lines

- **State:** **Running**, **Waiting for redstone** or **Off**, with why under it: "Ignores redstone", "Has a signal",
  "Needs a signal", "No signal", "Needs no signal" or "Set to Always off". Pulse and a block's own modes show
  **Its own redstone mode** and their info line ("One job per pulse").
- **Signal:** a lamp, "Signal", a 15-cell bar and the number: the strongest redstone signal the block gets now (0 to
  15).
- **Status line:** while the control stops the machine, its screen's status line says **Off (Always off)** or
  **Waiting for redstone (needs a signal)** / **(needs no signal)**, from the same mode and signal as the tab and the
  panel, so the three agree. A machine placed next to a signal that was already on sees it at once. The Celestial
  Manipulator acts on redstone itself.

## Machines with the Control tab

- **Power:** Compact Generator, Solar Crystal, Compact Energy Core (only its Out sides follow it; In sides always take
  power), Rift Crystal (the plain crystal kind), Rift Charger (when stopped it charges nothing and pays no card upkeep).
- **Work:** Mob Grinder, Soul Spawner (Always on, With signal and Without signal only), Repair Station, Enchanter,
  Fusion Conductor (adds Pulse), Celestial Manipulator (its own modes).
- **Area and logistics:** Field Crystal, Ward Crystal, Rift Magnet, Weave I/O and Weave Tap (when off, no items,
  fluids or energy go in or out; redstone colours keep working). The Weave Relay has no Control tab.

Not on it: decorative lights (Crystal Light, Rift Lamp, Crystal Lantern) keep their own three-mode button in the Light
Shape screen, and the Monitor's "Alarm works" choice stays on its own page.

## Jade, ComputerCraft, comparator

- **Jade:** "Redstone: With signal" (grey) when the mode is not the default, on every machine above except the
  Repair Station. While the Control stops the block, the Jade status line also says "Off" or "Waiting for redstone"
  on the Field, Ward, Solar and Rift Crystals, Rift Magnet, Rift Charger, Weave I/O, Soul Spawner, Mob Grinder and
  Repair Station. The Compact Energy Core has no Jade status line.
- **CC: Tweaked:** `getRedstoneMode()` and `setRedstoneMode(mode)` with `always_on`, `with_signal`, `without_signal`
  or `always_off` (any case) on the Compact Generator, Mob Grinder, Repair Station, Solar Crystal, Rift Charger and
  Weave I/O / Tap. The Ward Crystal has `getRedstoneMode()` only (a computer changes nothing on a ward). Setting needs
  a block a player owns.
- **Comparator:** reads the machine's own value (for example the Ward Crystal's buffer fill), never the Control mode.

## Saved and kept

- The mode is saved on the block. A broken block keeps it on its item with its other settings, and a settings
  copy / paste that the block offers carries it too.
- Old saves: a saved number never changes meaning. Old blocks keep Always on / With signal / Without signal; Always
  off was added after them (on the Fusion Conductor after Pulse). A broken or unknown value loads as the default, and
  the Rift Charger and Weave I/O / Tap, which got a Control later, start on Always on, so old blocks act as before.
