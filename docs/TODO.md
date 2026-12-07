# What still needs doing

Written 2026-12-05. Order: bugs, then graphics, then features. Update this file when an item is done.

## 1. Testing (Eli)

- [x] Job 19 runs 2c-2g, job 21, job 20, job 18: tested in game on the combined build (2026-12-05).
- [ ] Job 21 leftovers if seen again: the tier ladder guide still says the quest chapter "follows".
- [ ] Job 23 (branch `feature-finish-five`): in-game list in `docs/jobs/23-finish-five.md` for Compact Generators, Chaos
      Summoning Crystal, Celestial Manipulators, Mob Grinders and Drake gear (DA Test jar `...-finish5-1104e0e.jar`),
      then once on the AMP server. Then those five go to 100% except art.
- [ ] Guides and README for the vault, scythe, soulbound and rift charging still say `<world>/serverconfig/`; NeoForge
      26.1 keeps server configs in `config/`.

## 2. Merges and release

- [x] DA 1.8.0 released 2026-12-05: `main` `adcb865`, tag `v1.8.0`, GitHub release (DA jar only). Jobs 18, 19 (runs
      2c-2g, Vault off by default: `riftVault`), 20 and 21 merged.
- [x] DE fork `release/1.8.0` (`bb229f99`): unofficial-1.43 + Brandon's Core port.6 in the tracked patch, so
      `build-port.py` gives the tested jars.
- [x] Nextcloud `jars/1.8.0/` and `release-1.8.0/player/` (ten jars, INSTALL.txt, zip); same zip on Eli's Desktop.
- [x] Local instances: `ftb evolution 2` and `da test` on DA 1.8.0, DE 1.43, BC port.6 (old jars in
      `draconicascension-old-jars-2026-12-05` / `old-jars-2026-12-05`).
- [ ] Our pack must ship `config/draconicascension-startup.toml` with `packInstaller = true`.
- [ ] MineColonies: `E:\Modding\MineColonies-26.1.2` has newer Structurize and Domum Ornamentum builds (2026-12-05,
      same file names) that are not in the player zip. Test, then ship in a later zip.

## 3. Server (AMP FTBEvolution201)

- [x] 1.8.0 jar set installed 2026-12-05 (pack 1.12.0, NeoForge 26.1.2.130), server left stopped. Sticky backup
      "Pre-Draconic rollout 2026-12-05 1746 (pack v1.12.0)"; old jars in AMP trash.
- [x] 1.8.0 boot-looped on the server ("Failed to load datapacks", StackOverflowError in the chaos recipe filter).
      Fixed in **1.8.1** (tag v1.8.1, release notes; 1.8.0's release marked "use 1.8.1"); server booted Ready
      2026-12-05 21:10 with MineColonies. Second sticky backup "Pre-Draconic rollout 2026-12-05 1804": prune one.
- [ ] Eli tests on the server, then sends players the 2026-12-05 zip (now with DA 1.8.1; Nextcloud
      `release-1.8.1/player/`, `release-1.8.0` renamed `-withdrawn`).

## 4. Features

- [x] Vault screen cleanups (branch `feat/rift-tablet`): Light theme switch removed, no gap on the Screen card, 6 px
      settings scrollbar.
- [ ] Bring `bc-pr` up to date with the port-work BC tree.
- [x] Job 19 part 2: Rift Tablet + Rift Terminal + Remote Range card (`feat/rift-tablet`).
- [x] Job 19 part 3: quests, guide pages, JEI pages, `docs/wiki/vault.md` (the gh-pages card is the wiki session's).
- [x] Rift Vault open points (Eli, 2026-12-05): colour key stays Draconium Ingot + dye; 20,000 OP an open (x4 another
      dimension); tablets 3 / 6 / 12 / 24 pairs.
- [x] Eli tested the `feat/rift-tablet` jar in `da test` (2026-12-05); `riftVault` is on by default (85%).
- [x] injectorKits, soulbound, looting, sensor: on by default since 1.9.1.
- [ ] Section D: Crystal Network Map and progression guide pages (no brief yet).

## 5. Test automation

- [ ] Job 22: test bot upgrades + Rift Vault bot script (session on this PC), GameTests (DA Builder,
  `test/gametests-audit`, not merged). Bot fixes pushed (devbridge `50c15ed` on the restjack fork, runner `1a61d7b`);
  1 clean 576/576 run, the 3-in-a-row check is still owed.
- [ ] Parked (2026-12-05): run the bot on the Unraid Win11 VM (10.0.0.63, `ssh testvm`, key login works). Needs
  8 vCPU / 16 GB, JDK 25, Python, Mesa (no GPU), console autologon, and a scheduled task in the user session (the
  GitHub runner there is DisplayForge's service; leave it alone).

## 6. Wiki

- [ ] Update for 1.7.4, the Rift Vault and 1.8.0.
