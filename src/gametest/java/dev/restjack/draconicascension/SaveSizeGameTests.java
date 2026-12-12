package dev.restjack.draconicascension;

import dev.restjack.draconicascension.laserdrill.LaserUndo;
import dev.restjack.draconicascension.riftcharge.ChargeData;
import dev.restjack.draconicascension.riftcharge.ChargeLogic;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

/**
 * #449: what DA adds to a world save. Each test fills one store past its cap or cleanup (long use, simulated on a fresh
 * copy of the store, never the world's own) and checks the saved size stays bounded. The sizes go to the log as
 * "[#449 save size] store | cap | bytes" lines. Nothing here changes config.
 */
public final class SaveSizeGameTests {
    private SaveSizeGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("save_size_laser_undo_capped", DAGameTests.AIR_5x4x5, 40, SaveSizeGameTests::laserUndo),
                new DAGameTests.Test("save_size_charge_pins_capped", DAGameTests.AIR_5x4x5, 40, SaveSizeGameTests::chargePins),
                new DAGameTests.Test("save_size_vault_index", DAGameTests.AIR_5x4x5, 40, dev.restjack.draconicascension.vault.VaultSaveSize::index),
                new DAGameTests.Test("save_size_vault_tablets_cleaned", DAGameTests.AIR_5x4x5, 40, dev.restjack.draconicascension.vault.VaultSaveSize::tablets),
                new DAGameTests.Test("save_size_tank_channels_cleaned", DAGameTests.AIR_5x4x5, 40, dev.restjack.draconicascension.tank.TankSaveSize::channels),
                new DAGameTests.Test("save_size_portal_tablets_blank_not_saved", DAGameTests.AIR_5x4x5, 40, dev.restjack.draconicascension.tablet.TabletSaveSize::blank),
                new DAGameTests.Test("save_size_charger_registry_capped", DAGameTests.AIR_5x4x5, 40, dev.restjack.draconicascension.riftcharge.ChargerSaveSize::capped));
    }

    /** Bytes of {@code data} as a save file holds it: gzip of {"data": data}, as the game writes a .dat file. */
    public static int disk(Tag data) {
        CompoundTag root = new CompoundTag();
        root.put("data", data);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            NbtIo.writeCompressed(root, out);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out.size();
    }

    /** Bytes of {@code data} not compressed. */
    public static int raw(Tag data) {
        CompoundTag root = new CompoundTag();
        root.put("data", data);
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (DataOutputStream d = new DataOutputStream(out)) {
            NbtIo.write(root, d);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
        return out.size();
    }

    /** Logs one row of the size table and returns the raw bytes. */
    public static int record(String store, String cap, Tag data) {
        int raw = raw(data), disk = disk(data);
        DraconicAscension.LOG.info("[#449 save size] {} | {} | {} bytes ({} gzipped)", store, cap, raw, disk);
        return raw;
    }

    /**
     * Laser Drill Undo (#418): never saved (0 bytes in the world). In memory it keeps the last digs (at most
     * {@link LaserUndo#MAX_DIGS}, the config's top value) of at most {@link LaserUndo#MAX_BLOCKS} blocks each. 50 digs of
     * 5000 blocks leave 10 digs, the newest cut at 4096 blocks.
     */
    static void laserUndo(GameTestHelper h) {
        LaserUndo.History<String> undo = new LaserUndo.History<>();
        long now = 1000;
        for (int dig = 0; dig < 50; dig++) {
            for (int i = 0; i < 5000; i++) undo.record(now, "minecraft:overworld", dig, i % 300, i / 300, "stone", LaserUndo.MAX_DIGS);
            undo.end();
            now += LaserUndo.GAP_TICKS + 1;
        }
        h.assertValueEqual(undo.size(), LaserUndo.MAX_DIGS, "digs kept");
        h.assertValueEqual(undo.peek().size(), LaserUndo.MAX_BLOCKS, "blocks kept in the newest dig");
        h.assertTrue(undo.peek().truncated, "the newest dig says it was cut");
        DraconicAscension.LOG.info("[#449 save size] Laser Drill Undo | {} digs x {} blocks, in memory only, gone on logout | 0 bytes saved",
                LaserUndo.MAX_DIGS, LaserUndo.MAX_BLOCKS);
        h.succeed();
    }

    /** Rift Charge page settings (per player, saved on the player): pins stop at {@link ChargeLogic#MAX_PINS}. */
    static void chargePins(GameTestHelper h) {
        List<Integer> pins = new ArrayList<>();
        for (int i = 0; i < ChargeLogic.MAX_PINS; i++) pins.add(ChargeLogic.key(ChargeLogic.Group.values()[i % ChargeLogic.Group.values().length], i));
        ChargeData full = new ChargeData(ChargeLogic.Settings.DEFAULT.withPins(pins));
        Tag tag = ChargeData.CODEC.codec().encodeStart(NbtOps.INSTANCE, full).getOrThrow();
        int bytes = record("Rift Charge settings (per player)", ChargeLogic.MAX_PINS + " pins", tag);
        h.assertTrue(bytes < 2048, "a player's charge settings at the pin cap are " + bytes + " bytes");
        h.succeed();
    }
}
