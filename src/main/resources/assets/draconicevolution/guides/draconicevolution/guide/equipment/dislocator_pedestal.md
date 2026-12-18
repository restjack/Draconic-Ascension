---
navigation:
  title: "Portal Pedestal"
  parent: equipment/index.md
  icon: draconicascension:draconic_dislocator_pedestal
  position: 6
item_ids:
  - draconicascension:drake_dislocator_pedestal
  - draconicascension:wyvern_dislocator_pedestal
  - draconicascension:draconic_dislocator_pedestal
  - draconicascension:chaotic_dislocator_pedestal
  - draconicascension:creative_dislocator_pedestal
---

# Portal Pedestal

A pedestal that opens walk-through portals to your saved points (it used to be called the Advanced Dislocator Pedestal; placed pedestals keep working). The portals stand on a circle 3 blocks around it, each one facing the pedestal. They rise out of the floor when they open and sink back when they close, so the pedestal stays easy to reach.

| Tier | Portal spots | Portal size | Other dimensions |
|---|---|---|---|
| Drake | 1 (in front) | 3 wide | no |
| Wyvern | 4 (front, right, back, left) | 3 wide | no |
| Draconic | 8 (every 45°) | 2 wide | yes |
| Chaotic | 10 (every 36°) | 1 wide | yes |

Every portal is 3 blocks tall. The pedestal faces you when you place it: spot 1 is in front, the others follow clockwise. Each block of a spot must be air, or that spot won't open (the message says which block is in the way); nothing you built is ever replaced. A portal on a diagonal stands over a few more blocks than its width, so it needs a little more room. You go through only where you touch the portal itself, not the blocks around it. In a small room, switch on **One portal**: a single portal right in front of the pedestal shows whichever point you pick.

## Quick start

1. **Power it**: a cable, a Crystal Binder link, a Rift channel, or a charged item in the **Battery** slot (Power page). Opening a portal costs 50,000 OP and up.
2. **Add points**: **right-click the pedestal with a Dislocator**. A Dislocator adds its location, an Advanced Dislocator its whole list; the Dislocator stays in your hand. An empty pedestal says so on its wheel and Portals page: "Right-click me with a Dislocator to add its points".
3. **Open a portal**: right-click the pedestal for the wheel and click a point. Walk through.

## The look

Each portal is a thin pane of glowing energy in a dark frame, lit at night too. While it loads you see its swirl in the tier's colour; once it opens, the far side's picture fades in (or the swirl stays, when there is no picture yet). A glowing ring on the floor joins the portals, with a mark under each spot.

The orb on top is the pedestal's power crystal, and a Crystal Binder link's beam lands on it. It keeps the tier's colour; a glow in its core shows its state: steady while the buffer fills, an amber pulse when the buffer holds less than one opening (50,000 OP), none when nothing feeds it (no cable, crystal link, Rift channel or Battery; the claw beams go out too). A cable counts while it sends OP, and while the buffer it filled stays full. The bar in the front window shows how full the buffer is. A pink ring circles the orb while a Rift channel is set.

## The wheel and the screen

