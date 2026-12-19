package dev.restjack.draconicascension.enchanter.client;

import codechicken.lib.data.MCDataOutput;
import dev.restjack.draconicascension.MachineSides;
import dev.restjack.draconicascension.enchanter.EnchanterJob;
import dev.restjack.draconicascension.enchanter.EnchanterLibrary;
import dev.restjack.draconicascension.enchanter.EnchanterLogic;
import dev.restjack.draconicascension.enchanter.EnchanterMenu;
import dev.restjack.draconicascension.enchanter.EnchanterQueue;
import dev.restjack.draconicascension.enchanter.EnchanterTile;
import dev.restjack.draconicascension.enchanter.Enchanters;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SidesPopup;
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
 * #433: the drop-down list open on the Chaotic one (grey rows: Smite and Bane of Arthropods clash with Sharpness,
 * Mending is treasure), and the same with "sh" typed in its search box. #434: a job running (Sharpness VII on the
 * Chaotic one, 40% paid: the Cancel button and the progress bar), and the library view (all, then "Fits item" on with
 * the sword in). #465: the automation parts (#435): the Settings job list filled, the Add picker, the Sides window, and
 * Auto working with an item in the output slot. #602: the Drake one with a sword that has 3 enchantments (its list open:
 * the new ones grey, "item full") and its Info window. Default config numbers.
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

    /** #433: what a Chaotic Enchanter offers a diamond sword with Sharpness V (vanilla anvil costs), usable ones first. */
    private static final List<EnchanterView.Pick> SWORD_LIST = List.of(
            pick("fire_aspect", 0, 4, 2, 4, null), pick("knockback", 0, 4, 2, 2, null), pick("looting", 0, 3, 3, 4, null),
            SHARPNESS, pick("sweeping_edge", 0, 5, 3, 4, null), pick("unbreaking", 0, 5, 3, 2, null),
            pick("bane_of_arthropods", 0, 7, 5, 2, "conflict"), pick("mending", 0, 1, 1, 4, "not_offered"),
            pick("smite", 0, 7, 5, 2, "conflict"));

    /**
     * #602: what a Drake Enchanter offers an iron sword with Sharpness III, Unbreaking II and Looting I (3 enchantments,
     * its limit): the three on it can still be raised; the rest are grey ("item full"), Smite and Bane still clash.
     */
    private static final List<EnchanterView.Pick> DRAKE_LIST = List.of(
            pick("looting", 1, 3, 3, 4, null), pick("sharpness", 3, 5, 5, 1, null), pick("unbreaking", 2, 3, 3, 2, null),
            pick("bane_of_arthropods", 0, 5, 5, 2, "conflict"), pick("fire_aspect", 0, 2, 2, 4, "too_many"),
            pick("knockback", 0, 2, 2, 2, "too_many"), pick("mending", 0, 1, 1, 4, "not_offered"), pick("smite", 0, 5, 5, 2, "conflict"),
            pick("sweeping_edge", 0, 3, 3, 4, "too_many"));

    /**
     * #434: the library view's rows: the vanilla enchantments (curses left out) by name, with what a Chaotic Enchanter
     * that has read a few books knows, and whether a diamond sword can hold each. Ids, max level and anvil cost.
     */
    private static final String[][] VANILLA = {
            {"aqua_affinity", "1", "4", ""}, {"bane_of_arthropods", "5", "2", "s"}, {"binding_curse", "", "", ""},
            {"blast_protection", "4", "4", ""}, {"breach", "4", "4", ""}, {"channeling", "1", "8", ""}, {"density", "5", "2", ""},
            {"depth_strider", "3", "4", ""}, {"efficiency", "5", "1", ""}, {"feather_falling", "4", "2", ""},
            {"fire_aspect", "2", "4", "s"}, {"fire_protection", "4", "2", ""}, {"flame", "1", "4", ""}, {"fortune", "3", "4", ""},
            {"frost_walker", "2", "4", ""}, {"impaling", "5", "4", ""}, {"infinity", "1", "8", ""}, {"knockback", "2", "2", "s"},
            {"looting", "3", "4", "s"}, {"loyalty", "3", "1", ""}, {"luck_of_the_sea", "3", "4", ""}, {"lure", "3", "4", ""},
            {"mending", "1", "4", "s"}, {"multishot", "1", "4", ""}, {"piercing", "4", "1", ""}, {"power", "5", "1", ""},
            {"projectile_protection", "4", "2", ""}, {"protection", "4", "1", ""}, {"punch", "2", "4", ""},
            {"quick_charge", "3", "2", ""}, {"respiration", "3", "4", ""}, {"riptide", "3", "4", ""}, {"sharpness", "5", "1", "s"},
            {"silk_touch", "1", "8", ""}, {"smite", "5", "2", "s"}, {"soul_speed", "3", "8", ""}, {"sweeping_edge", "3", "4", "s"},
            {"swift_sneak", "3", "8", ""}, {"thorns", "3", "8", ""}, {"unbreaking", "3", "2", "s"}, {"vanishing_curse", "", "", ""},
            {"wind_burst", "3", "4", ""}};
    private static final EnchanterLibrary KNOWN = EnchanterLibrary.of(java.util.Map.of("minecraft:sharpness", 5, "minecraft:unbreaking", 3,
            "minecraft:efficiency", 5, "minecraft:protection", 4, "minecraft:looting", 3, "minecraft:fire_aspect", 2, "minecraft:mending", 1,
            "minecraft:feather_falling", 4, "minecraft:silk_touch", 1));

    private static List<EnchanterView.LibraryRow> libraryRows() {
        List<EnchanterView.LibraryRow> out = new ArrayList<>();
        for (String[] v : VANILLA) {
            if (v[1].isEmpty()) continue; // curses are left out
            String id = "minecraft:" + v[0];
            out.add(new EnchanterView.LibraryRow(id, Component.translatable("enchantment.minecraft." + v[0]), KNOWN.level(id), "s".equals(v[3]),
                    Integer.parseInt(v[1]), Integer.parseInt(v[2])));
        }
        out.sort(java.util.Comparator.comparing(r -> r.name().getString()));
        return out;
    }

    private static EnchanterView.Pick pick(String path, int current, int cap, int vanillaMax, int weight, String why) {
        return new EnchanterView.Pick("minecraft:" + path, Component.translatable("enchantment.minecraft." + path), current, cap, vanillaMax,
                weight, why, "conflict".equals(why) ? Component.translatable("enchantment.minecraft.sharpness") : null);
    }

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
        list.add(new Shot("enchanter_picker", () -> screen(EnchanterLogic.CHAOTIC, new ItemStack(Items.DIAMOND_SWORD), ItemStack.EMPTY, 0.6,
                EnchanterView.fixed(SWORD_LIST, null)), s -> ((EnchanterScreen.Screen) s).exportPicker("")));
        list.add(new Shot("enchanter_picker_search", () -> screen(EnchanterLogic.CHAOTIC, new ItemStack(Items.DIAMOND_SWORD), ItemStack.EMPTY, 0.6,
                EnchanterView.fixed(SWORD_LIST, null)), s -> ((EnchanterScreen.Screen) s).exportPicker("sh")));
        // #434: a job running, 40% paid (Sharpness VI to VII on Chaotic), and the library view
        EnchanterView.Pick sharpVi = new EnchanterView.Pick("minecraft:sharpness", Component.translatable("enchantment.minecraft.sharpness"), 6, 7, 5, 1,
                null, null, 5);
        long vii = EnchanterLogic.enchantCost(u, 6, 7, 5, 1, 5, 1).op();
        list.add(new Shot("enchanter_working", () -> {
            Screen sc = screen(EnchanterLogic.CHAOTIC, new ItemStack(Items.DIAMOND_SWORD), ItemStack.EMPTY, 0.3,
                    EnchanterView.fixed(List.of(sharpVi, UNBREAKING), null, libraryRows()));
            ((EnchanterScreen.Screen) sc).getMenu().tile.setJob(new EnchanterJob(EnchanterJob.ENCHANT, "minecraft:sharpness", 7, vii, vii * 2 / 5, 0));
            return sc;
        }, s -> {}));
        list.add(new Shot("enchanter_library", () -> screen(EnchanterLogic.CHAOTIC, new ItemStack(Items.DIAMOND_SWORD), ItemStack.EMPTY, 0.6,
                EnchanterView.fixed(SWORD_LIST, null, libraryRows())), s -> ((EnchanterScreen.Screen) s).exportLibrary(false)));
        list.add(new Shot("enchanter_library_fits", () -> screen(EnchanterLogic.CHAOTIC, new ItemStack(Items.DIAMOND_SWORD), ItemStack.EMPTY, 0.6,
                EnchanterView.fixed(SWORD_LIST, null, libraryRows())), s -> ((EnchanterScreen.Screen) s).exportLibrary(true)));
        // #465: the automation parts (#435): the job list in Settings (Smite greyed: not learned), the Add picker open on
        // it, the Sides window (top In, bottom Out), and Auto on and working with a finished item waiting in the output slot
        list.add(new Shot("enchanter_jobs", SidePanel.exportOpen("settings", EnchanterShots::jobs), s -> {}));
        list.add(new Shot("enchanter_jobs_add", SidePanel.exportOpen("settings", EnchanterShots::jobs), s -> ((EnchanterScreen.Screen) s).exportAdd()));
        list.add(new Shot("enchanter_sides", SidesPopup.exportOpen(() -> screen(EnchanterLogic.DRACONIC, new ItemStack(Items.DIAMOND_SWORD),
                ItemStack.EMPTY, 0.6, EnchanterView.fixed(List.of(SHARPNESS, UNBREAKING), null, libraryRows()), tile -> tile.sides.set(SIDES))), s -> {}));
        list.add(new Shot("enchanter_auto", () -> screen(EnchanterLogic.CHAOTIC, new ItemStack(Items.DIAMOND_SWORD), ItemStack.EMPTY, 0.5,
                EnchanterView.fixed(List.of(sharpVi, UNBREAKING), null, libraryRows()), tile -> {
                    tile.setQueue(JOBS);
                    tile.auto.set(true);
                    tile.items.setStackInSlot(EnchanterTile.OUTPUT_SLOT, new ItemStack(Items.DIAMOND_PICKAXE));
                    tile.outDone.set(true);
                    tile.setJob(new EnchanterJob(EnchanterJob.ENCHANT, "minecraft:sharpness", 7, vii, vii * 3 / 5, 0));
                }), s -> {}));
        // #602: the Drake Enchanter, its list open on a sword that has its 3 enchantments, and its Info window
        list.add(new Shot("enchanter_drake", () -> screen(EnchanterLogic.DRAKE, new ItemStack(Items.IRON_SWORD), ItemStack.EMPTY, 0.6,
                EnchanterView.fixed(DRAKE_LIST, null), tile -> tile.setLibrary(EnchanterLibrary.EMPTY)), s -> ((EnchanterScreen.Screen) s).exportPicker("")));
        list.add(new Shot("enchanter_drake_info", SidePanel.exportOpen("info", () -> screen(EnchanterLogic.DRAKE, new ItemStack(Items.IRON_SWORD),
                ItemStack.EMPTY, 0.6, EnchanterView.fixed(DRAKE_LIST, null), tile -> tile.setLibrary(EnchanterLibrary.EMPTY))), s -> {}));
        return list;
    }

    /** #465: a job list of three: Sharpness V and Unbreaking III (learned), Smite V (not learned, so greyed). */
    private static final EnchanterQueue JOBS = EnchanterQueue.of(List.of(new EnchanterQueue.Entry("minecraft:sharpness", 5),
            new EnchanterQueue.Entry("minecraft:unbreaking", 3), new EnchanterQueue.Entry("minecraft:smite", 5)));
    /** #465: the Sides window's setting: top In, bottom Out, the rest Off. */
    private static final int SIDES = MachineSides.with(MachineSides.with(MachineSides.ALL_OFF, 1, MachineSides.IN), 0, MachineSides.OUT);

    /** #465: a Chaotic Enchanter with a sword in, Auto on and the job list filled. */
    private static Screen jobs() {
        return screen(EnchanterLogic.CHAOTIC, new ItemStack(Items.DIAMOND_SWORD), ItemStack.EMPTY, 0.6,
                EnchanterView.fixed(SWORD_LIST, null, libraryRows()), tile -> {
                    tile.setQueue(JOBS);
                    tile.auto.set(true);
                });
    }

    private static Screen screen(int t, ItemStack item, ItemStack book, double full, EnchanterView.Source view) {
        return screen(t, item, book, full, view, tile -> {});
    }

    private static Screen screen(int t, ItemStack item, ItemStack book, double full, EnchanterView.Source view, Consumer<EnchanterTile> set) {
        var block = Enchanters.BLOCK_LIST.get(t).get();
        EnchanterTile tile = new EnchanterTile(POS, block.defaultBlockState()) {
            @Override
            public void sendPacketToServer(Consumer<MCDataOutput> writer, int id) {}
        };
        tile.items.setStackInSlot(EnchanterTile.TARGET_SLOT, item);
        tile.items.setStackInSlot(EnchanterTile.BOOK_SLOT, book);
        tile.opStorage.modifyEnergyStored(Math.round(tile.opStorage.getMaxOPStored() * full));
        tile.setLibrary(KNOWN);
        set.accept(tile);
        Inventory inv = ScreenExport.noPlayerInventory();
        return new EnchanterScreen.Screen(new EnchanterMenu(0, inv, tile), inv, block.getName(), view);
    }
}
