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
import dev.restjack.draconicascension.laserdrill.LaserDrills;
import dev.restjack.draconicascension.laserdrill.LaserFilter;
import dev.restjack.draconicascension.laserdrill.LaserFilterMenu;
import dev.restjack.draconicascension.laserdrill.LaserFilters;
import dev.restjack.draconicascension.laserdrill.LaserModules;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import dev.restjack.draconicascension.ui.SidePanel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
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
 * fit them, a filter and wheel settings in its data components) and the screens read it instead of the hand. The filter
 * menu is a subclass whose {@code drill()} returns that stack; the wheel takes it through its export constructor.
 * Edits would go to the server, but the export never clicks.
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
                new Shot("laser_wheel", wheel(LaserShots::fullDrill), NONE),
                new Shot("laser_wheel_no_modules", wheel(LaserShots::plainDrill), NONE),
                // #404: Magnet and Fill switched off on the module page: their slices dimmer
                new Shot("laser_wheel_modules_off", wheel(LaserShots::someOffDrill), NONE),
                // #400: the module page (Modules slice): the Draconic drill as it opens, and page 2 of a full Chaotic build
                new Shot("laser_wheel_modules", modules(LaserShots::fullDrill, 0), NONE),
                new Shot("laser_wheel_modules_chaotic", modules(LaserShots::chaoticDrill, 1), NONE));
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

    /** The V wheel for the drill {@code make} builds, as it shows when it opens (the mouse off the wheel: the key hint). */
    private static Supplier<Screen> wheel(Supplier<ItemStack> make) {
        return () -> {
            ItemStack drill = make.get();
            return new LaserDrillWheel.Screen(new LaserDrillWheel(InteractionHand.MAIN_HAND, () -> drill));
        };
    }

    /** #400: the V wheel's module page {@code page} (0 = the first) for the drill {@code make} builds. */
    private static Supplier<Screen> modules(Supplier<ItemStack> make, int page) {
        return () -> {
            ItemStack drill = make.get();
            return new LaserDrillWheel.Screen(new LaserDrillWheel(InteractionHand.MAIN_HAND, () -> drill, page));
        };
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
     * Filter, Magnet, Rift Link, Light, Fill and Tank Link; Area mode 3 deep, walls filled with stone; 14 boxes named;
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
     * #404: a Draconic drill with only Magnet, Light Placer and Fill Holes (9 slices), Magnet and Fill switched off on the
     * module page; walls filled with stone.
     */
    static ItemStack someOffDrill() {
        ItemStack s = drill(DRACONIC);
        for (String m : new String[]{"drake_" + LaserModules.MAGNET, "drake_" + LaserModules.LIGHT, "drake_" + LaserModules.FILL}) install(s, module(m));
        LaserDrills.setSettings(s, new LaserDrillMath.Settings(LaserDrillMath.AREA, 2, 16, 0, true, 80, true, true, true, 3, LaserDrillMath.TANK_FLUIDS, 50, false));
        for (String off : new String[]{LaserModules.MAGNET, LaserModules.FILL}) LaserModules.setOn(s, off, false);
        return s;
    }

    /** A Wyvern drill (15 boxes) with no modules: the filter greyed ("no Filter module"), the wheel's module slices grey. */
    static ItemStack plainDrill() {
        ItemStack s = drill(WYVERN);
        LaserDrills.setSettings(s, new LaserDrillMath.Settings(LaserDrillMath.TUNNEL, 1, 32, 0, true, 100));
        LaserFilters.setFilter(s, LaserFilter.preset(LaserFilter.Filter.DEFAULT, LaserFilter.slots(WYVERN)));
        return s;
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
