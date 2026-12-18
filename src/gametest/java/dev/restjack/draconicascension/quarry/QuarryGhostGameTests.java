package dev.restjack.draconicascension.quarry;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.List;

import static dev.restjack.draconicascension.quarry.QuarryGameTests.Site;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.floor;
import static dev.restjack.draconicascension.quarry.QuarryGameTests.site;

/** #578: the build helper's spots are the real multiblock: parts put on them (and only there) form the quarry. */
public final class QuarryGhostGameTests {
    private QuarryGhostGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("quarry_ghost_spots_form", DAGameTests.AIR_32x4x32, 60, QuarryGhostGameTests::spotsForm));
    }

    static void spotsForm(GameTestHelper h) {
        floor(h);
        Site s = site(h);
        BlockPos c = s.controller();
        h.setBlock(c, Quarries.CONTROLLERS.get(QuarryMath.DRAKE).get());
        QuarryTile t = h.getBlockEntity(c, QuarryTile.class);
        t.testFeature = true;
        List<QuarryGhostParts.Spot> spots = QuarryGhostParts.SPOTS;
        for (int i = 0; i < spots.size() - 1; i++) { // all but the last spot
            QuarryGhostParts.Spot p = spots.get(i);
            h.setBlock(c.offset(p.dx(), p.dy(), p.dz()), p.crystal() ? Quarries.CRYSTAL.get() : Quarries.CASING.get());
        }
        QuarryGhostParts.Spot last = spots.get(spots.size() - 1);
        h.startSequence()
                .thenIdle(3)
                .thenExecute(() -> h.assertFalse(t.isFormed(), "one part missing: not formed"))
                .thenExecute(() -> h.setBlock(c.offset(last.dx(), last.dy(), last.dz()), last.crystal() ? Quarries.CRYSTAL.get() : Quarries.CASING.get()))
                .thenWaitUntil(() -> h.assertTrue(t.isFormed(), "every spot filled: formed"))
                .thenSucceed();
    }
}
