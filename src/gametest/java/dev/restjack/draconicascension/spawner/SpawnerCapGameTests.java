package dev.restjack.draconicascension.spawner;

import com.brandon3055.brandonscore.blocks.BlockBCore;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.grinder.MobGrinders;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.Arrays;
import java.util.List;

import static dev.restjack.draconicascension.spawner.SpawnerGameTests.*;

/**
 * #314: the player's mob cap. It pauses spawning at the set number and spawns again below it; the setting is saved,
 * loaded and carried on the item; an old save (no setting) uses the config's cap; Jade's data (the status code, its mob
 * near, the cap, Mob Grinders in reach) and the cap line the screen shares with Jade.
 */
public final class SpawnerCapGameTests {
    private SpawnerCapGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("soul_spawner_cap_pauses_and_resumes", DAGameTests.AIR_9x5x9, 40, SpawnerCapGameTests::pausesAndResumes),
                new DAGameTests.Test("soul_spawner_cap_saved_and_on_item", DAGameTests.AIR_5x4x5, 40, SpawnerCapGameTests::savedAndOnItem),
                new DAGameTests.Test("soul_spawner_cap_old_save_uses_config", DAGameTests.AIR_5x4x5, 40, SpawnerCapGameTests::oldSave),
                new DAGameTests.Test("soul_spawner_jade_lines", DAGameTests.AIR_9x5x9, 40, SpawnerCapGameTests::jadeLines));
    }

    /**
     * Cap 5: it makes pigs up to 5 (not past it, though a batch is 12), then waits (capped); two pigs gone, it makes 2
     * more and waits again; a raised cap spawns more. A try can miss a spot, so each step tries until capped (#313: the
     * "spawns again" step too: one try could pick only taken spots and make none, which once failed a run). It has a
     * spawn budget of its own, so other spawner tests in the same tick can't use it up.
     */
    static void pausesAndResumes(GameTestHelper h) {
        BlockPos pos = new BlockPos(4, 1, 4);
        SoulSpawnerTile t = spawner(h, pos, 0, EntityType.PIG, 10_000_000);
        t.ownBudget = new SpawnerLogic.TickBudget(); // #313: not the budget the other tests of this tick share
        var level = h.getLevel();
        h.assertTrue(SpawnerConfig.tuning().perSpawn()[0] > 5, "the batch is bigger than the cap");
        t.setCap(5);
        h.assertValueEqual(t.localCap(), 5, "the cap in use");
        fillTo(h, t, 5, "first fill");
        h.assertValueEqual(t.localCount.get(), 5, "the screen's count");
        SoulSpawnerTile.SpawnResult r = t.trySpawn(level);
        h.assertValueEqual(r.status(), SpawnerLogic.ST_CAPPED, "status at the cap");
        h.assertValueEqual(r.made(), 0, "made at the cap");

        List<Pig> pigs = level.getEntitiesOfClass(Pig.class, t.capArea());
        pigs.get(0).discard();
        pigs.get(1).discard();
        // a try can miss every spot it picks (two tries a mob): try until one makes mobs, never past the 2 free places
        int made = 0;
        for (int i = 0; i < 20 && made == 0; i++) {
            r = t.trySpawn(level);
            made = r.made();
            h.assertTrue(made <= 2, "below the cap it spawns again, up to 2: " + made);
        }
        h.assertTrue(made > 0, "below the cap it spawns again: nothing made in 20 tries");
        fillTo(h, t, 5, "after two pigs went");

        t.setCap(8); // a raised cap spawns more
        fillTo(h, t, 8, "after raising the cap");
        h.killAllEntitiesOfClass(Pig.class);
        h.succeed();
    }

    /** Tries until the spawner says capped (at most 20 tries); the pigs in its cap area must then be exactly {@code cap}. */
    private static void fillTo(GameTestHelper h, SoulSpawnerTile t, int cap, String what) {
        var level = h.getLevel();
        int last = -1;
        for (int i = 0; i < 20 && last != SpawnerLogic.ST_CAPPED; i++) {
            last = t.trySpawn(level).status();
            int n = level.getEntitiesOfClass(Pig.class, t.capArea()).size();
            h.assertTrue(n <= cap, what + ": " + n + " pigs, past the cap of " + cap);
        }
        h.assertValueEqual(last, SpawnerLogic.ST_CAPPED, what + ": capped");
        h.assertValueEqual(level.getEntitiesOfClass(Pig.class, t.capArea()).size(), cap, what + ": pigs at the cap");
    }

    /** The setting goes through a save and load, a break and place (the item), and the top saves as "follow the config". */
    static void savedAndOnItem(GameTestHelper h) {
        var regs = h.getLevel().registryAccess();
        BlockPos a = new BlockPos(0, 1, 0), b = new BlockPos(2, 1, 0), c = new BlockPos(4, 1, 4);
        h.setBlock(a, block(0));
        SoulSpawnerTile t = tile(h, a);
        t.setCap(7);
        h.assertValueEqual(t.capSet.get(), 7, "saved setting");
        CompoundTag saved = t.saveCustomOnly(regs);

        h.setBlock(b, block(0));
        SoulSpawnerTile loaded = tile(h, b);
        loaded.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, regs, saved));
        h.assertValueEqual(loaded.localCap(), 7, "the cap after a load");

        ItemStack item = Block.getDrops(h.getBlockState(a), h.getLevel(), h.absolutePos(a), t).getFirst();
        h.assertTrue(item.get(SoulSpawners.SPAWNER_DATA.get()) != null, "a set cap is not the default: the item keeps it");
        h.setBlock(c, block(0));
        SoulSpawnerTile placed = tile(h, c);
        placed.applyComponentsFromItemStack(item);
        h.assertValueEqual(placed.localCap(), 7, "the cap from the item");

        int max = t.maxCap();
        t.setCap(max + 50);
        h.assertValueEqual(t.capSet.get(), 0, "the top (and above) saves as 0, the config's cap");
        h.assertValueEqual(t.localCap(), max, "at the top");
        t.setCap(-2);
        h.assertValueEqual(t.localCap(), 1, "the lowest cap");
        h.succeed();
    }

    /** A save from before #314 (no cap) uses the config's cap, and follows the config when it changes. */
    static void oldSave(GameTestHelper h) {
        var regs = h.getLevel().registryAccess();
        BlockPos a = new BlockPos(0, 1, 0), b = new BlockPos(2, 1, 2);
        h.setBlock(a, block(1));
        SoulSpawnerTile t = tile(h, a);
        t.setCap(10);
        CompoundTag saved = t.saveCustomOnly(regs);
        CompoundTag old = saved.copy();
        old.getCompound(BlockBCore.BC_MANAGED_DATA_FLAG).ifPresent(m -> m.remove("cap"));
        h.setBlock(b, block(1));
        SoulSpawnerTile loaded = tile(h, b);
        loaded.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, regs, old));
        h.assertValueEqual(loaded.capSet.get(), 0, "no setting in an old save");
        h.assertValueEqual(loaded.localCap(), SpawnerConfig.tuning().localCap()[1], "an old save: the config's cap");

        // the config's cap changes: the unset spawner follows; a setting above the new number is cut down to it
        SpawnerLogic.Tuning u = SpawnerConfig.tuning();
        int[] caps = Arrays.copyOf(u.localCap(), u.localCap().length);
        caps[1] = 6;
        SpawnerLogic.Tuning lower = new SpawnerLogic.Tuning(u.minDelay(), u.maxDelay(), u.perSpawn(), caps, u.opPerHealth(), u.buffer(),
                u.input(), u.ignoreSpawnRules(), u.maxMobsNearby(), u.maxSpawnsPerTick(), u.obeyMobCap(), u.keepSeconds());
        Object[] cfg = SpawnerConfig.swapForTest(lower, SpawnerConfig.blockedMobs());
        try {
            h.assertValueEqual(loaded.localCap(), 6, "unset: the new config number");
            h.assertValueEqual(t.localCap(), 6, "set to 10: cut to the config's 6");
        } finally {
            SpawnerConfig.restoreForTest(cfg);
        }
        h.assertValueEqual(t.localCap(), 10, "the setting is kept");
        h.succeed();
    }

    /**
     * Jade's data: the status code (Jade paints the screen's {@link SpawnerStatus} words and colour from it), its mob near
     * and the cap, the cap line the screen shares, and a Mob Grinder whose zone reaches the spawn area.
     */
    static void jadeLines(GameTestHelper h) {
        BlockPos pos = new BlockPos(4, 1, 4), grinder = new BlockPos(1, 1, 4);
        SoulSpawnerTile t = spawner(h, pos, 0, EntityType.PIG, 10_000_000);
        var level = h.getLevel();
        t.setCap(3);
        for (int i = 0; i < 10 && t.trySpawn(level).status() != SpawnerLogic.ST_CAPPED; i++) {}
        t.status.set((byte) t.trySpawn(level).status()); // what the tick syncs to the screen after a try
        CompoundTag d = t.jadeData(level);
        h.assertValueEqual(d.getIntOr("st", -1), (int) t.status.get(), "Jade's status is the screen's");
        h.assertValueEqual(SpawnerStatus.of(d.getIntOr("st", -1)), SpawnerStatus.CAPPED, "capped");
        h.assertValueEqual(d.getIntOr("near", -1), 3, "its mob near");
        h.assertValueEqual(d.getIntOr("cap", -1), 3, "the cap");
        h.assertValueEqual(d.getStringOr("mob", ""), "minecraft:pig", "the soul");

        // the line the screen's card and Jade share: "3 / 3"; before a count: "waits at 3"
        var line = SoulSpawnerTile.capLine(3, 3).getContents();
        h.assertTrue(line instanceof TranslatableContents tc && tc.getKey().equals(SoulSpawnerTile.CAP_KEY)
                && Arrays.equals(tc.getArgs(), new Object[]{"3", "3"}), "cap line: " + line);
        line = SoulSpawnerTile.capLine(-1, 36).getContents();
        h.assertTrue(line instanceof TranslatableContents tc && tc.getKey().equals(SoulSpawnerTile.CAP_ONLY_KEY), "no count yet: " + line);

        // a Mob Grinder next to it: its zone reaches the spawn area, and Jade counts the link
        int before = d.getIntOr("grinders", -1);
        h.setBlock(grinder, MobGrinders.BLOCK_LIST.getFirst().get());
        h.assertValueEqual(t.jadeData(level).getIntOr("grinders", -1), before + 1, "Mob Grinders reaching it");
        h.killAllEntitiesOfClass(Pig.class);
        h.succeed();
    }
}
