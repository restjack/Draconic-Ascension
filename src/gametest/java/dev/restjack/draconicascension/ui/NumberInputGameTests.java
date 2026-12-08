package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.riftmagnet.MagnetTile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.Arrays;
import java.util.List;
import java.util.UUID;

/**
 * #88: the server still checks number settings. A big step or a typed value far out of range (Ctrl+Shift-click,
 * "1M") sent to a Rift Magnet's area keeps the box inside the tier's reach, the same as the screen's own clamp.
 */
public final class NumberInputGameTests {
    private NumberInputGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("number_input_server_clamps_area", DAGameTests.AIR_5x4x5, 20, NumberInputGameTests::magnetArea));
    }

    private static final BlockPos AT = new BlockPos(2, 1, 2);

    private static JsonObject msg(String a, int axis, int d) {
        JsonObject m = new JsonObject();
        m.addProperty("a", a);
        m.addProperty("i", axis);
        m.addProperty("d", d);
        return m;
    }

    static void magnetArea(GameTestHelper h) {
        h.setBlock(AT, Gadgets.MAGNETS.get(dev.restjack.draconicascension.riftmagnet.MagnetLogic.WYVERN).get());
        MagnetTile t = h.getBlockEntity(AT, MagnetTile.class);
        UUID id = UUID.randomUUID();
        FakePlayer p = new FakePlayer(h.getLevel(), new GameProfile(id, "da-test-" + id.toString().substring(0, 8)));
        int reach = MagnetTile.maxRange(t.tier());

        t.action(p, msg("rad", 0, 1_000_000));
        h.assertTrue(t.radius()[0] == reach, "radius after a huge step: " + Arrays.toString(t.radius()) + ", reach " + reach);
        t.action(p, msg("rad", 0, -1_000_000));
        h.assertTrue(t.radius()[0] == 0, "radius after a huge step down: " + Arrays.toString(t.radius()));
        t.action(p, msg("off", 1, -Integer.MAX_VALUE));
        h.assertTrue(t.offset()[1] == -(reach - t.radius()[1]), "offset after a huge step: " + Arrays.toString(t.offset()));
        // a typed value: the screen sends the difference; within reach it lands exactly
        int target = Math.min(reach, 3), before = t.radius()[2];
        t.action(p, msg("rad", 2, target - before));
        h.assertTrue(t.radius()[2] == target, "typed radius: " + Arrays.toString(t.radius()) + ", expected " + target);
        h.succeed();
    }
}
