# Crystal Weave (#81, umbrella plan)

DA's crystal network for moving things other than DE energy (name: owner, 2026-12-06). Two crystals, cards, colour
channels, Binder links and beams; DE energy native, tiers, Rift bridge at Chaotic. Laser IO-style mechanic (cards,
channels, In / Out) with DA's own look and names.

## Parts

- **Weave Relay:** carries traffic. Binder links to other Weave crystals, range and links by tier, beams.
- **Weave I/O:** a Relay plus **card slots**. A card works on one **target**: a side of the crystal (the touching
  block) or a **remote target** (a block Binder-linked to the I/O within a short range).
- **Cards:** one item per type. Each card sets: target, **mode** (In = take from the target, Out = give to it, Stock =
  keep N in it where that makes sense), **channel colour** (16 dyes; channels are per type), and the type's own
  settings (filters, priority, round-robin, speed upgrade, ...). In and Out cards on the same type and colour anywhere
  on the Weave connect.
- **Routing** (items, fluids, energy, chemicals, mana): from In cards to Out cards on the same colour; nearest first
  or round-robin across ends (per card); never loops; skips ends that are full or unloaded; speed per hop by tier.
- **Shared by every card:** network name, channel names per type, ◎ highlight of a channel's targets at all ends,
  broken-link warnings, beam options, Jade, team rules (#14), lock, copy / paste.

## Phases

| Part | Issue | What | State |
|---|---|---|---|
| 1 | #80 | Weave Relay + Weave I/O, the shared link and card system, **redstone card** | planned: `issue-80-weave-redstone.md` |
| 2 | #69 | **Item card** and **fluid card** (XP rides the fluid card: it is a `c:experience` fluid, 20 mB per point, as the Mob Grinder and Magnet already do) | issue only |
| 3 | - | **Energy card** (DE OP / FE between I/Os, for blocks DE's own crystals can't reach easily). Low priority: DE crystals already move energy | idea |
| 4 | - | **AE2 test build**, then the **ME card**: an I/O joins two ME networks over the Weave like a P2P tunnel / Quantum Bridge; channels by tier (e.g. Wyvern 8, Draconic 16, Chaotic 32 + other dimensions over the Rift). Fallback if the card can't host the node: an **ME I/O** variant block | idea |
| 5 | - | **Chemical card** (Mekanism: gases, infusion, pigments, slurries are one chemical system) and **mana card** (Botania pools and spreaders; Ars Nouveau Source later). Optional compat, loaded only with the mod | idea |
| later | - | Ride DE's relay network (Weave traffic along DE crystal links), DA blocks listening to channels, Tablet page, Refined Storage like ME | idea |

## AE2 test build (before the ME card)

The ME card's I/O has to own an AE2 grid node (made on chunk load, owner set, saved, destroyed on break or card
removal). Older AE2 finds nodes through the block class implementing `IInWorldGridNodeHost`, which would make the base
crystal need AE2. Newer AE2 on NeoForge should also find them through a capability, registered only when AE2 is
installed. Test against the AE2 26.1 beta:

1. Register the in-world grid node host capability on the Weave I/O from an AE2-only compat class.
2. Make a node when an ME card goes in; link two I/Os; connect their nodes (`GridHelper.createConnection`).
3. Check channels pass, the node goes on card removal and chunk unload (network reboots, like a broken cable), and the
   game runs with AE2 removed.

Pass: ME is a card. Fail: an ME I/O variant block holds the node.

## Not doing

- A full storage network (search across the Weave, AE2 / Refined Storage style): other mods do it; the Vault covers
  the Rift side.
- Chunk loading by default: only the Chaotic-only option.

## Mods in the owner's play pack (checked 2026-12-06)

AE2 (26.1 beta) and Refined Storage are in; Ender IO (has liquid XP); Laser IO, XNet, Pipez, Integrated Dynamics and
Super Factory Manager are in (the Weave should feel different: beams, tiers, DE power, Rift bridge, remote targets).
Mekanism and Botania are **not** in; check they exist for 26.1 before part 5.
