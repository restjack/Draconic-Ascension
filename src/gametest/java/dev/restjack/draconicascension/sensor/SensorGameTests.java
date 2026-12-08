package dev.restjack.draconicascension.sensor;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.rift.RiftChannel;
import dev.restjack.draconicascension.rift.RiftEngine;
import dev.restjack.draconicascension.rift.RiftLogic;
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
 * Sensor GameTests (issue #9, #118): the redstone and comparator output at the "On at" / "Full at" thresholds, the
 * filter, the screen's settings surviving a save, the item and a non-owner's click, and old saves from before #118 (an
 * Energy level watch and a Chaotic sensor sending on a Rift channel). Same package as the sensor, so the tests can call
 * its package-private {@code scan()}, {@code settings()} and {@code readSettings()} instead of waiting for the scan timer.
 */
public final class SensorGameTests {
    private SensorGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("sensor_redstone_thresholds", DAGameTests.AIR_9x5x9, 60, SensorGameTests::thresholds),
                new DAGameTests.Test("sensor_settings_saved", DAGameTests.AIR_9x5x9, 40, SensorGameTests::settingsSaved),
                new DAGameTests.Test("sensor_old_save_loads", DAGameTests.AIR_9x5x9, 100, SensorGameTests::oldSave));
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
        // #118: the watch list sends the watch's number; one a higher tier opens is refused
        click(t, owner, "watch", "v", SensorLogic.W_WARD);
        same(h, t.watch(), SensorLogic.W_RAIN, "Ward watch on a Draconic sensor (opens at Chaotic)");
        click(t, owner, "watch", "v", SensorLogic.W_BOX);
        same(h, t.watch(), SensorLogic.W_BOX, "watch picked from the list");
        same(h, owner.getUUID(), t.owner(), "first editor claims a sensor placed with no owner");
        click(t, owner, "inv");
        // #88: numbers come as the new value; the server keeps them inside the limits
        click(t, owner, "range", "v", 999);
        same(h, t.settings().getIntOr("range", 0), 32, "range above the Draconic limit");
        click(t, owner, "range", "v", 24);
        click(t, owner, "iv", "v", 1);
        same(h, t.settings().getIntOr("iv", 0), 10, "scan time below the Draconic limit (0.5 s)");
        click(t, owner, "iv", "v", 25);
        click(t, owner, "full", "v", 14);
        click(t, owner, "on", "v", 20);
        same(h, t.settings().getIntOr("cfull", 0), 20, "Full at follows On at up");
        click(t, owner, "on", "v", 2);
        click(t, owner, "full", "v", 14);
        click(t, owner, "from", "v", 99);
        same(h, t.settings().getIntOr("from", 0), 23, "hour above 23");
        click(t, owner, "from", "v", 6);
        click(t, owner, "on", "d", 1); // the old step message (no value) changes nothing
        same(h, t.settings().getIntOr("con", 0), 2, "On at after an old-style step message");
        click(t, owner, "cat", "i", 3); // items on the ground (Draconic)
        click(t, owner, "fadd", "v", "minecraft:zombie");
        click(t, owner, "fadd", "v", "Steve");
        click(t, owner, "fadd", "v", "not a name!");
        CompoundTag set = t.settings();
        h.assertTrue(!set.equals(fresh), "clicks changed nothing");
        same(h, set.getBooleanOr("inv", false), true, "invert");
        same(h, set.getIntOr("range", 0), 24, "range");
        same(h, set.getIntOr("iv", 0), 25, "interval");
        same(h, set.getIntOr("con", 0), 2, "On at");
        same(h, set.getIntOr("cfull", 0), 14, "Full at");
        same(h, set.getIntOr("cats", 0), SensorLogic.DEFAULT_CATS | SensorLogic.CAT_ITEMS, "categories");
        same(h, set.getList("filter").map(l -> l.size()).orElse(0), 2, "filter entries (the bad one refused)");

        click(t, stranger, "inv");
        click(t, stranger, "fclear");
        click(t, stranger, "range", "v", 3);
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

    // ------------------------------------------------------------------ old saves (#118)

    /**
     * #118 load migration, with the real load code: a Chaotic sensor saved on the removed Energy level watch, set to send
     * on a Rift channel, loads on the default watch (Rain) with its other settings kept, does not send, leaves the
     * channel's member list on its first tick and saves none of the removed keys. An old item with the same data places
     * a sensor on Rain too.
     */
    static void oldSave(GameTestHelper h) {
        ServerPlayer p = player(h);
        String[] why = new String[1];
        RiftChannel ch = RiftEngine.INSTANCE.create(p, "da-test-sensor-old", false, why);
        if (ch == null) {
            h.fail("could not make a channel: " + why[0]);
            return;
        }
        BlockPos at = new BlockPos(2, 1, 2);
        SensorTile t = place(h, SensorLogic.CHAOTIC, at);
        BlockPos abs = h.absolutePos(at);
        String key = RiftChannel.key(h.getLevel().dimension().identifier().toString(), abs.asLong());
        RiftChannel.Member m = new RiftChannel.Member(); // what the old send left on the channel
        m.dim = h.getLevel().dimension().identifier().toString();
        m.pos = abs.asLong();
        m.kind = RiftLogic.KIND_SENSOR;
        m.tier = SensorLogic.CHAOTIC;
        ch.members.put(key, m);

        CompoundTag old = new CompoundTag();
        old.putInt("watch", SensorLogic.W_ENERGY_REMOVED);
        old.putBoolean("inv", true);
        old.putInt("from", 7);
        old.putInt("to", 19);
        old.putInt("range", 40);
        old.putInt("iv", 40);
        old.putInt("con", 3);
        old.putInt("cfull", 9);
        old.putInt("pon", 20);
        old.putInt("pfull", 90);
        old.putInt("cats", SensorLogic.CAT_HOSTILE);
        old.putInt("src", 0);
        old.putString("cdim", "minecraft:overworld");
        old.putLong("cpos", BlockPos.ZERO.asLong());
        old.putString("chan", ch.id.toString());
        CompoundTag tag = new CompoundTag();
        tag.put("sensor", old.copy());
        t.readExtraNBT(tag);

        CompoundTag now = t.settings();
        same(h, t.watch(), SensorLogic.W_RAIN, "Energy level watch loads as");
        same(h, now.getBooleanOr("inv", false), true, "invert kept");
        same(h, now.getIntOr("from", 0), 7, "From kept");
        same(h, now.getIntOr("to", 0), 19, "To kept");
        same(h, now.getIntOr("range", 0), 40, "range kept");
        same(h, now.getIntOr("iv", 0), 40, "scan time kept");
        same(h, now.getIntOr("con", 0), 3, "On at kept");
        same(h, now.getIntOr("cfull", 0), 9, "Full at kept");
        same(h, now.getIntOr("cats", 0), SensorLogic.CAT_HOSTILE, "categories kept");
        for (String gone : List.of("pon", "pfull", "src", "cdim", "cpos", "chan"))
            h.assertTrue(!now.contains(gone), "a removed setting is still saved: " + gone);

        // an old item with the same data
        ItemStack item = new ItemStack(Sensors.ITEM_LIST.get(SensorLogic.CHAOTIC).get());
        item.set(Sensors.SENSOR_DATA.get(), net.minecraft.world.item.component.CustomData.of(old));
        SensorTile placed = place(h, SensorLogic.CHAOTIC, new BlockPos(6, 1, 6));
        placed.applyComponentsFromItemStack(item);
        same(h, placed.watch(), SensorLogic.W_RAIN, "old item's Energy level watch places as");
        same(h, placed.settings().getIntOr("con", 0), 3, "old item's On at");

        h.startSequence()
                .thenWaitUntil(() -> h.assertTrue(!ch.members.containsKey(key), "the old sensor is still on the channel's member list"))
                .thenExecute(() -> {
                    CompoundTag saved = new CompoundTag();
                    t.writeExtraNBT(saved);
                    h.assertTrue(!saved.getCompoundOrEmpty("sensor").contains("chan"), "the old channel is saved again");
                    RiftChannel left = RiftEngine.INSTANCE.channel(ch.id);
                    if (left != null) RiftEngine.INSTANCE.delete(left, "gametest");
                })
                .thenSucceed();
    }
}
