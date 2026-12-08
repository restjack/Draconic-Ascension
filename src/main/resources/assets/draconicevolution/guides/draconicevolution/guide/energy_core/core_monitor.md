---
navigation:
  title: "Core Monitor"
  parent: energy_core/index.md
  icon: draconicascension:core_monitor
  position: 5
item_ids:
  - draconicascension:core_monitor
---

# Core Monitor

The **Core Monitor** shows an energy core's numbers from anywhere, even another dimension.

Panels facing the same way join into one screen, up to 4 by 4. Bigger screens show more: a graph from 3 by 2, stat cards and a live picture of the core on 3 by 3 and 4 by 4.

<Recipe id="draconicascension:machines/core_monitor" fallbackText="This recipe is switched off on this server." />

## Linking

Take a **Crystal Binder**, Shift-right-click the core (or a stabilizer or pylon), then right-click any panel. Panels added later join on their own.

A far core only updates while its chunk is loaded; the screen then shows the last values and how long ago.

## Settings

Right-click a panel with an empty hand. One row of tabs:
- **Display**: what the screen shows, unit (Mine, OP, RF, FE or J; new monitors show OP), graph range, ETA target, name and background.
- **Control**: turn the core on or off, locate it, preview the next tier.
- **Pylons**: each pylon, its rate and mode, and the core's rate limits.
- **Alerts**: chat, toast, sound and team, each with a **Test** button; the warn and alarm levels.
- **Redstone**: what signal the panels give.
- **Stats**: averages, peaks and a graph over 5 minutes, 1 hour or 24 hours.

The **i** button opens Info: what it does, a quick start, the owner and the computer peripheral.

Levels and limits step with the - and + buttons (Shift, Ctrl and Ctrl+Shift for bigger steps), or click the number to type one.

The player who places it owns it. The owner, their team and operators can change settings.

## Finding things

The eye next to a pylon, and the eye next to **Core power**, show that block through walls for 30 s (click again to stop) and put its position in chat as a JourneyMap waypoint, like every **Locate** in DA.

With CC: Tweaked the monitor is the peripheral **draconic_monitor**.

## Redstone

Each panel can give a signal: the fill level (0-15), on below the alarm level, on while full, or on while draining.
