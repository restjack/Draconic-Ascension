package dev.restjack.draconicascension.sensor;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.rift.RiftChannel;
import dev.restjack.draconicascension.rift.RiftEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Draconic Sensor GameTests (issue #9): the redstone and comparator output at the "On at" / "Full at" thresholds, the
 * filter, the screen's settings surviving a save, the item and a non-owner's click, and the Chaotic sensor's wireless
 * link on a Rift channel (sending, Invert, chunk unload and load). Same package as the sensor, so the tests can call its
 * package-private {@code scan()}, {@code settings()} and {@code readSettings()} instead of waiting for the scan timer.
 */
public final class SensorGameTests {
    private SensorGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("sensor_redstone_thresholds", DAGameTests.AIR_9x5x9, 60, SensorGameTests::thresholds),
                new DAGameTests.Test("sensor_settings_saved", DAGameTests.AIR_9x5x9, 40, SensorGameTests::settingsSaved),
                new DAGameTests.Test("sensor_rift_wireless_link", DAGameTests.AIR_5x4x5, 400, SensorGameTests::wireless));
    }

    // ------------------------------------------------------------------ helpers

    /** A NeoForge fake player with its own UUID (see VaultGameTests for why not a mock server player). */
    static ServerPlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        return new FakePlayer(h.getLevel(), new GameProfile(id, "da-test-" + id.toString().substring(0, 8)));
    }

    static SensorTile place(GameTestHelper h, int tier, BlockPos at) {
        h.setBlock(at, Sensors.BLOCK_LIST.get(tier).get());
        return h.getBlockEntity(at, SensorTile.class);
    }

    /** A screen click, as {@code GadgetNet} hands it to the block. */
    static void click(SensorTile t, ServerPlayer p, String action, Object... kv) {
        JsonObject m = new JsonObject();
        m.addProperty("a", action);
        for (int i = 0; i + 1 < kv.length; i += 2) {
            if (kv[i + 1] instanceof Number n) m.addProperty((String) kv[i], n);
            else if (kv[i + 1] instanceof Boolean b) m.addProperty((String) kv[i], b);
            else m.addProperty((String) kv[i], String.valueOf(kv[i + 1]));
        }
        t.action(p, m);
    }

    static void same(GameTestHelper h, Object actual, Object expected, String what) {
        if (!java.util.Objects.equals(actual, expected)) h.fail(what + ": expected " + expected + ", got " + actual);
    }

    // ------------------------------------------------------------------ redstone at the thresholds

    /**
     * A Draconic sensor counting passive mobs in a box of radius 2, "On at" 2 and "Full at" 4: 0 and 1 pig give 0, 2 give
     * 1, 3 give 8, 4 and 5 give 15, on every side and to a block next to it; the comparator gives the plain count; Invert
     * gives 15 minus the strength; a mob filter for cows leaves the pigs out; the Seen list names the pig.
     */
    static void thresholds(GameTestHelper h) {
        BlockPos at = new BlockPos(4, 1, 4);
        SensorTile t = place(h, SensorLogic.DRACONIC, at);
        CompoundTag s = new CompoundTag();
        s.putInt("watch", SensorLogic.W_BOX);
        s.putInt("range", 2);
        s.putInt("con", 2);
        s.putInt("cfull", 4);
        t.readSettings(s);
        ServerLevel level = h.getLevel();
        BlockPos abs = h.absolutePos(at);

        int[] want = {0, 0, 1, 8, 15, 15};
        List<Mob> pigs = new ArrayList<>();
        for (int n = 0; n < want.length; n++) {
            if (n > 0) pigs.add(h.spawnWithNoFreeWill(EntityType.PIG, at.offset(n % 2 == 0 ? 1 : -1, 0, n / 2 - 1)));
            t.scan();
            same(h, t.value(), (long) n, n + " pigs: count");
            same(h, t.output(), want[n], n + " pigs: redstone");
            for (Direction d : Direction.values()) same(h, level.getSignal(abs, d), want[n], n + " pigs: signal toward " + d);
            same(h, level.getBestNeighborSignal(abs.east()), want[n], n + " pigs: the block next to it");
            same(h, level.getBlockState(abs).getAnalogOutputSignal(level, abs, Direction.NORTH), Math.min(15, n), n + " pigs: comparator");
            same(h, level.getBlockState(abs).getValue(SensorBlock.ACTIVE), want[n] > 0, n + " pigs: lit eye");
        }
        h.assertTrue(!t.seen().isEmpty() && t.seen().get(0).text().equals(EntityType.PIG.getDescriptionId()), "Seen list has no pig: " + t.seen());

        ServerPlayer p = player(h);
        click(t, p, "inv");
        t.scan();
        same(h, t.output(), 0, "inverted with 5 pigs");
        same(h, t.comparator(), 5, "comparator is not inverted");

        click(t, p, "fadd", "v", "minecraft:cow");
        t.scan();
        same(h, t.value(), 0L, "pigs counted with only cows on the filter");
        same(h, t.output(), 15, "inverted, nothing counted");

        pigs.forEach(Mob::discard);
        h.succeed();
    }

    // ------------------------------------------------------------------ settings

    /**
     * Screen clicks change the settings; they survive the block's save (chunk unload, restart) and the item (break and
     * place); a player outside the owner's team can't change them.
     */
    static void settingsSaved(GameTestHelper h) {
        ServerPlayer owner = player(h), stranger = player(h);
        SensorTile t = place(h, SensorLogic.DRACONIC, new BlockPos(2, 1, 2));
        CompoundTag fresh = t.settings();
        for (int k = 0; k < 3; k++) click(t, owner, "watch", "d", 1); // rain -> thunder -> time -> box
        same(h, t.watch(), SensorLogic.W_BOX, "watch after 3 clicks");
        same(h, owner.getUUID(), t.owner(), "first editor claims a sensor placed with no owner");
        click(t, owner, "inv");
        click(t, owner, "range", "d", 1, "big", true);
        click(t, owner, "iv", "d", 1);
        click(t, owner, "on", "d", 1);
        click(t, owner, "full", "d", -1);
        click(t, owner, "cat", "i", 3); // items on the ground (Draconic)
        click(t, owner, "fadd", "v", "minecraft:zombie");
        click(t, owner, "fadd", "v", "Steve");
        click(t, owner, "fadd", "v", "not a name!");
        CompoundTag set = t.settings();
        h.assertTrue(!set.equals(fresh), "clicks changed nothing");
        same(h, set.getBooleanOr("inv", false), true, "invert");
        same(h, set.getIntOr("range", 0), 16 + 8, "range (16 + a Shift step of 8)");
        same(h, set.getIntOr("iv", 0), 25, "interval");
        same(h, set.getIntOr("con", 0), 2, "On at");
        same(h, set.getIntOr("cfull", 0), 14, "Full at");
        same(h, set.getIntOr("cats", 0), SensorLogic.DEFAULT_CATS | SensorLogic.CAT_ITEMS, "categories");
        same(h, set.getList("filter").map(l -> l.size()).orElse(0), 2, "filter entries (the bad one refused)");

        click(t, stranger, "inv");
        click(t, stranger, "fclear");
        same(h, t.settings(), set, "settings after a stranger's clicks");

        // the screen: the owner sees the filter entries; a stranger only their number (run 4a's rule)
        JsonObject mine = t.screenState(owner), theirs = t.screenState(stranger);
        same(h, mine.get("edit").getAsBoolean(), true, "owner may edit");
        same(h, mine.getAsJsonArray("filter").size(), 2, "owner's filter entries");
        same(h, theirs.get("edit").getAsBoolean(), false, "stranger may edit");
        same(h, theirs.get("all").getAsBoolean(), false, "stranger sees all");
        same(h, theirs.getAsJsonArray("filter").size(), 0, "stranger's filter entries");
        same(h, theirs.get("fn").getAsInt(), 2, "stranger's filter count");

        // block save and load (what a chunk unload or a restart does)
        SensorTile copy = place(h, SensorLogic.DRACONIC, new BlockPos(6, 1, 2));
        CompoundTag tag = new CompoundTag();
        t.writeExtraNBT(tag);
        copy.readExtraNBT(tag);
        same(h, copy.settings(), set, "settings after save and load");
        same(h, copy.owner(), owner.getUUID(), "owner after save and load");

        // break and place: the item carries the settings (not the owner: the placer owns the new block)
        ItemStack item = new ItemStack(Sensors.ITEM_LIST.get(SensorLogic.DRACONIC).get());
        item.applyComponents(t.collectComponents());
        h.assertTrue(item.has(Sensors.SENSOR_DATA.get()), "item has no saved settings");
        SensorTile placed = place(h, SensorLogic.DRACONIC, new BlockPos(2, 1, 6));
        placed.applyComponentsFromItemStack(item);
        same(h, placed.settings(), set, "settings from the item");

        // a sensor with default settings gives a plain item that stacks
        ItemStack plain = new ItemStack(Sensors.ITEM_LIST.get(SensorLogic.DRACONIC).get());
        plain.applyComponents(place(h, SensorLogic.DRACONIC, new BlockPos(6, 1, 6)).collectComponents());
        h.assertTrue(!plain.has(Sensors.SENSOR_DATA.get()), "an unchanged sensor's item carries settings");
        h.succeed();
    }

    // ------------------------------------------------------------------ Rift wireless sender

    /**
     * A Chaotic sensor watching a time window that is always open (From = To) sends 15 on its Rift channel; Invert brings
     * the channel to 0 and back; a chunk unload takes its signal off the channel (0, as no other sender is loaded) and a
     * load puts it back. The sensor is a channel member of kind "sensor" the whole time.
     */
    static void wireless(GameTestHelper h) {
        ServerPlayer p = player(h);
        String[] why = new String[1];
        RiftChannel ch = RiftEngine.INSTANCE.create(p, "da-test-sensor", false, why);
        if (ch == null) {
            h.fail("could not make a channel: " + why[0]);
            return;
        }
        UUID id = ch.id;
        SensorTile t = place(h, SensorLogic.CHAOTIC, new BlockPos(2, 1, 2));
        CompoundTag s = new CompoundTag();
        s.putInt("watch", SensorLogic.W_TIME);
        s.putInt("from", 0);
        s.putInt("to", 0);
        t.readSettings(s);
        click(t, p, "chan", "v", id.toString());
        same(h, t.channel(), id, "channel picked");
        h.assertTrue(ch.members.values().stream().anyMatch(m -> m.kind == dev.restjack.draconicascension.rift.RiftLogic.KIND_SENSOR),
                "the sensor is not a member of the channel");
        Runnable cleanUp = () -> {
            click(t, p, "chan", "v", "");
            RiftChannel left = RiftEngine.INSTANCE.channel(id);
            if (left != null) RiftEngine.INSTANCE.delete(left, "gametest");
        };
        h.startSequence()
                .thenWaitUntil(() -> same(h, RiftEngine.INSTANCE.signal(id), 15, "channel signal while sending"))
                .thenExecute(() -> {
                    same(h, t.output(), 15, "sensor output");
                    h.assertTrue(t.riftOnline(), "sensor not online on the channel");
                    click(t, p, "inv");
                })
                .thenWaitUntil(() -> same(h, RiftEngine.INSTANCE.signal(id), 0, "channel signal after Invert"))
                .thenExecute(() -> click(t, p, "inv"))
                .thenWaitUntil(() -> same(h, RiftEngine.INSTANCE.signal(id), 15, "channel signal after Invert off"))
                .thenExecute(t::onChunkUnloaded)
                .thenWaitUntil(() -> same(h, RiftEngine.INSTANCE.signal(id), 0, "channel signal after the chunk unloads"))
                .thenExecute(() -> {
                    h.assertTrue(ch.members.values().stream().anyMatch(m -> m.kind == dev.restjack.draconicascension.rift.RiftLogic.KIND_SENSOR),
                            "an unload must not take the sensor off the member list");
                    t.onLoad();
                })
                .thenWaitUntil(() -> same(h, RiftEngine.INSTANCE.signal(id), 15, "channel signal after the chunk loads again"))
                .thenExecute(cleanUp)
                .thenSucceed();
    }
}
