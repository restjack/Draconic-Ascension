package dev.restjack.draconicascension.vault.client;

import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.vault.VaultLogic;
import dev.restjack.draconicascension.vault.VaultMenu;
import dev.restjack.draconicascension.vault.VaultSearch;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.transfer.item.ItemResource;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Dev screen export (see {@link ScreenExport}): the Rift Vault screen on sample channels. It runs at the title screen,
 * with no world and no server: the menu is built from the open packet's bytes ({@link VaultMenu#sample}), and only items
 * whose data components are bound are used (an item that isn't is left out, so a shot never fails on it).
 */
public final class VaultShots {
    private VaultShots() {}

    private static final UUID CHANNEL = new UUID(0x5241_4654_5641_554CL, 0x1L);

    public static List<Shot> shots() {
        return List.of(
                new Shot("rift_vault_drake", () -> screen(VaultLogic.DRAKE, true, false), s -> {}),
                new Shot("rift_vault_wyvern", () -> screen(VaultLogic.WYVERN, true, false), s -> {}),
                new Shot("rift_vault_draconic", () -> screen(VaultLogic.DRACONIC, true, false), s -> {}),
                new Shot("rift_vault_chaotic", () -> screen(VaultLogic.CHAOTIC, true, false), s -> {}),
                // the fallback: laid out for a 480 x 270 window (GUI scale 4 at 1080p), so Chaotic drops to 15 columns and scrolls
                new Shot("rift_vault_chaotic_small", () -> small(screen(VaultLogic.CHAOTIC, true, false)), s -> {}),
                new Shot("rift_vault_search", () -> screen(VaultLogic.WYVERN, true, false, s -> query(s, "@minecraft #logs")), s -> {}),
                new Shot("rift_vault_craft", () -> screen(VaultLogic.DRACONIC, true, false, VaultShots::craft), s -> {}),
                new Shot("rift_vault_settings", () -> screen(VaultLogic.DRACONIC, true, true), s -> {}),
                new Shot("rift_vault_whitelist", () -> screen(VaultLogic.DRACONIC, true, true, VaultShots::whitelist), s -> {}),
                new Shot("rift_vault_remote", () -> screen(VaultLogic.WYVERN, false, true), s -> {}),
                // run 2e: the channel box hidden (narrower), with the crafting 3x3 (the window widens to fit it), and the settings tab
                new Shot("rift_vault_no_info", () -> screen(VaultLogic.DRAKE, true, false, VaultShots::noInfo), s -> {}),
                new Shot("rift_vault_no_info_chaotic", () -> screen(VaultLogic.CHAOTIC, true, false, VaultShots::noInfo), s -> {}),
                new Shot("rift_vault_no_info_craft", () -> screen(VaultLogic.DRAKE, true, false, s -> {
                    noInfo(s);
                    craft(s);
                }), s -> {}),
                new Shot("rift_vault_no_info_settings", () -> screen(VaultLogic.DRAKE, true, true, VaultShots::noInfo), s -> {}));
    }

    /** An item only when its components are bound (always in a world; at the title screen only after ScreenExport binds them). */
    private static ItemStack item(Item item, int count) {
        return item.builtInRegistryHolder().areComponentsBound() ? new ItemStack(item, count) : ItemStack.EMPTY;
    }

    private static VaultScreen.Screen screen(int tier, boolean atBlock, boolean settings) {
        return screen(tier, atBlock, settings, s -> {});
    }

    private static VaultScreen.Screen screen(int tier, boolean atBlock, boolean settings, java.util.function.Consumer<VaultScreen.Screen> extra) {
        int slots = VaultLogic.DEFAULT_SLOTS[tier], mult = VaultLogic.DEFAULT_MULTIPLIER[tier];
        Item[] kinds = {Items.COBBLESTONE, Items.STONE, Items.OAK_LOG, Items.BIRCH_LOG, Items.SPRUCE_LOG, Items.IRON_INGOT, Items.GOLD_INGOT,
                Items.DIAMOND, Items.REDSTONE, Items.COAL, Items.ENDER_PEARL, Items.GLASS, Items.TORCH, Items.BREAD, Items.DIAMOND_SWORD,
                Items.OAK_PLANKS, Items.STICK, Items.LAPIS_LAZULI, Items.QUARTZ, Items.AMETHYST_SHARD};
        int filled = Math.min(slots, tier == VaultLogic.CHAOTIC ? 140 : slots * 2 / 3);
        int used = 0;
        long total = 0;
        List<ItemStack> content = new ArrayList<>();
        for (int i = 0; i < filled; i++) {
            Item k = kinds[(i * 7 + i / 5) % kinds.length];
            int cap = k == Items.DIAMOND_SWORD ? 1 : k == Items.ENDER_PEARL ? 16 * mult : 64 * mult;
            int count = Math.max(1, (int) (cap * (0.25 + 0.75 * ((i * 37) % 100) / 100.0)));
            ItemStack st = item(k, count);
            content.add(st);
            if (!st.isEmpty()) {
                used++;
                total += count;
            }
        }
        int[] sides = {VaultLogic.EXTRACT, VaultLogic.INSERT, VaultLogic.BOTH, VaultLogic.BOTH, VaultLogic.OFF, VaultLogic.BOTH};
        VaultMenu.View view = new VaultMenu.View(1, 14, 11, 1, "Base storage", "Dragon Riders", tier, slots, used, total, sides, dev.restjack.draconicascension.vault.VaultSides.NORTH,
                true, "Builder", true, false, false, false);
        Inventory inv = ScreenExport.noPlayerInventory();
        VaultMenu menu = VaultMenu.sample(inv, CHANNEL, slots, mult, tier, atBlock, view);
        for (int i = 0; i < content.size(); i++) if (!content.get(i).isEmpty()) menu.vault.getSlot(i).set(content.get(i));
        // two kept slots (one empty, showing its ghost) and a no-sort slot
        ItemStack pearl = item(Items.ENDER_PEARL, 1);
        if (!pearl.isEmpty() && filled + 1 < slots) menu.sampleSlotSettings(filled + 1, ItemResource.of(pearl), false);
        if (!content.isEmpty() && !content.get(0).isEmpty()) menu.sampleSlotSettings(0, ItemResource.of(content.get(0)), false);
        if (content.size() > 3) menu.sampleSlotSettings(3, null, true);
        Component title = Component.literal("Base storage");
        VaultScreen.Screen s = new VaultScreen.Screen(menu, inv, title);
        if (settings) {
            ScreenExport.setField(provider(s), VaultScreen.class, "settings", true);
            menu.gridHidden = true;
        }
        extra.accept(s);
        return s;
    }

    /** Lays the screen out for a small window (ScreenExport builds it after this). */
    private static VaultScreen.Screen small(VaultScreen.Screen s) {
        ScreenExport.setField(provider(s), VaultScreen.class, "forcedScreen", new int[]{480, 270});
        s.getMenu().scroll = 2;
        return s;
    }

    private static Object provider(VaultScreen.Screen s) {
        return ScreenExport.getField(s.getModularGui(), ModularGui.class, "provider");
    }

    private static void query(VaultScreen.Screen s, String q) {
        Object p = provider(s);
        ScreenExport.setField(p, VaultScreen.class, "query", q);
        ScreenExport.setField(p, VaultScreen.class, "parsed", VaultSearch.parse(q));
    }

    /** The crafting grid with planks in it and sticks in the result. Set straight on the containers (no server). */
    private static void craft(VaultScreen.Screen s) {
        ScreenExport.setField(provider(s), VaultScreen.class, "craft", true);
        VaultMenu m = s.getMenu();
        m.craftShown = true;
        ItemStack plank = item(Items.OAK_PLANKS, 1);
        if (!plank.isEmpty()) {
            m.craftSlots.setItem(1, plank.copy());
            m.craftSlots.setItem(4, plank.copy());
        }
        ItemStack sticks = item(Items.STICK, 4);
        if (!sticks.isEmpty()) m.resultSlots.setItem(0, sticks);
    }

    /** The channel box hidden for this screen only (the player's setting is not touched). */
    private static void noInfo(VaultScreen.Screen s) {
        ScreenExport.setField(provider(s), VaultScreen.class, "info", false);
    }

    private static void whitelist(VaultScreen.Screen s) {
        ScreenExport.setField(provider(s), VaultScreen.class, "whitelistView", true);
        s.getMenu().filter = new dev.restjack.draconicascension.vault.VaultFilter(false,
                List.of("minecraft:cobblestone", "minecraft:oak_log", "minecraft:iron_ingot", "minecraft:diamond", "minecraft:redstone"),
                List.of("#c:ores", "@minecraft"));
    }
}
