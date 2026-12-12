package dev.restjack.draconicascension.enchanter.client;

import codechicken.lib.data.MCDataOutput;
import dev.restjack.draconicascension.enchanter.EnchanterLogic;
import dev.restjack.draconicascension.enchanter.EnchanterMenu;
import dev.restjack.draconicascension.enchanter.EnchanterTile;
import dev.restjack.draconicascension.enchanter.Enchanters;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.ui.SidePanel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

/**
 * Dev screen export (see {@link ScreenExport}): the Draconic Enchanter screen (#422). There is no world in the export,
 * so the enchantment rows are fixed ({@link EnchanterView#fixed}): a Chaotic one with a diamond sword (Sharpness V to
 * VII), a Draconic one with a sword and a book to merge, a Wyvern one with no item, and the Settings and Info windows.
 * Default config numbers.
 */
public final class EnchanterShots {
    private EnchanterShots() {}

    private static final BlockPos POS = new BlockPos(96, 64, -280);

    private static final EnchanterView.Pick SHARPNESS = new EnchanterView.Pick("minecraft:sharpness",
            Component.translatable("enchantment.minecraft.sharpness"), 5, 7, 5, 1);
    private static final EnchanterView.Pick SHARPNESS_D = new EnchanterView.Pick("minecraft:sharpness",
            Component.translatable("enchantment.minecraft.sharpness"), 3, 6, 5, 1);
    private static final EnchanterView.Pick UNBREAKING = new EnchanterView.Pick("minecraft:unbreaking",
            Component.translatable("enchantment.minecraft.unbreaking"), 0, 4, 3, 2);

    public static List<Shot> shots() {
        List<Shot> list = new ArrayList<>();
        list.add(new Shot("enchanter_chaotic", () -> screen(EnchanterLogic.CHAOTIC, new ItemStack(Items.DIAMOND_SWORD), ItemStack.EMPTY, 0.6,
                EnchanterView.fixed(List.of(SHARPNESS, UNBREAKING), null)), s -> {}));
        EnchanterLogic.Tuning u = EnchanterLogic.Tuning.DEFAULT;
        list.add(new Shot("enchanter_merge", () -> screen(EnchanterLogic.DRACONIC, new ItemStack(Items.DIAMOND_SWORD), new ItemStack(Items.ENCHANTED_BOOK), 0.4,
                EnchanterView.fixed(List.of(SHARPNESS_D, UNBREAKING), new EnchanterView.MergeView(2, 1,
                        EnchanterLogic.mergeCost(u, 3, 4, 5, 1).plus(EnchanterLogic.mergeCost(u, 0, 2, 3, 2))))), s -> {}));
        list.add(new Shot("enchanter_empty", () -> screen(EnchanterLogic.WYVERN, ItemStack.EMPTY, ItemStack.EMPTY, 0.1,
                EnchanterView.fixed(List.of(), null)), s -> {}));
        for (String w : new String[]{"settings", "info"})
            list.add(new Shot("enchanter_" + w, SidePanel.exportOpen(w, () -> screen(EnchanterLogic.CHAOTIC, new ItemStack(Items.DIAMOND_SWORD),
                    ItemStack.EMPTY, 0.6, EnchanterView.fixed(List.of(SHARPNESS, UNBREAKING), null))), s -> {}));
        return list;
    }

    private static Screen screen(int t, ItemStack item, ItemStack book, double full, EnchanterView.Source view) {
        var block = Enchanters.BLOCK_LIST.get(t).get();
        EnchanterTile tile = new EnchanterTile(POS, block.defaultBlockState()) {
            @Override
            public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}
        };
        tile.items.setStackInSlot(EnchanterTile.TARGET_SLOT, item);
        tile.items.setStackInSlot(EnchanterTile.BOOK_SLOT, book);
        tile.opStorage.modifyEnergyStored(Math.round(tile.opStorage.getMaxOPStored() * full));
        Inventory inv = ScreenExport.noPlayerInventory();
        return new EnchanterScreen.Screen(new EnchanterMenu(0, inv, tile), inv, block.getName(), view);
    }
}
