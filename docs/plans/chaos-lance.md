# Chaos Lance (#374)

From the ideas list (#348, I10): a hand-held beam weapon that drains stored energy per shot and recharges through Rift
charging. Tiers raise damage, range and energy per shot. A visible beam with the DA crystal look, a cooldown, the energy
tooltip and RF/OP units, config for damage and cost, JEI, guide and a quest. Behind a new `chaosLance` switch, off by
default (like `launchPad` and `elevator`): the switch gates the recipes and the quests, the items are always registered.

## What was built

- **Items:** `<tier>_chaos_lance` (Drake, Wyvern, Draconic, Chaotic), one class `lance/ChaosLanceItem`, registered in
  `lance/ChaosLances` (always, like every switched feature). Stack size 1, fire resistant, tier rarity.
- **The shot** (`ChaosLanceItem.fire`, server only): right-click. Hitscan: a ray from the eye where the player looks,
  stopped by the first solid block (collision shape, fluids ignored) or the tier's range. Living things whose box
  (0.3 bigger) the ray crosses are lined up nearest first; `LanceMath.pick` takes up to the tier's pierce count. Each
  takes the tier's damage as a player attack (loot, XP and kill credit as with a sword). No knockback beyond vanilla's,
  no block changes of any kind.
- **Who it hits** (`LanceMath.mayHit`, plain Java): it passes through the player, team mates (`ScytheItem.ally`:
  scoreboard, FTB Teams, /rift party, their pets), mounts, armour stands, the dead and players unless `hitPlayers` is on
  and PvP allows. The first thing it doesn't pass through is the aimed one and is always hit (as a sword's target);
  further along the line it spares pets, villagers and named mobs, as the scythe's sweep does by default. The facts are
  the scythe's own `ScytheMath.Target`.
- **Energy:** `lance/LanceEnergy`, the Portal Tablet's pattern (`TabletEnergy`): OP kept in a `lance_op` data component,
  OP and FE capabilities, receive only (`canExtract` false), so the Rift Charger (pad, area, Link Card), Draconic's
  chargers and any FE charger fill it, nothing drains it, and the Rift charging page never counts it as a battery. Fill
  rate: capacity / 100 a tick. Every shot costs, hit or miss; creative mode is free. Short of a shot: a soft click and
  a bar line (`msg...chaos_lance.no_power`, at most once a second). Fusing to the next tier keeps the charge
  (`IFusionDataTransfer`).
- **Cooldown:** per player, in a never-saved attachment (`lance_state`), checked on the server by game time; the
  vanilla item cooldown is set too so the hotbar shows the shade.
- **The beam** (client): the server sends `LanceNet.Shot` (start a little in front of the holding hand, end, tier) to
  players within 128 blocks who have DA. `lance/client/LanceBeams` draws it with the Rift beam renderer, `RiftBeamFX`
  (DA's own beam texture, crossed quads, glowing end caps, Draconic's effect renderer and additive blend), in the tier
  colour (`TierColours`): full width at once, fading over 8 ticks. `RiftBeamFX` became generic over the tile it hangs on
  and got `free` / `aim` for a beam with no crystal; the lance's beams hang on `BeamAnchor`, a stand-in tile that is
  never placed. Sounds: Beacon power select at the player, amethyst resonance where it stops; tier dust and end-rod
  sparks at each hit and where it hits a block.
- **Tooltip:** charge (`{E}`, so RF or OP by the client's `energyUnit`), damage, range, targets, energy a shot and the
  wait, how to charge it, the upgrade line, the right-click hint. A charge bar like the tablet's.
- **Config:** `[chaosLance]` in the server file (`LanceConfig`): `cooldownTicks`, `hitPlayers`, and per tier `damage`,
  `range`, `pierce`, `energyPerShot`, `capacity`. Read into `LanceMath.Tuning` on load; players see the server's numbers.
- **Data:** recipes in `recipe/chaos_lance/` (switch `chaosLance`), names, JEI page `chaos_lance`, tab order in the gear
  group after the Scythe (creative Combat tab too), guide page `equipment/chaos_lance.md`, four invisible quests (row
  y 29, after the Elevator Crystals), FEATURES row, sounds and messages lists. Art: `tools/make_chaos_lance.py` (16x,
  pixel by pixel, no Pillow).
- **Tests:** `LanceMathTest` (numbers per tier, cost, charge, cooldown, who it hits, pierce order) and `LanceGameTests`
  (a hit in range and its cost, a miss out of range that still costs, the cooldown, no charge then charged and not
  drainable, a Wyvern lance piercing two of three pigs).

## Picked for the owner

| Question | Picked | Other options |
|---|---|---|
| Tiers | Drake, Wyvern, Draconic, Chaotic, no Creative one | a Creative lance; start at Wyvern |
| Numbers | damage 8 / 12 / 18 / 28, range 16 / 24 / 32 / 48 blocks, pierce 1 / 2 / 3 / 4 | flat pierce 1; longer ranges (64+) |
| Energy | 4k / 16k / 64k / 256k OP a shot, holds 400k / 1.6M / 6.4M / 25.6M (100 shots each), hit or miss | cost only on a hit; cost by damage dealt |
| Ammo | energy only, no ammo item | an ammo crystal item |
| Cooldown | 20 ticks for every tier, per player | faster at higher tiers; per lance |
| Beam | hitscan, stops at the first solid block | a projectile; passes through glass |
| Pierce | up to the tier's count, nearest first; the aimed one always, bystanders further on spared like the scythe | no pierce; hit everything on the line |
| Block damage | none | break soft blocks; set fires |
| PvP | passes through players by default; `hitPlayers` lets it hit where PvP and teams allow | on by default |
| Modules | a plain energy item, not a Draconic modular tool | a module grid (damage, energy modules) |
| Recipe | Drake crafted (Draconium, Draconium Core, End Crystal, Blaze Rod); higher tiers fused with that tier's core and energy core plus End Crystals, a Nether Star, Large Chaos Fragments | other ingredients |
| Switch | `chaosLance`, off by default | on |
| Name | "Chaotic Chaos Lance" for the top tier (the tier word stays first, as everywhere) | rename the item family |

## Left for the owner

- In game: how the beam looks (width, fade, start point in first and third person), the sounds, the art, the numbers
  against the pack.
- A wiki page when the switch goes on.
