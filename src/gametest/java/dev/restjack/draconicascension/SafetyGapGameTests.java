package dev.restjack.draconicascension;

import codechicken.lib.data.MCDataByteBuf;
import codechicken.lib.inventory.container.modular.ModularSlot;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.deco.CrystalLightBlock;
import dev.restjack.draconicascension.deco.Deco;
import dev.restjack.draconicascension.deco.DecoCrystal;
import dev.restjack.draconicascension.deco.DecoCrystalBlock;
import dev.restjack.draconicascension.deco.DecoCrystalNet;
import dev.restjack.draconicascension.deco.LightMode;
import dev.restjack.draconicascension.deco.LightShapeNet;
import dev.restjack.draconicascension.deco.LightShapes;
import dev.restjack.draconicascension.disenchanter.DisenchantLogic;
import dev.restjack.draconicascension.disenchanter.DisenchanterMenu;
import dev.restjack.draconicascension.disenchanter.DisenchanterTile;
import dev.restjack.draconicascension.disenchanter.Disenchanters;
import dev.restjack.draconicascension.monitor.DeReactorSource;
import dev.restjack.draconicascension.monitor.ReactorSource;
import dev.restjack.draconicascension.monitor.TileCoreMonitor;
import dev.restjack.draconicascension.quarry.QuarryNet;
import dev.restjack.draconicascension.ui.Alerts;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * #541: small server-safety gaps. A player who may not build can't restyle a placed Decorative Crystal; a stranger can't
 * take or put items in a Disenchanter's slots; the Disenchanter's target is capped; a stranger's Core Monitor test alert
 * (and pylon locate) is refused like any other setting; the quarry info ask is answered at most once every few ticks.
 */
