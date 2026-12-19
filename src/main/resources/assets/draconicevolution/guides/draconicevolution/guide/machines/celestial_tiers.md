---
navigation:
  title: "Celestial Manipulator Tiers"
  parent: machines/index.md
  icon: draconicascension:chaotic_celestial_manipulator
  position: 7
item_ids:
  - draconicascension:wyvern_celestial_manipulator
  - draconicascension:draconic_celestial_manipulator
  - draconicascension:chaotic_celestial_manipulator
  - draconicascension:creative_celestial_manipulator
---

# Celestial Manipulator Tiers

Draconic Evolution's own [Celestial Manipulator](celestial_manipulator.md) is the Drake step. Fusion turns it into a Wyvern,
then a Draconic, then a Chaotic one. Each tier does everything the one below does, cheaper, and adds something.

Time and weather are shared by every dimension on the server, so every tier changes them for everyone.

| Tier | Buffer | Clear / rain | Storm | Per tick of time skipped (a day) | Longest skip |
|---|---|---|---|---|---|
| Drake: Draconic Evolution's Celestial Manipulator | 8M | 256k | 384k | 320 OP (7.7M) | 1 day |
| Wyvern | 16M | 128k | 192k | 160 OP (3.8M) | 1 day |
| Draconic | 64M | 64k | 96k | 80 OP (1.9M) | 7 days |
| Chaotic | 256M | 32k | 48k | 40 OP (0.96M) | 30 days |

Weather changes at once. A skip needs its whole cost stored before it starts, then winds the clock forward (faster on
higher tiers); Stop ends it early. Each run starts a short cooldown (30 / 10 / 0 seconds; operators skip it). The cooldown is saved, so
a server restart doesn't clear it.

## Wyvern: redstone

The redstone button picks what a signal does (click: next, right-click: back):
- **Off**: redstone does nothing.
- **Pulse**: a signal turning on runs the action shown next to it (click it to pick another).
- **Strength**: the signal strength picks the action. In this mode the screen shows the number under each button:
  1 = clear, 2 = rain, 3 = storm, 4 = sunrise, 5 = noon, 6 = sunset, 7 = moonrise, 8 = midnight, 9 = moonset,
  10 = skip days, 11 to 15 = Stop.
- **Night**: while powered, it skips to sunrise every time night falls.

## Draconic: weather lock and longer skips

**Weather lock** holds clear skies, rain or a storm for as long as it has power (256 OP per tick). The weather never
changes on its own while it holds. Without power the lock pauses and the weather goes back to normal. Only one lock
works at a time on a server; another one says who holds it. The **Skip days** button skips 1 to 7 days (pick with - and +,
or click the number and type it).

## Chaotic: time speed

**Time speed** makes the day run at 0 (stopped), 1/4, 1/2, 1, 2, 4 or 8 times its normal speed: 4,096 OP per tick for each
step away from normal (1/2 and 2 = 4,096; 1/4 and 4 = 8,192; 0 and 8 = 12,288). Weather lock costs 128 OP per tick here,
and skips go up to 30 days.

Only the day length changes: machines, crops and mobs get no extra ticks, so crops do not grow faster. Shorter nights
and longer days do help anything that runs on daylight. The day goes back to normal when you pick 1, when the power runs
out, when the block is broken or unloaded, or when the server stops. One block holds time speed at a time.

## Who may use it

Set per tier in `[celestialManipulator]` in `config/draconicascension-server.toml` (a server config: players see the server's rules). By default a Wyvern is Public: anyone may use it (its owner can turn on the **Team lock**),
while a Draconic or Chaotic can only be used by its owner (whoever placed it), their team (FTB Teams, a scoreboard team
or a `/rift party`) and operators. A server can make a tier operators only. In single player you can always use it.

The **Chat** toggle (off by default) tells everyone who changed the time, weather, weather lock or time speed. Every
change is written to the server log either way (a server can turn that off: `[auditLog] celestial`). A comparator reads how full it is (0 to 15); a running skip
shows on the screen and in Jade instead. Breaking it keeps its OP and settings, and so does each upgrade.

## Creative Celestial Manipulator

Creative tab only; no recipe makes it. It uses no power and has no cooldown: every Chaotic action, any time. Who may use it still applies (see above).

<Recipe id="draconicascension:celestial/wyvern_celestial_manipulator" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:celestial/draconic_celestial_manipulator" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:celestial/chaotic_celestial_manipulator" fallbackText="This recipe is switched off on this server." />
