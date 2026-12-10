# Rift System — Design (Draconic Ascension)

Status: **APPROVED 2026-11-28**, building as one release, **DA 1.4.0** (stage labels below are grouping only).

Decisions (2026-11-28): owner said "add all of those" → items 1–65 yes. #17 yes (drop Collector / Distributor) and #18 yes (permission check) taken as defaults; flip either if wanted. #66 keep "Rift". #67 numbers OK. #68 lowest tier is Wyvern (no Basic). #69 recipes OK. #70 build everything at once in three parallel sessions, owner tests at the end. #64 correction: the Field Crystal lives in DA (`fieldcrystal/`), not only Evo Tweaks.

**Rework 2026-11-28 (owner, after the first test round) — supersedes the items it names:**
- Rift Relay (#32) **dropped**: the transfer fee scales by crystal tier instead (config `feeMultiplier` per tier, a transfer pays the mean of both ends; Basic 1, Wyvern 0.75, Draconic 0.5, Chaotic 0.25, Creative 0).
- Rift Cell (#33) **dropped**: a Compact Energy Core (#65) with "Channel storage" on is the channel's store. Old `rift_cell` loads as an empty Wyvern core.
- Rift Alarm (#37) **merged into the Meter** (#38): store low / member offline / no source / flow below X → redstone + optional bell. Old Relay / Alarm blocks load as Meters.
- Keystone + Key (#31) **dropped**: Public = anyone joins; the allow list + "Blocked" cover the rest. Roles (#29) are Owner / Manager / Member (+ Blocked).
- Rift Binder (#39) **dropped**: Draconic's Crystal Binder links; the Network page is on every crystal screen.
- Charging (#41–#52) **redesigned**: Rift Charger in 4 tiers (Basic pad, Wyvern selectable area, Draconic whole dimension, Chaotic all dimensions; each keeps the lower tiers' abilities). Draconic / Chaotic charge players through a personal Link Card paired at the charger (cap 8 / 32, upkeep 1,000 / 4,000 OP/t per card while its owner is online). Binding / Dimensional Cards and the Rift Link module dropped.
- New looks: Compact Core "Orbit Core", Magnet "Pulse Antenna" (pull box shown only while holding a Crystal Binder or wrench), Charger "Charge Pad".
- Direct crystal links (owner 2026-11-28, later): the Charger and Magnet take Crystal Binder links straight from Draconic relay / wireless / I/O crystals (fill only, up to 4 links, range 32; `gadget/CrystalPort`). Rift Crystals take relay-sized link counts (8 / 16 / 32 / 64). The Compact Core stays off the crystal network: crystals balance by fill %, which would drain the core.

Build split (each on its own branch off `rift-base`, which holds this doc and the shared contract `rift/api/RiftApi.java`):
- **rift/core** — items 1–40, 55–58, 60–63 (channel engine, implements `RiftApi`).
- **rift/charging** — items 41–53 (Charger, Binding Cards, player page, Rift Link module).
- **rift/gadgets** — items 54, 59, 64, 65 (Magnet, ComputerCraft, Field Crystal toggles, Compact Energy Core).

Every item has a number. Answer like "1 yes, 2 no, 7 change: ...". Numbers are fixed — new items get new numbers, removed items stay listed as dropped.

All numbers (rates, ranges, fees, costs) are **starting values** and live in the server config.

---

## Ground rules

1. **Standalone mod.** Designed for Draconic Ascension on its own, not for one modpack. Overlap with other mods is fine.
2. **Energy only.** No items or fluids. Keep the internal API generic so other resources could be added much later, but build none of it.
3. **FTB Teams optional.** With FTB Teams: use its teams. Without: fall back to vanilla scoreboard teams, else a simple built-in party list.
4. **Draconic feel.** End-game tiers are expensive, powerful and worth the grind. Power is created, stored, moved and spent — every convenience costs OP.
5. **No half-done features.** Every feature ships with: Conductor-style Brandon's Core screen, custom Draconic icons, status message on every click, tooltip on every control, Jade info, config values, tests, README section. If a stage runs long, cut whole features, never polish.
6. **Shader-safe.** Every beam and effect tested with Sodium, Embeddium and Iris (the reason the Draconic Render Patcher exists).

---

## Stage 1 — DA 1.4.0 "Rift core"

7. **Rift Crystal block.** A spinning portal-style core. Tiers Wyvern / Draconic / Chaotic, plus a Creative one (#24).

   | Tier | Rate cap (OP/t) | Range | Dimensions |
   |---|---|---|---|
   | Wyvern | 256k | 2,000 blocks | Same |
   | Draconic | 8M | Whole dimension | Same |
   | Chaotic | 128M | Anywhere | Any |

8. **Channels.** Owned by a player or a team. Named, and saved on the server (not in the block).
9. **Visibility.** Private (owner only), Team (team members), Public (listed for everyone, joined only from an allow list or with a Key, #31). No passwords.
10. **Mode per crystal.** Input (sends into the channel), Output (takes from the channel), or Send + Receive.
11. **Settings for each side.** Push / Pull / Off for each of the 6 faces.
12. **Rate limit per crystal**, below its tier cap.
13. **Transfer fee.** Default: a percentage of what's sent — about 2% in the same dimension, rising with distance, about 8% across dimensions. Config can switch to a **flat OP per tick** model instead. The fee also prevents free-power loops.
14. **Crossing dimensions.** Chaotic tier, or a Dimensional upgrade item on a lower tier (higher fee).
15. **Channel colour and icon.** Used for the link beam, the block's glow and every screen.
16. **Link into Draconic crystal networks.** The Rift Crystal can be linked with Draconic's Crystal Binder into a Draconic relay / wireless network, like a relay crystal. Draconic's own Wireless crystals already pull from blocks (input mode) and push into blocks (output mode), so Rift only adds the long-distance link.
17. **Dropped: Rift Collector and Rift Distributor.** Draconic's Wireless crystal already does both. (Yes = confirm drop.)
18. **Permission check on Draconic networks.** Rift refuses power from a Draconic network that draws from blocks you aren't allowed to use. No = leave it the way Draconic already works.
19. **Network page.** Every crystal on the channel: dimension, coordinates, live flow in/out, online / offline, with Locate (reuses the Ward Crystal highlight).
20. **Copy / Paste / Reset**, reusing the Ward Crystal Wards-tab code. Settings kept when the crystal is broken or upgraded through Fusion.
21. **Channel limit** per player and per team (config), to stop spam.
22. **In-game help.** A "?" button on every screen that opens guide pages.
23. **Placement and status feedback.** Status box shows why a crystal isn't moving power ("Channel has no input", "Other end unloaded", "Rate limit reached").
24. **Creative Rift Crystal.** Unlimited power, no fee. For pack makers and testing.
25. **Safety and performance.**
    - One shared record per channel, updated once a tick, not once per crystal. Each crystal holds only a small buffer.
    - Server per-tick work limit; idle channels sleep.
    - `/rift stats` shows server load per channel.
    - Unloaded crystal = offline; no power lost or duplicated when chunks unload or a crystal is broken mid-transfer.
    - If a transfer fails partway, the power goes back to the source.
    - Saved data carries a version number so old worlds keep working after updates.
26. **Team changes.** If a player leaves a team or a team is deleted, their crystals stop working but keep their settings.
27. **Admin command.** List, inspect and force-change any channel.

---

## Stage 2 — DA 1.5.0 "Rift network"

28. **Load balancing on outputs.** Channel mode: Priority, Round-robin, Fill evenly, or Lowest % first. An **Overflow** output gets only what's left over. Inputs can drain several sources evenly.
29. **Roles on a channel.** Owner, Manager, Send only, Receive only, Viewer.
30. **Channel log.** Who joined, left, changed or removed what. Hand ownership to someone else. *(2026-12, owner, #93: the log is off every screen; old saved lines are dropped on load. A server can write the same events to its server log with `[auditLog] riftChannels`, off by default.)*
31. **Keystone and Key.** A physical Key for a channel: whoever holds it can join. Keys can be revoked (each carries a hidden code).
32. **Rift Relay.** A relay on the way lowers the fee for long distances and other dimensions, so building infrastructure pays off. (Separate from Draconic's relay crystal.)
33. **Channel storage blocks.** Add-on blocks that give a channel its own energy store. Makes backup power real.
34. **Rift Gate.** Cheap block to join a channel: no storage, small rate. Early-game entry. *(2026-11-28, owner: renamed **Basic Rift Crystal**, the first tier of the crystal ladder Basic → Wyvern → Draconic → Chaotic, same look as the others; same numbers and recipe; old `rift_gate` ids load as Basic.)*
35. **Surge mode.** Temporary boost past the rate limit, with a cooldown and an extra fee.
36. **Alerts.** Chat message or toast when an output runs dry, a crystal goes offline, a channel loses its source, or someone joins your channel. Each player can mute each type. *(Removed in #95, 2026-12: chat alerts move to the Rift Meter, #96.)*
37. **Alarm block.** Sound and/or redstone signal when a channel runs low or a crystal goes offline.
38. **Rift Meter block.** Shows a channel's live flow, stored power and crystal count. Comparator output.
39. **Upgraded Crystal Binder.** Opens the network page from anywhere; turn crystals on or off remotely; copy and paste settings.
40. **Redstone control** on every Rift block: Ignore / High / Low.

---

## Stage 3 — DA 1.6.0 "Charging and gadgets"

41. **Rift Charger block.** An output on a channel (or fed by a cable next to it). Charges only players whose Binding Card is inside.

    | Tier | Range | Dimension | Card slots |
    |---|---|---|---|
    | Wyvern | 32 blocks | Same | 2 |
    | Draconic | Whole dimension | Same | 6 |
    | Chaotic | Anywhere | Any, with a Dimensional card | 12 |

42. **Binding Card.** Right-click to bind to yourself. Binding someone else sends them an "accept?" prompt. Two kinds: **Local** (charger's range) and **Dimensional** (any dimension, costs more to craft, higher fee).
43. **Card copies and revoke.** Craft a blank card with a bound card to get two. All copies share one hidden code; "Revoke all my cards" turns them all off.
44. **One card in several chargers (backup power).** Each card slot is Primary or Backup with a priority number. The server picks, once a tick per player, the best online Primary with power. Backups only cover what's missing when the Primary is offline, empty or can't keep up. Only the charger that sent power takes the fee — no double charging.
45. **Failover alert.** "Charging switched to backup (Nether base)" to the player, and to the charger owner if different.
46. **Player charging page** (keybind; it's your inventory):
    - On/off per group: Armor, Curios, Hotbar, Offhand, Main inventory.
    - Pin specific slots (e.g. only slot 3 and the chestplate).
    - Charging order, including "Curios first".
    - Only charge below X%.
    - Skip batteries and capacitors (on by default; server can force it on) — stops using your inventory to carry power across dimensions.
    - Pause all.
47. **Charger list on the player page.** Every charger holding your card: Active / Standby / Offline / No power, and which one is charging you now. Locate button per row.
48. **Location privacy.** You see a charger's location only if you own it, share its team, or its owner turned on "Show location to paired players". Otherwise "Location hidden" with the dimension only.
49. **Highlight toggle on the charger** (and every Rift block): outlines the block in the world, 30 seconds or until toggled off.
50. **Charger owner controls.** Which cards are accepted, rate limit per card, priority between players.
51. **Charging cost.** Higher fee than block-to-block transfer, plus a small OP upkeep per card per tick even when nothing needs charging.
52. **Rift Link armor module.** A Draconic armor module for the chestpiece module grid, as an alternative to the Binding Card. Higher tiers: more range, lower fee; Chaotic works across dimensions. Uses the same player charging page.
53. **Charge and discharge slots** in the Rift Crystal: put a battery in to feed the channel, or an item in to charge it from the channel. *(Removed in #95, 2026-12: the Rift Charger does this; old slot items drop on the crystal.)*
54. **Rift Magnet block (items and XP).**
    - Range: Wyvern 8, Draconic 16, Chaotic 32 blocks; slider to shrink.
    - Power: small upkeep per tick plus a cost per item and per XP point; from a channel or a cable.
    - Item filter: allow or block list, match by item, mod or tag.
    - XP on/off; stored in an internal tank, tap out to a player or as liquid XP.
    - Pushes items into a chest or pipe using the per-side settings.
    - Ignores items a player threw in the last 3 seconds.
    - Optional: won't pull from another team's claim or ward.
    - Redstone control, area highlight, "buffer full" warning.

---

## Stage 4 — DA 1.7.0 "Integration and visuals"

55. **Energy Core link.** A crystal next to a Draconic Energy Core reads it directly. **Reserve mode:** only send while the core is above X%. **Emergency feed:** only send while the target is below Y%. *(Removed in #95, 2026-12, owner: the crystal fills and draws a neighbouring core freely; priority, rate cap and redstone cover limits.)*
56. **Chunk loading.** A crystal can keep its own chunk loaded for an OP cost; server can disable it. Uses the Ward Crystal when installed, works without it.
57. **Public API and KubeJS events**, so other mods and pack makers can read channels and react to them.
58. **Comparator output** for buffer and flow on every Rift block.
59. **ComputerCraft support** (optional dependency).
60. **Wireless redstone channel.** Sends a redstone signal over a channel — a signal, not a resource, so it doesn't break rule 2. *(Removed in #90 and #118, 2026-12: redstone over distance comes back with the Crystal Weave redstone card.)*
61. **Beams.** Rift link beam in the channel colour; sky beam above an active crystal; brightness follows flow; off when idle. Tested under rule 6.
62. **Flow graph.** Last 60 seconds of flow on the network page.
63. **Jade tooltips** for every Rift block (also required by rule 5 from stage 1 onward; this item is the full detail view).

---

## Outside Rift — other DA ideas

64. **Field Crystal toggles: Oxygen and Food spreader** (Evo Tweaks Field Crystal, inspired by Draconic Machinery). *(Moved to the Ward Crystal's Players page in #110, 2026-12.)*
65. **Compact Energy Core.** Smaller, cheaper Draconic Energy Core for the mid game.

---

## Open questions

66. **Name.** Keep "Rift" (Rift Crystal, Rift Charger, Rift Magnet...)?
67. **Tier numbers.** Are the rate caps and ranges in #7 the right scale?
68. **Lower tier.** Add a Basic tier below Wyvern, or start at Wyvern?
69. **Recipes.** Chaotic tier needs Chaotic Shards + Awakened Draconium + Fusion. Confirm the general cost level.
70. **Stage order.** Keep 1.4 core → 1.5 network → 1.6 charging → 1.7 integration?

---

## Sources looked at (2026-11-28)

In the FTB Evolution 2 pack: Tesseract, Powah (Ender Cell / Gate, Player Transmitter, Binding Cards, Discharger), Interdimensional Wireless Transmitter, dimenergy, Draconic Evolution's own crystals and Crystal Binder. From memory: Flux Networks, Mekanism Quantum Entangloporter. CurseForge pages: Draconic Evolution Render Patcher, Draconic Additions, PackagedDraconic, AE2 Draconic Fusion Autocrafter, Draconic Machinery (1.16.5, unmaintained), Draconic Evolution Respiration Module. Ideas only — no code or assets copied.
