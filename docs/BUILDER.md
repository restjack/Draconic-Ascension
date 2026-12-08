# DA builder: how a build/code session works (2026-11-29)

For the long-lived **DA builder** session on Tower (Eli's Unraid server, Claude Code Remote Control container). The
**hub** is a separate Claude session on Eli's PC. It holds the private notes (task list, mockups, server details),
writes the briefs and hands out one job at a time. Jobs arrive as cross-session messages from the hub, or from Eli
directly in the chat.

## Where things are on Tower

| What | Path |
|---|---|
| This repo | `/work/Draconic-Ascension` |
| Our Draconic Evolution fork | `/work/Draconic-Evolution` (branch `eli/upstream-fixes`) |
| Compile-only jars | `/work/Draconic-Ascension/libs/` (gitignored; list and sources in `docs/CLOUD-BUILD-TEST.md` on branch `cloud-build-test`) |
| Gradle downloads | `$GRADLE_USER_HOME` = `/config/.gradle` (kept across image updates) |
| Java | OpenJDK 25 in the image |

## Build

```bash
cd /work/Draconic-Ascension
bash ./gradlew build --no-daemon          # compiles + runs the unit tests (~2 min; first run longer)
```

### GameTests (job 22; branches that have `src/gametest`)

```bash
cd /work/Draconic-Ascension
bash ./gradlew build runGameTestServer --no-daemon -Pgametest_de_dir=/work/jars/de-1.43-31e1cda8
```

- `runGameTestServer` starts a headless server with DA, DE, BC, CCL, Quack, MA and Cucumber, runs every
  `draconicascension:*` GameTest and fails on any failed test (about half a minute on Tower). It is not part of `build`.
- DE: compiling always uses the DE jar in `libs/`; the GameTest server loads the one `Draconic-Evolution-*.jar` in
  `gametest_de_dir` (default `libs/`). On Tower that is a local DE build in `/work/jars/<de-version>-<commit>/` (never
  committed). The log line `runGameTestServer: Draconic Evolution from ...` shows which jar ran.
- Counts for the report: `bash ./gradlew testCounts --no-daemon` prints one line, e.g.
  `Unit tests: 401 run, 0 failed. GameTests: 13 run, 0 failed.` Unit tests come from `build/test-results/test/TEST-*.xml`,
  GameTests from `build/gametest/report.xml`. Copy that line into the report's "tests run / failed" line.
- On a branch without `src/gametest`, run `build` only and write "GameTests: not on this branch".
- Tower's `/config/.gradle/gradle.properties` sets `gametest_de_dir` to the DE 1.43 folder, so on Tower the plain
  `build runGameTestServer` also loads DE 1.43. The `-P` flag above still works and wins.
- Writing GameTests (26.1):
  - Use NeoForge `FakePlayer`, not `makeMockServerPlayerInLevel()`: with Brandon's Core loaded the mock player gets
    `brandonscore:network` packets on a connection with no channels and throws `UnsupportedOperationException`.
  - `GameTestHelper.relativePos(abs)` mirrors the position in an unrotated test (it inverts with `CLOCKWISE_180`).
    Use `abs.subtract(helper.absolutePos(BlockPos.ZERO))` instead.
  - `placeAt(player, stack, pos, face)` places at `pos.relative(face)`, with the stack in the main hand.
  - `assertValueEqual(value, expected)` prints its two values the wrong way round in the failure message.
  - Some blocks register a tick after placing (e.g. a Ward Crystal joins `WardIndex` one tick later). Wait with
    `succeedWhen` / `thenWaitUntil`, never a fixed short delay.
  - A test that owns a whole chunk uses `AIR_32x4x32`. New sizes go in `SIZES` in `tools/make_gametest_structures.py`.
  - Wiring files (`build.gradle`, this file, `tools/`, the structures) must stay identical on both test branches:
    commit once, cherry-pick the same day. Each branch keeps its own lines in `DAGameTests.all()`.

After a fork change: `cd /work/Draconic-Evolution && git pull && python3 gradle/build-port.py assemble`, then copy the
three jars (DE, Brandon's Core, CodeChicken Lib) into DA's `libs/` again. Paths are in the main `README.md`, "Getting
Draconic Evolution for 26.1.2".

### Wiki pictures (needs a desktop: the real client runs)

`python tools/capture_wiki.py --harness <devbridge-runner> --mods <a mods folder with DE, BC, CCL, Jade, MA>` starts the
dev client with devbridge, photographs every block alone, opens every block's screen, shoots the showcase rows, and
writes `build/wiki-capture/{blocks,screens,showcase}/`. `--only blocks|screens|showcase` for one part. The showcase
datapack (`tools/capture/da_showcase`, dev only, not in the jar) also works in any world: `/function da:all_showcase`.

## Rules for every job

- **One DA writer at a time.** Work only on the branch the job names, or make one from it. Never commit to `main`.
- **Spec first:** `docs/DESIGN-BACKLOG.md` (decided designs), `docs/RIFT-DESIGN.md`, the main README. If something the job
  needs isn't decided there, ask the hub (reply to its message) instead of guessing.
- **Commit author:** `restjack <restjack@users.noreply.github.com>` (set it in this clone's git config if it isn't).
- **Never commit or upload a jar.** DE's and Brandon's Core's licence forbids uploading theirs; `libs/` and `build/` stay on Tower.
- **Public repo:** no coordinates, player names, world names or server addresses in code, docs, commits or pictures.
- **Push only the job's branch**, and only when the job says to. No pull requests, no merges: Eli does those.
- **Before reporting "done":** `bash ./gradlew build --no-daemon` passes. Add or update unit tests for logic you change.
  Nothing can be tested in game here; say what Eli should check in game.
- Match the house style: screens follow `docs/ui/STYLE-GUIDE.md` and `docs/ui/STYLE-CHECK.md` and use `ScreenKit` (320x240, a tooltip and a status line on every control),
  plain short English in lang files and guide pages, guide pages in both formats (GuideME `.md` + Patchouli `.json`).

## UI review jobs (#65, from 2026-12-07)

The UI review is a set of GitHub issues (label `ui-review`, milestones Phase 0 to Phase 4 and Later). The hub sends
one issue number per job; don't pick issues yourself, because a session on Eli's PC may be editing the same files.

- Read first: `docs/ui/UI-REVIEW-2026-12.md` (owner rules, phases, "How to work an issue"), `docs/ui/STYLE-GUIDE.md`
  (look, icons, word list, number steps, break times), `docs/ui/STYLE-CHECK.md`, then the issue, its comments and
  every issue it links.
- Never work an issue labelled `needs-decision` or `later`, or one whose **Blocked by** issues are still open. If the
  hub sends one by mistake, say so and stop.
- Stay inside the issue. Anything else you find goes in the report as a suggested comment or new issue.
- Owner rules that bite most in code: keep the art of removed blocks, rename shown names only (ids and saved data
  stay), never renumber tiers, nothing in an old save is lost on load (items in removed slots drop or move).
- Branch name: `ui/<issue>-<short-name>`, from `main`.
- Good fits for Tower: shared code with tests (number format, break-time table, redstone mode mapping, number steps,
  migrations), lang and Jade wording. Screen layout and art need the real client: do the code and list what Eli must
  check in game; the PC hub takes the screen export.
- The hub posts the issue comment and closes the issue after Eli merges. Add to the report a short "for the issue"
  paragraph it can paste.

## One subagent per job (Eli, 2026-11-29)

The main DA builder chat is a thin coordinator, so it never has to be cleared:

- For each job step (a step-1 plan or a step-2 build), start **one fresh subagent** (Agent tool) and hand it the
  brief's path, this file, and the step to do. The subagent does all the reading, coding, building, testing and pushing.
- Before a step-2 build, write the hub's answers into the brief's "Decided" section (on the job branch) so the
  subagent starts from the files alone, not from this chat.
- The subagent returns only its report (the format below). The main chat relays it to the hub, then starts the next
  step's subagent (the queue rules are in `docs/jobs/README.md`).
- Subagents can't message the hub: questions go back to the main chat, which asks the hub.
- Permission prompts from a subagent show in this chat as usual; never work around one.

## Report back (reply to the hub's message)

1. Branch and commit(s)
2. BUILD SUCCESSFUL / FAILED, tests run / failed
3. What changed, in a few lines
4. What Eli should test in game
5. Anything unsure or not done
