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

After a fork change: `cd /work/Draconic-Evolution && git pull && python3 gradle/build-port.py assemble`, then copy the
three jars (DE, Brandon's Core, CodeChicken Lib) into DA's `libs/` again. Paths are in the main `README.md`, "Getting
Draconic Evolution for 26.1.2".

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
- Match the house style: screens follow `docs/ui/STYLE-CHECK.md` + `docs/ui/SCREENS-CONTRACT.md` and use `ScreenKit` (320x240, a tooltip and a status line on every control),
  plain short English in lang files and guide pages, guide pages in both formats (GuideME `.md` + Patchouli `.json`).

## Report back (reply to the hub's message)

1. Branch and commit(s)
2. BUILD SUCCESSFUL / FAILED, tests run / failed
3. What changed, in a few lines
4. What Eli should test in game
5. Anything unsure or not done
