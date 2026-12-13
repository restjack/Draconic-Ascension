package dev.restjack.draconicascension.laserdrill.client;

import com.brandon3055.brandonscore.api.power.IOPStorage;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.modules.Module;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleEntity;
import com.brandon3055.draconicevolution.api.modules.lib.StackModuleContext;
import com.brandon3055.draconicevolution.init.DEModules;
import dev.restjack.draconicascension.laserdrill.LaserDrillConfig;
import dev.restjack.draconicascension.laserdrill.LaserDrillMath;
import dev.restjack.draconicascension.laserdrill.LaserDrillRestore;
import dev.restjack.draconicascension.laserdrill.LaserRestore;
import dev.restjack.draconicascension.laserdrill.LaserDrills;
import dev.restjack.draconicascension.laserdrill.LaserFilter;
import dev.restjack.draconicascension.laserdrill.LaserFilterMenu;
import dev.restjack.draconicascension.laserdrill.LaserFilters;
import dev.restjack.draconicascension.laserdrill.LaserModules;
import dev.restjack.draconicascension.laserdrill.LaserStrip;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.ui.SidePanel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * #390: screen export shots (dev only, see {@link ScreenExport}) of the Crystal Laser Drill (#375), prefix
 * {@code laser_}. No player and no server: each shot builds a drill stack (energy, modules fitted the way the GameTests
 * fit them, a filter and drill settings in its data components) and the screens read it instead of the hand. The filter
 * menu is a subclass whose {@code drill()} returns that stack; the settings strip (#473) takes it through its export
 * constructor.
 * Edits would go to the server, but the export never clicks. #405: Draconic's module screen with the module guide, on a
 * stand-in player ({@link #standInInventory}). #408: Draconic's item config screen with the drill's hint line.
 */
public final class LaserShots {
    private LaserShots() {}

    private static final int WYVERN = 1, DRACONIC = 2;

    public static List<Shot> shots() {
        return List.of(
                new Shot("laser_filter", filter(null, LaserShots::fullDrill), NONE),
                new Shot("laser_filter_settings", filter("settings", LaserShots::fullDrill), NONE),
                new Shot("laser_filter_info", filter("info", LaserShots::fullDrill), NONE),
                new Shot("laser_filter_no_module", filter(null, LaserShots::plainDrill), NONE),
                // #473: the settings strip above the hotbar (it replaced the V wheel), one shot a tab: the Draconic drill
                // with every module that has a tile, Dig (Mode picked), Items (Filter picked), Sound
                new Shot("laser_strip_dig", strip(LaserShots::fullDrill, LaserStrip.DIG, 0), NONE),
                new Shot("laser_strip_items", strip(LaserShots::fullDrill, LaserStrip.ITEMS, 0), NONE),
                new Shot("laser_strip_sound", strip(LaserShots::fullDrill, LaserStrip.SOUND, 1), NONE),
                // the Wyvern drill with no modules in Tunnel mode (Length shows; Size dimmed), and its empty Modules tab
                new Shot("laser_strip_dig_no_modules", strip(LaserShots::plainDrill, LaserStrip.DIG, 1), NONE),
                new Shot("laser_strip_modules_none", strip(LaserShots::plainDrill, LaserStrip.MODULES, 0), NONE),
                // #404: Magnet and Fill switched off on the Modules tab: their Items tiles dimmed
                new Shot("laser_strip_items_off", strip(LaserShots::someOffDrill, LaserStrip.ITEMS, 1), NONE),
                // #400: the Modules tab: the Draconic drill, the full Chaotic build scrolled to its last kind, the Creative drill
                new Shot("laser_strip_modules", strip(LaserShots::fullDrill, LaserStrip.MODULES, 0), NONE),
                new Shot("laser_strip_modules_chaotic", strip(LaserShots::chaoticDrill, LaserStrip.MODULES, 99), NONE),
                new Shot("laser_strip_modules_creative", strip(dev.restjack.draconicascension.laserdrill.LaserDrillBuiltIn::stack, LaserStrip.MODULES, 0), NONE),
                // #405: Draconic's module screen (Shift + C) with the module guide: the full Chaotic build at the top and
                // scrolled to Extras, and an empty Drake drill
                new Shot("laser_module_guide", moduleScreen(LaserShots::chaoticDrill, LaserShots::chaoticCarried), s -> guide(s, 0)),
                new Shot("laser_module_guide_extras", moduleScreen(LaserShots::chaoticDrill, LaserShots::chaoticCarried), s -> guide(s, 1)),
                new Shot("laser_module_guide_drake", moduleScreen(LaserShots::drakeDrill, LaserShots::drakeCarried), s -> guide(s, 0)),
                // #401: the Creative drill's module guide (its Modules tab: laser_strip_modules_creative)
                new Shot("laser_module_guide_creative", moduleScreen(dev.restjack.draconicascension.laserdrill.LaserDrillBuiltIn::stack, List::of), s -> guide(s, 0)),
                // #408: Draconic's item config screen (C) with #395's "More drill settings: hold V" line, as it first
                // opens: the Draconic drill (its AOE settings listed) and the Wyvern drill with no modules
                new Shot("laser_config_hint", configScreen(LaserShots::fullDrill), DrillConfigHint::attach, LaserShots::configPlayer),
                new Shot("laser_config_hint_no_modules", configScreen(LaserShots::plainDrill), DrillConfigHint::attach, LaserShots::configPlayer),
                // #467 / #471: the Restore tab: a Wyvern drill (Material, Plants, Trees, Flowing and Area locked), a Chaotic drill
                // (every option open), a Draconic drill with blocks in its store (Take out picked), and the Creative drill as
                // made (Restore off: a click turns it on)
                new Shot("laser_strip_restore", strip(() -> restoreDrill(WYVERN, null), LaserStrip.RESTORE, 1), NONE),
                new Shot("laser_strip_restore_chaotic", strip(() -> restoreDrill(3, null), LaserStrip.RESTORE, 8), NONE),
                new Shot("laser_strip_restore_store", strip(() -> restoreDrill(DRACONIC, new LaserRestore.Store(java.util.Map.of(
                        "minecraft:dirt", 812, "minecraft:cobblestone", 430, "minecraft:cobbled_deepslate", 96))), LaserStrip.RESTORE, 9), NONE),
                new Shot("laser_strip_restore_creative", strip(dev.restjack.draconicascension.laserdrill.LaserDrillBuiltIn::stack, LaserStrip.RESTORE, 0), NONE),
                // #478: Restore's preview on the Restore tab (Restore picked): what the next fill puts down, and short of blocks (red)
                new Shot("laser_strip_restore_plan", () -> {
                    ItemStack drill = restoreDrill(DRACONIC, new LaserRestore.Store(java.util.Map.of("minecraft:dirt", 20)));
                    return new LaserDrillStrip.Screen(new LaserDrillStrip(() -> drill, LaserStrip.RESTORE, 0, new dev.restjack.draconicascension.laserdrill.LaserDrillNet.Plan(
                            false, 100, new dev.restjack.draconicascension.laserdrill.RestorePlan.Result(49, List.of(
                            new dev.restjack.draconicascension.laserdrill.RestorePlan.Kind("minecraft:dirt", 30),
                            new dev.restjack.draconicascension.laserdrill.RestorePlan.Kind("minecraft:grass_block", 15),
                            new dev.restjack.draconicascension.laserdrill.RestorePlan.Kind("minecraft:stone", 4)), false, 8, 20, 21, 0, true))));
                }, NONE));
    }

    /** The stand-in player the last {@link #configScreen} was built on (the export builds a shot's screen before it asks). */
    private static net.minecraft.client.player.LocalPlayer configPlayer;

    private static net.minecraft.client.player.LocalPlayer configPlayer() {
        return configPlayer;
    }

    /**
     * #408: Draconic's item config screen (C) for the drill {@code make} builds, in the first hotbar slot of a stand-in
     * player ({@code export.client.StandInPlayer}, as the de_tool_config shot, #409). The shot names that player, so the
     * export lets it stand in for {@code mc.player} and {@code mc.level}: Draconic's config screen reads both while it builds.
     */
    private static Supplier<Screen> configScreen(Supplier<ItemStack> make) {
        return () -> {
            ItemStack drill = make.get();
            var player = dev.restjack.draconicascension.export.client.StandInPlayer.make();
            Inventory inv = player.getInventory();
            inv.setItem(0, drill);
            configPlayer = player;
            var menu = new com.brandon3055.draconicevolution.inventory.ConfigurableItemMenu(0, inv,
                    new com.brandon3055.brandonscore.inventory.PlayerSlot(0, com.brandon3055.brandonscore.inventory.PlayerSlot.EnumInvCategory.MAIN));
            dev.restjack.draconicascension.export.client.StandInPlayer.open(player, menu);
            return new com.brandon3055.draconicevolution.client.gui.modular.itemconfig.ConfigurableItemGui.Screen(menu, inv,
                    Component.translatable("gui.draconicevolution.item_config.name"));
        };
    }

    /** No page to pick: each screen shows as it opens. */
    private static final java.util.function.Consumer<Screen> NONE = s -> {};

    // ### the screens

    /** The filter screen for the drill {@code make} builds; {@code window} "settings" / "info" opens that side window. */
    private static Supplier<Screen> filter(String window, Supplier<ItemStack> make) {
        Supplier<Screen> screen = () -> {
            ItemStack drill = make.get();
            Inventory inv = sampleInventory(drill);
            LaserFilterMenu menu = new LaserFilterMenu(0, inv, 0) {
                @Override
                public ItemStack drill() {
                    return drill;
                }
            };
            return new LaserFilterScreen.Screen(menu, inv, Component.translatable("screen.draconicascension.laser_filter.title", drill.getHoverName()));
        };
        return window == null ? screen : SidePanel.exportOpen(window, screen);
    }

    /** #473: the settings strip for the drill {@code make} builds, on tab {@code tab} with tile {@code picked} picked (past the end: the last). */
    private static Supplier<Screen> strip(Supplier<ItemStack> make, int tab, int picked) {
        return () -> {
            ItemStack drill = make.get();
            return new LaserDrillStrip.Screen(new LaserDrillStrip(() -> drill, tab, picked));
        };
    }

    /**
     * #405: Draconic's module screen for the drill {@code make} builds, the drill in the first hotbar slot of a stand-in
     * player ({@link #standInInventory}) that also carries {@code carried}. Draconic's menu reads its player (inventory,
     * registries), so the shot gives it one with no world behind it.
     */
    private static Supplier<Screen> moduleScreen(Supplier<ItemStack> make, Supplier<List<ItemStack>> carried) {
        return () -> {
            ItemStack drill = make.get();
            Inventory inv = standInInventory();
            inv.setItem(0, drill);
            List<ItemStack> more = carried.get();
            for (int i = 0; i < more.size(); i++) inv.setItem(9 + i, more.get(i));
            var menu = new com.brandon3055.draconicevolution.inventory.ModularItemMenu(0, inv,
                    new com.brandon3055.brandonscore.inventory.PlayerSlot(0, com.brandon3055.brandonscore.inventory.PlayerSlot.EnumInvCategory.MAIN));
            // #410: Draconic's module grid reads player.containerMenu.getCarried() on tick; in game the open menu is this one.
            ScreenExport.setField(inv.player, net.minecraft.world.entity.player.Player.class, "containerMenu", menu);
            Component title = drill.getHoverName().plainCopy().append(" ").append(Component.translatable("gui.draconicevolution.modular_item.modules"));
            return new com.brandon3055.draconicevolution.client.gui.modular.ModularItemGui.Screen(menu, inv, title);
        };
    }

    /** #405: the guide added (the export draws screens without the init event), scrolled to {@code pos}. */
    private static void guide(Screen s, double pos) {
        DrillModuleGuide.attach(s, pos, true); // #410: open even where it lies over the window (small export screen)
    }

    // ### the drills

    /**
     * #400: a Chaotic drill (8x8) with the full build: AOE, 8 Speed, Junk Filter, Ender Collection, Energy, Energy Link, Soulbound and
     * one of each Laser module kind (Fortune, not Silk Touch); Smelt, Speed and Ore Locate switched off. 20 kinds: 2 pages of 10.
     */
    static ItemStack chaoticDrill() {
        ItemStack s = drill(3);
        install(s, DEModules.CHAOTIC_AOE.get());
        for (int i = 0; i < 8; i++) install(s, DEModules.CHAOTIC_SPEED.get());
        install(s, DEModules.WYVERN_JUNK_FILTER.get());
        install(s, DEModules.WYVERN_ENDER_COLLECTION.get());
        install(s, DEModules.CHAOTIC_ENERGY.get());
        install(s, DEModules.CHAOTIC_ENERGY_LINK.get());
        install(s, dev.restjack.draconicascension.soulbound.Soulbound.MODULE.get());
        for (String m : new String[]{"chaotic_" + LaserModules.RANGE, "chaotic_" + LaserModules.EFFICIENCY, "chaotic_" + LaserModules.FORTUNE,
                "draconic_" + LaserModules.SMELT, "drake_" + LaserModules.MAGNET, "drake_" + LaserModules.XP, "drake_" + LaserModules.RIFT_LINK,
                "drake_" + LaserModules.LIGHT, "drake_" + LaserModules.FREEZE, "drake_" + LaserModules.FILL, "drake_" + LaserModules.PING,
                "drake_" + LaserModules.TANK_LINK, "drake_" + LaserModules.FILTER})
            install(s, module(m));
        for (String off : new String[]{LaserModules.SMELT, LaserModules.SPEED, LaserModules.PING}) LaserModules.setOn(s, off, false);
        return s;
    }

    /**
     * A Draconic drill (21 boxes) at 70% energy with an AOE module and DA's Draconic Range, Efficiency and Fortune,
     * Filter, Magnet, Rift Link, Light, Fill and Tank Link; Area mode (a saved depth of 3 loads as 1, #473), walls filled with stone; 14 boxes named;
     * #403 break sounds 60%, laser hum 40%.
     */
    static ItemStack fullDrill() {
        ItemStack s = drill(DRACONIC);
        install(s, DEModules.DRACONIUM_AOE.get());
        for (String m : new String[]{"draconic_" + LaserModules.RANGE, "draconic_" + LaserModules.EFFICIENCY, "draconic_" + LaserModules.FORTUNE,
                "drake_" + LaserModules.FILTER, "drake_" + LaserModules.MAGNET, "drake_" + LaserModules.RIFT_LINK, "drake_" + LaserModules.LIGHT,
                "drake_" + LaserModules.FILL, "drake_" + LaserModules.TANK_LINK})
            install(s, module(m));
        LaserDrills.setSettings(s, new LaserDrillMath.Settings(LaserDrillMath.AREA, 3, 16, 0, true, 60, true, true, true, 3, LaserDrillMath.TANK_FLUIDS, 40, false));
        LaserFilters.setFilter(s, new LaserFilter.Filter(true, LaserFilter.CHEST, sampleRules()));
        return s;
    }

    /**
     * #404: a Draconic drill with only Magnet, Light Placer and Fill Holes (three Items tiles), Magnet and Fill switched off
     * on the Modules tab; walls filled with stone.
     */
    static ItemStack someOffDrill() {
        ItemStack s = drill(DRACONIC);
        for (String m : new String[]{"drake_" + LaserModules.MAGNET, "drake_" + LaserModules.LIGHT, "drake_" + LaserModules.FILL}) install(s, module(m));
        LaserDrills.setSettings(s, new LaserDrillMath.Settings(LaserDrillMath.AREA, 2, 16, 0, true, 80, true, true, true, 3, LaserDrillMath.TANK_FLUIDS, 50, false));
        for (String off : new String[]{LaserModules.MAGNET, LaserModules.FILL}) LaserModules.setOn(s, off, false);
        return s;
    }

    /** A Wyvern drill (15 boxes) with no modules: the filter greyed ("no Filter module"), the strip's module tiles dimmed. */
    static ItemStack plainDrill() {
        ItemStack s = drill(WYVERN);
        LaserDrills.setSettings(s, new LaserDrillMath.Settings(LaserDrillMath.TUNNEL, 1, 32, 0, true, 100));
        LaserFilters.setFilter(s, LaserFilter.preset(LaserFilter.Filter.DEFAULT, LaserFilter.slots(WYVERN)));
        return s;
    }

    /**
     * #467: a drill of {@code tier} with a Restore module: Topsoil (2 layers) and Mine ores on; on a Chaotic drill
     * Flowing water and Area too; {@code store} in its filler store (null: empty), with Keep fill on (#479).
     */
    static ItemStack restoreDrill(int tier, LaserRestore.Store store) {
        ItemStack s = drill(tier);
        install(s, module("wyvern_" + LaserModules.RESTORE));
        boolean chaotic = tier >= 3;
        LaserDrillRestore.setSettings(s, new LaserRestore.Settings(LaserRestore.DIRT_STONE, true, 2, false, false, chaotic, true, chaotic, store != null));
        if (store != null) LaserDrillRestore.setStore(s, store);
        return s;
    }

    /** #405: an empty Drake drill (4x4). */
    static ItemStack drakeDrill() {
        return drill(0);
    }

    /** #405: next to the Chaotic build: Silk Touch (doesn't fit with its Fortune) and two more Speed. */
    static List<ItemStack> chaoticCarried() {
        return List.of(new ItemStack(module("drake_" + LaserModules.SILK).getItem()), new ItemStack(DEModules.CHAOTIC_SPEED.get().getItem(), 2));
    }

    /** #405: next to the Drake drill: a Range, two Speed and a Magnet module. */
    static List<ItemStack> drakeCarried() {
        return List.of(new ItemStack(module("drake_" + LaserModules.RANGE).getItem()), new ItemStack(DEModules.DRACONIUM_SPEED.get().getItem(), 2),
                new ItemStack(module("drake_" + LaserModules.MAGNET).getItem()));
    }

    /** Junk voided, gems kept, a raw-ore tag and coal to the chest; everything else to the chest. */
    static List<LaserFilter.Rule> sampleRules() {
        List<LaserFilter.Rule> r = new ArrayList<>();
        String[] voided = {"cobblestone", "cobbled_deepslate", "tuff", "gravel", "dirt", "andesite", "diorite", "granite", "flint"};
        int slot = 0;
        for (String id : voided) r.add(new LaserFilter.Rule(slot++, "minecraft:" + id, "", LaserFilter.VOID));
        r.add(new LaserFilter.Rule(slot++, "minecraft:diamond", "", LaserFilter.KEEP));
        r.add(new LaserFilter.Rule(slot++, "minecraft:emerald", "", LaserFilter.KEEP));
        r.add(new LaserFilter.Rule(slot++, "minecraft:lapis_lazuli", "", LaserFilter.KEEP));
        r.add(new LaserFilter.Rule(slot++, "minecraft:raw_iron", "c:raw_materials", LaserFilter.CHEST));
        r.add(new LaserFilter.Rule(slot, "minecraft:coal", "", LaserFilter.CHEST));
        return r;
    }

    /** As LaserDrillGameTests.drill: a drill of {@code tier} at 70% of its energy. */
    private static ItemStack drill(int tier) {
        ItemStack s = new ItemStack(LaserDrills.ITEM_LIST.get(tier).get());
        IOPStorage op = EnergyUtils.getStorage(s);
        if (op != null) op.modifyEnergyStored(LaserDrillMath.capacity(LaserDrillConfig.tuning(), tier) * 7 / 10 - op.getOPStored());
        return s;
    }

    /** As LaserDrillGameTests.install. */
    private static void install(ItemStack stack, Module<?> module) {
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            ModuleEntity<?> e = module.createEntity();
            e.setPos(0, 0);
            host.addModule(e, new StackModuleContext(stack, null, EquipmentSlot.MAINHAND));
        }
    }

    /** As LaserModuleGameTests.module: a DA laser module by id ("draconic_laser_range"). */
    private static Module<?> module(String id) {
        for (var holder : LaserModules.ITEM_LIST)
            if (holder.getId().getPath().equals("item_" + id)) return holder.get().getModule();
        throw new IllegalArgumentException(id);
    }

    /**
     * #405: an inventory with a stand-in player: a LocalPlayer and a level made without constructors (as the export's
     * own stand-in, {@code FusionShots}' level), enough for Draconic's module menu (the player's inventory, the
     * registries, client side).
     */
    private static Inventory standInInventory() {
        // #418: allocated (and filled) by StandInPlayer, the one place that makes stand-in players
        var player = dev.restjack.draconicascension.export.client.StandInPlayer.allocate(net.minecraft.client.player.LocalPlayer.class);
        ScreenExport.setField(player, net.minecraft.world.entity.Entity.class, "level",
                dev.restjack.draconicascension.export.client.StandInPlayer.allocateRaw(StandInLevel.class));
        var equipment = new net.minecraft.world.entity.EntityEquipment();
        ScreenExport.setField(player, net.minecraft.world.entity.LivingEntity.class, "equipment", equipment);
        Inventory inv = new Inventory(player, equipment);
        ScreenExport.setField(player, net.minecraft.world.entity.player.Player.class, "inventory", inv);
        ScreenExport.setField(player, net.minecraft.world.entity.player.Player.class, "cooldowns", new net.minecraft.world.item.ItemCooldowns());
        return inv;
    }

    /** A ClientLevel shell: no constructor run, so only the lookups below are safe to call. */
    private static final class StandInLevel extends net.minecraft.client.multiplayer.ClientLevel {
        private static final net.minecraft.core.RegistryAccess REGISTRIES =
                net.minecraft.core.RegistryAccess.fromRegistryOfRegistries(net.minecraft.core.registries.BuiltInRegistries.REGISTRY);

        @SuppressWarnings("DataFlowIssue")
        private StandInLevel() {
            super(null, null, null, null, 0, 0, null, false, 0L, 0); // never called
        }

        @Override
        public net.minecraft.core.RegistryAccess registryAccess() {
            return REGISTRIES;
        }

        @Override
        public net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> dimension() {
            return net.minecraft.world.level.Level.OVERWORLD;
        }

        @Override
        public boolean isClientSide() {
            return true;
        }
    }

    /** No player: the drill in the first hotbar slot (the selected one, as when the screen opens) and a few things more. */
    private static Inventory sampleInventory(ItemStack drill) {
        Inventory inv = ScreenExport.noPlayerInventory();
        inv.setItem(0, drill);
        inv.setItem(1, new ItemStack(Items.DIAMOND_SWORD));
        inv.setItem(2, new ItemStack(Items.TORCH, 48));
        inv.setItem(8, new ItemStack(Items.COOKED_BEEF, 23));
        inv.setItem(9, new ItemStack(Items.RAW_IRON, 37));
        inv.setItem(10, new ItemStack(Items.DIAMOND, 6));
        return inv;
    }
}
