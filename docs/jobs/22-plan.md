# Job 22, Part C plan: GameTests in Draconic Ascension (step 1)

Plan (step 1), approved 2026-12-05. Checked on Tower on 2026-12-05 against the jars in the Gradle cache:
ModDevGradle (MDG) 2.0.141, NeoForge 26.1.2.126, FML 11.0.15, and the patched Minecraft 26.1.2 sources in
`build/moddev/artifacts`.

## Decided (Eli, 2026-12-05: plan approved with all 4 recommendations)

1. **Branches:** two test branches, one per base, with the same wiring commit on both (byte-identical, cherry-picked,
   no merge commits):
   - `test/gametests-audit` from `fix/da-audit-2026-12-04` (81966f3);
   - `test/gametests-vault` from `feat/rift-vault` (77d1485).
2. **FTB claims:** a small test-only claim override in `WardFtb.claim`, null in normal play (run 3). FTB Library is not
   downloaded.
3. **Grinder XP test:** call the private handler by reflection; no main-code change (run 3).
4. **`runGameTestServer` stays a separate task**, not part of `build` or `check`.
5. **Commits:** no Co-Authored-By lines (job 22 brief).

Found while building run 1: MDG starts every run through `net.neoforged:DevLaunch`, which is not in Tower's offline
Gradle cache. `runGameTestServer` therefore starts NeoForge's `net.neoforged.fml.startup.GameTestServer` itself, with
MDG's prepared VM and program argument files, and DevLaunch is left out of the gametest runtime classpath (see
`build.gradle`). No download needed.

## What the jars say (checked, not from memory)

- DA uses **ModDevGradle 2.0.141** (`net.neoforged.moddev`), not NeoGradle.
- NeoForge 26.1.2.126 has a **`gameTestServer` run type** (main class `net.neoforged.fml.startup.GameTestServer`,
  sets `neoforge.enableGameTest=true`). MDG's `RunModel` has no `gameTestServer()` shortcut, so the run sets
  `type = "gameTestServer"`. A run named `gameTestServer` becomes the task **`runGameTestServer`** (like `runServer`
  from `server` today).
- **`neoforge.enabledGameTestNamespaces` is gone.** `GameTestHooks.isGametestEnabled()` is now just "not production,
  and (in the IDE, or the GameTest server, or `neoforge.enableGameTest`)". Tests are picked by the `--tests` selector.
- **Registration (1.21.5+ style, still true in 26.1):**
  - A test's code is a `Consumer<GameTestHelper>` in the built-in registry `Registries.TEST_FUNCTION`. We register
    it with a normal `RegisterEvent` / `DeferredRegister`.
  - The test itself is a `GameTestInstance` (a `FunctionGameTestInstance(functionKey, TestData)`) in the datapack
    registry `Registries.TEST_INSTANCE`. Environments are `TestEnvironmentDefinition` in `Registries.TEST_ENVIRONMENT`.
  - NeoForge's `RegisterGameTestsEvent` (mod bus) lets code add both instances and environments, so no
    `test_instance` JSON files are needed.
  - `TestData` holds the environment, a **structure id**, max ticks, setup ticks, required, rotation, attempts, etc.
- **Structures:** vanilla only ships `minecraft:empty`, which is 1x1x1. We need our own empty (air) structures.
- **Exit code and report:** when all tests end, `GameTestServer` calls `System.exit(<number of failed required tests>)`.
  It also exits -1 if the `--tests` selector matches nothing or the datapacks fail to load. `--report <file>` writes a
  JUnit-like XML (`<testsuite>` with one `<testcase>` each, `<failure>` for failed required tests).
- MDG's `RunGameTask` extends Gradle's `JavaExec`, so any non-zero exit **fails the Gradle task**.
- `GameTestHelper` in 26.1 has what we need: `makeMockServerPlayerInLevel()`, `makeMockPlayer(GameType)`,
  `placeAt(player, stack, pos, face)`, `useBlock`, `destroyBlock`, `spawnItem`, `assertRedstoneSignal`,
  `runAfterDelay`, `succeedWhen`, `startSequence`, and NeoForge's `getCapability`/`requireCapability`.
