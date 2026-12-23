package dev.restjack.draconicascension.ui;

import java.util.Collection;
import java.util.Map;

/**
 * The guide page each Info window's Guide button opens (#256) (STYLE-GUIDE "Side buttons": Info holds what the block
 * does, its numbers and the Guide button). Pages are in Draconic's GuideME guide ({@code draconicevolution:guide}),
 * paths under {@code assets/draconicevolution/guides/draconicevolution/guide/}. The server opens only a page listed
 * here. Plain Java; {@code GuidePagesTest} checks every page exists.
 */
public final class GuidePages {
    private GuidePages() {}

    /** Screen name (the Info window's owner, as the screen export names it) to guide page. */
    private static final Map<String, String> PAGES = Map.ofEntries(
            Map.entry("celestial_manipulator", "machines/celestial_tiers.md"),
            Map.entry("compact_generator", "energy_network/compact_generator.md"),
            Map.entry("fusion_conductor", "fusion_crafting/conductor.md"),
            Map.entry("compact_core", "energy_core/compact_energy_core.md"),
            Map.entry("core_monitor", "energy_core/core_monitor.md"),
            Map.entry("rift_tank", "machines/rift_tank.md"),
            Map.entry("mob_grinder", "machines/mob_grinder_tiers.md"),
            Map.entry("soul_spawner", "machines/soul_spawner_tiers.md"), // #227
            Map.entry("enchanter", "machines/draconic_enchanter.md"), // #422
            Map.entry("solar_crystal", "energy_network/solar_crystal.md"),
            Map.entry("rift_nexus", "endgame/rift_nexus.md"),
            Map.entry("rift_crystal", "energy_network/rift_crystal.md"), // #272: the Rift screens' Guide button (all kinds)
            Map.entry("field_crystal", "energy_network/field_crystal.md"),
            Map.entry("ward_crystal", "energy_network/ward_crystal.md"),
            Map.entry("rift_charger", "energy_network/rift_charger.md"),
            Map.entry("rift_page", "energy_network/rift_charger.md"),
            Map.entry("network_map", "energy_network/crystal_catalyst.md"),
            Map.entry("crystal_catalyst", "energy_network/crystal_catalyst.md"),
            Map.entry("dislocator_pedestal", "equipment/dislocator_pedestal.md"),
            Map.entry("dislocator_tablet", "equipment/dislocator_tablet.md"),
            Map.entry("crystal_companion", "equipment/crystal_companion.md"), // #671: the companion's own screen
            Map.entry("sensor", "machines/draconic_sensor.md"),
            Map.entry("rift_magnet", "energy_network/rift_magnet.md"),
            Map.entry("weave", "machines/crystal_weave.md"),
            Map.entry("laser_filter", "equipment/laser_drill.md"), // #375 part 4: the Laser Drill's filter screen
            Map.entry("repair_station", "machines/repair_station.md"), // #421
            Map.entry("disenchanter", "machines/disenchanter.md"), // #499
            Map.entry("crystal_quarry", "machines/crystal_quarry.md"), // #511
            Map.entry("chrono_crystal", "machines/chrono_crystal.md")); // #512

    /** The guide page for a screen's Info window, or null when it has none. */
    public static String page(String screen) {
        return PAGES.get(screen);
    }

    /** May the server open this page (one of the listed ones)? */
    public static boolean known(String page) {
        return page != null && PAGES.containsValue(page);
    }

    /** Every screen name with a page. */
    public static Collection<String> screens() {
        return PAGES.keySet();
    }
}
