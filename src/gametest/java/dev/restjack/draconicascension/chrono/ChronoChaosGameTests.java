package dev.restjack.draconicascension.chrono;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.chaoscrop.ChaosCrop;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static dev.restjack.draconicascension.chrono.ChronoGameTests.*;

/**
 * #566: a Chrono Crystal must not speed up the Chaos Crux, the Chaos Planter Feeder or AgriTech's planters: sped up,
 * a planter farm with Chaos Seeds would make Chaos Fragments many times faster, past the Chaos Guardian. A furnace in
 * the same cube is the check that the crystal does run. The planter part runs when AgriTech is on the test server.
 */
public final class ChronoChaosGameTests {
    private ChronoChaosGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("chrono_chaos_farm_blocked", DAGameTests.AIR_9x5x9, 200, ChronoChaosGameTests::chaosFarmBlocked));
    }

    static void chaosFarmBlocked(GameTestHelper h) {
        ChronoTile c = crystal(h, new BlockPos(4, 1, 4), 3, tuning());
        furnace(h, new BlockPos(5, 1, 4));
        List<String> placed = new ArrayList<>();
        h.setBlock(new BlockPos(3, 1, 4), ChaosCrop.CRUX.get());
        placed.add("chaos_crux");
        h.setBlock(new BlockPos(4, 1, 5), ChaosCrop.FEEDER.get());
        placed.add("chaos_feeder");
        Optional<Block> basic = BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("agritechevolved", "basic_planter"));
        Optional<Block> advanced = BuiltInRegistries.BLOCK.getOptional(Identifier.fromNamespaceAndPath("agritechevolved", "advanced_planter"));
        if (basic.isPresent()) {
            h.setBlock(new BlockPos(4, 1, 3), basic.get());
            placed.add("basic_planter");
        }
        if (advanced.isPresent()) {
            h.setBlock(new BlockPos(5, 1, 5), advanced.get());
            placed.add("advanced_planter");
        }
        h.startSequence().thenIdle(3).thenExecute(() -> {
            c.scanForTest();
            h.assertValueEqual(c.machinesForTest(), 1, "only the furnace is sped up, not " + placed);
            for (String id : placed) {
                Block b = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath(id.endsWith("planter") ? "agritechevolved" : "draconicascension", id));
                h.assertTrue(c.blocked(b.defaultBlockState()), id + " is on the never-sped-up list");
            }
        }).thenSucceed();
    }
}
