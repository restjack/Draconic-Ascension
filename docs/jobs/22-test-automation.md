# Job 22: Less manual testing (test bot upgrades, Rift Vault script, GameTests)

Asked by Eli on 2026-12-05: "Lets plan all of this". Goal: most of each in-game test list runs by itself; Eli only
judges the look and does multiplayer. The bot work must help every mod we work on, not only DA.

## Where things run

- **This PC (Eli's desktop):** has a screen and GPU, so it is the only place the bot can run the game. Eli is fine with
  it running here automatically when needed.
- **Tower (the DA Builder's PC):** builds and runs unit tests, but has no display, so it cannot start a game client.
  GameTests need no window, so Tower can run those.

## The pieces today

- **devbridge-runner** (`E:\Modding\Client-Test-Harness`, github `restjack/devbridge-runner`): Python runner
  `mctest.py`. It starts the dev client, loads a template world, plays JSON step scripts, takes screenshots, checks for
  missing textures and new log errors, and writes a pass/fail report. DA has `da-setup`, `da-smoke` and `da-gear`
  scripts (project `draconic-ascension`, port 8612).
- **devbridge** (`E:\Modding\devbridge`, upstream `Flatts3000/devbridge`, not ours): the dev-only mod plus the
  `gamebridge` CLI.
  - Verbs: cmd, screenshot, hud, input, pause, screen, cursor, use, click (with `--button`), mine, key (with hold
    ticks), look, stop.
  - Our local change: one patch, `patches/devbridge-cli-null-screen.patch`, plus an uncommitted edit to `cli.py`.
- **DA:** JUnit tests only (pure logic). No GameTests yet.

## Part A: test bot upgrades (runner + devbridge, every mod)

1. **`mine` step:** break the block under the crosshair (devbridge already has the verb).
2. **Clicks inside screens:** right-click (`button` 1, which devbridge already supports), **Shift-click** and
   number-key swaps over a slot. Shift-click needs a modifier on devbridge's `click`, which is a devbridge change.
3. **Number checks on command output:** e.g. `{"cmd": "rift vault info ...", "expectNum": {"items": 64}}`, or
   a regex with a captured number and a compare (`=`, `>=`, `<=`).
4. **`restart` step:** save and quit, relaunch the same world (not a fresh template copy), continue the script. Used
   for "survives a restart" checks.
5. **`aim` step:** look at a block face, e.g. `{"aim": [x, y, z, "north"]}`. A `tp ... facing` command plus a check
   with `look` that the crosshair is on that block and face.
6. **`slot` helper:** click a slot of an open container by index (needs the screen's slot positions from devbridge
   `screen`, or a fixed layout table per screen).
7. Keep the runner's own self-test (`test_mctest.py`) passing, and add tests for every new step.

## Part B: Rift Vault bot script (`scripts/da-vault.json`, plus setup if needed)

Covers the parts of the job 19 test lists that a single player can do:

- **Place:** all 4 tiers in all 4 facings. Screenshots open, closed, day and night. Gem per scope. Inlays at 16
  colours.
- **Colour keys:** a key on each inlay, left to right; `/rift vault info` shows the new channel. The confirm screen
  when items are involved: "No" changes nothing, "Yes" moves the vault.
- **Screens:** each tier's grid with no scroll bar, settings, crafting, whitelist, the search queries, sort, fill,
  memory and no-sort, with a screenshot of each.
- **Capacity:** fill a slot to 128 / 256 / 512 / 1,024 cobble by command, and check that a sword stays 1.
- **Pick-ups (needs Part A 2):** click, Shift-click and number keys from a 1,024 slot never give more than 64, with no
  dupes. Includes the bundle right-click and left-click.
- **Pipes:** hoppers on each side mode; counts after a wait; comparator 0..15; Personal and Team export off by default.
- **Break and replace (needs Part A 1):** items stay in the channel; `orphans` and `recover`.
- **Restart (needs Part A 4):** everything persists.
- **Jade:** a screenshot with Shift held. No line is wider than the limit.
- Log scan clean; no crash.

## Part C: GameTests in DA (headless, run on Tower and here)

- Add NeoForge GameTest support to DA's build (a `gameTestServer` run). Tests live in `src/gametest` or a
  `gametest` package, and never ship in the release jar.
- **Vault tests:**
  - hopper in and out per side mode;
  - comparator;
  - break, drop, replace keeps the items;
  - re-key moves no items;
  - sort keeps every item;
  - a random insert/extract sequence through the block's handler, with no dupe or loss;
  - save and reload the channel;
  - the data limit refuses.
- **Other DA tests worth adding:** the Chaos recipe filter (no recipe but ours makes Chaos Essence); the Mob Grinder XP
  request clamp; claims and wards refusing a Rift Magnet.
- The builder runs GameTests with the unit tests on every job and lists the count in its report.

## Order

C can start now (Tower). A then B run on this PC (they need a game window to try out).

## Decided (Eli, 2026-12-05: "Yes, queue it", all three recommendations)

- **A + B are built by a session on this PC**, which can launch the game. **C is built by the DA Builder on Tower.**
- **devbridge:** fork `Flatts3000/devbridge` to `restjack/devbridge` and carry our changes there. An upstream PR comes
  later, and only if Eli asks.
- **The bot runs automatically** after each combined test build, before Eli plays.

## Decisions for Eli (the questions as asked)

1. **Who builds A + B:** a session on this PC (it can launch the game and try each step), or the DA Builder writes it
   and this PC runs it. Recommend a session on this PC.
2. **devbridge changes (Shift-click):** keep them as patches in devbridge-runner, fork `Flatts3000/devbridge` to
   `restjack/devbridge`, or offer them upstream as a pull request. Recommend fork, then an upstream PR if Eli wants.
3. **When the bot runs:** by hand ("run the vault tests"), or automatically after every test build before Eli plays.
   Recommend automatically after each combined test build.

## Two steps: plan first

**Step 1, plan only.** Per part: files to add or change, the step syntax for each new runner step, how Shift-click
reaches the game, the GameTest wiring in `build.gradle`, and an estimate of how much of the job 19 lists becomes
automatic. Then stop for Eli's answers. **Step 2** starts only after the reply.

## Done means

- A: new steps work against the DA dev client; the runner self-test passes; README updated.
- B: `python mctest.py run draconic-ascension --scripts da-vault.json` passes on this PC with a report and screenshots.
- C: `gradlew runGameTestServer` (or the NeoForge task name) passes on Tower and here; the counts are in the report.
- No Co-Authored-By lines in commits.
