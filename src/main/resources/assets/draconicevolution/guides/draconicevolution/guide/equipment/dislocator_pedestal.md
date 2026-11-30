---
navigation:
  title: "Advanced Dislocator Pedestal"
  parent: equipment/index.md
  icon: draconicascension:draconic_dislocator_pedestal
  position: 6
item_ids:
  - draconicascension:drake_dislocator_pedestal
  - draconicascension:wyvern_dislocator_pedestal
  - draconicascension:draconic_dislocator_pedestal
  - draconicascension:chaotic_dislocator_pedestal
---

# Advanced Dislocator Pedestal

A pedestal that opens walk-through portals to your saved points. The portals stand in a ring 3 blocks around it, rise out of the floor when they open and sink back when they close, so the pedestal stays easy to reach.

| Tier | Portal spots | Portal size | Other dimensions |
|---|---|---|---|
| Drake | 1 (in front) | 3 wide | no |
| Wyvern | 4 (one per side) | 3 wide | no |
| Draconic | 8 (two per side) | 2 wide | yes |
| Chaotic | 10 | 1 wide | yes |

Every portal is 3 blocks tall. The pedestal faces you when you place it: spot 1 is in front, the others follow clockwise. Each block of a spot must be air, or that spot won't open; nothing you built is ever replaced. In a small room, switch on **One portal**: a single portal right in front of the pedestal shows whichever point you pick.

## Points

The pedestal stores as many points as you like; its tier sets how many sit on a portal spot at once.

- **Right-click the pedestal with a Dislocator** to add its location, or with an **Advanced Dislocator** to add its whole list, names kept. The Dislocator stays in your hand. Bound and player Dislocators can't be added.
- **Listed for my team** puts the pedestal in your team's list; **Add team pedestals** on another pedestal adds every listed one as a point 2 blocks in front of it. A portal to such a point opens a **return portal** on that pedestal while yours is open.
- Break the pedestal and the item keeps its points: place it again and they are back. The fusion upgrade to the next tier keeps them too.

## Opening a portal

Pick a point for a spot in the pedestal's screen and press **Open**. The far side is loaded first: until it is, the portal is a dark pane and nobody can go through. Then it checks for a safe place to land (up to 4 blocks around the point, at most a 3-block drop) and that you may go there: no portal opens into a chunk claimed by another team, or into a Ward Crystal's area with the player teleport lock whose owner is not on your team. A ward only counts while its crystal's chunk is loaded.

If any check fails, or the far side does not load within 10 s, the portal closes and you get every OP back. An open portal stays 10 s; **Hold open** keeps it open while the buffer pays for it. Walk through to travel: your mount, your leashed animals and your own pets that are not sitting come with you.

## Power

| | Cost |
|---|---|
| Opening | 50,000 OP + 25 OP per block of distance |
| To another dimension | x4 |
| Hold open | 20,000 OP/t per portal |

The 10,000,000 OP buffer fills from cables, a **Crystal Binder** link from any Draconic relay, wireless or I/O crystal, a **Rift channel** (up to 256,000 OP/t), or a charged **capacitor**: right-click it onto the pedestal (up to 256,000 OP/t); sneak + right-click with an empty hand takes it out. When it can't pay yet, the screen tells you how long until the next opening is affordable.

## Who can use it

**Private** (only you), **Team** (default) or **Public**. Only the owner, their team or an op can change the settings. Someone who may not use the pedestal can't walk through its portals either.

## Redstone and computers

It gives a redstone signal of 15 while a portal is loading or open. A comparator reads 8 while loading and 15 while open. With CC: Tweaked it is a `dislocator_pedestal` peripheral: `getPoints()`, `getSpots()`, `open(name)`, `openSpot(n)`, `close()`, `getEnergy()`, `getMaxEnergy()`, `status()`. A computer acts as the owner.

<Recipe id="draconicascension:pedestal/drake_dislocator_pedestal" />
<Recipe id="draconicascension:pedestal/wyvern_dislocator_pedestal" />
<Recipe id="draconicascension:pedestal/draconic_dislocator_pedestal" />
<Recipe id="draconicascension:pedestal/chaotic_dislocator_pedestal" />

Server owners: every number is in `config/draconicascension-pedestal.toml`.
