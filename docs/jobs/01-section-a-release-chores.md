# Job 01: Section A release chores (version 1.6.0)

**Size:** tiny. **Repo:** `/work/Draconic-Ascension`. **Branch:** work on `drake-rename-kit-soulbound` itself (no new branch).

## Why

Release **1.6.0** = Section A (Drake rename, Injector kits, Soulbound) + the quest line (`quests-ascension`) + the
Chaos Guardian respawn (`feat/guardian-respawn`, with the fork's `feat/guardian-shield-cap`). Eli merges them in that
order. `v1.5.0` is already tagged (Solar Crystal), so the branch must stop saying 1.5.0.

## Do

1. `gradle.properties`: `mod_version=1.5.0` → `mod_version=1.6.0`.
2. Main `README.md`, the "build it yourself" part (around "Core, CodeChicken Lib, Quack, JEI, Jade and CC: Tweaked jars
   in `libs/`"): the list is missing jars the build needs. Add **CC: Tweaked core-api and common-api, FTB Teams, FTB
   Chunks**. Use `docs/CLOUD-BUILD-TEST.md` on branch `cloud-build-test` (or what is really in `libs/` on Tower) as the
   source of truth; list every jar the build needs, nothing more. No jar versions that point at private paths.
3. Anywhere else the README or guide says the current version is 1.5.0 for these features, make it 1.6.0. Leave history
   lines (changelog entries for 1.5.0) alone.
4. If the README has a changelog / "What's new" section, add a 1.6.0 entry covering the three parts above, in plain short
   English (one line each). The Guardian respawn line should say it needs the matching Draconic Evolution fork build.

## Done means

- `bash ./gradlew build --no-daemon` passes; jar name says `1.6.0`.
- One commit, author `restjack <restjack@users.noreply.github.com>`, message like
  "Release prep: version 1.6.0, README libs list".
- **Push** `drake-rename-kit-soulbound` (this job may push that branch only).
- Report in the `docs/BUILDER.md` format. Nothing to test in game for this job.

## Don't

- No tag, no release, no merge. Don't touch `quests-ascension` or `feat/guardian-*` (Eli merges in order; they will pick
  this commit up then).
