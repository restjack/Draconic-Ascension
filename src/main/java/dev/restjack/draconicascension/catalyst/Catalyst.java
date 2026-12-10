package dev.restjack.draconicascension.catalyst;

import dev.restjack.draconicascension.ui.BreakTimes;
import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Crystal Network Monitor registration. Only called when Draconic Evolution is loaded: every class in this package
 * references DE or Brandon's Core. One block, no tiers (2026-11-27).
 * <p>
 * Shown name since #113: <b>Crystal Network Monitor</b> (was Crystal Catalyst). Only the shown name changed: the block
 * and item id {@code crystal_catalyst}, the {@code crystal_catalyst_settings} component, the saved tags and the lang
 * key names stay, so placed blocks and items keep working. Art unchanged.
 * <p>
 * <b>One network view</b> (#113, #10): this block is the one place that reads a Draconic crystal network
 * ({@link CatalystWalk}, nothing else may walk one). Any other view of a network, such as the Draconic Tablet's Network
 * Map (#10), shows a Monitor's snapshot ({@link CatalystNet}, {@link CatalystLogic}) remotely instead of walking the
 * network itself. {@code NetworkMonitorFilesTest} checks it.
 */
public final class Catalyst {
    private Catalyst() {}

    public static final String NAME = "crystal_catalyst";
    /** Height of the small crystal (block space); beams end here. */
    public static final double CRYSTAL_Y = 0.48;

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<net.minecraft.core.component.DataComponentType<?>> DATA =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** Settings of a broken Catalyst (#106); copied by the loot table. */
    public static final DeferredHolder<net.minecraft.core.component.DataComponentType<?>, net.minecraft.core.component.DataComponentType<net.minecraft.world.item.component.CustomData>> SETTINGS =
            DATA.register("crystal_catalyst_settings", () -> net.minecraft.core.component.DataComponentType.<net.minecraft.world.item.component.CustomData>builder()
                    .persistent(net.minecraft.world.item.component.CustomData.CODEC).networkSynchronized(net.minecraft.world.item.component.CustomData.STREAM_CODEC).build());

    public static final DeferredHolder<Block, CatalystBlock> BLOCK = BLOCKS.register(NAME, id -> new CatalystBlock(BlockBehaviour.Properties.of()
            .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_GREEN)
            .strength(BreakTimes.untieredHardness(), BreakTimes.untieredResistance()).requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 7)));
    public static final DeferredHolder<Item, ItemBlockBCore> ITEM = ITEMS.register(NAME, id -> new ItemBlockBCore(BLOCK.get(),
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CatalystTile>> TILE = TILES.register(NAME,
            () -> new BlockEntityType<>(CatalystTile::new, BLOCK.get()));

    /** Set by the client code. Right-click: open the screen. No-op on a dedicated server. */
    public static Consumer<BlockPos> openScreen = pos -> {};
    /** Set by the client code. Sneak + right-click: world flow overlay on / off for this player. */
    public static Consumer<BlockPos> toggleOverlay = pos -> {};

    public static void register(IEventBus modBus) {
        // Evo Tweaks registered these before the split (2026-11-27).
        for (var r : java.util.List.of(BLOCKS, ITEMS, TILES)) dev.restjack.draconicascension.DraconicAscension.aliasFrom("evotweaks", r, NAME);
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(BLOCKS); // old ids from the rename table
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(ITEMS);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        DATA.register(modBus);
        modBus.addListener(CatalystNet::register);
        modBus.addListener(NetworkMapNet::register); // #10: the Network Map screen
        modBus.addListener(Catalyst::creativeTab);
        // the Network Map's list of loaded Monitors (#10) starts empty on the next server
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> CatalystIndex.clear());
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) event.accept(ITEM.get());
    }
}
