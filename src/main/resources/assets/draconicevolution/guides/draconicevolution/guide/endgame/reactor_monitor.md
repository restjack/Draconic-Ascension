---
navigation:
  title: "Watching the Reactor"
  parent: endgame/index.md
  icon: draconicascension:core_monitor
  position: 6
---

# Watching the Reactor

A Draconic Ascension [Monitor](../energy_core/core_monitor.md) can watch a Draconic Reactor from anywhere, even another dimension. It reads the reactor; it does not change how the reactor works.

## Linking

Take a **Crystal Binder**, Shift-right-click the reactor core, a stabilizer or an injector, then right-click any Monitor panel. The panels show **REACTOR**, the state and the temperature.

## What it shows

- **Field strength** is the big percent and the bar: the number that matters for safety.
- The reactor's **state**: Offline, Charging, Running, Stopping, Cooling, No structure, or Critical when it is about to explode.
- **Temperature**, **energy saturation** and **fuel used**.
- **Gives**: what the reactor makes minus what its field takes, per tick.

The reactor must be in a loaded chunk. If it is not, the screen keeps the last values and says how long ago.

## Alarms

On the **Alerts** page:
- **Field below the alarm level.** A Monitor linked to its first reactor moves a 10% alarm level to 20%. It only counts while the field must hold (running, stopping, or warming up past 2,000 C).
- **Temperature above** a level, 8,000 C to start (0 = off).
- **Fuel used at** a percent, off to start: time to refuel.
- **Critical** always rings.

Alerts go to chat, a toast, a sound or your team, once each time a condition turns bad. The **Bell** rings at the block.

## Redstone

Each panel gives the same choices as for a core, read the reactor's way:
- **Fill level**: the field strength, 0 to 15.
- **On below alarm**: the field is below the alarm level.
- **On while full**: energy saturation is full.
- **On while draining**: the field takes more than the reactor makes.
- **On while the alarm rings**: any reactor alarm.

A comparator reads the **temperature**: 0 cold, 15 at 10,000 C.

## Keeping it safe

A reactor explodes when its field runs out while it is hot. To save one: **keep the field fed** and **stop taking energy out**, so saturation climbs and it cools. A good setup: set a panel to **On while the alarm rings** and wire it to the flux gate that takes energy out. See [Reactor Safety](reactor_safety.md).

**Shut down on alarm** (Alerts page, off to start) presses the reactor's own **Shutdown** once when the alarm starts. Shutdown alone does not save a failing field: the field still needs its energy until the reactor is cold. The Monitor never stops the field's input.

With CC: Tweaked, `getReactor()` on the **draconic_monitor** peripheral gives the last reading. `getEta()` gives -1 for a reactor: it has no time to full or empty.
