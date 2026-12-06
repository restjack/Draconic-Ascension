# Issue #5: Wiki: config paths, five features, new tablet screen

Branch `job/issue-5-wiki-fixes` off `main` 914901d. Docs only, plus one unit test.

## Goal

1. Every config path on the site is right for NeoForge 26.1.
2. Full pages for Compact Generator, Guardian respawn (Chaos Summoning Crystal), Celestial Manipulators, Mob Grinders
   and Drake gear.
3. The Vault page describes the Rift Tablet and Rift Terminal screens and clicks as they are on `main`.
4. The Install page says players need CodeChicken Lib `4.7.0+26.1.2-port.3`.

## Where the wiki lives, and how it is published

- The public site is the `gh-pages` branch (root = the site). There is no workflow and no build script in this repo.
  Comments in the pages name `build_site.py` / `build_public.py` (fills `INGAME_FILES`, sets `view: false`); those
  are the hub's, not in the repo. `gallery/build.py` is on gh-pages only.
- `site/` on `main` was last synced at feab797 and was far behind gh-pages (no `install.html`, `changelog.html`,
  `gallery.html`; older `index.html`, `block.html`, `screens.html`, `viewer.html`).
- This job first copied the seven HTML pages from `origin/gh-pages` into `site/` unchanged (own commit), then edited
  them. Images, `gallery/`, `export/` and `assets/` were not copied (about 24 MB, unchanged by this job, already on
  gh-pages).
- **To publish:** copy `site/index.html`, `site/block.html`, `site/install.html` (and the other four pages, which are
  unchanged copies) to the root of `gh-pages` and commit there. Nothing else on gh-pages changes. Only Eli or the hub
  pushes gh-pages.
- `index.html` and `block.html` are the same page (block mode reads `#slug`); they differ only in the nav highlight.
  The new `SiteLinksTest` checks that they stay identical.
- `docs/wiki/vault.md` is the Vault card's text source; it now matches the site.

## What changed

### 1. Config paths

Checked in code: NeoForge 26.1.2.126 (FML `ConfigTracker`, `ServerLifecycleHooks`) loads **every** config type from
the instance's `config/`. `<world>/serverconfig/` is only an override folder: a file there replaces the one in
`config/` for that world (NeoForge writes a readme there saying so). Job 23 found the same on the play instance.
The issue text says server configs live in `world/serverconfig/`; the code says otherwise, so the site now says
`config/` and explains the override folder.

DA's registrations (`ModConfig.Type`):

| File | Type |
|---|---|
| `-common`, `-rift`, `-gadgets`, `-solar`, `-pedestal`, `-chaoscrop`, `-sensor` | COMMON |
| `-rift-charging`, `-generator`, `-grinder`, `-celestial` (SERVER since job 23), `-guardian`, `-drake-gear`, `-scythe`, `-soulbound`, `-vault` | SERVER |
| `-pictures-client`, `-vault-client` | CLIENT |
| `-startup` | STARTUP |

- Home / block pages: every `world/serverconfig/...` and `serverconfig/...` now `config/...`; server-config tables
  say "(server config, sent to players)" (generator, grinder, celestial, guardian, drake gear, scythe, rift charging,
  four vault tables). The footer line points to the Install page.
- Install page: a new **Configs** section (`#configs`) with every file, its type and what is in it, and the override
  rule.
- Outside the site, the three stragglers job 23 left: `scythe.md`, `soulbound.md` guide pages and the README's rift
  charging line now say `config/`.

### 2. The five feature pages

gh-pages already had full cards for all five (what, use, tiers, recipe, tips, config table), written in the 1.8.2
catch-up. Every number was checked against `GeneratorLogic`, `GrinderLogic`, `CelestialLogic`, `DrakeConfig`,
`GuardianRespawn` and `RespawnLogic`: all match. Updated to job 23 (`docs/jobs/23-finish-five.md`):

- chips 80% to 90%;
- Mob Grinder: keeps its OP on chunk unload / restart (next release);
- Celestial: server config, players see the server's costs and rules;
- Chaos Guardian respawn: a crystal's chunk unloading stops the ritual ("broken") instead of loading the chunk;
- Compact Generator and Drake gear: players see the server's numbers;
- config paths as above.

Issue #4 only needs to check these cards.

### 3. Vault page: Rift Tablet and Rift Terminal

From `RiftTabletItem`, `RiftRemote`, `RiftTerminalTile`, `RiftRemoteClient` and `RiftListScreen` on `main`:

- Right-click a vault: opens it (the block's use runs first, tablet in hand or not).
- Sneak + right-click a vault with the tablet: pairs (free), action bar names the channel and counts, or says why not.
- Right-click the tablet in the air (sneaking or not) or Alt+V (hand or Curios charm slot): the list. Alt+V or Esc
  closes the list or the remote vault screen.
- The list: charge and pair count on top; up to 9 rows (scroll), star, colours, name, tier, fill bar, distance or
  dimension; favourites, then most recently opened, then pairing order; click opens, star toggles, hold 1 s unpairs;
  grey rows with a red reason; lost channels listed for emptying.
- Terminal: right-click (sneaking or not); power on top; Personal and Team channels, never Public; click opens; no
  pairs or stars; screen closes past 8 blocks or when the terminal breaks or runs dry.

**Needs an update once "design A" is merged:** the redesigned Rift Tablet list screen exists only on the hub's
unpushed `feat/rift-tablet` branch. The site and `docs/wiki/vault.md` describe the list on `main`. When design A lands,
rewrite the "The list" tips on the Rift Tablet card (and the Terminal's list line) in `site/index.html`,
`site/block.html` and `docs/wiki/vault.md`.

### 4. Install page

A bold note under the jar table: players need CodeChicken Lib `4.7.0+26.1.2-port.3` too; with `port.2` a player hears
no Draconic sounds, because Brandon's Core `port.6` sends its sound and entity packets in a form only `port.3` reads.

### Test

`SiteLinksTest` (unit test, runs in `gradlew build`): the seven pages exist; every `href="x.html"` between pages
resolves; `block.html#slug` links match a BLOCKPAGES slug; `install.html#id` / `changelog.html#id` anchors exist; no
page names a `serverconfig/draconicascension-*.toml` file; `index.html` and `block.html` match apart from the nav.

## Decided (Tower, 2026-12-05, needs Eli review)

- **Config path truth:** followed the NeoForge code (all configs in `config/`, `serverconfig/` only overrides), not the
  issue's note. The site says both, clearly.
- **site/ resync:** copied the seven HTML pages from gh-pages into `site/` so `main` holds the real source again. Did
  not copy images, `gallery/` (build.py, data, textures) or `export/` (big, unchanged). If Eli wants `site/` to be a
  full mirror, copy the rest of gh-pages in a later commit.
- **No new pictures** on the five pages: there are no in-game shots for Celestial, Guardian or Drake gear yet, and art
  is out of scope. Compact Generator and Mob Grinder pages already pull their in-game shots.
- **Release wording:** the job 23 fixes are written as "next release" (they are on `main`, after 1.8.2).
- **Celestial row** on the Install table says "server from the next release; common in 1.8.2".
- Fixed the three remaining `serverconfig/` mentions outside the site (two guide pages, README), since they were the
  same wrong path. The matching Patchouli pages name only the file, so they needed nothing.
