package dev.restjack.draconicascension;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * The feature switches (job 15): one key per feature, read by the recipe condition
 * {"type": "draconicascension:config", "key": "..."}. A switch that is off means that feature's recipes don't load.
 * Items, blocks and anything already placed keep working. Plain Java, so the table can be unit-tested.
 *
 * To switch a feature on for everyone: change its default here and its row in docs/FEATURES.md in the same commit.
 */
public final class Features {
    private Features() {}

    /** One switch: its config key, its default, and the items it gates (the toml comment). */
    public record Feature(String key, boolean defaultOn, String items) {}

    /** The existing ore-recipe switch. It stays at the top level of the toml, so old configs keep their value. */
    public static final String CRUSHER_ORE_RECIPES = "crusherOreRecipes";

    /** #669: the switch for blocks with a built-in crystal on the Weave. It gates no recipe, only the links ({@link #NO_RECIPE}). */
    public static final String WEAVE_BUILT_IN = "weaveBuiltIn";

    /** #670: the switch for the Weave logic cards: their recipe, and (off) placed cards give nothing. */
    public static final String WEAVE_LOGIC = "weaveLogic";

    /** Switches that gate behaviour, not recipes (the recipe checks leave them out). */
    public static final java.util.Set<String> NO_RECIPE = java.util.Set.of(WEAVE_BUILT_IN);