public final class SafetyGapGameTests {
    private SafetyGapGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("safety_deco_restyle_needs_build", DAGameTests.AIR_5x4x5, 20, SafetyGapGameTests::decoRestyle),
                new DAGameTests.Test("safety_light_shape_mode_needs_build", DAGameTests.AIR_5x4x5, 20, SafetyGapGameTests::lightNeedsBuild),
                new DAGameTests.Test("safety_disenchanter_slots_locked", DAGameTests.AIR_5x4x5, 20, SafetyGapGameTests::disenchanterSlots),
                new DAGameTests.Test("safety_disenchanter_target_cap", DAGameTests.AIR_5x4x5, 20, SafetyGapGameTests::disenchanterTarget),
                new DAGameTests.Test("safety_monitor_test_alert_owner_only", DAGameTests.AIR_5x4x5, 20, SafetyGapGameTests::monitorTestAlert),
                new DAGameTests.Test("safety_quarry_ask_rate", DAGameTests.AIR_5x4x5, 40, SafetyGapGameTests::quarryAskRate));
    }

    /** A FakePlayer that keeps the chat and action bar lines it is sent. */
    static final class Listener extends FakePlayer {
        final List<Component> lines = new ArrayList<>();

        Listener(GameTestHelper h, String role) {
            this(h, UUID.randomUUID(), role);
        }

        private Listener(GameTestHelper h, UUID id, String role) {
            super(h.getLevel(), new GameProfile(id, "da-" + role + "-" + id.toString().substring(0, 6)));
        }

        @Override public void sendSystemMessage(Component m) { lines.add(m); }
        @Override public void sendOverlayMessage(Component m) { lines.add(m); }

        boolean heard(String key) {
            List<String> keys = new ArrayList<>();
            for (Component c : lines) keys(c, keys);
            return keys.contains(key);
        }

        private static void keys(Component c, List<String> out) {
            if (c.getContents() instanceof TranslatableContents t) out.add(t.getKey());
            for (Component s : c.getSiblings()) keys(s, out);
        }
    }

    static FakePlayer fake(GameTestHelper h, String role) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, "da-" + role + "-" + id.toString().substring(0, 6)));
    }

    /** A player in adventure mode (not allowed to build) can't restyle a placed crystal; a survival player can. */
    static void decoRestyle(GameTestHelper h) {
        BlockPos floor = new BlockPos(2, 1, 2), pos = floor.above();
        h.setBlock(floor, Blocks.STONE);
        h.setBlock(pos, Deco.CRYSTAL.get().defaultBlockState());
        BlockPos abs = h.absolutePos(pos);
        Vec3 near = Vec3.atCenterOf(h.absolutePos(pos.east()));
        FakePlayer visitor = fake(h, "visitor");
        visitor.setPos(near.x, near.y, near.z);
        visitor.setGameMode(GameType.ADVENTURE);
        DecoCrystal.Style before = h.getBlockState(pos).getValue(DecoCrystalBlock.STYLE);
        DecoCrystal.Style other = before == DecoCrystal.Style.WEAVE ? DecoCrystal.Style.SOLAR : DecoCrystal.Style.WEAVE;
        h.assertTrue(!DecoCrystalNet.apply(visitor, new DecoCrystalNet.Set(DecoCrystalNet.STYLE, other.ordinal(), -1, abs)),
                "a player who may not build is refused");
        h.assertTrue(h.getBlockState(pos).getValue(DecoCrystalBlock.STYLE) == before, "the refused pick changed nothing");
        FakePlayer builder = fake(h, "builder");
        builder.setPos(near.x, near.y, near.z);
        builder.setGameMode(GameType.SURVIVAL);
        h.assertTrue(DecoCrystalNet.apply(builder, new DecoCrystalNet.Set(DecoCrystalNet.STYLE, other.ordinal(), -1, abs)),
                "a player who may build restyles it");
        h.assertTrue(h.getBlockState(pos).getValue(DecoCrystalBlock.STYLE) == other, "the style shows");
        h.succeed();
    }

    /** A player in adventure mode can't change a placed Crystal Light's shape or redstone mode; a survival player can. */
    static void lightNeedsBuild(GameTestHelper h) {
        BlockPos floor = new BlockPos(2, 1, 2), pos = floor.above();
        h.setBlock(floor, Blocks.STONE);
        h.setBlock(pos, Deco.LIGHTS.get(0).get().defaultBlockState().setValue(CrystalLightBlock.FACING, net.minecraft.core.Direction.UP));
        BlockPos abs = h.absolutePos(pos);
        Vec3 near = Vec3.atCenterOf(h.absolutePos(pos.east()));
        int shape = h.getBlockState(pos).getValue(CrystalLightBlock.SHAPE), other = (shape + 1) % LightShapes.COUNT;
        LightMode mode = h.getBlockState(pos).getValue(LightMode.MODE), otherMode = mode.step(1);

        FakePlayer visitor = fake(h, "visitor");
        visitor.setPos(near.x, near.y, near.z);
        visitor.setGameMode(GameType.ADVENTURE);
        h.assertTrue(!LightShapeNet.apply(visitor, new LightShapeNet.Pick(other, -1, abs)), "shape: a player who may not build is refused");
        h.assertTrue(!LightShapeNet.apply(visitor, new LightShapeNet.SetMode(otherMode.ordinal(), -1, abs)), "mode: a player who may not build is refused");
        h.assertTrue(h.getBlockState(pos).getValue(CrystalLightBlock.SHAPE) == shape, "the refused shape changed nothing");
        h.assertTrue(h.getBlockState(pos).getValue(LightMode.MODE) == mode, "the refused mode changed nothing");

        FakePlayer builder = fake(h, "builder");
        builder.setPos(near.x, near.y, near.z);
        builder.setGameMode(GameType.SURVIVAL);
        h.assertTrue(LightShapeNet.apply(builder, new LightShapeNet.Pick(other, -1, abs)), "shape: a player who may build reshapes it");
        h.assertTrue(LightShapeNet.apply(builder, new LightShapeNet.SetMode(otherMode.ordinal(), -1, abs)), "mode: a player who may build sets it");
        h.assertTrue(h.getBlockState(pos).getValue(CrystalLightBlock.SHAPE) == other, "the shape shows");
        h.assertTrue(h.getBlockState(pos).getValue(LightMode.MODE) == otherMode, "the mode shows");
        h.succeed();
    }

    static DisenchanterTile disenchanter(GameTestHelper h, FakePlayer owner) {
        BlockPos at = new BlockPos(2, 1, 2);
        h.setBlock(at, Disenchanters.BLOCK_LIST.get(DisenchantLogic.DRACONIC).get().defaultBlockState());
        DisenchanterTile t = h.getBlockEntity(at, DisenchanterTile.class);
        t.owner.placed(owner);
        return t;
    }

    /** The block slot of the menu that shows {@code index} of the tile's items. */
    static Slot slot(DisenchanterMenu m, DisenchanterTile t, int index) {
        for (Slot s : m.slots)
            if (s instanceof ModularSlot ms && ms.getItemHandler() == t.items && ms.getContainerSlot() == index) return s;
        throw new IllegalStateException("no slot " + index);
    }

    /** A stranger can't take the output books or swap the input; the owner can. */
    static void disenchanterSlots(GameTestHelper h) {
        FakePlayer owner = fake(h, "owner"), stranger = fake(h, "stranger");
        DisenchanterTile t = disenchanter(h, owner);
        t.items.setStackInSlot(DisenchanterTile.SLOT_IN, new ItemStack(Items.DIAMOND_SWORD));
        t.items.setStackInSlot(DisenchanterTile.SLOT_BOOKS, new ItemStack(Items.BOOK, 4));
        t.items.setStackInSlot(DisenchanterTile.SLOT_BOOK_OUT, new ItemStack(Items.ENCHANTED_BOOK));
        t.items.setStackInSlot(DisenchanterTile.SLOT_OUT, new ItemStack(Items.IRON_SWORD));

        DisenchanterMenu theirs = new DisenchanterMenu(1, stranger.getInventory(), t);
        h.assertTrue(!slot(theirs, t, DisenchanterTile.SLOT_BOOK_OUT).mayPickup(stranger), "a stranger can't take an output book");
        h.assertTrue(!slot(theirs, t, DisenchanterTile.SLOT_OUT).mayPickup(stranger), "a stranger can't take the output item");
        h.assertTrue(!slot(theirs, t, DisenchanterTile.SLOT_IN).mayPickup(stranger), "a stranger can't take the input");
        h.assertTrue(!slot(theirs, t, DisenchanterTile.SLOT_BOOKS).mayPickup(stranger), "a stranger can't take the books");
        h.assertTrue(!slot(theirs, t, DisenchanterTile.SLOT_IN).mayPlace(new ItemStack(Items.GOLDEN_SWORD)), "a stranger can't put in an item");
        h.assertTrue(!slot(theirs, t, DisenchanterTile.SLOT_BOOKS).mayPlace(new ItemStack(Items.BOOK)), "a stranger can't put in books");

        DisenchanterMenu mine = new DisenchanterMenu(2, owner.getInventory(), t);
        h.assertTrue(slot(mine, t, DisenchanterTile.SLOT_BOOK_OUT).mayPickup(owner), "the owner takes an output book");
        h.assertTrue(slot(mine, t, DisenchanterTile.SLOT_IN).mayPickup(owner), "the owner takes the input");
        h.assertTrue(slot(mine, t, DisenchanterTile.SLOT_BOOKS).mayPlace(new ItemStack(Items.BOOK)), "the owner puts in books");
        h.assertTrue(!slot(mine, t, DisenchanterTile.SLOT_BOOK_OUT).mayPlace(new ItemStack(Items.ENCHANTED_BOOK)), "nobody puts into an output");
        h.succeed();
    }

    /** A too-long or malformed target is refused and changes nothing, from a player and from a computer. */
    static void disenchanterTarget(GameTestHelper h) {
        FakePlayer owner = fake(h, "owner");
        DisenchanterTile t = disenchanter(h, owner);
        h.assertTrue(t.setTarget(owner, " Minecraft:Sharpness ") == null, "a good id is set");
        h.assertValueEqual(t.target.get(), "minecraft:sharpness", "cleaned target");
        h.assertValueEqual(t.setTarget(owner, "a:" + "b".repeat(32_000)), "bad_target", "a 32k target is refused");
        h.assertValueEqual(t.setTarget(owner, "not an id"), "bad_target", "a malformed target is refused");
        h.assertValueEqual(t.target.get(), "minecraft:sharpness", "a refused target changes nothing");
        h.assertTrue(t.computerTarget("a:" + "b".repeat(200)) != null, "a computer's long target is refused");
        h.assertValueEqual(t.target.get(), "minecraft:sharpness", "still unchanged");
        h.assertTrue(t.setTarget(owner, DisenchantLogic.ALL) == null, "All is set");
        h.assertValueEqual(t.target.get(), DisenchantLogic.ALL, "All");
        h.succeed();
    }

    /** A mock reactor the Monitor can link to (its numbers don't matter here). */
    static final class Quiet implements ReactorSource {
        @Override public String state() { return "COLD"; }
        @Override public double temperature() { return 20; }
        @Override public double field() { return 0; }
        @Override public double maxField() { return 100; }
        @Override public long saturation() { return 0; }
        @Override public long maxSaturation() { return 100; }
        @Override public double fuelLeft() { return 0; }
        @Override public double fuelConverted() { return 0; }
        @Override public double generation() { return 0; }
        @Override public double fieldInput() { return 0; }
        @Override public boolean canStop() { return false; }
        @Override public void shutDown() {}
    }

    static void send(TileCoreMonitor mon, FakePlayer p, int channel) {
        MCDataByteBuf data = new MCDataByteBuf(Unpooled.buffer());
        data.writeByte(channel);
        mon.receivePacketFromClient(data, p, TileCoreMonitor.MSG_ALERT_TEST);
    }

    /** A stranger's test alert is refused with the usual line and tells them nothing; the owner's runs. */
    static void monitorTestAlert(GameTestHelper h) {
        BlockPos at = new BlockPos(2, 1, 2), rx = new BlockPos(2, 1, 4);
        Listener owner = new Listener(h, "owner"), stranger = new Listener(h, "stranger");
        h.setBlock(at, DAContent.CORE_MONITOR.get());
        GlobalPos gp = GlobalPos.of(h.getLevel().dimension(), h.absolutePos(rx));
        DeReactorSource.mock(gp, new Quiet());
        TileCoreMonitor mon = h.getBlockEntity(at, TileCoreMonitor.class);
        mon.linkScreen(gp, owner);
        h.assertTrue(mon.isLinked(), "linked");
        h.assertValueEqual(mon.owner.get(), owner.getUUID(), "the linker owns it");

        send(mon, stranger, Alerts.Channel.CHAT.bit);
        h.assertTrue(!stranger.heard(Alerts.TEST_LINE), "a stranger gets no test alert");
        h.assertTrue(stranger.heard("msg.draconicascension.access.team"), "a stranger is told it is not theirs: " + stranger.lines);
        send(mon, stranger, Alerts.Channel.TEAM.bit);
        h.assertTrue(!stranger.heard(Alerts.TEST_TEAM) && !stranger.heard(Alerts.TEST_TEAM_NONE), "a stranger isn't told the team's recipients");

        send(mon, owner, Alerts.Channel.CHAT.bit);
        h.assertTrue(owner.heard(Alerts.TEST_LINE), "the owner gets the test alert: " + owner.lines);
        h.succeed();
    }

    /** One ask per kind every few ticks per player; a second player is not held back by the first. */
    static void quarryAskRate(GameTestHelper h) {
        FakePlayer a = fake(h, "asker"), b = fake(h, "other");
        h.assertTrue(QuarryNet.mayAsk(a, false), "the first overlay ask");
        h.assertTrue(!QuarryNet.mayAsk(a, false), "a second one on the same tick is dropped");
        h.assertTrue(QuarryNet.mayAsk(a, true), "a remote ask counts on its own");
        h.assertTrue(QuarryNet.mayAsk(b, false), "another player asks freely");
        h.runAfterDelay(QuarryNet.ASK_MIN_TICKS, () -> {
            h.assertTrue(QuarryNet.mayAsk(a, false), "asked again after " + QuarryNet.ASK_MIN_TICKS + " ticks");
            h.succeed();
        });
    }
}
