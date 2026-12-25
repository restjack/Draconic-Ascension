package dev.restjack.draconicascension.tank;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

import java.util.List;
import java.util.UUID;

/**
 * Rift Tank access: a tank keyed to one player's Personal channel and owned by another gives that owner no fluid
 * through the bucket slots or Cauldron mode, and its screen does not show the channel; placing a tank whose saved key
 * the placer may not use starts it unlinked on the placer's own key, while the key's owner keeps the link. Each player
 * with the screen open gets their own view: the channel's contents only for one who may use the channel.
 */
public final class TankAccessGameTests {
    private TankAccessGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("rift_tank_foreign_key_gives_nothing", DAGameTests.AIR_9x5x9, 200, TankAccessGameTests::foreignKey),
                new DAGameTests.Test("rift_tank_placed_by_other_unlinks", DAGameTests.AIR_9x5x9, 200, TankAccessGameTests::placedByOther),
                new DAGameTests.Test("rift_tank_screen_view_per_viewer", DAGameTests.AIR_9x5x9, 100, TankAccessGameTests::viewPerViewer));
    }

    static FakePlayer player(GameTestHelper h, String name) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, name + "-" + id.toString().substring(0, 6)));
    }

    /** Saved tank settings: a Personal key of {@code keyOwner} on the given colours. */
    static CompoundTag personalKey(UUID keyOwner, int c1, int c2, int c3) {
        CompoundTag t = new CompoundTag();
        t.putIntArray("c", new int[]{c1, c2, c3});
        t.putInt("scope", TankTile.PERSONAL);
        t.putString("key_owner", keyOwner.toString());
        return t;
    }

    /** A tank owned by {@code owner} with these saved settings, as a tank loaded from an older save would be. */
    static TankTile tank(GameTestHelper h, BlockPos at, FakePlayer owner, CompoundTag settings) {
        TankTile t = TankGameTests.place(h, 0, at);
        t.owner.placed(owner);
        t.readSettings(settings);
        return t;
    }

    /** Player B owns a tank on player A's Personal key: buckets, Cauldron mode and the screen give B nothing of A's. */
    static void foreignKey(GameTestHelper h) {
        FakePlayer a = player(h, "da-tank-a"), b = player(h, "da-tank-b");
        int c1 = DyeColor.ORANGE.getId(), c2 = DyeColor.PURPLE.getId(), c3 = DyeColor.BROWN.getId();
        BlockPos mine = new BlockPos(2, 2, 4), theirs = new BlockPos(6, 2, 4), cauldron = new BlockPos(6, 1, 4);
        TankTile ta = tank(h, mine, a, personalKey(a.getUUID(), c1, c2, c3));
        h.setBlock(cauldron, Blocks.CAULDRON);
        TankTile tb = tank(h, theirs, b, personalKey(a.getUUID(), c1, c2, c3));
        FluidResource water = FluidResource.of(Fluids.WATER);
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    var ch = ta.channel();
                    h.assertTrue(ch != null && ch == tb.channel(), "both tanks are on A's channel");
                    ch.store.fill(water, 8000, false);
                    ch.store.fill(FluidResource.of(Fluids.LAVA), 4000, false);
                    tb.items.setStackInSlot(TankTile.SLOT_IN, new ItemStack(Items.BUCKET, 4));
                    tb.modeForTest(TankLogic.CAULDRON);
                    tb.opened(b);
                    JsonObject v = JsonParser.parseString(tb.viewFor(b)).getAsJsonObject();
                    h.assertFalse(v.has("slots"), "B's screen shows A's fluids");
                    h.assertTrue(v.has("na"), "B's screen does not say the channel is not open to them");
                    tb.closed(b);
                    ta.opened(a);
                    h.assertTrue(JsonParser.parseString(ta.viewFor(a)).getAsJsonObject().has("slots"), "A's own screen lost the fluids");
                    ta.closed(a);
                })
                .thenIdle(45)
                .thenExecute(() -> {
                    h.assertTrue(tb.items.getStackInSlot(TankTile.SLOT_OUT).isEmpty(), "B got a filled bucket: " + tb.items.getStackInSlot(TankTile.SLOT_OUT));
                    h.assertTrue(tb.items.getStackInSlot(TankTile.SLOT_IN).getCount() == 4, "B's empty buckets were used");
                    h.assertTrue(h.getBlockState(cauldron).is(Blocks.CAULDRON), "Cauldron mode filled B's cauldron: " + h.getBlockState(cauldron));
                    h.assertTrue(ta.channel().store.drain(water, Long.MAX_VALUE, true) == 8000, "A's water went down");
                })
                .thenSucceed();
    }

    /**
     * A tank item saved on A's Personal key: placed by B it starts unlinked on B's key and fills no bucket; placed by A
     * it keeps the link.
     */
    static void placedByOther(GameTestHelper h) {
        FakePlayer a = player(h, "da-tank-a"), b = player(h, "da-tank-b");
        int c1 = DyeColor.PINK.getId(), c2 = DyeColor.GRAY.getId(), c3 = DyeColor.LIGHT_BLUE.getId();
        BlockPos ref = new BlockPos(1, 2, 4), byB = new BlockPos(4, 2, 4), byA = new BlockPos(7, 2, 4);
        TankTile home = tank(h, ref, a, personalKey(a.getUUID(), c1, c2, c3));
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    home.channel().store.fill(FluidResource.of(Fluids.WATER), 8000, false);
                    ItemStack item = new ItemStack(Tanks.ITEM_LIST.get(0).get());
                    item.set(Tanks.TANK_DATA.get(), CustomData.of(personalKey(a.getUUID(), c1, c2, c3)));
                    ItemStack forA = item.copy();
                    b.setItemInHand(InteractionHand.MAIN_HAND, item);
                    h.placeAt(b, item, byB.below(), Direction.UP);
                    a.setItemInHand(InteractionHand.MAIN_HAND, forA);
                    h.placeAt(a, forA, byA.below(), Direction.UP);
                    TankTile tb = h.getBlockEntity(byB, TankTile.class), ta = h.getBlockEntity(byA, TankTile.class);
                    h.assertTrue(tb.channelKey() == null, "B's tank kept A's key: " + tb.channelKey());
                    h.assertTrue(b.getUUID().toString().equals(tb.settings().getStringOr("key_owner", "")), "B's tank is not on B's own key");
                    h.assertTrue(ta.channel() != null && ta.channel() == home.channel(), "A's own tank lost its link");
                    tb.items.setStackInSlot(TankTile.SLOT_IN, new ItemStack(Items.BUCKET));
                })
                .thenIdle(25)
                .thenExecute(() -> {
                    TankTile tb = h.getBlockEntity(byB, TankTile.class);
                    h.assertTrue(tb.items.getStackInSlot(TankTile.SLOT_OUT).isEmpty(), "B's tank filled a bucket");
                    h.assertTrue(home.channel().store.drain(FluidResource.of(Fluids.WATER), Long.MAX_VALUE, true) == 8000, "A's water went down");
                })
                .thenSucceed();
    }

    /** A's tank on A's Personal key, screen open for A and B at once: A's view keeps the fluids, B's has none. */
    static void viewPerViewer(GameTestHelper h) {
        FakePlayer a = player(h, "da-tank-a"), b = player(h, "da-tank-b");
        BlockPos at = new BlockPos(4, 2, 4);
        TankTile t = tank(h, at, a, personalKey(a.getUUID(), DyeColor.RED.getId(), DyeColor.LIME.getId(), DyeColor.GRAY.getId()));
        Runnable check = () -> {
            JsonObject va = JsonParser.parseString(t.viewFor(a)).getAsJsonObject(), vb = JsonParser.parseString(t.viewFor(b)).getAsJsonObject();
            h.assertTrue(va.has("slots") && !va.has("na"), "A's view lost the fluids while B has the screen open");
            h.assertFalse(vb.has("slots"), "B's view shows A's fluids");
            h.assertTrue(vb.has("na"), "B's view does not say the channel is not open to them");
        };
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    t.channel().store.fill(FluidResource.of(Fluids.WATER), 5000, false);
                    t.opened(a);
                    t.opened(b);
                    check.run();
                })
                .thenIdle(10) // the views sent again on the tick
                .thenExecute(() -> {
                    check.run();
                    t.closed(b);
                    t.closed(a);
                    h.assertValueEqual(t.viewFor(a), "{}", "a closed screen's view");
                })
                .thenSucceed();
    }
}
