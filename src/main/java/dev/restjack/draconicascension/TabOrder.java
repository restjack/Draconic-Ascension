package dev.restjack.draconicascension;

import dev.restjack.draconicascension.compat.JeiInfo;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * The order of the DA creative tab (#137): grouped (power, machines, storage, travel, gear, decorative), each family in
 * tier order (Drake, Wyvern, Draconic, Chaotic, then Creative and Rainbow). Decorative blocks go tier by tier, so one
 * tier's whole building set sits together. JEI's list follows the creative tab order by default, so it gets the same
 * order. Plain Java (no Minecraft classes) so {@code TabOrderTest} can check that every item has a group.
 *
 * <p>#379: the items are split over three creative tabs ({@link Tab}): Blocks (machines and other working blocks), Deco
 * blocks (the decorative group) and Items (tools, gear, kits, cards, keys). Each family is listed in exactly one tab
 * ({@link #tabsOf}); {@code TabOrderTest} and {@code CreativeTabGameTests} fail on an item in no tab or in two. Inside a
 * tab the order above still holds.
 */
public final class TabOrder {
    private TabOrder() {}

    /** The groups, in tab order. */
    public enum Group { POWER, MACHINES, STORAGE, TRAVEL, GEAR, DECORATIVE }

    /** The three DA creative tabs (#379), in the order the creative menu shows them. */
    public enum Tab { BLOCKS, DECO, ITEMS }

    /** Tier prefixes in tab order; an item without one sorts before the tiered ones of its family. */
    private static final List<String> TIERS = List.of("drake", "wyvern", "draconic", "chaotic", "creative", "rainbow");

    /** Families (as {@link JeiInfo#family} names them) per group, in tab order. */
    private static final List<List<String>> FAMILIES = List.of(
            // power: wireless power, stores, makers, then the network tools and chargers
            List.of("rift_crystal", "rift_dimensional_upgrade", "rift_nexus", "compact_energy_core", "compact_generator",
                    "solar_crystal", "field_crystal", "crystal_catalyst", "core_monitor", "rift_charger", "rift_link_card"),
            // machines
            List.of("fusion_conductor", "injector_kit", "mob_grinder", "soul_spawner", "soul_spawner_kit",
                    "spawner_speed_card", "spawner_count_card", "spawner_range_card", "spawner_no_player_card", "spawner_light_card",
                    "celestial_manipulator", "sensor", "ward_crystal", "rift_magnet", "chaos_crux", "chaos_feeder", "chaos_summoning_crystal",
                    "enchanter", // #422
                    "weave_relay", "weave_io", "weave_tap", "weave_kit", "weave_design_card", "weave_logic_card", // #670
                    "weave_redstone_card", "weave_item_card", "weave_fluid_card", "repair_station",
                    "disenchanter", // #499
                    "quarry_controller", "quarry_casing", "quarry_crystal", "quarry_module", "quarry_remote", // #511
                    "chrono_crystal", // #512
                    "companion_charger"), // #613
            // storage: the Vault family
            List.of("rift_vault", "rift_vault_kit", "rift_colour_key", "stack_card", "void_card", "compacting_card",
                    "push_pull_card", "remote_range_card", "rift_tablet", "rift_terminal", "rift_tank", "fluid_filter_card", "bucket_card"),
            // travel
            List.of("dislocator_pedestal", "dislocator_tablet", "launch_pad", "elevator_crystal"),
            // gear
            List.of("drake_gear", "scythe", "chaos_lance", "laser_drill", "laser_range", "laser_efficiency", "laser_fortune", "laser_silk", "laser_magnet", "laser_smelt", "laser_xp", "laser_rift_link", "laser_light", "laser_freeze", "laser_fill", "laser_ping", "laser_tank_link", "laser_filter", "laser_shears", "laser_muffler", "laser_liquid_void", "laser_restore", "shield_gauntlet", "chrono_burst_module", "crystal_companion", "companion_core", "companion_seed", "companion_whistle", "looting", "soulbound"),
            // decorative
            List.of("deco_stone", "crystal_wall", "crystal_fence", "crystal_fence_gate", "crystal_door", "crystal_trapdoor", "crystal_glass", "clear_crystal_glass", "tinted_crystal_glass", "rift_rune_stone", "energy_trim", "decorative_pipe",
                    "crystal_light", "rift_lamp", "crystal_lantern", "trophy_pedestal", "dragon_bust", "dragon_head", "decorative_crystal"));

    /** Families per creative tab (#379). A new family goes in exactly one of these and in one group of {@link #FAMILIES}. */
    private static final Map<Tab, List<String>> TAB_FAMILIES = new EnumMap<>(Map.of(
            Tab.BLOCKS, List.of(
                    // power
                    "rift_crystal", "rift_nexus", "compact_energy_core", "compact_generator", "solar_crystal", "field_crystal",
                    "crystal_catalyst", "core_monitor", "rift_charger",
                    // machines
                    "fusion_conductor", "mob_grinder", "soul_spawner", "celestial_manipulator", "sensor", "ward_crystal", "rift_magnet",
                    "chaos_crux", "chaos_feeder", "chaos_summoning_crystal", "weave_relay", "weave_io", "weave_tap", "repair_station",
                    "enchanter", // #422
                    "disenchanter", // #499
                    "quarry_controller", "quarry_casing", "quarry_crystal", // #511
                    "chrono_crystal", // #512
                    "companion_charger", // #613
                    // storage
                    "rift_vault", "rift_terminal", "rift_tank",
                    // travel
                    "dislocator_pedestal", "launch_pad", "elevator_crystal"),
            Tab.DECO, List.of(
                    "deco_stone", "crystal_wall", "crystal_fence", "crystal_fence_gate", "crystal_door", "crystal_trapdoor", "crystal_glass",
                    "clear_crystal_glass", "tinted_crystal_glass", "rift_rune_stone", "energy_trim", "decorative_pipe", "crystal_light",
                    "rift_lamp", "crystal_lantern", "trophy_pedestal", "dragon_bust", "dragon_head", "decorative_crystal"),
            Tab.ITEMS, List.of(
                    // power
                    "rift_dimensional_upgrade", "rift_link_card",
                    // machines: kits and cards
                    "injector_kit", "soul_spawner_kit", "spawner_speed_card", "spawner_count_card", "spawner_range_card",
                    "spawner_no_player_card", "spawner_light_card", "weave_kit", "weave_design_card", "weave_logic_card", "weave_redstone_card",
                    "weave_item_card", "weave_fluid_card", "quarry_module", "quarry_remote", // #511
                    // storage: kits, keys, cards, tablets
                    "rift_vault_kit", "rift_colour_key", "stack_card", "void_card", "compacting_card", "push_pull_card",
                    "remote_range_card", "rift_tablet", "fluid_filter_card", "bucket_card",
                    // travel
                    "dislocator_tablet",
                    // gear
                    "drake_gear", "scythe", "chaos_lance", "laser_drill", "laser_range", "laser_efficiency", "laser_fortune", "laser_silk", "laser_magnet", "laser_smelt", "laser_xp", "laser_rift_link", "laser_light", "laser_freeze", "laser_fill", "laser_ping", "laser_tank_link", "laser_filter", "laser_shears", "laser_muffler", "laser_liquid_void", "laser_restore", "shield_gauntlet", "chrono_burst_module", "crystal_companion", "companion_core", "companion_seed", "companion_whistle", "looting", "soulbound")));

    /** Every tab that lists the family of item id path {@code path}: one for a good item, none or two is a bug. */
    public static List<Tab> tabsOf(String path) {
        String family = familyOf(path);
        if (family == null) return List.of();
        List<Tab> out = new ArrayList<>();
        for (Tab t : Tab.values()) if (TAB_FAMILIES.get(t).contains(family)) out.add(t);
        return out;
    }

    /** True when creative tab {@code tab} shows item id path {@code path}. Hidden old ids are the caller's to leave out. */
    public static boolean inTab(Tab tab, String path) {
        String family = familyOf(path);
        return family != null && TAB_FAMILIES.get(tab).contains(family);
    }

    /** The families creative tab {@code tab} lists, read-only (for tests). */
    public static List<String> tabFamilies(Tab tab) {
        return TAB_FAMILIES.get(tab);
    }

    /** The families group {@code group} lists, read-only (for tests). */
    public static List<String> groupFamilies(Group group) {
        return FAMILIES.get(group.ordinal());
    }

    private static String familyOf(String path) {
        return path.equals("fusion_conductor") ? path : JeiInfo.family(path);
    }

    /** The group of item id path {@code path}, or null for an item no group lists yet (it goes last; the test fails). */
    public static Group group(String path) {
        String family = familyOf(path);
        if (family == null) return null;
        for (int g = 0; g < FAMILIES.size(); g++) if (FAMILIES.get(g).contains(family)) return Group.values()[g];
        return null;
    }

    /** 0 Drake to 5 Rainbow as in {@link #TIERS}, -1 for an untiered item. */
    public static int tier(String path) {
        String p = path.startsWith("item_") ? path.substring(5) : path;
        if (p.startsWith("polished_") || p.startsWith("chiseled_")) p = p.substring(9);
        for (int t = 0; t < TIERS.size(); t++) if (p.startsWith(TIERS.get(t) + "_")) return t;
        return -1;
    }

    private static int familyIndex(String path) {
        Group g = group(path);
        return g == null ? Integer.MAX_VALUE : FAMILIES.get(g.ordinal()).indexOf(familyOf(path));
    }

    /** Sorts by group, then family and tier (decorative: tier, then family). Equal keys keep their given order. */
    public static final Comparator<String> ORDER = Comparator
            .comparingInt((String p) -> { Group g = group(p); return g == null ? Integer.MAX_VALUE : g.ordinal(); })
            .thenComparingInt(p -> group(p) == Group.DECORATIVE ? tier(p) : familyIndex(p))
            .thenComparingInt(p -> group(p) == Group.DECORATIVE ? familyIndex(p) : tier(p));

    /**
     * Item id paths in tab order. {@code paths} come in registration order; items with the same group, family and tier
     * (a building set's shapes, the Drake gear pieces) keep it. Hidden old ids are the caller's to leave out.
     */
    public static List<String> sort(List<String> paths) {
        List<String> out = new ArrayList<>(paths);
        out.sort(ORDER); // List.sort is stable
        return out;
    }
}
