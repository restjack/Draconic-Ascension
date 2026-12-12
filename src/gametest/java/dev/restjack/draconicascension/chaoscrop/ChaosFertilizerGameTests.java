package dev.restjack.draconicascension.chaoscrop;

import dev.restjack.draconicascension.DAGameTests;
import net.neoforged.fml.ModList;

import java.util.List;

/**
 * #385: an AgriTech planter growing Chaos Seeds refuses fertilizer (bodies in {@link ChaosFertilizerChecks}). This class
 * names no AgriTech type, so DA's GameTest registration also loads in dev runs without AgriTech (#388).
 */
public final class ChaosFertilizerGameTests {
    private ChaosFertilizerGameTests() {}

    public static List<DAGameTests.Test> tests() {
        if (!ModList.get().isLoaded(ChaosCrop.AGRITECH) || !ModList.get().isLoaded("mysticalagriculture")) return List.of();
        return List.of(
                new DAGameTests.Test("chaos_planter_refuses_fertilizer", DAGameTests.AIR_5x4x5, 400, h -> ChaosFertilizerChecks.run(h, false)),
                new DAGameTests.Test("chaos_advanced_planter_refuses_fertilizer", DAGameTests.AIR_5x4x5, 400, h -> ChaosFertilizerChecks.run(h, true)));
    }
}
