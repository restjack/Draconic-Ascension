package dev.restjack.draconicascension.ui;

import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.gadget.Gadgets;
import dev.restjack.draconicascension.riftmagnet.MagnetTile;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

import java.util.List;

/**
 * #120: the shared filter. A Rift Magnet whose filter was saved before #120 (old entries such as {@code #minecraft:logs}
 * from a typed {@code #logs}) keeps every entry, on the block and on its item after breaking, and still filters by
 * them; new typed entries use the shared syntax ({@code #ores} is {@code #c:ores}). The Rift Vault's case is
 * {@code VaultGameTests.filterSavedBefore120}.
 */
public final class FilterGameTests {
    private FilterGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("filter_magnet_old_entries_kept", DAGameTests.AIR_5x4x5, 40, FilterGameTests::magnetOldEntries));
    }

    private static final BlockPos A = new BlockPos(1, 1, 1), B = new BlockPos(3, 1, 3);
    private static final List<String> OLD = List.of("minecraft:cobblestone", "@create", "#minecraft:logs");

    static void magnetOldEntries(GameTestHelper h) {
        Block magnet = Gadgets.MAGNETS.get(dev.restjack.draconicascension.riftmagnet.MagnetLogic.WYVERN).get();
        h.setBlock(A, magnet);
        MagnetTile t = h.getBlockEntity(A, MagnetTile.class);
        CompoundTag saved = new CompoundTag();
        saved.putInt("fmode", 2); // deny list, the saved int before #120
        ListTag f = new ListTag();
        OLD.forEach(e -> f.add(StringTag.valueOf(e)));
        saved.put("filter", f);
        t.readSettings(saved);
        h.assertValueEqual(t.filter(), OLD, "entries after load");
        h.assertValueEqual(t.filterMode(), 2, "mode after load");
        h.assertFalse(t.passes(new ItemStack(Items.OAK_LOG)), net.minecraft.network.chat.Component.literal("an old #minecraft:logs entry still denies logs"));
        h.assertFalse(t.passes(new ItemStack(Items.COBBLESTONE)), net.minecraft.network.chat.Component.literal("cobblestone denied"));
        h.assertTrue(t.passes(new ItemStack(Items.DIRT)), "dirt passes the deny list");

        // newly typed: the shared syntax
        h.assertValueEqual(t.addFilter("#ores"), "#c:ores", "typed #ores");
        h.assertFalse(t.passes(new ItemStack(Items.IRON_ORE)), net.minecraft.network.chat.Component.literal("iron ore is in #c:ores"));

        // break, place again: every entry travels on the item
        ServerLevel level = h.getLevel();
        BlockPos abs = h.absolutePos(A);
        List<ItemStack> drops = Block.getDrops(level.getBlockState(abs), level, abs, level.getBlockEntity(abs));
        h.assertTrue(drops.size() == 1, "one item drops, got " + drops.size());
        h.setBlock(A, Blocks.AIR);
        h.setBlock(B, magnet);
        MagnetTile back = h.getBlockEntity(B, MagnetTile.class);
        back.applyComponentsFromItemStack(drops.get(0));
        h.assertValueEqual(back.filter(), List.of("minecraft:cobblestone", "@create", "#minecraft:logs", "#c:ores"), "entries on the placed item");
        h.assertValueEqual(back.filterMode(), 2, "mode on the placed item");
        h.succeed();
    }
}
