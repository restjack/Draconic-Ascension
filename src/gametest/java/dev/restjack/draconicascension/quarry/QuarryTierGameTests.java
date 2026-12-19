package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.build;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/**
 * #603: every part of a formed Crystal Quarry (the eight casings and the Quarry Crystal) finds its controller and so
 * its tier, which the Jade line names ("Part of a Draconic Crystal Quarry"). Jade is not loaded on the GameTest server,
 * so this checks what the Jade part line reads: {@link Quarries#controllerNear} and {@link QuarryTierText}.
 */
public final class QuarryTierGameTests {
    private QuarryTierGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String box = DAGameTests.AIR_32x4x32;
        return List.of(
                new DAGameTests.Test("quarry_parts_know_tier_draconic", box, 60, h -> partsKnowTier(h, QuarryMath.DRACONIC, "draconic")),
                new DAGameTests.Test("quarry_parts_know_tier_creative", box, 60, h -> partsKnowTier(h, QuarryMath.CREATIVE, "creative")));
    }

    static void partsKnowTier(GameTestHelper h, int tier, String name) {
        Site s = site(h);
        QuarryTile t = build(h, s, tier, true);
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(t.isFormed(), "formed"))
                .thenExecute(() -> {
                    BlockPos c = h.absolutePos(s.controller());
                    h.assertTrue(t.tier() == tier, "controller tier " + t.tier());
                    for (int dx = -1; dx <= 1; dx++)
                        for (int dz = -1; dz <= 1; dz++) {
                            if (dx == 0 && dz == 0) continue;
                            check(h, t, c.offset(dx, 0, dz), name, "casing " + dx + "," + dz);
                        }
                    check(h, t, c.above(), name, "crystal");
                })
                .thenSucceed();
    }

    private static void check(GameTestHelper h, QuarryTile t, BlockPos part, String name, String what) {
        QuarryTile near = Quarries.controllerNear(h.getLevel(), part);
        h.assertTrue(near == t, what + ": finds the controller");
        h.assertTrue(near.isFormed(), what + ": formed");
        h.assertTrue(QuarryTierText.name(near.tier()).equals(name), what + ": tier word " + QuarryTierText.name(near.tier()));
    }
}
