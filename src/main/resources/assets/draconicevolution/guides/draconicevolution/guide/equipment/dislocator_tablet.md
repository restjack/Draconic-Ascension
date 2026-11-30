---
navigation:
  title: "Draconic Tablet"
  parent: equipment/index.md
  icon: draconicascension:draconic_dislocator_tablet
  position: 8
item_ids:
  - draconicascension:drake_dislocator_tablet
  - draconicascension:wyvern_dislocator_tablet
  - draconicascension:draconic_dislocator_tablet
  - draconicascension:chaotic_dislocator_tablet
---

# Draconic Tablet

**Not craftable yet on most servers.** This feature is still being tested, so its recipe is switched off by default. Server owners: set `tablet = true` in the `[features]` section of `config/draconicascension-common.toml`, then run `/reload`.

A handheld [Advanced Dislocator Pedestal](dislocator_pedestal.md). It keeps a list of points and opens a walk-through portal **in front of you** to one of them. It comes in four tiers: Drake, Wyvern, Draconic and Chaotic Dislocator Tablet.

| Tier | Active points | Portals at once | Other dimensions | Extras | Charge |
|---|---|---|---|---|---|
| Drake | 1 | 1 | no | | 2M OP |
| Wyvern | 4 | 1 | no | | 8M OP |
| Draconic | 16 | 2 | yes | Recall home | 32M OP |
| Chaotic | all | 3 | yes | Recall home, party portal | 128M OP |

The tablet stores as many points as you like. Only **active** points (ticked ✔ on the Points page) can be opened; the tier sets how many can be active.

## Opening it

- **Right-click** the tablet, or press **Alt+T**: the screen.
- Hold **`** (the key left of 1): the **quick wheel**. Point at a slice and let go to open it; let go in the middle to cancel. A flick past the edge still picks. The wheel shows your favourite active points, 8 to a page (scroll for more), or every active point when none is a favourite. The inner ring is **Back** (left) and **Recall home** (right). You can keep walking while you hold it.
- **Alt+B**: a portal Back. **Alt+H**: Recall home.

The hotkeys work while the tablet is **held** in either hand or **worn in a charm slot** (with Curios installed). All four can be changed in Controls.

## The screen

- **Points**: every point, 50 to a page, with search and sort (active first, name, distance, last used, cost). Flags: ★ favourite, ⌂ home, ✔ active. Pick one to rename it, open it, tick it active, make it home, give it an **icon** (the item in your other hand; right-click Icon for the automatic one) or remove it (click ✕ twice). Double-click a row to open it, right-click a row to tick it.
- **Capture**: saves where you stand (place, facing and dimension) as a new point. The name starts as the biome's. Toggles: **Active** and **Make home**.
- **Portal**: **Open** (the picked point), **Back**, **Recall home** and **Party portal**, each with its cost or why it can't open; the portals you have open now (click one to close it) and **Close all**; the cooldown.
- **Settings**: the **home pedestal** (Sync now, Unlink), **Auto-sync**, **Ask before crossing** (a trip to another dimension needs a second click on the screen), **Pets and leashed mobs**, and your hotkeys.

## Portals

A portal is 1 wide and 2 tall, 2 blocks in front of you, facing you. If something is in the way it tries 3 blocks in front, then 2 blocks to the side. It only opens in air and never replaces a block. It rises from the floor, stays dark until the far side is loaded and checked (safe landing, no other team's claim or locked ward), then stays open 10 s and sinks back. Only you can walk through it; your pets and leashed animals come along when **Pets and leashed mobs** is on. Each trip sets your **Back** point.

The charge is taken when the far side is ready, so a portal that can't open costs nothing. After you ask for a portal there is a **15 s cooldown** (cleared if it can't open).

| | Cost |
|---|---|
| Opening | 50,000 OP + 25 OP per block of distance |
| To another dimension | x4 |
| Party portal | x2 |

## Home and the party portal

- **Recall home** (Draconic and up) opens a portal to the point marked ⌂ home. With none marked it goes to your home pedestal's front.
- The **party portal** (Chaotic) is 2 wide and 3 tall, stays open 20 s and costs twice as much: you and anyone on your team can walk through it. It counts as one of your 3 portals.

## Pictures

**Capture** takes the new point's picture at once, looking where you look. **Retake picture** (Capture page) takes a new one of the tablet point you stand at (within 4 blocks). Other points get theirs the first time you arrive there. The picture shows on the tablet's portals, in the middle of the quick wheel and on the Points page; click the picture box to **Refresh** it on your next visit. **Show pictures** (Settings) hides them for this tablet. A synced point shares its picture with the pedestal. Pictures stay on your computer.

## Syncing with a pedestal

**Shift + right-click** a pedestal with the tablet: it becomes the tablet's **home pedestal** and both point lists are synced. The pedestal's Add points page has a **Sync tablet** button too. A point removed on one side is removed on the other at the next sync, and the newest rename wins. With **Auto-sync** on, the tablet syncs whenever its screen or wheel opens and after each change. You need to be allowed to change the pedestal (owner, team or op). Check marks and home stay the tablet's own.

## Charging

Charge it in a Rift Charger, any Draconic charger, or with a Link Card while you carry or wear it. The tablet only takes OP in: it never powers anything else.

<Recipe id="draconicascension:tablet/drake_dislocator_tablet" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:tablet/wyvern_dislocator_tablet" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:tablet/draconic_dislocator_tablet" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:tablet/chaotic_dislocator_tablet" fallbackText="This recipe is switched off on this server." />

Each tier is made by fusion from the one below; the points, settings and charge are kept.

Server owners: every number is in the `[tablet]` section of `config/draconicascension-pedestal.toml`.
