package dev.restjack.draconicascension.laserdrill;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.vault.VaultStorage;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.neoforged.neoforge.common.util.FakePlayer;

import java.util.List;

import static dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.player;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.CHEST;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.chest;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.drillWith;
import static dev.restjack.draconicascension.laserdrill.LaserModuleGameTests.mineOne;

/**
 * #608: when drops fall back from the Rift Link, the drill says why (each reason at most once every
 * {@link LaserLinkInfo#REASON_GAP} ticks); a Drake drill reaches a linked Rift Vault from anywhere. Round 2: no
 * distance limit, Drake and Wyvern their own dimension, Draconic any (with the fee), Chaotic any (free), power by drill,
 * and the one-time linkRange update.
 */
public final class LaserLinkReasonGameTests {
    private LaserLinkReasonGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("laser_link_fallback_reasons", DAGameTests.AIR_9x5x9, 40, LaserLinkReasonGameTests::reasons),
                new DAGameTests.Test("laser_link_drake_vault_anywhere", DAGameTests.AIR_9x5x9, 40, LaserLinkReasonGameTests::drakeVault),
                new DAGameTests.Test("laser_link_dimensions", DAGameTests.AIR_9x5x9, 40, LaserLinkReasonGameTests::dimensions),
                new DAGameTests.Test("laser_link_migration", DAGameTests.AIR_9x5x9, 40, LaserLinkReasonGameTests::migration));
    }

    /** The note gate between two notes (one a second) is not what this test looks at: open it. */
    private static void openBar(LaserDrills.State s) {
        s.lastNote = Long.MIN_VALUE;
        s.lastLinkReason = null;
    }

    static void reasons(GameTestHelper h) {
        ItemStack stack = drillWith(0, "drake_laser_rift_link");
        FakePlayer p = player(h, stack);
        ChestBlockEntity chest = chest(h);
        LaserDrillLink.use(p, stack, h.absolutePos(CHEST), Direction.UP);
        LaserDrills.State s = LaserDrills.of(p);
        for (int i = 0; i < chest.getContainerSize(); i++) chest.setItem(i, new ItemStack(Items.DIRT, 64));
        openBar(s);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(s.lastLinkReason, LaserDrillLink.Status.FULL, "full chest: the reason is said");
        openBar(s);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertTrue(s.lastLinkReason == null, "full again at once: not said twice");
        chest.clearContent();
        LaserDrillMath.Extras d = LaserDrillMath.Extras.DEFAULT;
        // #484: this player's own link range (1 block), not the shared config
        s.testExtras = new LaserDrillMath.Extras(new int[]{1, 256, 0, -1}, d.crossDimensionFee(), false);
        openBar(s);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(s.lastLinkReason, LaserDrillLink.Status.TOO_FAR, "out of range: another reason is said");
        h.assertValueEqual(p.getInventory().countItem(Items.COBBLESTONE), 3, "all three fell back to the inventory");
        s.testExtras = null;
        openBar(s);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(chest.countItem(Items.COBBLESTONE), 1, "in range: into the chest");
        h.assertTrue(s.lastLinkReason == null, "nothing fell back: nothing said");
        h.succeed();
    }

    /** #608: a Drake drill with a link range of 1 still sends drops to its linked Rift Vault; off in the config, it doesn't. */
    static void drakeVault(GameTestHelper h) {
        ItemStack stack = drillWith(0, "drake_laser_rift_link");
        FakePlayer p = player(h, stack);
        VaultStorage st = LaserRestoreVaultGameTests.vault(h, p);
        LaserDrills.State s = LaserDrills.of(p);
        LaserDrillMath.Extras d = LaserDrillMath.Extras.DEFAULT;
        s.testExtras = new LaserDrillMath.Extras(new int[]{1, 256, 0, -1}, d.crossDimensionFee(), false, d.pingRange(), d.pingCost(),
                new boolean[]{true, true, true, true});
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(LaserRestoreVaultGameTests.count(st, Items.COBBLESTONE), 1L, "Drake: into the far Vault");
        s.testExtras = new LaserDrillMath.Extras(new int[]{1, 256, 0, -1}, d.crossDimensionFee(), false, d.pingRange(), d.pingCost(),
                new boolean[]{false, true, true, true});
        openBar(s);
        mineOne(h, p, stack, Blocks.STONE);
        h.assertValueEqual(LaserRestoreVaultGameTests.count(st, Items.COBBLESTONE), 1L, "linkVaultAnywhere off: not into the Vault");
        h.assertValueEqual(s.lastLinkReason, LaserDrillLink.Status.TOO_FAR, "and the drill says why");
        h.succeed();
    }

    /**
     * #608 round 2: a chest in the Nether. Drake: "in another dimension", drops fall back. Chaotic: sent, no fee.
     * Draconic: sent, the fee per item. A chest whose area isn't loaded: "not loaded", for every tier. The extra
     * power a block follows the drill's tier. The Nether chunk is forced only for this test and freed at the end.
     */
    static void dimensions(GameTestHelper h) {
        var nether = h.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        h.assertTrue(nether != null, "the test server has a Nether");
        net.minecraft.core.BlockPos at = new net.minecraft.core.BlockPos(8, 120, 8);
        nether.setChunkForced(0, 0, true);
        nether.getChunk(0, 0);
        var before = nether.getBlockState(at);
        nether.setBlock(at, Blocks.CHEST.defaultBlockState(), 3);
        try {
            ChestBlockEntity chest = (ChestBlockEntity) nether.getBlockEntity(at);
            LaserDrillLink.Link link = new LaserDrillLink.Link("minecraft:the_nether", at.asLong(), "", "block.minecraft.chest");
            LaserDrillLink.Link far = new LaserDrillLink.Link("minecraft:the_nether", new net.minecraft.core.BlockPos(4_000_000, 64, 4_000_000).asLong(), "",
                    "block.minecraft.chest");

            ItemStack drake = drillWith(0, "drake_laser_rift_link");
            FakePlayer p = player(h, drake);
            drake.set(LaserDrills.LINK.get(), link);
            LaserDrills.State s = LaserDrills.of(p);
            openBar(s);
            mineOne(h, p, drake, Blocks.STONE);
            h.assertValueEqual(s.lastLinkReason, LaserDrillLink.Status.OTHER_DIMENSION, "Drake: in another dimension");
            h.assertValueEqual(p.getInventory().countItem(Items.COBBLESTONE), 1, "Drake: the drop came back");
            h.assertValueEqual(chest.countItem(Items.COBBLESTONE), 0, "Drake: nothing in the Nether chest");

            ItemStack chaotic = drillWith(3, "drake_laser_rift_link");
            long e0 = LaserDrillGameTests.energy(chaotic);
            var sent = LaserDrillLink.deliver(p, chaotic, 3, link, List.of(new ItemStack(Items.COBBLESTONE, 3)), false);
            h.assertValueEqual(sent.status(), LaserDrillLink.Status.SENT, "Chaotic: sent to the Nether");
            h.assertValueEqual(chest.countItem(Items.COBBLESTONE), 3, "Chaotic: in the chest");
            h.assertValueEqual(LaserDrillGameTests.energy(chaotic), e0, "Chaotic: no fee");

            ItemStack draconic = drillWith(2, "drake_laser_rift_link");
            long d0 = LaserDrillGameTests.energy(draconic);
            sent = LaserDrillLink.deliver(p, draconic, 2, link, List.of(new ItemStack(Items.COBBLESTONE, 3)), false);
            h.assertValueEqual(sent.status(), LaserDrillLink.Status.SENT, "Draconic: sent to the Nether");
            h.assertValueEqual(chest.countItem(Items.COBBLESTONE), 6, "Draconic: in the chest");
            h.assertValueEqual(d0 - LaserDrillGameTests.energy(draconic), 3 * LaserDrillConfig.extras(p).crossDimensionFee(), "Draconic: the fee per item");

            h.assertValueEqual(LaserDrillLink.deliver(p, chaotic, 3, far, List.of(new ItemStack(Items.COBBLESTONE)), false).status(),
                    LaserDrillLink.Status.UNLOADED, "Chaotic: a chest whose area isn't loaded still isn't reached");

            // power a block while linked, by drill tier (the live config's numbers)
            int[] pct = LaserDrillConfig.moduleCosts().riftLink();
            for (int t = 0; t < 4; t++) {
                ItemStack d = drillWith(t, "drake_laser_rift_link");
                long plain = LaserModules.perBlock(d, t, false);
                d.set(LaserDrills.LINK.get(), link);
                long base = LaserDrillMath.cost(LaserDrillConfig.tuning(), t, false);
                h.assertValueEqual(LaserModules.perBlock(d, t, false), LaserDrillMath.perBlock(base, pct[t], 0), "tier " + t + " linked");
                h.assertValueEqual(plain, LaserDrillMath.perBlock(base, 0, 0), "tier " + t + " not linked");
                // #642: held in the Overworld, a tier that can't reach the Nether pays nothing for the link
                boolean reaches = LaserDrillMath.dimensions(LaserDrillConfig.extras(p), t) != LaserDrillMath.LinkDimensions.SAME;
                h.assertValueEqual(LaserModules.perBlock(d, t, false, p), LaserDrillMath.perBlock(base, reaches ? pct[t] : 0, 0),
                        "#642: tier " + t + " held in another dimension");
            }
            // #642: past a distance limit (this player's own test numbers, not the server's) the link is free too
            var x = LaserDrillConfig.extras();
            s.testExtras = new LaserDrillMath.Extras(new int[]{16, 16, 16, 16}, x.crossDimensionFee(), false, x.pingRange(), x.pingCost(),
                    x.vaultAnywhere(), x.linkDimensions());
            try {
                net.minecraft.core.BlockPos here = net.minecraft.core.BlockPos.containing(p.position());
                String dim = h.getLevel().dimension().identifier().toString();
                LaserDrillLink.Link near = new LaserDrillLink.Link(dim, here.offset(4, 0, 0).asLong(), "", "block.minecraft.chest");
                LaserDrillLink.Link away = new LaserDrillLink.Link(dim, here.offset(500, 0, 0).asLong(), "", "block.minecraft.chest");
                for (int t = 0; t < 4; t++) {
                    ItemStack d = drillWith(t, "drake_laser_rift_link");
                    long base = LaserDrillMath.cost(LaserDrillConfig.tuning(), t, false);
                    d.set(LaserDrills.LINK.get(), near);
                    h.assertValueEqual(LaserModules.perBlock(d, t, false, p), LaserDrillMath.perBlock(base, pct[t], 0), "#642: tier " + t + " in reach");
                    d.set(LaserDrills.LINK.get(), away);
                    h.assertValueEqual(LaserModules.perBlock(d, t, false, p), base, "#642: tier " + t + " too far");
                }
            } finally {
                s.testExtras = null;
            }
            chest.clearContent();
        } finally {
            nether.setBlock(at, before, 3);
            nether.setChunkForced(0, 0, false);
        }
        h.succeed();
    }

    /**
     * #608 round 2: the new defaults are in the server config, and the one-time linkRange update runs on an old file (an
     * in-memory file, never the real config): old defaults move to 0, a changed number stays, a second run does nothing.
     */
    static void migration(GameTestHelper h) {
        var spec = dev.restjack.draconicascension.ConfigFiles.SERVER;
        Object[][] want = {{"drake", "linkRange", 0}, {"wyvern", "linkRange", 0}, {"chaotic", "linkRange", 0},
                {"drake", "linkDimensions", LaserDrillMath.LinkDimensions.SAME}, {"wyvern", "linkDimensions", LaserDrillMath.LinkDimensions.SAME},
                {"draconic", "linkDimensions", LaserDrillMath.LinkDimensions.ANY_WITH_FEE}, {"chaotic", "linkDimensions", LaserDrillMath.LinkDimensions.ANY},
                {"moduleCost", "riftLinkDrake", 20}, {"moduleCost", "riftLinkWyvern", 10}, {"moduleCost", "riftLinkDraconic", 5},
                {"moduleCost", "riftLinkChaotic", 0}};
        for (Object[] w : want) {
            Object v = spec.getSpec().get(List.of("laserDrill", (String) w[0], (String) w[1]));
            h.assertTrue(v instanceof net.neoforged.neoforge.common.ModConfigSpec.ValueSpec vs && w[2].equals(vs.getDefault()),
                    "laserDrill." + w[0] + "." + w[1] + " default " + w[2] + ": " + (v instanceof net.neoforged.neoforge.common.ModConfigSpec.ValueSpec vs2 ? vs2.getDefault() : v));
        }
        h.assertTrue(spec.getSpec().get(List.of("laserDrill", "moduleCost", "riftLinkOtherDimension")) == null, "the old other-dimension price is gone");
        var old = com.electronwill.nightconfig.core.CommentedConfig.inMemory();
        String[] tiers = LaserDrillMath.TIER_NAMES;
        int[] was = {64, 256, 50, -1};
        for (int t = 0; t < 4; t++) {
            old.set(List.of("laserDrill", tiers[t], "linkRange"), was[t]);
            old.set(List.of("laserDrill", tiers[t], "linkDimensions"), LaserDrillMath.Extras.LINK_DIMENSIONS[t].name());
            old.set(List.of("laserDrill", tiers[t], "linkVaultAnywhere"), t != 0); // #641: Drake's vault switch off
        }
        var r = dev.restjack.draconicascension.ConfigFiles.migrateLaserLinkFile(old);
        h.assertTrue(r != null && r.changed(), "the old defaults migrate");
        h.assertValueEqual(((Number) old.get(List.of("laserDrill", "drake", "linkRange"))).intValue(), 64, "#641: Drake 64 with the vault switch off stays 64");
        h.assertValueEqual(((Number) old.get(List.of("laserDrill", "wyvern", "linkRange"))).intValue(), 0, "Wyvern 256 -> no limit");
        h.assertValueEqual(((Number) old.get(List.of("laserDrill", "draconic", "linkRange"))).intValue(), 50, "Draconic 50 was the owner's: stays");
        h.assertValueEqual(old.get(List.of("laserDrill", "draconic", "linkDimensions")), "SAME", "#640: and keeps Draconic to its own dimension");
        h.assertValueEqual(old.get(List.of("laserDrill", "drake", "linkDimensions")), "SAME", "Drake stays in its own dimension");
        h.assertValueEqual(((Number) old.get(List.of("laserDrill", "chaotic", "linkRange"))).intValue(), 0, "Chaotic -1 -> no limit");
        h.assertValueEqual(old.get(List.of("laserDrill", "chaotic", "linkDimensions")), "ANY", "Chaotic keeps its new default");
        h.assertValueEqual(((Number) old.get(List.of("laserDrill", LaserLinkMigration.VERSION_KEY))).intValue(), 1, "version saved");
        h.assertTrue(dev.restjack.draconicascension.ConfigFiles.migrateLaserLinkFile(old) == null, "a second run is a no-op");
        h.succeed();
    }
}
