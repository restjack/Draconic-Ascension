# Issue #17: guide pages "what Draconic Ascension adds and changes"

Slug `guide-what-da-adds`, branch `job/issue-17-guide-what-da-adds`, from `main` (2026-12-05).

## Goal

Draconic Evolution's guide has a "This Port" section. DA had no page that says, for each part of DE's guide, which DA
blocks and items extend it, what DA changes in DE's own behaviour, and which features are off by default.

## Scope

- One new guide section **Draconic Ascension**, in both formats:
  - GuideME: `guides/draconicevolution/guide/draconic_ascension/` (`index.md` + 6 pages).
  - Patchouli: category `draconic_ascension.json` + 7 entries (`overview` + 6) in `entries/draconic_ascension/`.
- One page per DE guide category, in DE's order: Fusion Crafting, Energy Core, Energy Transport (DE's name for the
  energy network section), Tools, Armour & Modules, Machines, Endgame. Each page has three parts: **Added** (a table:
  item, tiers, switch), **Changes to Draconic**, **Off by default**.
- The start page (`index.md` / the category's first entry) lists the features that are off by default and what DA does
  everywhere (retrogen, crusher recipes, wrench pick-up, quest chapters).
- Wiki source: `docs/wiki/what-da-adds.md`, linked from the wiki home (`site/index.html`, "More").
- Unit test `WhatDaAddsGuideTest`: both formats exist, every link points at a page that exists, and the "off by
  default" list on the start page matches `Features.java` (so the page can't go stale when a switch goes on).
- No new lang keys: DE's book has `"i18n": false`, so Patchouli text is literal like every other DA entry, and GuideME
  pages are Markdown.

## Plan

1. Inventory from `docs/FEATURES.md`, the README "What it adds" table and the existing DA guide pages.
2. Write the 7 GuideME pages and the category + 6 Patchouli entries.
3. Test, wiki source, wiki home link.
4. `build runGameTestServer`, `testCounts`, push the branch, update the issue.

## Decided (Tower, 2026-12-05, needs Eli review)

1. **One section, seven pages**, not one long overview page: the issue asks for one page per DE category, and a
   section of its own sits next to DE's "This Port" in the guide's navigation, the same way.
2. **DE's start page is not overridden.** The guide's start page (`index.md` in GuideME, the book's landing text in
   Patchouli) lives in the DE jar. Shipping a copy in DA would shadow every later DE edit to it. Instead:
   - Patchouli: the new category shows on the book's landing page with DE's categories (sortnum 8, after This Port).
   - GuideME: the new section is a top-level page (position 8), so it is listed in the navigation beside DE's
     sections on the start page.
   - Suggested for the DE fork later (not done here, not this job's repo): one line on DE's `index.md` and in
     `book.json`'s `landing_text` pointing at `draconic_ascension/index.md`.
3. **Page titles** are "<category>: what DA adds", so they don't read as a second copy of DE's sections in search.
   DE's "Energy Transport" name is used for the energy network page (file `energy_network.md`).
4. **Links only to DA pages.** DE pages are named, not linked, so the link test can check every link against DA's own
   files without the DE jar.
5. **"Changes to Draconic" lists only what is in the repo:** vanilla enchantment tags on DE tools, swords, staffs and
   chestpieces; Draconium retrogen; Chaos Guardian respawn (and the optional harder repeat fights, off); the pack
   installer's `chaosIslandSeparation` (off unless `packInstaller = true`); the Chaos Crop's removal of other mods'
   Chaos Seed / Chaos Essence recipes; DE's Mob Grinder and Celestial Manipulator being the first tier that fusion
   upgrades. Everything else says "none".
6. **Wiki:** the wiki home is `site/index.html`. A new card in its "More" list links to the text source
   `docs/wiki/what-da-adds.md` on GitHub (the same text-source pattern as `docs/wiki/vault.md`). The wiki session can
   turn it into a styled page later. Nothing pushed to `gh-pages`.
7. **Progression guide (#10):** it doesn't exist yet, so nothing links to it and nothing links from it. When #10 is
   written, it should link to `draconic_ascension/index.md` (GuideME) / `draconic_ascension/overview` (Patchouli),
   which ticks the last box of #17.

No balance numbers in this job.
