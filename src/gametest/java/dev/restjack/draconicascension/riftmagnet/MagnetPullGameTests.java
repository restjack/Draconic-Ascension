package dev.restjack.draconicascension.riftmagnet;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.companion.CompanionRules;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.rift.RiftData;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * What a Rift Magnet leaves on the ground: an item whose pickup delay runs (also a display item that never expires and
 * never ages), an item flagged {@code PreventRemoteMovement}, and an item another player dropped (when they died or
 * threw it) unless that player is the owner or on the owner's team. Plain drops and the team's are pulled.
 */
public final class MagnetPullGameTests {
    private MagnetPullGameTests() {}

    private static final BlockPos AT = new BlockPos(4, 1, 4);

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("magnet_leaves_protected_items", DAGameTests.AIR_9x5x9, 40, MagnetPullGameTests::rules),
                new DAGameTests.Test("magnet_pull_leaves_protected_items", DAGameTests.AIR_9x5x9, 100, MagnetPullGameTests::pull),
                new DAGameTests.Test("magnet_ward_later", DAGameTests.AIR_32x4x32, 200, MagnetPullGameTests::wardLater));
    }

    static FakePlayer player(GameTestHelper h, String name) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, name + "-" + id.toString().substring(0, 6)));
    }

    static ItemEntity drop(GameTestHelper h, Item item, int n, double x, double z) {
        Vec3 at = Vec3.atLowerCornerOf(h.absolutePos(BlockPos.ZERO)).add(x, 1.05, z);
        ItemEntity e = new ItemEntity(h.getLevel(), at.x, at.y, at.z, new ItemStack(item, n), 0, 0, 0);
        e.setPickUpDelay(0);
        h.getLevel().addFreshEntity(e);
        return e;
    }

    /** The mark a player's toss or death drop gets (fake players are never marked by the events, so set it here). */
    static ItemEntity droppedBy(ItemEntity e, FakePlayer p) {
        e.getPersistentData().putString(CompanionRules.DROPPED_BY, p.getUUID().toString());
        return e;
    }

    static void party(GameTestHelper h, FakePlayer owner, FakePlayer mate) {
        RiftData d = RiftData.get(h.getLevel().getServer());
        d.parties.put(owner.getUUID(), new HashSet<>(Set.of(owner.getUUID(), mate.getUUID())));
        d.partyNames.put(owner.getUUID(), "test party");
    }

    static void disband(GameTestHelper h, FakePlayer owner) {
        RiftData d = RiftData.get(h.getLevel().getServer());
        d.parties.remove(owner.getUUID());
        d.partyNames.remove(owner.getUUID());
    }

    static MagnetTile magnet(GameTestHelper h, FakePlayer owner) {
        for (int x = 0; x < 9; x++) for (int z = 0; z < 9; z++) h.setBlock(new BlockPos(x, 0, z), Blocks.STONE);
        h.setBlock(AT, Gadgets.MAGNETS.get(MagnetLogic.DRAKE).get());
        MagnetTile t = h.getBlockEntity(AT, MagnetTile.class);
        t.ownerForTest(owner.getUUID());
        return t;
    }

    /** Each rule on its own. */
    static void rules(GameTestHelper h) {
        FakePlayer owner = player(h, "da-magnet"), mate = player(h, "da-mate"), stranger = player(h, "da-stranger");
        MagnetTile t = magnet(h, owner);
        party(h, owner, mate);
        try {
            var sl = h.getLevel();
            ItemEntity plain = drop(h, Items.COBBLESTONE, 1, 1.5, 1.5);
            h.assertFalse(t.leaves(sl, plain), "a plain drop is left");
            ItemEntity young = drop(h, Items.COBBLESTONE, 1, 1.5, 2.5);
            young.setPickUpDelay(40);
            h.assertTrue(t.leaves(sl, young), "an item whose pickup delay runs is pulled");
            ItemEntity display = drop(h, Items.DIAMOND, 1, 1.5, 3.5);
            display.setNeverPickUp();
            display.setUnlimitedLifetime();
            h.assertTrue(display.getAge() < 0, "a lasting display item has a negative age");
            h.assertTrue(t.leaves(sl, display), "a lasting display item is pulled");
            ItemEntity flagged = drop(h, Items.IRON_INGOT, 1, 1.5, 4.5);
            flagged.getPersistentData().putBoolean(CompanionRules.PREVENT_REMOTE_MOVEMENT, true);
            h.assertTrue(t.leaves(sl, flagged), "a PreventRemoteMovement item is pulled");
            h.assertTrue(t.leaves(sl, droppedBy(drop(h, Items.GOLD_INGOT, 1, 1.5, 5.5), stranger)), "a stranger's death drop is pulled");
            h.assertFalse(t.leaves(sl, droppedBy(drop(h, Items.GOLD_INGOT, 1, 1.5, 6.5), mate)), "the team's drop is left");
            h.assertFalse(t.leaves(sl, droppedBy(drop(h, Items.GOLD_INGOT, 1, 1.5, 7.5), owner)), "the owner's own drop is left");
        } finally {
            disband(h, owner);
        }
        h.succeed();
    }

    /** A running magnet pulls the plain and the team's drops and leaves the rest where they are. */
    static void pull(GameTestHelper h) {
        FakePlayer owner = player(h, "da-magnet"), mate = player(h, "da-mate"), stranger = player(h, "da-stranger");
        MagnetTile t = magnet(h, owner);
        party(h, owner, mate);
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored());
        drop(h, Items.COBBLESTONE, 2, 2.5, 2.5);
        droppedBy(drop(h, Items.GOLD_INGOT, 3, 6.5, 2.5), mate);
        ItemEntity theirs = droppedBy(drop(h, Items.DIAMOND, 4, 2.5, 6.5), stranger);
        ItemEntity flagged = drop(h, Items.IRON_INGOT, 5, 6.5, 6.5);
        flagged.getPersistentData().putBoolean(CompanionRules.PREVENT_REMOTE_MOVEMENT, true);
        ItemEntity display = drop(h, Items.EMERALD, 6, 4.5, 6.5);
        display.setNeverPickUp();
        display.setUnlimitedLifetime();
        h.onEachTick(() -> {
            h.assertTrue(theirs.isAlive() && theirs.getItem().getCount() == 4, "a stranger's death drop was pulled");
            h.assertTrue(flagged.isAlive() && flagged.getItem().getCount() == 5, "a PreventRemoteMovement item was pulled");
            h.assertTrue(display.isAlive() && display.getItem().getCount() == 6, "a lasting display item was pulled");
        });
        h.succeedWhen(() -> {
            h.assertTrue(count(t, Items.COBBLESTONE) == 2, "the plain drop is not in the buffer (" + t.state() + ")");
            h.assertTrue(count(t, Items.GOLD_INGOT) == 3, "the team's drop is not in the buffer");
            h.assertTrue(count(t, Items.DIAMOND) + count(t, Items.IRON_INGOT) + count(t, Items.EMERALD) == 0, "a left item is in the buffer");
            disband(h, owner);
            theirs.discard();
            flagged.discard();
            display.discard();
        });
    }

    /**
     * A magnet that was there first keeps pulling in its chunk after a stranger's ward is painted over it; the same
     * magnet counted as placed after the ward is stopped there.
     */
    static void wardLater(GameTestHelper h) {
        FakePlayer owner = player(h, "da-magnet");
        BlockPos o = h.absolutePos(BlockPos.ZERO);
        int fx = ((o.getX() + 15) >> 4 << 4) - o.getX(), fz = ((o.getZ() + 15) >> 4 << 4) - o.getZ();
        for (int x = 0; x < 16; x++) for (int z = 0; z < 16; z++) h.setBlock(new BlockPos(fx + x, 0, fz + z), Blocks.STONE);
        BlockPos at = new BlockPos(fx + 8, 1, fz + 8), wardAt = new BlockPos(fx + 8, 1, fz + 12);
        h.setBlock(at, Gadgets.MAGNETS.get(MagnetLogic.DRAKE).get());
        MagnetTile t = h.getBlockEntity(at, MagnetTile.class);
        t.ownerForTest(owner.getUUID());
        t.energy.modifyEnergyStored(t.energy.getMaxOPStored());
        BlockPos item = h.absolutePos(new BlockPos(fx + 10, 1, fz + 8));
        h.startSequence()
                .thenIdle(2)
                .thenExecute(() -> {
                    h.assertFalse(t.forbiddenForTest(item), "no ward yet: the magnet pulls here");
                    t.placedSinceForTest(h.getLevel().getGameTime() - 1); // placed a tick before the ward (a tie goes to the ward)
                    h.setBlock(wardAt, dev.restjack.draconicascension.ward.WardCrystals.CREATIVE.get());
                    CompoundTag wt = new CompoundTag();
                    wt.putString("wc_owner", UUID.randomUUID().toString());
                    h.getBlockEntity(wardAt, dev.restjack.draconicascension.ward.WardCrystalTile.class).readExtraNBT(wt);
                })
                .thenWaitUntil(() -> h.assertTrue(h.getBlockEntity(wardAt, dev.restjack.draconicascension.ward.WardCrystalTile.class).active(), "the ward is on"))
                .thenIdle(3)
                .thenExecute(() -> {
                    h.assertTrue(h.getBlockEntity(wardAt, dev.restjack.draconicascension.ward.WardCrystalTile.class).wards(item), "the ward covers the magnet's chunk");
                    h.assertFalse(t.forbiddenForTest(item), "placed before the ward: a stranger's ward painted later does not stop it");
                    drop(h, Items.COBBLESTONE, 2, fx + 10.5, fz + 8.5);
                })
                .thenWaitUntil(() -> h.assertTrue(count(t, Items.COBBLESTONE) == 2, "the magnet placed first pulls under the later ward (" + t.state() + ")"))
                .thenExecute(() -> {
                    t.placedSinceForTest(h.getLevel().getGameTime());
                    h.assertTrue(t.forbiddenForTest(item), "placed after the ward: the ward stops it");
                })
                .thenSucceed();
    }

    static int count(MagnetTile t, Item item) {
        int n = 0;
        for (int i = 0; i < t.buffer.getSlots(); i++) if (t.buffer.getStackInSlot(i).is(item)) n += t.buffer.getStackInSlot(i).getCount();
        return n;
    }
}
