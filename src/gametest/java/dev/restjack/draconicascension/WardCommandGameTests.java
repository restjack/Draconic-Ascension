package dev.restjack.draconicascension;

import dev.restjack.draconicascension.ward.WardCrystalTile;
import dev.restjack.draconicascension.ward.WardCrystals;
import dev.restjack.draconicascension.ward.WardIndex;
import dev.restjack.draconicascension.ward.WardLogic;
import dev.restjack.draconicascension.ward.WardRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.UUID;

import static dev.restjack.draconicascension.CommandGameTests.run;

/**
 * #547: {@code /da ward list} finds a placed Ward Crystal (and a saved-only entry), {@code show} shows it, {@code off}
 * and {@code on} switch it and say so, and a place with no crystal is a red line that drops the stale entry.
 */
public final class WardCommandGameTests {
    private WardCommandGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("ward_command_list_show_off_on", DAGameTests.AIR_32x4x32, 100, WardCommandGameTests::listShowOffOn));
    }

    private static final String OWNER = "ward_owner_547";

    static void listShowOffOn(GameTestHelper h) {
        BlockPos zero = h.absolutePos(BlockPos.ZERO);
        // a spot inside the one whole chunk the 32 x 32 box holds, so the ward's own chunk is this test's
        int fx = (((zero.getX() + 15) >> 4) << 4) - zero.getX() + 8, fz = (((zero.getZ() + 15) >> 4) << 4) - zero.getZ() + 8;
        BlockPos rel = new BlockPos(fx, 1, fz);
        BlockPos abs = h.absolutePos(rel);
        h.setBlock(rel, WardCrystals.CREATIVE.get());
        WardCrystalTile t = h.getBlockEntity(rel, WardCrystalTile.class);
        CompoundTag owner = new CompoundTag();
        owner.putString("wc_owner", UUID.randomUUID().toString());
        owner.putString("wc_owner_name", OWNER);
        t.readExtraNBT(owner);
        String dim = h.getLevel().dimension().identifier().toString();
        String at = " " + dim + " " + abs.getX() + " " + abs.getY() + " " + abs.getZ();
        var server = h.getLevel().getServer();
        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(WardIndex.all(h.getLevel()).contains(t), "the crystal joined the index"))
                .thenExecute(() -> {
                    CommandGameTests.Recorder list = run(h, true, "da ward list " + OWNER);
                    h.assertValueEqual(list.keys(), List.of("command.draconicascension.ward.list", "command.draconicascension.ward.row"), "list: title and one row");
                    h.assertTrue(list.lines.get(1).getString().contains(abs.toShortString()) && list.lines.get(1).getString().contains(OWNER),
                            "the row names the owner and the place: " + list.lines.get(1).getString());
                    h.assertTrue(WardRegistry.get(server).all().stream().anyMatch(k -> k.pos().equals(abs) && k.owner().equals(OWNER)), "saved in the list");

                    CommandGameTests.Recorder show = run(h, true, "da ward show" + at);
                    h.assertValueEqual(show.keys(), List.of("command.draconicascension.ward.show.title", "command.draconicascension.ward.show.owner",
                            "command.draconicascension.ward.show.area", "command.draconicascension.ward.show.state", "command.draconicascension.ward.show.access",
                            "command.draconicascension.ward.show.options", "command.draconicascension.ward.show.mobs"), "show: every line");

                    CommandGameTests.Recorder off = run(h, true, "da ward off" + at);
                    h.assertValueEqual(off.keys(), List.of("command.draconicascension.ward.off"), "off: done");
                    h.assertTrue(t.redstoneMode() == WardLogic.RS_ALWAYS_OFF && !t.active() && t.state() == WardLogic.OFF, "switched off at once");
                    h.assertTrue(!t.isRemoved() && h.getBlockEntity(rel, WardCrystalTile.class) == t, "it stays placed");
                    h.assertValueEqual(run(h, true, "da ward off" + at).keys(), List.of("command.draconicascension.ward.already_off"), "off twice: nothing changed");
                    CommandGameTests.Recorder on = run(h, true, "da ward on" + at);
                    h.assertValueEqual(on.keys(), List.of("command.draconicascension.ward.on"), "on: done");
                    h.assertTrue(t.redstoneMode() == WardLogic.RS_IGNORE, "redstone Always on again");

                    // an entry whose chunk is not loaded shows as such; at a place with no crystal show is red and drops it
                    BlockPos gone = abs.above(2);
                    WardRegistry.get(server).put(dim, gone, OWNER + "_b", 1);
                    CommandGameTests.Recorder saved = run(h, true, "da ward list " + OWNER + "_b");
                    h.assertValueEqual(saved.keys(), List.of("command.draconicascension.ward.list", "command.draconicascension.ward.row_unloaded"), "saved-only row");
                    CommandGameTests.Recorder none = run(h, true, "da ward show " + dim + " " + gone.getX() + " " + gone.getY() + " " + gone.getZ());
                    h.assertValueEqual(none.keys(), List.of("command.draconicascension.ward.unknown"), "no crystal there");
                    h.assertTrue(WardRegistry.get(server).all().stream().noneMatch(k -> k.pos().equals(gone)), "the stale entry is dropped");

                    CommandGameTests.Recorder player = run(h, false, "da ward list");
                    h.assertTrue(player.lines.stream().map(Component::getString).noneMatch(l -> l.contains(OWNER)), "a non-op gets no list");
                    WardRegistry.get(server).remove(dim, abs); // leaves the shared saved list as it was
                })
                .thenSucceed();
    }
}
