# Issue #7: Wyvern Soulbound Module (65%)

Branch `job/issue-7-soulbound` off `main` 914901d.

## Goal

Finish what can be finished without a game client for feature `soulbound`, so Eli can test it in game and switch it on.
**The switch stays off** (Eli, 2026-12-02: `injectorKits`, `soulbound`, `looting` and `sensor` stay off until he tests
them).

## Where it stood

- `soulbound/Soulbound.java` (1.6.0, audit fixes in run 4b): module, item, recipe, attachment `soulbound_kept`
  (copied on death, saved with the player), server config, late-cancel give-back, lenient saved list.
- Guide page in both formats, quest (invisible while off), JEI info page, lang keys: all there.
- FEATURES.md: 65%, every point `?`, point 8 `-`, wiki `?`. No GameTest.
- `origin/drake-rename-kit-soulbound` holds the first, unbuilt version; `main` is ahead of it (run 4b fixes). Nothing to
  bring over.

## Scope and plan

1. Code gaps and edge cases:
   - death (any cause, `/kill` included): pieces kept and paid;
   - respawn: back in the same slot, else any free slot, else at the feet;
   - another mod cancelling the death: before Soulbound (Undying, totem) nothing taken; after it, given back at the
     end of the tick with the OP;
   - graves and keepInventory: Soulbound takes the pieces at LOW, before a grave mod at LOWEST or the drops event;
     keepInventory on = nothing taken;
   - End exit portal: a respawn with `endConquered`, no death event: nothing taken, nothing added;
   - **fixed:** NeoForge fake players (deployers, turtles) were treated like players. A fake player never respawns, so
     its soulbound gear would have been kept in its attachment forever (lost). Now skipped: its gear drops as before.
   - **fixed:** the late-cancel check looked the player up in the player list; it now keeps the player entity, so a
     player not in the list is checked too, and a real death's old entity (dead, then removed) is never given anything.
2. GameTests (`src/gametest/.../soulbound/SoulboundGameTests.java`, 8 tests).
3. Guide page (GuideME `.md` and Patchouli `.json`): `/kill`, End exit and fake player lines; config path `config/`
   (the same one-line fix as issue #5's branch, so the merge is clean).
4. Wiki source `docs/wiki/soulbound.md`, with a ready card for `site/index.html` / `site/block.html` once issue #5's
   resync of `site/` is merged (`site/` on `main` has no Soulbound card to edit).
5. FEATURES.md row and notes, honestly.

## GameTests

NeoForge's `FakePlayer.die` does nothing and a fake player never respawns, so the tests post what the game posts:
`CommonHooks.onLivingDeath` with `/kill`'s damage source (health set to 0 first, as in a real death), then
`PlayerEvent.Clone` (copies the attachment, as `PlayerList.respawn` does) and `PlayerRespawnEvent`. Test fake players
are let through with `Soulbound.allowFakePlayerForTests(uuid)`.

| Test | Checks |
|---|---|
| `soulbound_keeps_on_death_and_respawn` | sword in hotbar + worn chestpiece: taken, plain items left to drop, 4M OP each, back in the same slots; a taken slot sends the sword elsewhere; the dead entity gets nothing back |
| `soulbound_drops_without_power` | 1M OP piece stays (drops), no charge |
| `soulbound_cancelled_death_costs_nothing` | a death cancelled before Soulbound takes nothing |
| `soulbound_late_cancel_gives_back` | player alive after the death event: piece back at the end of the tick, OP refunded |
| `soulbound_keep_inventory_takes_nothing` | keepInventory on: nothing taken or paid |
| `soulbound_skips_other_fake_players` | another mod's fake player keeps nothing |
| `soulbound_end_exit_is_not_a_death` | End exit respawn: nothing paid, nothing added |
| `soulbound_saved_list_skips_unreadable` | the saved list reads back (slot, module, OP); an unreadable entry is skipped, the rest kept |

## Numbers

No new numbers. Existing server config `config/draconicascension-soulbound.toml`:

| Key | Default |
|---|---|
| `enabled` | `true` |
| `opPerTrigger` | 4,000,000 OP (one Wyvern energy module's capacity) |
| `keepWithoutPower` | `false` |

## Switching it on (after Eli's test)

- One server: `soulbound = true` in `[features]` of `config/draconicascension-common.toml`, then `/reload`.
- Release: in `Features.java`, `new Feature("soulbound", false, "Wyvern Soulbound Module."),` becomes
  `new Feature("soulbound", true, "Wyvern Soulbound Module."),`. The same commit must (tests check it): set the FEATURES.md
  row to `on`, point 11 `Y`; remove `"invisible": true` from quest `5DEFC4E9AD776625` in the quest chapter; remove the
  "Not craftable yet" note from `equipment/soulbound.md` and the "Not craftable yet" page from `soulbound.json`.

## What to test in game

1. Install the module in a charged Draconic chestpiece (worn) and a Draconic sword (hotbar slot 4). Die to a mob:
   neither drops nor lands in a grave; on respawn both are in the same slots, each 4M OP lighter; chat says
   "Soulbound kept 2 piece(s) for you".
2. Same with `/kill`.
3. A piece with under 4M OP: it drops (or goes in the grave), red chat line.
4. Die with an Undying module ready (or a totem in hand): nothing taken, no OP spent.
5. `/gamerule keepInventory true` and die: no OP spent, everything kept by vanilla.
6. Die, log out on the death screen, log back in, respawn: pieces come back.
7. With graveless (or the pack's grave mod): the grave holds everything except the soulbound pieces.
8. A soulbound piece in a Curios slot: comes back into the inventory.
9. Kill the Ender Dragon and go through the exit portal with soulbound gear: nothing is taken, no OP spent, no chat line.
10. Dedicated server: all of the above on a server, tooltip shows the server's cost.
11. Try to install it in Draconium-tier gear (refused), and two in one piece (refused).

## Decided (Tower, 2026-12-05, needs Eli review)

- **Fake players are skipped** (their gear drops), instead of being kept. A fake player never respawns, so keeping
  would lose the gear. GameTests opt in by UUID through a public `allowFakePlayerForTests`; nothing in play calls it.
- **Late-cancel watch keeps the player entity**, not a UUID lookup.
- **`/kill` keeps and charges** like any death (no special case).
- **Priority stays LOW** for taking the pieces. A grave mod that grabs the inventory in a LivingDeathEvent listener at
  NORMAL or higher would get the pieces first; the pack's graveless runs at LOWEST, and Gravestone-style mods use the
  drops event, which comes after. Moving to HIGH is a one-word change if a pack needs it.
- **Wiki:** source in `docs/wiki/soulbound.md` plus a ready card for `site/`; `site/` itself not edited on this branch
  because issue #5 replaces those pages (a clean merge matters more). Point 4's wiki stays `?` until it is published.
- **75%:** points 6, 8, 9, 10 now Y; 1, 2, 3, 5, 7 still need the game.
