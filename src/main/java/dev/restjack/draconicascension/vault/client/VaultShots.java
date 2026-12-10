package dev.restjack.draconicascension.vault.client;

import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.vault.VaultLogic;
import dev.restjack.draconicascension.vault.VaultMenu;
import dev.restjack.draconicascension.vault.VaultFilter;
import dev.restjack.draconicascension.vault.VaultNetwork;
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

    /**
     * #281: the search shot's query: a mod part and a word, so the sample's logs show bright and the rest dimmed. No
     * {@code #tag} part: tags come from the server's data, so at the title screen (no world) a tag matches nothing and
     * the shot showed "0 found" with every slot dimmed. Short, so it shows in full next to the "N found" count.
     */
    public static final String SEARCH = "@mine log";

    private static final UUID CHANNEL = new UUID(0x5241_4654_5641_554CL, 0x1L);

    public static List<Shot> shots() {
        return List.of(
                new Shot("rift_vault_drake", () -> screen(VaultLogic.DRAKE, true, false), s -> {}),
                new Shot("rift_vault_wyvern", () -> screen(VaultLogic.WYVERN, true, false), s -> {}),
                new Shot("rift_vault_draconic", () -> screen(VaultLogic.DRACONIC, true, false), s -> {}),
                new Shot("rift_vault_chaotic", () -> screen(VaultLogic.CHAOTIC, true, false), s -> {}),
                // the fallback: laid out for a 480 x 270 window (GUI scale 4 at 1080p), so Chaotic drops to 15 columns and scrolls
                new Shot("rift_vault_chaotic_small", () -> small(screen(VaultLogic.CHAOTIC, true, false)), s -> {}),
                new Shot("rift_vault_search", () -> screen(VaultLogic.WYVERN, true, false, s -> s.vault().setQuery(SEARCH)), s -> {}),
                new Shot("rift_vault_craft", () -> screen(VaultLogic.DRACONIC, true, false, VaultShots::craft), s -> {}),
                // run 2f: the sort menu, pin mode with a pop-up, the settings page at the top, the middle and the bottom
                new Shot("rift_vault_sort_menu", () -> screen(VaultLogic.DRACONIC, true, false, s -> s.vault().sortMenu = true), s -> {}),
                new Shot("rift_vault_pin_toast", () -> screen(VaultLogic.WYVERN, true, false, s -> {
                    s.vault().pinMode = true;
                    s.vault().show(Component.literal("Click vault slots to pin them: Sort and pipes leave them alone"));
                }), s -> {}),
                new Shot("rift_vault_settings", () -> screen(VaultLogic.DRACONIC, true, true), s -> {}),
                new Shot("rift_vault_settings_filter", () -> screen(VaultLogic.DRACONIC, true, true, VaultShots::filter), s -> scrollSettings((VaultScreen.Screen) s, 0.55)),
                new Shot("rift_vault_settings_end", () -> screen(VaultLogic.CHAOTIC, true, true, VaultShots::filter), s -> scrollSettings((VaultScreen.Screen) s, 1)),
                new Shot("rift_vault_settings_drake", () -> screen(VaultLogic.DRAKE, true, true), s -> {}),
                new Shot("rift_vault_remote", () -> screen(VaultLogic.WYVERN, false, true), s -> {}),
                // #296: the same page scrolled to its Screen card, so the "Channel name in title" row shows (#207)
                new Shot("rift_vault_remote_title", () -> screen(VaultLogic.WYVERN, false, true), s -> ((VaultScreen.Screen) s).vault().settingsPage().exportShowCard("card.screen")),
                // #196: the card panels and the Tablet / Terminal list
                new Shot("rift_vault_settings_void", () -> screen(VaultLogic.DRACONIC, true, true, VaultShots::cards), s -> openCard((VaultScreen.Screen) s, 0)),
                new Shot("rift_vault_settings_push", () -> screen(VaultLogic.DRACONIC, true, true, VaultShots::cards), s -> openCard((VaultScreen.Screen) s, 1)),
                // #178: the card on Cable, with the "cable or crystal" hint
                new Shot("rift_vault_settings_push_cable", () -> screen(VaultLogic.DRACONIC, true, true, s -> cards(s, true)), s -> openCard((VaultScreen.Screen) s, 1)),
                new Shot("rift_list_tablet", () -> list(false), s -> {}),
                new Shot("rift_list_terminal", () -> list(true), s -> {}));
    }

    /** Opens card {@code open}'s panel and scrolls to it (after the screen is built). */
    private static void openCard(VaultScreen.Screen s, int open) {
        ScreenExport.setField(s.vault().settingsPage(), VaultSettingsPage.class, "cardOpen", open);
        scrollSettings(s, 0.5);
    }

    /** A Void card and a Push / Pull card in the channel's sockets. */
    private static void cards(VaultScreen.Screen s) {
        cards(s, false);
    }

    /** The same, with the Push / Pull card on Cable power when {@code cable} (#178). */
    private static void cards(VaultScreen.Screen s, boolean cable) {
        ItemStack voidCard = ItemStack.EMPTY, push = ItemStack.EMPTY;
        for (var h : dev.restjack.draconicascension.vault.RiftVaults.CARDS) {
            ItemStack st = item(h.get(), 1);
            var c = dev.restjack.draconicascension.vault.VaultCardItem.card(st);
            if (c == null) continue;
            if (c.kind() == dev.restjack.draconicascension.vault.VaultCards.Kind.VOID) voidCard = st;
            if (c.kind() == dev.restjack.draconicascension.vault.VaultCards.Kind.PUSH_PULL) push = cable
                    ? dev.restjack.draconicascension.vault.VaultCardItem.withPush(st, dev.restjack.draconicascension.vault.VaultPushPull.Setup.DEFAULT
                    .withPower(dev.restjack.draconicascension.vault.VaultPushPull.CABLE))
                    : st;
        }
        List<ItemStack> tray = new ArrayList<>();
        ItemStack dirt = item(Items.DIRT, 64), rot = item(Items.ROTTEN_FLESH, 12);
        if (!dirt.isEmpty()) tray.add(dirt);
        if (!rot.isEmpty()) tray.add(rot);
        s.getMenu().cards = new VaultMenu.Cards(4, List.of(voidCard, push, ItemStack.EMPTY, ItemStack.EMPTY), new boolean[VaultLogic.MAX_CARDS], tray,
                1_234, 1, 42_000, 100_000, true, List.of(new VaultMenu.PowerChannel(new UUID(5, 6), "Main Grid")));
    }

    /** The Vault Tablet's (or the Vault Terminal's) list on sample channels. */
    private static net.minecraft.client.gui.screens.Screen list(boolean terminal) {
        com.google.gson.JsonObject st = new com.google.gson.JsonObject();
        if (terminal) {
            st.addProperty("x", 0);
            st.addProperty("y", 64);
            st.addProperty("z", 0);
            st.addProperty("use", 40);
        } else {
            st.addProperty("t", new UUID(7, 8).toString());
            st.addProperty("paired", 4);
            st.addProperty("max", 8);
            st.addProperty("cost", 2_000);
            st.addProperty("costx", 4);
        }
        st.addProperty("tier", VaultLogic.DRACONIC);
        st.addProperty("op", 640_000);
        st.addProperty("cap", 1_000_000);
        com.google.gson.JsonArray rows = new com.google.gson.JsonArray();
        rows.add(row("a", "Base storage", VaultLogic.CHAOTIC, "personal", "Builder", 812, 1024, 0, 1, 14, 11, true, 0, 12));
        rows.add(row("b", "Mine outpost", VaultLogic.DRACONIC, "team", "Dragon Riders", 140, 256, 1, 4, 2, 9, false, 1, 230));
        rows.add(row("c", "", VaultLogic.WYVERN, "public", "Kai", 54, 54, 3, 3, 3, 5, false, -1, -1));
        rows.add(row("d", "Farm overflow", VaultLogic.DRAKE, "personal", "Builder", 3, 27, 13, 13, 0, 2, false, -1, 60));
        st.add("rows", rows);
        com.google.gson.JsonArray lost = new com.google.gson.JsonArray();
        com.google.gson.JsonObject l = row("e", "Old base", VaultLogic.WYVERN, "personal", "Builder", 20, 54, 1, 2, 3, 1, false, -1, -1);
        l.addProperty("lost", true);
        lost.add(l);
        st.add("lost", lost);
        return new RiftListScreen.Screen(new RiftListScreen(st));
    }

    private static com.google.gson.JsonObject row(String id, String name, int tier, String scope, String owner, long used, long slots,
                                                  int c1, int c2, int c3, long items, boolean fav, int recent, long dist) {
        com.google.gson.JsonObject r = new com.google.gson.JsonObject();
        r.addProperty("c", new UUID(9, id.charAt(0)).toString());
        r.addProperty("name", name);
        r.addProperty("tier", tier);
        r.addProperty("scope", scope);
        r.addProperty("owner", owner);
        r.addProperty("used", used);
        r.addProperty("slots", slots);
        r.addProperty("items", items * 1000);
        r.addProperty("vaults", 1);
        r.addProperty("c1", c1);
        r.addProperty("c2", c2);
        r.addProperty("c3", c3);
        r.addProperty("dim", dist < 0 ? "minecraft:the_nether" : "minecraft:overworld");
        if (dist >= 0) r.addProperty("dist", dist);
        r.addProperty("cost", 2_000);
        if (fav) r.addProperty("fav", true);
        if (recent >= 0) r.addProperty("recent", recent);
        return r;
    }

    /** An item only when its components are bound (always in a world; at the title screen only after ScreenExport binds them). */
    private static ItemStack item(Item item, int count) {
        return item.builtInRegistryHolder().areComponentsBound() ? new ItemStack(item, count) : ItemStack.EMPTY;
    }

    private static VaultScreen.Screen screen(int tier, boolean atBlock, boolean settings) {
        return screen(tier, atBlock, settings, s -> {});
    }

    private static VaultScreen.Screen screen(int tier, boolean atBlock, boolean settings, java.util.function.Consumer<VaultScreen.Screen> extra) {
        int slots = VaultLogic.DEFAULT_SLOTS[tier], mult = VaultLogic.DEFAULT_STACK_CARD[Math.max(0, tier - 1)];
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
        // Front, Back, Left, Right, Top, Bottom
        int[] sides = {VaultLogic.EXTRACT, VaultLogic.INSERT, VaultLogic.BOTH, VaultLogic.INSERT, VaultLogic.INSERT, VaultLogic.OFF};
        VaultMenu.View view = new VaultMenu.View(1, 14, 11, 1, "Base storage", "Dragon Riders", tier, slots, used, total, sides, dev.restjack.draconicascension.vault.VaultSides.NORTH,
                true, "Builder", true, false, false, false, mult, VaultLogic.DEFAULT_CARD_SLOTS[tier], false, false, false);
        Inventory inv = ScreenExport.noPlayerInventory();
        VaultMenu menu = VaultMenu.sample(inv, CHANNEL, slots, mult, tier, atBlock, view);
        for (int i = 0; i < content.size(); i++) if (!content.get(i).isEmpty()) menu.vault.getSlot(i).set(content.get(i));
        // two kept slots (one empty, showing its ghost) and a pinned slot
        ItemStack pearl = item(Items.ENDER_PEARL, 1);
        if (!pearl.isEmpty() && filled + 1 < slots) menu.sampleSlotSettings(filled + 1, ItemResource.of(pearl), false);
        if (!content.isEmpty() && !content.get(0).isEmpty()) menu.sampleSlotSettings(0, ItemResource.of(content.get(0)), false);
        if (content.size() > 3) menu.sampleSlotSettings(3, null, true);
        Component title = Component.literal("Base storage");
        VaultScreen.Screen s = new VaultScreen.Screen(menu, inv, title);
        menu.vaults = List.of(new VaultNetwork.VaultEntry("minecraft:overworld|0|64|0", "", "minecraft:overworld", true, 0, 64, 0, true),
                new VaultNetwork.VaultEntry("minecraft:overworld|100|40|-20", "Mine outpost", "minecraft:overworld", true, 100, 40, -20, true),
                new VaultNetwork.VaultEntry("minecraft:the_nether|8|70|8", "Nether hub", "minecraft:the_nether", true, 8, 70, 8, false));
        menu.viewers = List.of(new VaultNetwork.Viewer(new UUID(1, 2), "Alex"), new VaultNetwork.Viewer(new UUID(3, 4), "Kai"));
        if (settings) {
            s.vault().settings = true;
            menu.gridHidden = true;
        }
        extra.accept(s);
        return s;
    }

    /** Lays the screen out for a small window (ScreenExport builds it after this). */
    private static VaultScreen.Screen small(VaultScreen.Screen s) {
        ScreenExport.setField(s.vault(), VaultScreen.class, "forcedScreen", new int[]{480, 270});
        s.getMenu().scroll = 2;
        return s;
    }

    /** Scrolls the settings page to {@code pos} (0 top, 1 bottom) once the screen is built. */
    private static void scrollSettings(VaultScreen.Screen s, double pos) {
        Object scroll = ScreenExport.getField(s.vault().settingsPage(), VaultSettingsPage.class, "scroll");
        ((com.brandon3055.brandonscore.client.gui.modular.elements.GuiScrolling) scroll)
                .scrollState(com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis.Y).setPos(pos);
    }

    /** The crafting grid with planks in it and sticks in the result. Set straight on the containers (no server). */
    private static void craft(VaultScreen.Screen s) {
        s.vault().craft = true;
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

    /** A sample filter: a Block list of five items and two chips. */
    private static void filter(VaultScreen.Screen s) {
        s.getMenu().filter = new VaultFilter(true,
                List.of("minecraft:cobblestone", "minecraft:oak_log", "minecraft:iron_ingot", "minecraft:diamond", "minecraft:redstone"),
                List.of("#c:ores", "@minecraft"));
    }
}
