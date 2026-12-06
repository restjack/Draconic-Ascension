# What still needs doing

Written 2026-12-05. Order: bugs, then graphics, then features. Update this file when an item is done.

## 1. Testing (Eli)

- [ ] **Job 19, Rift Vault runs 2c + 2d** (`feat/rift-vault` `82b6f0d`). Delete the old
      `serverconfig/draconicascension-vault.toml` first (NeoForge keeps the old x1/x2/x4/x8).
- [ ] **Job 21, DA 1.8.0 audit fixes** (`fix/da-audit-2026-12-04` `81d99d4`). Loose ends:
  - [ ] the tier ladder guide still says the quest chapter "follows";
  - [ ] the Celestial cooldown numbers in Patchouli come from code defaults: check them;
  - [ ] FTB allies are read by reflection: check in game;
  - [ ] Mystical Automation Farmer: no recipe but ours makes Chaos Essence (JEI + "removed" log lines);
  - [ ] the pack must ship `config/draconicascension-startup.toml` with `packInstaller = true` (installer is opt-in now).
- [ ] **Job 20, DE unofficial-1.43** (Draconic-Evolution `fix/audit-2026-12-04` `d812eba`). Network version "2":
      clients and server must update together.
- [ ] Test lists: the builder offered `docs/jobs/19-test-list.md` and `docs/jobs/21-test-list.md`; not asked yet.

## 2. Merges and release (after testing)

- [ ] Merge job 21 into `main` (DA 1.8.0).
- [ ] Merge DE `fix/audit-2026-12-04`, release DE 1.43.
- [ ] Rift Vault: wait for parts 2-3, or merge into 1.8.x behind its switch (off)? Eli to decide.
- [ ] Job 18 (`fix/export-failures` `dd68588`): merge, then re-run the export (Eli's side).
- [ ] Release steps: GitHub release (DA jar only), Nextcloud `jars/<ver>/`, player zip, AMP server, local instances.
- [ ] Ship Brandon's Core **port.6** (not port.5) in the player zip, server and instances: it fixes the empty JEI item
      list beside every BC screen. Built from DE's port-work tree (`Draconic-Evolution/.gradle/port-work/sources/
      BrandonsCore`, uncommitted edits there); never build BC from `bc-pr` (older, crashes DE 1.43).

## 3. Server (AMP FTBEvolution201)

- [ ] Updated to pack 1.12.0 + DA 1.7.4 on 2026-12-03 but never started. First start: watch the log, MineColonies
      has never booted there.
- [ ] Later: DA 1.8.0 + DE 1.43, with a new player zip (everyone updates together).

## 4. Features

- [ ] Job 19 runs 2f + 2g (`docs/jobs/19-run-2f-2g.md`, mockup `docs/mockups/rift-vault-2g.html`): screen redesign,
      per-tier channels, double vaults, upgrade cards. Sent to the builder 2026-12-05 (plan step first).
      Vault screen restyle done here and tested in game (`fix/vault-forged-look` `ba6b755`): vanilla look, Sophisticated
      Storage style side tab, settings page, palette colours with one Apply, JEI list + drag. Builder merges it for 2g.
- [ ] Vault screen cleanups: the "Light theme" switch does nothing now; the gap left by the viewers switch; the thick
      settings scrollbar; bring `bc-pr` up to date with the port-work BC tree.
- [ ] Job 19 part 2: Rift Tablet + Rift Terminal (plan step first).
- [ ] Job 19 part 3: upgrades (stack, filter, void, compacting), quests, wiki card.
- [ ] Rift Vault open points: colour key material (placeholder Draconium Ingot + dye), remote-open energy cost,
      Rift Tablet tiers and pair limits.
- [ ] Low priority, still off: injectorKits, soulbound, looting, sensor.
- [ ] Section D: Crystal Network Map and progression guide pages (no brief yet).

## 5. Test automation

- [ ] Job 22: test bot upgrades + Rift Vault bot script (session on this PC), GameTests (DA Builder).
  Bot fixes pushed (devbridge `50c15ed` on the restjack fork, runner `1a61d7b`); 1 clean 576/576 run, the 3-in-a-row
  check is still owed.
- [ ] Parked (2026-12-05): run the bot on the Unraid Win11 VM (10.0.0.63, `ssh testvm`, key login works). Needs
  8 vCPU / 16 GB, JDK 25, Python, Mesa (no GPU), console autologon, and a scheduled task in the user session (the
  GitHub runner there is DisplayForge's service; leave it alone).

## 6. Wiki

- [ ] Update for 1.7.4, the Rift Vault and 1.8.0.
