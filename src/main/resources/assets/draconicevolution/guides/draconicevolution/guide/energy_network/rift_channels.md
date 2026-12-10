---
navigation:
  title: "Rift Channels"
  parent: energy_network/index.md
  icon: draconicascension:wyvern_rift_crystal
  position: 11
---

# Rift Channels

A channel belongs to a player or a team and lives on the server. **Personal**: owner and the allow list. **Team**: your team too. **Public**: anyone may join.

Roles: **Owner**, **Manager** and **Member**. Managers change the name, colour, sigil, visibility, balancing and the allow list. **Blocked** keeps one player off, even on a Team or Public channel. A channel lists at most 256 players with a role.

Moving a block to another channel (join, create or leave) needs the block's owner, their team or an op. A manager can still change a member's settings and switch it on or off, but can't take someone else's crystal off the channel.

**Balancing**: Priority, Round-robin, Fill evenly or Lowest % first; an **Overflow** output only gets what is left. A void (a Creative Rift Crystal in Void mode) always looks empty, so under Lowest % first it takes an equal share first and gets the rest only after the other outputs.

**Priority** (-99 to 99, on each crystal's Flow page) sets the order outputs are filled in: **higher numbers first**; equal numbers take turns, one each tick. It counts only with Priority balancing, and always among Overflow outputs. Inputs ignore it.

The transfer fee is lower for higher tiers: a transfer pays the average of both crystals' tier rates.

Ownership can be handed over. There is no channel log on screen; a server can write who joined, left or changed what
to its server log (`[auditLog] riftChannels` in `draconicascension-common.toml`, off by default).