    /** Every switch, in toml order. Default on at 80% or more, or by the owner's decision (docs/FEATURES.md). */
    public static final List<Feature> ALL = List.of(
            new Feature("rift", true, "Rift Crystals (Drake to Chaotic), Dimensional Upgrade; Monitors can watch a channel."),
            new Feature("riftCharging", true, "Rift Chargers (Drake to Chaotic), Link Card."),
            new Feature("gadgets", true, "Compact Energy Cores and Rift Magnets (Drake to Chaotic)."),
            new Feature("fieldCrystal", true, "Field Crystals (Drake to Chaotic)."),
            new Feature("wardCrystal", true, "Ward Crystals (Drake to Chaotic). Only the recipes: the [wardCrystal] section holds its numbers."),
            new Feature("machines", true, "Crystal Network Monitor, Fusion Conductor, Monitor."),
            new Feature("solarCrystal", true, "Solar Crystals (Drake to Chaotic)."),
            new Feature(CRUSHER_ORE_RECIPES, true, "Draconium ore recipes for other mods' crushers."),
            new Feature("injectorKits", true, "Injector Upgrade Kits (Wyvern to Chaotic)."),
            new Feature("soulbound", true, "Wyvern Soulbound Module."),
            new Feature("looting", true, "Looting Modules (Drake to Chaotic). Also needs scythe."),
            new Feature("compactGenerator", true, "Compact Generators (Drake to Chaotic)."),
            new Feature("chaosCrop", true, "Chaos Seeds, Chaos Crux, Chaos Planter Feeder, chaos fragments from essence, the AgriTech planter recipe."),
            new Feature("guardianRespawn", true, "Chaos Summoning Crystal."),
            new Feature("celestial", true, "Celestial Manipulators (Wyvern to Chaotic)."),
            new Feature("mobGrinder", true, "Mob Grinders (Wyvern to Chaotic)."),
            new Feature("sensor", true, "Sensors (Drake to Chaotic)."),
            new Feature("pedestal", true, "Portal Pedestals (Drake to Chaotic)."),
            new Feature("tablet", true, "Portal Tablets (Drake to Chaotic)."),
            new Feature("drakeGear", true, "Drake bow, chestpiece, pickaxe and sword, and their upgrades to Wyvern."),
            new Feature("scythe", true, "Scythes (Drake to Chaotic)."),
            new Feature("riftVault", true, "Vaults (Drake to Chaotic), Vault Colour Keys, Vault Upgrade Kits, Upgrade Cards, Vault Tablets, Vault Terminal."),
            new Feature("decorative", true, "Decorative blocks (Drake to Chaotic): stone, bricks, tiles, stairs, slabs, walls, crystal walls, fences, gates, doors and trapdoors, rune stone, energy trim, crystal lights, Rift lamps, crystal lanterns, trophy pedestals, the Decorative Crystal."),
            new Feature("crystalWeave", true, "Weave Relays, Weave I/Os and Weave Taps (Drake to Chaotic), Weave Threads."),
            new Feature("riftTank", true, "Rift Tanks (Drake to Chaotic), Fluid Filter Card, Bucket Card."),
            new Feature("soulSpawner", true, "Soul Spawner Kits (Wyvern to Chaotic): Soul Spawners from Draconic Evolution's Stabilized Spawner."),
            new Feature("riftNexus", true, "Chaotic Rift Nexus: links its owner's Rift power, Vaults and Tanks across dimensions for an energy upkeep. Off also stops placed ones."),
            new Feature("launchPad", true, "Launch Pads (Drake to Chaotic): fling a player who steps on one, for a little energy."),
            new Feature("elevator", true, "Elevator Crystals (Drake to Chaotic): jump to go up to the next one, sneak to go down, for a little energy."),
            new Feature("chaosLance", true, "Chaos Lances (Drake to Chaotic): a hand-held beam weapon that runs on stored energy, refilled by Rift charging."),
            new Feature("laserDrill", true, "Crystal Laser Drills (Drake to Chaotic): a hand-held mining laser with a Draconic module grid, running on stored energy."),
            new Feature("enchanter", true, "Draconic Enchanters (Wyvern to Chaotic): pick an enchantment and its level past the vanilla max, merge books, for energy and XP."),
            new Feature("repairStation", true, "Repair Stations (Wyvern to Chaotic): repair an item's durability with energy, no XP, no materials."),
            new Feature("disenchanter", true, "Disenchanters (Wyvern to Chaotic): pull enchantments off an item onto books, one or all, for energy or XP."),
            new Feature("laserRestore", true, "Restore module (Wyvern drills and up): the drill fills holes back to the ground the world seed first made. Also needs laserDrill."),
            new Feature("shieldGauntlet", true, "Shield Gauntlets (Drake to Chaotic): an area shield worn in a Curios hands slot or the off hand; keeps hostile mobs out and stops projectiles, for energy."),
            new Feature("crystalQuarry", true, "Crystal Quarries (Drake to Chaotic, plus Creative): a 3x3 multiblock that mines a lane of chunks down to a chosen depth into storage next to it, for energy."),
            new Feature("chronoCrystal", true, "Chrono Crystals (Drake to Chaotic, plus Creative): speed up machines and growth in a cube around them, for energy. Off also stops placed ones."),
            new Feature("crystalCompanion", false, "Crystal Companion: a crystal creature that follows its owner like a tamed wolf. Only the recipe: placed companions stay."),
            new Feature(WEAVE_BUILT_IN, false, "Blocks with a built-in crystal (Ward Crystal, Crystal Quarry crystal, Solar Crystal, Field Crystal, Companion Charger) join the Crystal Weave over a Crystal Binder link to a Weave Relay, with no Weave I/O. No recipe: off stops the links (they stay saved) and the Binder refuses new ones."));
            new Feature(WEAVE_LOGIC, false, "Weave Logic Cards (AND, OR, XOR, NOT, Timer, Counter, Compare, Latch) in a Weave I/O, working on the Weave's redstone colours. Off also stops the cards already in an I/O (they stay in)."));


    private static final Map<String, Feature> BY_KEY = new LinkedHashMap<>();

    static {
        for (Feature f : ALL)
            if (BY_KEY.put(f.key(), f) != null) throw new IllegalStateException("Duplicate feature key " + f.key());
    }

    /** The switch with this key, or null. */
    public static Feature get(String key) {
        return BY_KEY.get(key);
    }

    public static boolean isKnown(String key) {
        return BY_KEY.containsKey(key);
    }
}
