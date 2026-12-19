package dev.restjack.draconicascension.disenchanter.client;

import codechicken.lib.data.MCDataOutput;
import dev.restjack.draconicascension.MachineSides;
import dev.restjack.draconicascension.disenchanter.DisenchantLogic;
import dev.restjack.draconicascension.disenchanter.DisenchanterMenu;
import dev.restjack.draconicascension.disenchanter.DisenchanterTile;
import dev.restjack.draconicascension.disenchanter.Disenchanters;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SidesPopup;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.disenchanter.DisenchantLogic.State;

/**
 * Dev screen export (see {@link ScreenExport}): the Disenchanter screen (#499 step 1), one shot per tier, one empty,
 * the pick list open, the Sides window, and its Settings and Info windows. #602: the Drake one (one tier shot; "Next one"
 * picked, Pull takes one book), its pick list ("Next one" first) and its Info window (Split level off). Default config numbers. The enchantments
 * come from the vanilla registry lookup (the export has no world), so curses show as plain enchantments here.
 */
public final class DisenchanterShots {
    private DisenchanterShots() {}

    private static final BlockPos POS = new BlockPos(124, 64, -340);
    private static HolderLookup.RegistryLookup<Enchantment> enchantments;

    public static List<Shot> shots() {
        List<Shot> list = new ArrayList<>();
        for (int t = 0; t < DisenchantLogic.TIERS; t++) {
            int tier = t;
            list.add(new Shot("disenchanter_" + DisenchantLogic.TIER_NAMES[t], () -> screen(tier, true), s -> {}));
        }
        list.add(new Shot("disenchanter_empty", () -> screen(DisenchantLogic.WYVERN, false), s -> {}));
        list.add(new Shot("disenchanter_picker", () -> screen(DisenchantLogic.WYVERN, true), s -> ((DisenchanterScreen.Screen) s).exportPicker()));
        list.add(new Shot("disenchanter_sides", SidesPopup.exportOpen(() -> screen(DisenchantLogic.DRACONIC, true)), s -> {}));
        // #499 step 2: the book splitter, Drop level, Split level's pick list
        list.add(new Shot("disenchanter_book_split", () -> modeScreen(DisenchantLogic.DRACONIC, DisenchantLogic.Mode.PULL, true), s -> {}));
        list.add(new Shot("disenchanter_drop", () -> modeScreen(DisenchantLogic.CHAOTIC, DisenchantLogic.Mode.DROP, false), s -> {}));
        list.add(new Shot("disenchanter_split_picker", () -> modeScreen(DisenchantLogic.WYVERN, DisenchantLogic.Mode.SPLIT, false),
                s -> ((DisenchanterScreen.Screen) s).exportPicker()));
        for (String w : new String[]{"settings", "info"})
            list.add(new Shot("disenchanter_" + w, SidePanel.exportOpen(w, () -> screen(DisenchantLogic.CHAOTIC, true)), s -> {}));
        // #499 step 3: the block's filter and Feed Enchanter in Settings
        list.add(new Shot("disenchanter_filter", SidePanel.exportOpen("settings", DisenchanterShots::filterScreen), s -> {}));
        // #602: the Drake one's pick list and Info window
        list.add(new Shot("disenchanter_drake_picker", () -> screen(DisenchantLogic.DRAKE, true), s -> ((DisenchanterScreen.Screen) s).exportPicker()));
        list.add(new Shot("disenchanter_drake_info", SidePanel.exportOpen("info", () -> screen(DisenchantLogic.DRAKE, true)), s -> {}));
        return list;
    }

    private static Holder<Enchantment> ench(ResourceKey<Enchantment> key) {
        if (enchantments == null)
            enchantments = net.minecraft.data.registries.VanillaRegistries.createLookup().lookupOrThrow(Registries.ENCHANTMENT);
        return enchantments.getOrThrow(key);
    }

