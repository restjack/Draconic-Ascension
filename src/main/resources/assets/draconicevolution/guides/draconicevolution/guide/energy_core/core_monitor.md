---
navigation:
  title: "Monitor"
  parent: energy_core/index.md
  icon: draconicascension:core_monitor
  position: 5
item_ids:
  - draconicascension:core_monitor
---

# Monitor

The **Monitor** is a wall screen that watches one thing from anywhere, even another dimension: an **Energy Core**, a **Compact Energy Core**, a **Rift channel** or a **Draconic Reactor**. What you link it to sets what it watches. (Channels had their own block before, the Rift Meter: old Rift Meters became Monitors set to their channel, with their alarms.)

Panels facing the same way join into one screen, up to 4 by 4. Bigger screens show more: a graph from 3 by 2, stat cards on 3 by 3 and 4 by 4, and for an Energy Core a live picture of the core.

<Recipe id="draconicascension:machines/core_monitor" fallbackText="This recipe is switched off on this server." />

## Linking

- **Energy Core** or **Compact Energy Core**: take a **Crystal Binder**, Shift-right-click the core (for an Energy Core also a stabilizer or pylon), then right-click any panel.
- **Draconic Reactor**: Shift-right-click the reactor core, a stabilizer or an injector with a **Crystal Binder**, then right-click any panel. See [Watching the Reactor](../endgame/reactor_monitor.md).
- **Rift channel**: open the screen, go to **Control** and click **Watch a Rift channel**, then pick one from the channel list. You can pick any channel you may see. The Monitor watches the channel; it does not join it.

Panels added later join on their own. A far core only updates while its chunk is loaded; the screen then shows the last values and how long ago.

## Settings

Right-click a panel with an empty hand. Every kind has the same pages:
- **Display**: what the screen shows, unit (Mine, OP, RF, FE or J; new monitors show OP), graph range, ETA target.
- **Control**: an Energy Core: turn it on or off, locate it, preview the next tier. A Compact Core: its tier and numbers. A Rift channel: its store, flow and members online, and the channel picker. A reactor: its state, temperature, field, saturation, fuel and what it gives.
- **Alerts**: chat, toast, sound and team, each with a **Test** button; the warn and alarm levels; the **Bell**.
- **Redstone** (side button): the signal the panels give, the comparator, and **Alarm works**.

An Energy Core adds **Pylons** (each pylon, its mode and the core's rate limits) and **Stats** (averages, peaks and a graph over 5 minutes, 1 hour or 24 hours). The stats start over when the core's chunk unloads or the server restarts; until a full day is in, the Low card says how far back it goes (Low 45 min, Low 5 h).

The **Info** button opens what it does, a quick start, the owner and the computer peripheral.

Levels and limits step with the - and + buttons (Shift, Ctrl and Ctrl+Shift for bigger steps), or click the number to type one.

DA's `machines` switch only removes the recipe. Placed Monitors stop watching an Energy Core only with Draconic's `coreMonitor` switch (Draconic's server config, Extras section); watching a Compact Core, a Rift channel or a reactor does not follow it.

The player who places it owns it. The owner, their team and operators can change settings.

## Alarms and alerts

The alarm rings when the fill drops below the **alarm level**. An Energy Core also rings when a stabilizer breaks or the core turns off. A Rift channel can also ring when its flow out drops below a set amount, a member is offline, or it has no source; each of these starts off. A reactor rings on a low field, high temperature, fuel used, or when it is about to explode.

**Someone joined** (Rift only, off by default) sends one alert each time a new member joins the channel.

Alerts go to the owner (and their team with **Team**) once each time a condition turns bad. The **Bell** rings at the block while the alarm rings. **Alarm works** lets a redstone signal into the Monitor pause its alarm: Always on, With signal, Without signal or Always off.

## Redstone

Each panel can give a signal: the fill level (0-15), on below the alarm level, on while full, on while draining, or on while the alarm rings.

A comparator reads the fill level. On a Rift channel it reads what you pick: the store, the flow out (a log scale) or the members online. On a reactor it reads the temperature.

## Finding things

The eye next to a pylon, and the eye next to **Core power**, show that block through walls for 30 s (click again to stop) and put its position in chat as a JourneyMap waypoint, like every **Locate** in DA.

With CC: Tweaked the monitor is the peripheral **draconic_monitor**; `getWatch()` says what it watches, `getChannel()` names its Rift channel and `getReactor()` gives a reactor's last reading.