- NeoForge's GameTest server turns off mob spawning and weather.
- MDG for 26.1 has no "additional runtime classpath": extra runtime jars go in a normal configuration
  (`runtimeOnly`, or the source set's own `...RuntimeOnly`). Mod jars on the classpath are found by FML's
  `InDevJarLocator`.
- `prepareServerRun --offline` resolves on Tower with nothing new to download (assets were already cached on Dec 4),
  so a server-type run should not need new downloads.

## 1. build.gradle wiring

```groovy
sourceSets {
    gametest {
        compileClasspath += sourceSets.main.output + sourceSets.main.compileClasspath
        runtimeClasspath += sourceSets.main.output + sourceSets.main.runtimeClasspath
    }
}
configurations {
    gametestImplementation.extendsFrom implementation
    gametestRuntimeOnly.extendsFrom runtimeOnly
}

dependencies {
    // only the GameTest server loads these; main still compiles against all of libs/ (compileOnly)
    gametestCompileOnly fileTree('libs') { include '*.jar' }
    gametestRuntimeOnly fileTree('libs') {
        include 'Draconic-Evolution-*.jar', 'BrandonsCore-*.jar', 'codechickenlib-*.jar', 'Quack-*.jar',
                'MysticalAgriculture-*.jar', 'Cucumber-*.jar'
    }
}

neoForge {
    runs {
        gameTestServer {
            type = 'gameTestServer'
            sourceSet = sourceSets.gametest
            loadedMods = [mods."${mod_id}"]
            programArgument '--tests'
            programArgument "${mod_id}:*"
            programArgument '--report'
            programArgument layout.buildDirectory.file('gametest/report.xml').get().asFile.absolutePath
        }
    }
    mods { "${mod_id}" { sourceSet sourceSets.main; sourceSet sourceSets.gametest } }
}

tasks.named('runGameTestServer') {
    timeout = java.time.Duration.ofMinutes(15)  // a hung server fails instead of blocking the job
}
```

(Shape only; exact names are settled in the build run. The existing `configureEach { gameDirectory = ... }` puts it in
`run/gameTestServer`, which is gitignored.)

- **Task name:** `runGameTestServer`.
- **Fails the build on a failed test:** the exit code is the failed count, `JavaExec` fails on non-zero. Also fails
  on "no tests found" (-1, thanks to `--tests draconicascension:*`), a crash, or the 15-minute timeout.
- **Why the gametest source set is in the mod's `sourceSet` list:** MDG puts both output folders into one mod
  (`MOD_CLASSES`). Then GameTest classes can live in the same Java packages as the code they test
  (`dev.restjack.draconicascension.vault`, `...grinder`, ...) and use package-private methods, with no split
  package between two mods. `runClient` and `runServer` stay on `main` only.
- **Registration with no change to main code:** one class in the gametest source set, an
  `@EventBusSubscriber(modid = "draconicascension")`, registers each function on `RegisterEvent`
  (`Registries.TEST_FUNCTION`) and each instance on `RegisterGameTestsEvent`. FML scans annotations in both folders.
- **`build` should NOT depend on it (recommendation).** It stays a separate task called next to `build`:
  - A GameTest run starts a full server with DE (about 1 to 2 minutes more, more on the first run).
  - It needs the runtime jars in `libs/`, which any other machine may not have.
  - The first dev run of DA with DE on the classpath is new ground (see risks). If it breaks, `build` must still work.
  - Once it has been green for a few jobs, Eli can choose to hook it into `check`.

## 2. Where the tests live, and how they stay out of the jar

- Code: `src/gametest/java/dev/restjack/draconicascension/...` (same packages as the code under test).
- Resources: `src/gametest/resources/`
  - `data/draconicascension/structure/gametest/air_5x4x5.nbt`, `air_20x4x5.nbt` and so on (empty structures);
  - the Chaos filter fixture recipes, in a separate namespace `dagametest` (`data/dagametest/recipe/...`).
- Air structures: made once by a small stdlib Python script in `tools/` (gzip NBT, no new dependency) and committed
  (about 150 bytes each). `.gitignore` does not block `.nbt`.
- **Mechanism:** the `jar` task packs `sourceSets.main.output` only. The gametest source set is never added to it,
  and `main` never references a gametest class.
- **Check:** a small Gradle task `checkJarHasNoGameTests` (finalizes `jar`, so it runs in every `build`) opens the
  built jar and fails if any class name contains `GameTest`, or any path contains `dagametest/` or
  `structure/gametest/`. By hand:
  `unzip -l build/libs/DraconicAscension-26.1.2-<version>.jar | grep -i -E "gametest|dagametest"` must print nothing.
- Naming rule so the check works: every GameTest class name ends in `GameTests` (e.g. `VaultGameTests`).

## 3. Which branch to start from

The two bases share build files (only `mod_version` differs) and their merge-base is `9e75e91`.

**Recommended: two branches, one per base, with the same wiring commit on both.**

- `test/gametests-audit` from `fix/da-audit-2026-12-04`: wiring commit, then filter, grinder and magnet tests.
- `test/gametests-vault` from `feat/rift-vault`: the same wiring commit (cherry-picked, byte-identical), then the vault
  tests.
- Shared files (build.gradle block, the registration helper, the air structures, the jar check) are identical on both.
  When both reach `main`, git sees the same change on both sides and merges it cleanly. Test files are in different
  folders, so they never clash.
- Eli's combined test build can merge the two test branches too (or not: they change nothing in the jar).
- No merge commits by the builder (the BUILDER rule), and each test branch can go to `main` with its feature.

Other options:
- **A. One branch from a merge of both bases.** Simplest to build, but the builder would make a merge (against the
  rule), and the branch can't reach `main` until both features do.
- **B. Commit the tests straight onto `feat/rift-vault` and `fix/da-audit-2026-12-04`.** No new branches; tests travel
  with their feature. But it adds commits to branches Eli is testing right now.
- **C. Wiring first on one branch, tests later.** Delays the vault tests, which are the main gain.

Rule for later: if the wiring changes after both branches exist, make the change once and cherry-pick it to the
other branch the same day, so the two copies never drift.

## 4. The tests

Cost: **S** = under an hour of build-run work, **M** = a few hours, **L** = most of a run. Every test is in its own
air structure and its own channel/owner (fresh mock players), so tests don't share state.

### Rift Vault (on `test/gametests-vault`)

Common setup: a mock `ServerPlayer` places the vault with `placeAt` (so `setPlacedBy` and the channel join run as in
play). Side modes and export are set through `readData`/the menu action (package-private, same package).

| Test | Arranges | Asserts | Hooks | Cost |
|---|---|---|---|---|
| Hopper per side mode | Vault, a hopper above (in) and below (out), for each side mode (insert, extract, both, off) and export on/off; 64 cobble in the top hopper. | After N ticks: counts match `mayInsert`/`mayExtract` for that mode; total cobble (hoppers + channel) is always 64. | None. | M |
| Comparator | Vault with a comparator behind it. Fill slots step by step. | Comparator reads 0 empty, then the value from `VaultLogic.comparator(used, slots)` (1..15), via `assertRedstoneSignal`. | None. | S |
| Break, drop, replace | Fill the channel (mixed items, one with components). Break the vault with a mock player holding a diamond pickaxe; pick up the dropped vault; place it again. | Dropped item carries `rift_vault_data`; the new vault is on the same channel; every item and count is unchanged; no orphan. | None. | M |
| Re-key moves no items | Vault with items. `requestRekey` to a new colour key, then answer "Yes". | Old channel still holds exactly the same items; the vault now points at the new channel; no item was copied or lost. | None (package-private `requestRekey`/`answer`). | M |
| Sort keeps every item | 40+ kinds, some with components, some no-sort slots. Call the storage sort. | The multiset of (item, components, count) is the same before and after; no-sort slots didn't move. | None. | S |
| Random insert/extract | Seeded random 2,000 steps through the block's side handler (the capability), inside transactions, some aborted. A plain `HashMap` model runs beside it. | After each step: handler contents equal the model; totals never change except by what was inserted or extracted; aborted transactions change nothing. Seed printed on failure. | None. | M |
| Save and reload | Fill a channel. Force a save (`server.getDataStorage().saveAndJoin()`), read the channel's `.dat` file from disk and decode it with the same `SavedDataType` codec. | Decoded slots equal the live slots (items, components, counts, memory, no-sort); the index file has the channel. | None (package-private `VaultItems.file`/`type`). A true restart isn't possible inside one GameTest server; that stays with the bot's `restart` step (Part B). | M |
| Data limit refuses | Shrink the channel's limits with `VaultStorage.resize(..., tiny channel KB, tiny item KB)`. Try a big item (written book or full shulker box) and a plain one. | Big one: insert returns 0 and nothing changes; plain one goes in. Limits put back after. | None (package-private `resize`). | S |

### On `test/gametests-audit`

| Test | Arranges | Asserts | Hooks | Cost |
|---|---|---|---|---|
| Chaos recipe filter | Fixture recipes in `src/gametest/resources/data/dagametest/recipe/`: one crafting recipe that makes `mysticalagriculture:chaos_essence`, one that uses `chaos_seeds` as an output-side item, and a harmless control recipe. Needs Mystical Agriculture + Cucumber on the runtime classpath. | After the server's reload: the two chaos fixtures are gone, the control is still there, DA's own chaos recipes are still there, and no recipe outside `draconicascension:` has Chaos Essence as its result. Also proves the reflection swap of `RecipeManager.recipes` works on a real server. | None. Optional extra (L): a test-only recipe type whose codec can't write, to cover the "by fields" path. Mystical Automation's real Farmer recipe can't be tested (not on disk). | M |
| Mob Grinder XP clamp | Grinder placed by a mock player (so it is the owner). Tank part full. Player at level 30. Send take and store requests with levels `Integer.MAX_VALUE`, `-5`, `0` (all) and `10,001`. | Levels used are clamped to 0..10,000; player XP + tank XP is the same before and after; tank never goes over its size or under 0; player level never negative. A neighbour (other mock player) changes nothing. | The handler `receiveXpRequest(MCDataInput, ServerPlayer)` is private. Call it by reflection with a CCL `MCDataInput` built from a byte buffer (no main change). Or, if Eli prefers, a tiny package-private `xpRequest(op, levels, player)` seam. | M |
| Ward refuses a Rift Magnet | Wide air structure (20 blocks, so it always crosses a chunk edge). Magnet in chunk A owned by player 1, filled with OP (`energy` is public). Ward Crystal in chunk B owned by player 2, OP filled so it is active. Items and an XP orb dropped in chunk B. Control: same, but the ward is player 1's. | Foreign ward: items and orb are still on the ground after the magnet's interval x 3. Own ward: they are pulled. Unowned magnet: skips any warded chunk. | None for wards. | M |
| FTB claim refuses a Rift Magnet | As above, but chunk B is "claimed" by another team. | Items not pulled from a foreign claim; pulled from an own claim. | **FTB Chunks can't load** (FTB Library is not on Tower). Needs a test seam in `WardFtb.claim`: a package-private static `claimOverride` (null in play) that a test sets for chunk B and clears after. One small main-code change. | S (+ seam) |

Total: 12 tests (8 vault, 4 other).

## 5. What can't run headless, and other mods

- **DE, Brandon's Core and CodeChicken Lib are NOT on the runtime classpath today.** `build.gradle` has
  `compileOnly fileTree('libs')` only, and DA's `neoforge.mods.toml` makes `draconicevolution` and `brandonscore`
  **required**. So today `runServer` could not even start DA. The GameTest run adds DE, BC, CCL and Quack (CCL nests
  Quack as jar-in-jar; it is also in `libs/` as its own jar) with `gametestRuntimeOnly`. None of these three needs
  anything else (Curios, CC and EnderStorage are optional for DE).
- **Mystical Agriculture + Cucumber:** needed only for the Chaos filter test (`ChaosCrop.register` runs only with MA).
  Both are in `libs/` and need nothing else.
- **FTB Chunks / FTB Teams:** in `libs/`, but both need **FTB Library**, which is not on Tower (and nothing may be
  downloaded). So claims are faked with the seam above, and team checks fall back to "team = the player" (what
  `WardFtb` already does without FTB Teams).
- **Left out of the run:** JEI, Jade (client UI), CC: Tweaked API jars, AgriTech Evolved, FTB. DA treats them as soft.
- **Not testable headless at all:** screens, renders, Jade lines, guide pages, anything with a look. These stay with
  Eli and the bot (Parts A/B). Multiplayer feel stays with Eli.

## 6. Risks

1. **First dev run of DA with DE on the classpath.** Nobody has run DA from Gradle before. DE, BC, CCL and Cucumber have
   mixins and access transformers. FML should apply both at runtime in dev, but this is the first proof. If an AT is
   not applied, add those AT files to `neoForge.accessTransformers` for this project. Budget a whole run for this.
2. **Package-private access across the two folders** relies on MDG putting both into one mod. If FML splits them, the
   tests move to public test hooks instead (more main-code changes).
3. **Hopper and magnet timing** can be flaky. Use `succeedWhen` with generous max ticks, no fixed sleeps.
4. **Mock players** may miss bits real ones have (e.g. menu sync). The tests call server-side logic, not screens.
5. **The XP test uses reflection** on a private method; a rename breaks the test (it fails loudly, it doesn't pass by
   mistake).
6. **Two copies of the wiring** (one per branch) can drift. Rule in section 3.
7. **Eli's PC** needs the same jars in its `libs/` for "passes here" (the Done-means line).

**Total estimate: 3 build runs, plus 1 spare.**
- Run 1: wiring, air structures, jar check, one smoke test (place a vault/grinder, read it back) on both branches.
  This is where risk 1 shows up.
- Run 2: the 8 vault tests.
- Run 3: Chaos filter, XP clamp, ward and claim tests (with the `WardFtb` seam if approved).
- Spare: flaky timing fixes, or AT trouble from run 1.

## 7. "GameTests with the unit tests on every job", made concrete

Every job's final check (on any branch that has the wiring):

```bash
cd /work/Draconic-Ascension
bash ./gradlew build runGameTestServer --no-daemon
```

Counts for the report:
- **Unit tests:** `build/test-results/test/TEST-*.xml` (sum of `tests`, `failures`, `errors`, `skipped`).
- **GameTests:** `build/gametest/report.xml` (count of `<testcase>` and `<failure>`). The log also says
  `All N required tests passed :)` or `N required tests failed :(` with each failed test's id and message.

A small Gradle task `testCounts` (no new dependency, reads both XML files) prints one line for the report, e.g.
`Unit tests: 341 run, 0 failed. GameTests: 12 run, 0 failed.` The builder copies that line into its "BUILD
SUCCESSFUL / tests run / failed" report line. BUILDER.md's "Build" section gets the new command when the wiring lands.

On a branch without the wiring yet (older job branches), the builder runs `build` only and says "GameTests: not on
this branch".

## Questions for Eli

1. **Branches:** two test branches, one per base (recommended), or commit the tests straight onto the two feature
   branches, or one branch from a merge of both?
2. **Test seams in main code:** OK to add a tiny `WardFtb` claim override (null in play) to fake FTB claims? Or
   copy FTB Library (and whatever it needs) from your instance into Tower's `libs/` so real FTB Chunks claims can run?
3. **Grinder XP test:** reflection on the private handler (no main change, recommended), or a small package-private
   seam?
4. **`build` and GameTests:** keep `runGameTestServer` separate (recommended), or hook it into `check` once it has been
   green for a while?
5. **Commit lines:** the brief says "No Co-Authored-By lines in commits". Confirm that applies to Part C commits too.
