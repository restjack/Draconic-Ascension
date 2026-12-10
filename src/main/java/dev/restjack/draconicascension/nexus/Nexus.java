package dev.restjack.draconicascension.nexus;

import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import dev.restjack.draconicascension.rift.RiftEngine;
import dev.restjack.draconicascension.ui.BreakTimes;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Chaotic Rift Nexus (#12, plan {@code docs/plans/chaotic-capstone.md}): one block, its block entity and menu, a data
 * component for the broken item (OP and the Link switch), and the hook that tells the Rift engine which channels are
 * linked. Only called with Draconic Evolution loaded.
 */
public final class Nexus {
    private Nexus() {}

    public static final String ID = "chaotic_rift_nexus";

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** OP and the Link switch of a broken Nexus; copied by the loot table. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> DATA = COMPONENTS.register("rift_nexus_data",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    public static final DeferredHolder<Block, NexusBlock> BLOCK = BLOCKS.register(ID, id -> new NexusBlock(BlockBehaviour.Properties.of()
            .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_BLACK).sound(SoundType.METAL).lightLevel(s -> 7)
            .strength(BreakTimes.Table.MACHINE.hardness(3), BreakTimes.Table.MACHINE.resistance(3)).requiresCorrectToolForDrops()));

    public static final DeferredHolder<Item, ItemBlockBCore> ITEM = ITEMS.register(ID, id -> new ItemBlockBCore(BLOCK.get(),
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(Rarity.EPIC)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NexusTile>> TILE = TILES.register("rift_nexus",
            () -> new BlockEntityType<>(NexusTile::new, BLOCK.get()));

    public static final DeferredHolder<MenuType<?>, MenuType<NexusMenu>> MENU = MENUS.register("rift_nexus",
            () -> IMenuTypeExtension.create(NexusMenu::new));

    public static void register(IEventBus modBus, ModContainer container) {
        modBus.addListener(ModConfigEvent.Loading.class, NexusConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, NexusConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, NexusConfig::onUnload);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        MENUS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(Nexus::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(ITEM.get());
        });
        // the Rift engine asks once per channel per plan; the list is a handful of entries
        RiftEngine.LINKED = ch -> NexusLinks.covers(ch.owner, ch.team);
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> NexusLinks.clear());
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityOP.OP, TILE.get(), (t, side) -> t.opStorage);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TILE.get(), (t, side) -> t.opStorage);
    }
}
