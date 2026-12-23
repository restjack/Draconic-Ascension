package dev.restjack.draconicascension;

import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.draconicevolution.init.DEContent;
import dev.restjack.draconicascension.fusion.FusionConductor;
import dev.restjack.draconicascension.fusion.FusionConductorMenu;
import dev.restjack.draconicascension.fusion.TileFusionConductor;
import dev.restjack.draconicascension.monitor.CoreMonitor;
import dev.restjack.draconicascension.monitor.CoreMonitorMenu;
import dev.restjack.draconicascension.monitor.TileCoreMonitor;
import dev.restjack.draconicascension.ui.BreakTimes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Fusion Conductor + Core Monitor: built in our Draconic fork (unofficial-1.15 / eli.8), moved here in 1.1.0.
 * Their switches and the conductor tier lists stay in Draconic's own config (DEConfig, sections Extras and
 * Fusion Conductor), because the energy core's limits and history (fork code) read the same coreMonitor switch.
 */
public final class DAContent {
    private DAContent() {}

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);

    public static final DeferredHolder<Block, FusionConductor> FUSION_CONDUCTOR = BLOCKS.register("fusion_conductor",
            id -> new FusionConductor(DEContent.HARDENED_MACHINE.get().setId(ResourceKey.create(Registries.BLOCK, id))));
    public static final DeferredHolder<Block, CoreMonitor> CORE_MONITOR = BLOCKS.register("core_monitor",
            id -> new CoreMonitor(DEContent.HARDENED_MACHINE.get().strength(BreakTimes.untieredHardness(), BreakTimes.untieredResistance())
                    .setId(ResourceKey.create(Registries.BLOCK, id)))); // #147: untiered row; Fusion Conductor keeps DE's values
    public static final DeferredHolder<Item, ItemBlockBCore> ITEM_FUSION_CONDUCTOR = ITEMS.register("fusion_conductor",
            id -> new ItemBlockBCore(FUSION_CONDUCTOR.get(), new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix()));
    public static final DeferredHolder<Item, ItemBlockBCore> ITEM_CORE_MONITOR = ITEMS.register("core_monitor",
            id -> new ItemBlockBCore(CORE_MONITOR.get(), new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TileFusionConductor>> TILE_FUSION_CONDUCTOR = TILES.register("fusion_conductor",
            () -> new BlockEntityType<>(TileFusionConductor::new, FUSION_CONDUCTOR.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TileCoreMonitor>> TILE_CORE_MONITOR = TILES.register("core_monitor",
            () -> new BlockEntityType<>(TileCoreMonitor::new, CORE_MONITOR.get()));
    public static final DeferredHolder<MenuType<?>, MenuType<FusionConductorMenu>> MENU_FUSION_CONDUCTOR = MENUS.register("fusion_conductor",
            () -> IMenuTypeExtension.create(FusionConductorMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<CoreMonitorMenu>> MENU_CORE_MONITOR = MENUS.register("core_monitor",
            () -> IMenuTypeExtension.create(CoreMonitorMenu::new));

    static void register(IEventBus modBus) {
        // Our Draconic fork registered these before 1.1.0. Menus are never saved, so they need no alias.
        for (String name : List.of("fusion_conductor", "core_monitor"))
            for (var r : List.of(BLOCKS, ITEMS, TILES)) DraconicAscension.aliasFrom("draconicevolution", r, name);
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(BLOCKS); // old ids from the rename table
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(ITEMS);
        dev.restjack.draconicascension.DraconicAscension.aliasHandedOver(ITEMS); // #107: Rift Meter items load as Monitors
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(DAContent::capabilities);
        // #460: CC: Tweaked methods for the newer machines (generic sources, registered once at startup)
        modBus.addListener((net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent e) -> {
            if (ModList.get().isLoaded("computercraft")) e.enqueueWork(() -> dev.restjack.draconicascension.compat.DAComputers.registerSources());
        });
        dev.restjack.draconicascension.monitor.CompactCoreBinding.register(); // #107: Monitors watch Compact Cores too
        dev.restjack.draconicascension.monitor.CoreLimits.register(); // #649: limits of a core whose Monitor went
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                e.accept(ITEM_FUSION_CONDUCTOR.get());
                e.accept(ITEM_CORE_MONITOR.get());
            }
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        TileFusionConductor.register(event);
        if (ModList.get().isLoaded("computercraft")) dev.restjack.draconicascension.compat.DAComputers.register(event);
    }
}