- **Right-click** the pedestal: the **wheel**. The outer ring is the portal spots with the point on each (number, icon, name); click one to open its portal, click an open one to close it, right-click to **Locate** it. The inner ring: **Back**, **Manage** (the full screen) and **Close all**. The middle shows the cost, or how long until there is power for it; click it (or press Esc) to cancel. The wheel closes once a portal starts opening.
- **Sneak + right-click** with an empty hand (or Manage, or Tab on the wheel): the **full screen**, with five pages:
  - **Portals**: the ring seen from above (open portals glow) and the spots as rows: how far (another dimension shows its letter: N 2.3k is the Nether, scaled 1:8), when last used and the state. Click to select, double-click to open, right-click to Locate. **Drag a row onto the ring** to put that point on that spot; the one there swaps places.
  - **Points**: every point, 50 to a page, with search and sort (spot, name, distance, last used, cost). Pick one to rename it, make it a **favourite** (always on top), give it an **icon** (hold an item and click Icon; right-click Icon for the automatic one), put it on a spot (**Spot**: click next, right-click back, shift-click off its spot), open, Locate or **Remove** (click twice).
  - **Add points**: see below.
  - **Power**: the buffer, crystal and Rift input, the Rift channel, the **Battery** slot, the costs and the last 60 s.
  - **Settings**, in groups: **Settings** (One portal, Hold open, **Pets + leashed**: do your pets and leashed animals come along through this pedestal, Show pictures, the pedestal's name), **Permissions** (who can use it, Listed for my team, the owner) and **Redstone and computers** (what it gives out).
- **Keys 1-0** open spots 1-10 on the wheel and the Portals page.
- **Locate** outlines a point for 30 s with a line from the pedestal (in this dimension).

## Back

Every time you go through a pedestal portal, the place you left from becomes your **Back** point (one per player, for every pedestal). **Back** on the wheel or the Portals page opens a portal there on the first free spot, at the normal cost.

## Points

The pedestal stores up to 500 points (a server can change this); its tier sets how many sit on a portal spot at once. The rest wait in the library (Points page) until you put them on a spot. In **One portal** mode any point can open through the single portal.

- **Right-click the pedestal with a Dislocator** to add its location, or with an **Advanced Dislocator** to add its whole list, names kept. The Dislocator stays in your hand. Bound and player Dislocators can't be added. Points already there are not added twice.
- **Add points page**, to pick only some: click the Dislocator slot to pick a Dislocator you carry (it stays in your inventory), tick which of its locations to add (new ones start ticked) and press **Add**.
- **Listed for my team** puts the pedestal in your team's list; **Add team pedestals** on another pedestal adds every listed one as a point 2 blocks in front of it. A portal to such a point opens a **return portal** on that pedestal while yours is open.
- Break the pedestal and the item keeps its points: place it again and they are back. The fusion upgrade to the next tier keeps them too. A pedestal not placed again within 90 days forgets its points (the item then starts empty).

## Tablet sync

A [Portal Tablet](dislocator_tablet.md) syncs its points with a pedestal. **Shift + right-click** the pedestal with the tablet, or press **Sync tablet** (bottom right of the Add points page) with a tablet in your inventory: the pedestal becomes the tablet's home pedestal and both lists are synced. New points go both ways (onto empty spots here), a point removed on one side is removed on the other at the next sync, and the newest rename wins. Only someone who may change the pedestal can sync. A plain right-click with the tablet still opens the wheel.

## Pictures

Each point gets a **picture** of its far side: taken on your computer the first time you arrive there through a pedestal or tablet portal, and only you see it. It shows on the open portal (instead of the swirl), in the middle of the wheel and in the Points page's picture box, darker at night.

- **Refresh** (Points page) takes a new one on your next visit; click again to cancel. A point that moved more than 2 blocks gets a new picture on its own.
- An **old** badge marks a picture more than 14 days old, **moved** one whose point has moved.
- **Show pictures** (Settings) hides them for this pedestal, for you only.
- Pictures are taken in first person, standing still a moment after you arrive. Size, caps and the "old" age are in `[pictures]` in `config/draconicascension-client.toml`; the files are in `draconicascension/pictures` in your game folder.

## Opening a portal

Pick a spot on the wheel (or press **Open** on the Portals page). The far side is loaded first: until it is, the portal shows only its swirl and nobody can go through. Then it checks for a safe place to land (up to 4 blocks around the point, at most a 3-block drop) and that you may go there, checked where you will actually land: no portal opens into a chunk claimed by another team, or into a Ward Crystal's area with the player teleport lock whose owner is not on your team. A ward only counts while its crystal's chunk is loaded.

If any check fails, or the far side does not load within 10 s, the portal closes and you get every OP back. Closing it yourself before it has loaded gives every OP back too. If the pedestal's chunk unloads or the server stops while a portal loads, its OP goes back into the buffer. An open portal stays 10 s; **Hold open** keeps it open while the buffer pays for it. Each time someone walks through a held portal the landing is checked again: if it was built over, the nearest safe place is used, and with none left the portal closes. Walk through to travel: your mount comes with you, and so do your leashed animals and your own pets that are not sitting (unless **Pets + leashed** is off).

Everyone is checked again as they walk through. Someone the pedestal lets in travels with the **owner's** rights: a friend on the access list may walk into the owner's claimed base (the owner's team and FTB allies count). Someone it does not let in is refused. Walking back through a **return portal** also needs the access of the pedestal it leads back to, and that pedestal must be loaded.

Each portal keeps the 3x3 chunks around its far side loaded while it loads, while it is open and for a moment after it closes. One player's portals (with a tablet's) may keep **90** chunks loaded at once, 10 portals (a full Chaotic pedestal), and the whole server **256**. One more is refused with a message: close a portal you are holding open first. A portal opened by a computer counts for the pedestal's owner. Server owners: `maxLoadedChunksPerPlayer` and `maxLoadedChunksServer` in `[pedestal]` in `config/draconicascension-common.toml` (0 = no cap).

## Power

| | Cost |
|---|---|
| Opening | 50,000 OP + 25 OP per block of distance |
| To another dimension | x4 |
| Hold open | 20,000 OP/t per portal |

The 10,000,000 OP buffer fills from cables, a **Crystal Binder** link from any Draconic relay, wireless or I/O crystal, a **Rift channel** (up to 256,000 OP/t), or a charged capacitor or other OP item in the **Battery** slot (drained up to 256,000 OP/t): right-click it onto the pedestal (a powered tool, weapon or armour piece is not put in), or click the empty slot on the Power page to put in your fullest OP item; click the full slot to take it out. Hoppers work too. When it can't pay yet, the screen tells you how long until the next opening is affordable.

## Who can use it

**Personal** (only you), **Team** (default) or **Public**. Only the owner, their team or an op can change the settings. Someone who may not use the pedestal can't walk through its portals either.

## Redstone and computers

It gives a redstone signal of 15 while a portal is loading or open. A comparator reads 8 while loading and 15 while open. With CC: Tweaked it is a `dislocator_pedestal` peripheral: `getPoints()`, `getSpots()`, `open(name)`, `openSpot(n)`, `close()`, `getEnergy()`, `getMaxEnergy()`, `status()`. A computer acts as the owner.

## Creative Portal Pedestal

Creative tab only; no recipe makes it. Portals cost no power to open or hold. It has the Chaotic spots and opens portals into other dimensions.

<Recipe id="draconicascension:pedestal/drake_dislocator_pedestal" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:pedestal/wyvern_dislocator_pedestal" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:pedestal/draconic_dislocator_pedestal" fallbackText="This recipe is switched off on this server." />
<Recipe id="draconicascension:pedestal/chaotic_dislocator_pedestal" fallbackText="This recipe is switched off on this server." />

Server owners: every number is in `[portalPedestal]` in `config/draconicascension-common.toml`.
