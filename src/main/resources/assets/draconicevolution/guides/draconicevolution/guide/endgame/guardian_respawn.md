---
navigation:
  title: "Respawn the Chaos Guardian"
  parent: endgame/index.md
  icon: draconicascension:chaos_summoning_crystal
  position: 5
item_ids:
  - draconicascension:chaos_summoning_crystal
---

# Respawn the Chaos Guardian

A beaten Chaos Island can be fought again, like summoning the Ender Dragon again with End Crystals. You need four **Chaos Summoning Crystals**.

<Recipe id="draconicascension:guardian/chaos_summoning_crystal" fallbackText="This recipe is switched off on this server." />

## The ritual

1. Beat the Guardian and break the island's Chaos Crystal for its shards, as usual.
2. Place one summoning crystal due **north**, **east**, **south** and **west** of where the Chaos Crystal stood: 3 to 12 blocks out, on the line through the centre (1 block either side is fine), and within 16 blocks of its height. The four don't need to be the same distance out.
3. When the fourth is down, beams run to the centre. After 5 seconds the four crystals are used up and the Chaos Crystal grows back.
4. Walk to the centre of the island to start the fight. The reward is the same as the first time: 5 Chaos Shards, a Dragon Heart and the XP.

A crystal placed anywhere else is just a block: break it to get it back. Right-click a crystal to check the ritual again. The action bar tells you what is missing.

## Cooldown

An island can be summoned again **24 hours** (real time) after its Chaos Crystal was broken. Place or right-click a crystal after that. Before then, the action bar shows how long is left and nothing is used up. Jade on a placed crystal shows the time left too.

An island whose Chaos Crystal is gone but that was never seen broken (beaten before this was added, or the crystal went some other way) starts its 24 hours the first time you place or right-click a crystal there.

The ritual only works on a real Chaos Island: there must be plenty of End Stone around and below the centre. A spot out in the void, or a small build, is refused.

## Harder repeat fights

Off by default: every fight is the same, like the vanilla Ender Dragon. A server can turn on `scaleRepeatFights`: each repeat fight on the same island then has **+25%** health and shield, up to **+100%**.

Server owners: the on/off switch, the cooldown and the scaling numbers are in `[guardianRespawn]` in `config/draconicascension-server.toml`.
