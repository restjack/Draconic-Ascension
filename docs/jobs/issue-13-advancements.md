# Issue #13: advancements for the main milestones

## Goal

FTB Quests users get the progression from the quest chapters. Players without FTB Quests get no milestones. This job
adds a Draconic Ascension advancement tab, so they can see progress too.

## Scope

- An advancement tree for: the four tier cores (Drake, Wyvern, Draconic, Chaotic), first Rift Crystal, first Vault,
  first tablet (Draconic Tablet or Rift Tablet), Guardian respawned, and Chaos crop harvested.
- Titles and descriptions in `en_us.json`, in plain short English.
- A milestone whose feature switch is off doesn't load, in the same way as that feature's recipes.
- Not in scope: the capstone milestone. Issue #12 hasn't built it yet, so it's skipped here (no placeholder). Add
  it to this tree when #12 lands. Its parent should be `tier_chaotic`.

## The tree

| Id | Parent | Frame | Earned by | Needs |
|---|---|---|---|---|
| `root` | none | task | Draconium Dust or Ingot in the inventory | DE loaded |
| `tier_drake` | root | goal | Draconium Core | DE loaded |
| `tier_wyvern` | tier_drake | goal | Wyvern Core | DE loaded |
| `tier_draconic` | tier_wyvern | goal | Draconic (awakened) Core | DE loaded |
| `tier_chaotic` | tier_draconic | challenge | Chaotic Core | DE loaded |
| `rift_crystal` | tier_drake | task | any Rift Crystal, Drake to Chaotic (`inventory_changed`) | `rift` |
| `rift_vault` | tier_drake | task | placing any Vault, Drake to Chaotic (`placed_block`) | `riftVault` |
| `tablet` | tier_drake | task | any Draconic Tablet or Rift Tablet (`inventory_changed`) | `tablet` OR `riftVault` |
| `guardian_respawned` | tier_draconic | goal | `draconicascension:guardian_respawned` | `guardianRespawn` |
| `chaos_crop_harvested` | tier_draconic | goal | `draconicascension:chaos_crop_harvested`, or Chaos Essence in the inventory | `chaosCrop`, Mystical Agriculture loaded |

Files: `src/main/resources/data/draconicascension/advancement/*.json`, written by hand like the other data files. DA
has no datagen. The root's background is DA's own `block/rift_terminal_side` texture, so no new art was needed.

## How it works

- **Triggers.** Vanilla `inventory_changed` and `placed_block` are used wherever they fit. There are two custom
  triggers in `advancement/DATriggers.java`. Each is registered on `Registries.TRIGGER_TYPE` through a
  `DeferredRegister`, which is the 26.1 NeoForge way. Each is vanilla's `PlayerTrigger` under our id, because
  neither trigger needs options of its own.
  - `guardian_respawned` fires when the ritual finishes (`GuardianRespawn.finish`). Every player within 128 blocks of
    the island centre gets it, the same players who get the "done" chat line.
  - `chaos_crop_harvested` fires when a player breaks a fully grown Chaos crop (`ChaosCrop.onBreak`, a
    `BreakBlockEvent` listener at the lowest priority that skips cancelled events). The listener is only registered
    when Mystical Agriculture is loaded.
- **Switches.** Each advancement has a `neoforge:conditions` list. It uses DA's existing recipe condition
  `{"type": "draconicascension:config", "key": ...}` and a `neoforge:mod_loaded` check, like the recipes do. A
  switched-off milestone doesn't load at all, so it doesn't show up in the tab. NeoForge evaluates these conditions
  for advancements, because `ServerAdvancementManager` is a `SimpleJsonResourceReloadListener`.

## Tests

- `AdvancementFilesTest` (unit) checks these things:
  - the tree matches the table above;
  - every parent exists, and every advancement leads back to the one root;
  - a parent never has a switch or mod check that its child lacks;
  - every switch is a real `Features` key, including keys inside `neoforge:or`;
  - every title and description key is in `en_us.json`;
  - every custom trigger is registered;
  - every DA item has a name in the lang file;
  - every other mod's item has a `mod_loaded` check.
- `AdvancementGameTests` (GameTest) checks these things:
  - all 10 advancements load;
  - each custom trigger completes its advancement;
  - Chaos Essence completes `chaos_crop_harvested`;
  - only a grown Chaos crop counts as ripe;
  - an ingot, a core, a Rift Crystal and a Rift Tablet complete their advancements, and so does placing a Vault.

## Decided (Tower, 2026-12-05, needs Eli review)

1. **Tier reached = holding that tier's DE core.** The cores are Draconium, Wyvern, Draconic (awakened) and Chaotic.
   This matches the quest chapters, where each tier's column opens with its core quest. DE has no advancements of its
   own, so these don't clash with anything.
2. **Root:** earned by having Draconium Dust or an Ingot. It shows no toast and makes no chat line, like vanilla's
   tab roots. Its icon is the Drake Rift Crystal and its background is DA's `rift_terminal_side` block texture.
3. **Layout:** the three "firsts" (Rift Crystal, Vault, tablet) hang off `tier_drake`, since all three have a Drake
   tier. Guardian respawned and Chaos crop hang off `tier_draconic`, because both come after the first Guardian
   fight and need no Chaotic Core. The Chaotic tier uses the `challenge` frame and the other tiers use `goal`.
4. **Every parent is either ungated or shares its child's switches.** If a gated advancement had a gated parent,
   switching the parent's feature off would make Minecraft drop the child with an error. The unit test enforces this.
5. **First tablet:** either kind counts. It loads when `tablet` or `riftVault` is on (`neoforge:or`).
6. **First Rift Crystal is earned on getting one, but first Vault is earned on placing one.** A Vault only does
   something once it's placed. The tier cores and tablets are earned on getting the item.
7. **Chaos crop harvested** has two ways to earn it. One is the custom trigger, for breaking a grown crop by hand.
   The other is getting Chaos Essence, for AgriTech planter users and right-click-harvest mods, which don't break the
   block. DA already removes every other recipe that makes Chaos Essence, so essence means the crop was harvested.
   This advancement also needs Mystical Agriculture to be loaded. It doesn't add MA's own `crop_enabled` condition.
8. **Guardian respawned** goes to every player within 128 blocks, not only the one who started the ritual. The
   ritual doesn't record who started it.
9. **Fake players never earn milestones.** `DATriggers.fire` skips them, and NeoForge's `PlayerAdvancements.award`
   refuses them anyway.
10. **No rewards** (XP or items) on any advancement, so the advancements don't change balance. There are no new
    balance numbers, so this job has no config table.
11. **No new art and no guide page.** The issue's "icons and text in the guide's language" is covered by item icons
    and plain lang text. A guide page for the tab can be added later if wanted.
12. **The capstone (#12) is skipped**, as asked. There is no placeholder file.