    /**
     * Drake (#602) and Wyvern: a diamond sword with Sharpness V, Unbreaking III and Looting II, All ("Next one" on the
     * Drake) picked, ready. Draconic: the same,
     * Sharpness picked, out of plain books (some sides set, for the Sides window). Chaotic: Auto on, a pulled sword in
     * the item output and three books in the book outputs.
     */
    private static Screen screen(int t, boolean item) {
        DisenchanterTile tile = tile(t);
        if (item) {
            ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
            ItemEnchantments.Mutable m = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
            m.set(ench(Enchantments.SHARPNESS), 5);
            m.set(ench(Enchantments.UNBREAKING), 3);
            m.set(ench(Enchantments.LOOTING), 2);
            State st = t <= DisenchantLogic.WYVERN ? State.READY : t == DisenchantLogic.DRACONIC ? State.NO_BOOKS : State.EMPTY;
            if (t == DisenchantLogic.CHAOTIC) {
                tile.items.setStackInSlot(DisenchanterTile.SLOT_OUT, s);
                tile.outPulled.set(true);
                tile.auto.set(true);
                int i = 0;
                for (var e : m.toImmutable().entrySet())
                    tile.items.setStackInSlot(DisenchanterTile.SLOT_BOOK_OUT + i++, DisenchanterTile.book(e.getKey(), e.getIntValue()));
            } else {
                s.set(DataComponents.ENCHANTMENTS, m.toImmutable());
                tile.items.setStackInSlot(DisenchanterTile.SLOT_IN, s);
            }
            if (t == DisenchantLogic.DRACONIC) {
                tile.target.set("minecraft:sharpness");
                int sides = MachineSides.with(MachineSides.ALL_BOTH, 1, MachineSides.IN); // top In
                sides = MachineSides.with(sides, 0, MachineSides.OUT); // bottom Out
                tile.sides.set(MachineSides.with(sides, 2, MachineSides.OFF)); // north Off
            } else {
                tile.items.setStackInSlot(DisenchanterTile.SLOT_BOOKS, new ItemStack(Items.BOOK, 24));
            }
            tile.state.set((byte) st.ordinal());
            tile.energy.modifyEnergyStored(tile.energy.getMaxOPStored() * 3 / 5);
        }
        return open(tile);
    }

    /**
     * #499 step 2: {@code mode} picked, ready, 24 plain books. {@code book}: an enchanted book with Sharpness V,
     * Unbreaking III and Looting II in the item slot; else a sword with Sharpness V and Looting I (Looting greys out in
     * Split level).
     */
    private static Screen modeScreen(int t, DisenchantLogic.Mode mode, boolean book) {
        DisenchanterTile tile = tile(t);
        ItemEnchantments.Mutable m = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        m.set(ench(Enchantments.SHARPNESS), 5);
        if (book) m.set(ench(Enchantments.UNBREAKING), 3);
        m.set(ench(Enchantments.LOOTING), book ? 2 : 1);
        ItemStack s = new ItemStack(book ? Items.ENCHANTED_BOOK : Items.DIAMOND_SWORD);
        s.set(book ? DataComponents.STORED_ENCHANTMENTS : DataComponents.ENCHANTMENTS, m.toImmutable());
        tile.items.setStackInSlot(DisenchanterTile.SLOT_IN, s);
        tile.items.setStackInSlot(DisenchanterTile.SLOT_BOOKS, new ItemStack(Items.BOOK, 24));
        tile.mode.set((byte) mode.ordinal());
        tile.state.set((byte) State.READY.ordinal());
        tile.energy.modifyEnergyStored(tile.energy.getMaxOPStored() * 3 / 5);
        return open(tile);
    }

    /**
     * #499 step 3: the Draconic one's Settings: Skip curses on, Mending and Unbreaking on the keep list, Mending picked
     * (Keep on), Feed Enchanter on; a sword with Sharpness V, Unbreaking III and Mending in the item slot.
     */
    private static Screen filterScreen() {
        DisenchanterTile tile = tile(DisenchantLogic.DRACONIC);
        ItemEnchantments.Mutable m = new ItemEnchantments.Mutable(ItemEnchantments.EMPTY);
        m.set(ench(Enchantments.SHARPNESS), 5);
        m.set(ench(Enchantments.UNBREAKING), 3);
        m.set(ench(Enchantments.MENDING), 1);
        ItemStack s = new ItemStack(Items.DIAMOND_SWORD);
        s.set(DataComponents.ENCHANTMENTS, m.toImmutable());
        tile.items.setStackInSlot(DisenchanterTile.SLOT_IN, s);
        tile.items.setStackInSlot(DisenchanterTile.SLOT_BOOKS, new ItemStack(Items.BOOK, 24));
        tile.target.set("minecraft:mending");
        tile.filter.set(new DisenchantLogic.Filter(true, List.of("minecraft:mending", "minecraft:unbreaking")).encode());
        tile.feed.set(true);
        tile.state.set((byte) State.REFUSED.ordinal());
        tile.energy.modifyEnergyStored(tile.energy.getMaxOPStored() * 3 / 5);
        return open(tile);
    }

    private static DisenchanterTile tile(int t) {
        return new DisenchanterTile(POS, Disenchanters.BLOCK_LIST.get(t).get().defaultBlockState()) {
            @Override
            public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}
        };
    }

    private static Screen open(DisenchanterTile tile) {
        Inventory inv = ScreenExport.noPlayerInventory();
        return new DisenchanterScreen.Screen(new DisenchanterMenu(0, inv, tile), inv, tile.getBlockState().getBlock().getName());
    }
}
