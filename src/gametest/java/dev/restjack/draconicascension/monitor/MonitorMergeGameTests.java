package dev.restjack.draconicascension.monitor;

import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAContent;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.LoadMigrations;
import dev.restjack.draconicascension.rift.RiftChannel;
import dev.restjack.draconicascension.rift.RiftContent;
import dev.restjack.draconicascension.rift.RiftDeviceTile;
import dev.restjack.draconicascension.rift.RiftEngine;
import dev.restjack.draconicascension.rift.RiftUi;
import dev.restjack.draconicascension.ui.RedstoneOutput;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;
import java.util.UUID;

/**
 * #107: the Rift Meter merged into the Monitor. A placed old Meter becomes a Monitor set to its channel, with its alarms,
 * redstone and owner, and leaves the channel's member list; an old Meter item (in a chest or hand) loads as a Monitor
 * item and, with saved settings, places a Monitor on that channel.
 */
public final class MonitorMergeGameTests {
    private MonitorMergeGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("monitor_merge_placed_meter", DAGameTests.AIR_5x4x5, 100, MonitorMergeGameTests::placedMeter),
                new DAGameTests.Test("monitor_merge_meter_item", DAGameTests.AIR_5x4x5, 100, MonitorMergeGameTests::meterItem),
                new DAGameTests.Test("monitor_merge_meter_click", DAGameTests.AIR_5x4x5, 100, MonitorMergeGameTests::meterClick),
                new DAGameTests.Test("monitor_merge_meter_no_screen", DAGameTests.AIR_5x4x5, 100, MonitorMergeGameTests::meterNoScreen));
    }

    private static FakePlayer fake(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, "da-mon-" + id.toString().substring(0, 6)));
    }

    private static void same(GameTestHelper h, Object got, Object want, String what) {
        h.assertTrue(java.util.Objects.equals(got, want), what + ": got " + got + ", want " + want);
    }

    /** #172: an old Meter clicked before its swap opens no screen; the click turns it into a Monitor at once. */
    static void meterClick(GameTestHelper h) {
        FakePlayer p = fake(h);
        BlockPos at = new BlockPos(2, 1, 2);
        h.setBlock(at, RiftContent.METER.get());
        RiftDeviceTile meter = h.getBlockEntity(at, RiftDeviceTile.class);
        meter.riftClaim(p);
        meter.onBlockUse(h.getBlockState(at), p, InteractionHand.MAIN_HAND, null);
        h.assertTrue(h.getBlockState(at).is(DAContent.CORE_MONITOR.get()), "the clicked Meter did not become a Monitor");
        same(h, h.getBlockEntity(at, TileCoreMonitor.class).owner.get(), p.getUUID(), "owner");
        h.succeed();
    }

    /** #173: the Rift screen's server side takes no state request or action for an old Meter; a crystal still gets one. */
    static void meterNoScreen(GameTestHelper h) {
        FakePlayer p = fake(h);
        BlockPos meter = new BlockPos(1, 1, 2), crystal = new BlockPos(3, 1, 2);
        h.setBlock(meter, RiftContent.METER.get());
        h.setBlock(crystal, RiftContent.CRYSTALS.get(0).get());
        p.setPos(h.absolutePos(new BlockPos(2, 1, 2)).getCenter());
        h.assertTrue(h.getBlockEntity(meter, RiftDeviceTile.class) != null, "the Meter swapped before the check");
        h.assertTrue(RiftUi.nodeAt(p, h.absolutePos(meter)) == null, "an old Meter still reaches the Rift screen's server side");
        h.assertTrue(RiftUi.nodeAt(p, h.absolutePos(crystal)) != null, "a Rift Crystal no longer reaches its screen's server side");
        h.succeed();
    }

    /** A placed Meter with every setting changed becomes a Rift Monitor that keeps them; nothing is lost. */
    static void placedMeter(GameTestHelper h) {
        FakePlayer p = fake(h);
        String[] why = new String[1];
        RiftChannel ch = RiftEngine.INSTANCE.create(p, "da-test-monitor-merge", false, why);
        if (ch == null) {
            h.fail("could not make a channel: " + why[0]);
            return;
        }
        BlockPos at = new BlockPos(2, 1, 2);
        h.setBlock(at.north(), Blocks.STONE); // no room in front to the north: the Monitor faces east
        h.setBlock(at, RiftContent.METER.get());
        RiftDeviceTile meter = h.getBlockEntity(at, RiftDeviceTile.class);
        meter.riftClaim(p);
        meter.setChannel(ch.id, p);
        CompoundTag set = new CompoundTag();
        set.putInt("red", 2);   // Without signal
        set.putInt("cmp", 1);   // Flow
        set.putInt("low", 30);
        set.putBoolean("snd", true);
        set.putBoolean("rso", true);
        set.putBoolean("off", true);
        set.putBoolean("src", true);
        set.putLong("fb", 5000);
        meter.applySettings(set);
        BlockPos abs = h.absolutePos(at);
        String key = RiftChannel.key(h.getLevel().dimension().identifier().toString(), abs.asLong());
        h.assertTrue(ch.members.containsKey(key), "the old Meter is a member before the move");

        h.assertTrue(LoadMigrations.convertNow(h.getLevel(), abs), "the Meter was not converted");
        h.assertTrue(h.getBlockState(at).is(DAContent.CORE_MONITOR.get()), "the Meter did not become a Monitor");
        same(h, h.getBlockState(at).getValue(CoreMonitor.FACING), Direction.EAST, "facing");
        TileCoreMonitor m = h.getBlockEntity(at, TileCoreMonitor.class);
        same(h, m.watch(), CoreMonitorLogic.WATCH_RIFT, "watches");
        same(h, m.riftChannel.get(), ch.id.toString(), "channel");
        same(h, (int) m.alarmAt.get(), 30, "store low becomes Alarm below");
        same(h, m.bell.get(), true, "sound becomes the Bell");
        same(h, (int) m.alarmRedstone.get(), 2, "redstone control becomes Alarm works");
        same(h, (int) m.comparatorMode.get(), CoreMonitorLogic.CMP_FLOW, "comparator");
        same(h, (int) m.redstoneMode.get(), RedstoneOutput.MONITOR.code(RedstoneOutput.ON_WHILE_ALARM), "alarm output");
        same(h, m.onOffline.get(), true, "member offline");
        same(h, m.onSource.get(), true, "no source");
        same(h, m.flowBelow.get(), 5000L, "flow below");
        same(h, m.onJoin.get(), false, "someone joined starts off");
        same(h, m.owner.get(), p.getUUID(), "owner");
        h.assertTrue(!ch.members.containsKey(key), "the Meter's member entry is still on the channel");

        h.startSequence()
                .thenWaitUntil(() -> same(h, m.riftName.get(), ch.name, "the Monitor reads the channel"))
                .thenExecute(() -> h.assertTrue(!ch.members.containsKey(key), "the Monitor joined the channel"))
                .thenExecute(() -> {
                    RiftChannel left = RiftEngine.INSTANCE.channel(ch.id);
                    if (left != null) RiftEngine.INSTANCE.delete(left, "gametest");
                })
                .thenSucceed();
    }

    /** An old Meter item loads as a Monitor item; with saved settings it places a Monitor on that channel. */
    static void meterItem(GameTestHelper h) {
        var old = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "rift_meter"));
        same(h, old, DAContent.ITEM_CORE_MONITOR.get(), "the rift_meter item id");
        for (String older : List.of("rift_relay", "rift_alarm"))
            same(h, BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(DraconicAscension.MODID, older)), DAContent.ITEM_CORE_MONITOR.get(), older + " item id");

        FakePlayer p = fake(h);
        UUID channel = UUID.randomUUID();
        // the item as an old save holds it: id "rift_meter" with the Meter's settings component
        CompoundTag set = new CompoundTag();
        set.putString("ch", channel.toString());
        set.putInt("low", 15);
        set.putBoolean("snd", true);
        set.putBoolean("rso", false);
        set.putInt("cmp", 2);
        CompoundTag comps = new CompoundTag();
        comps.put(DraconicAscension.MODID + ":rift_settings", set);
        CompoundTag tag = new CompoundTag();
        tag.putString("id", DraconicAscension.MODID + ":rift_meter");
        tag.putInt("count", 1);
        tag.put("components", comps);
        ItemStack stack = ItemStack.CODEC.parse(h.getLevel().registryAccess().createSerializationContext(NbtOps.INSTANCE), tag)
                .resultOrPartial(e -> h.fail("old item did not load: " + e)).orElse(ItemStack.EMPTY);
        h.assertTrue(stack.is(DAContent.ITEM_CORE_MONITOR.get()), "the old item is not a Monitor item");
        h.assertTrue(stack.has(RiftContent.SETTINGS.get()), "the old item lost its settings");

        BlockPos at = new BlockPos(1, 1, 1);
        h.setBlock(at.below(), Blocks.STONE);
        p.setItemInHand(InteractionHand.MAIN_HAND, stack);
        h.placeAt(p, stack, at.below(), Direction.UP);
        h.assertTrue(h.getBlockState(at).is(DAContent.CORE_MONITOR.get()), "the old item did not place a Monitor");
        TileCoreMonitor m = h.getBlockEntity(at, TileCoreMonitor.class);
        same(h, m.watch(), CoreMonitorLogic.WATCH_RIFT, "watches");
        same(h, m.riftChannel.get(), channel.toString(), "channel");
        same(h, (int) m.alarmAt.get(), 15, "Alarm below");
        same(h, m.bell.get(), true, "Bell");
        same(h, (int) m.redstoneMode.get(), 0, "alarm output off stays Off");
        same(h, (int) m.comparatorMode.get(), CoreMonitorLogic.CMP_MEMBERS, "comparator");
        same(h, m.owner.get(), p.getUUID(), "owner is the placer");

        // a plain old Meter item places a plain Monitor
        BlockPos at2 = new BlockPos(3, 1, 3);
        h.setBlock(at2.below(), Blocks.STONE);
        ItemStack plain = new ItemStack(old);
        p.setItemInHand(InteractionHand.MAIN_HAND, plain);
        h.placeAt(p, plain, at2.below(), Direction.UP);
        same(h, h.getBlockEntity(at2, TileCoreMonitor.class).watch(), CoreMonitorLogic.WATCH_CORE, "a plain item's Monitor watches");

        // a broken Rift Monitor keeps its channel on the item
        ItemStack back = new ItemStack(DAContent.ITEM_CORE_MONITOR.get());
        back.applyComponents(m.collectComponents());
        h.assertTrue(back.has(RiftContent.SETTINGS.get()), "a Rift Monitor's item lost its channel");
        h.succeed();
    }
}
