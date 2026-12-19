package dev.restjack.draconicascension.repair;

import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.mojang.serialization.Codec;
import dev.restjack.draconicascension.ui.BreakTimes;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Repair Station registration (#421): four tiers (#602: Drake, then Wyvern, Draconic, Chaotic), one block entity, one menu, and the worn
 * counter's item component. Numbers in [repairStation] of the server config; recipes behind the {@code repairStation}
 * feature switch. Only called with Draconic Evolution loaded.
 */
public final class RepairStations {
    private RepairStations() {}

    /** The feature switch key. */
    public static final String FEATURE = "repairStation";

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    private static final DeferredRegister<DataComponentType<?>> DATA = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /**
     * The worn counter (off by default): how many times a Repair Station finished repairing this item. Only written
     * while the counter is on; never touches the anvil's repair cost.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> WORN = DATA.register("repair_worn",
            () -> DataComponentType.<Integer>builder().persistent(Codec.intRange(0, 1_000_000)).networkSynchronized(ByteBufCodecs.VAR_INT).build());

    /** BLOCK_LIST.get(tier), 0 Drake to 3 Chaotic (#602: the DA scale; the tier is in the id, so old ids keep theirs). */
    public static final List<DeferredHolder<Block, RepairStationBlock>> BLOCK_LIST = new ArrayList<>();
    public static final List<DeferredHolder<Item, ItemBlockBCore>> ITEM_LIST = new ArrayList<>();

    static {
        Rarity[] rarity = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int tier = 0; tier < RepairLogic.TIERS; tier++) {
            int t = tier;
            String name = RepairLogic.TIER_NAMES[t] + "_repair_station";
            var block = BLOCKS.register(name, id -> new RepairStationBlock(props(id, t), t));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new ItemBlockBCore(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(rarity[t]))));
        }
    }

    /** {@code breakRow}: the break-time row (BreakTimes: 0 Drake to 3 Chaotic). */
    private static BlockBehaviour.Properties props(Identifier id, int breakRow) {
        return BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_GRAY)
                .sound(SoundType.METAL).strength(BreakTimes.Table.MACHINE.hardness(breakRow), BreakTimes.Table.MACHINE.resistance(breakRow))
                .requiresCorrectToolForDrops();
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RepairStationTile>> TILE = TILES.register("repair_station",
            () -> new BlockEntityType<>(RepairStationTile::new, BLOCK_LIST.stream().map(DeferredHolder::get).toArray(Block[]::new)));

    public static final DeferredHolder<MenuType<?>, MenuType<RepairMenu>> MENU = MENUS.register("repair_station",
            () -> IMenuTypeExtension.create(RepairMenu::new));

    public static void register(IEventBus modBus) {
        modBus.addListener(ModConfigEvent.Loading.class, RepairConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, RepairConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, RepairConfig::onUnload);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        MENUS.register(modBus);
        DATA.register(modBus);
        modBus.addListener(RepairStations::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEM_LIST.forEach(item -> e.accept(item.get()));
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityOP.OP, TILE.get(), (t, side) -> t.energy);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TILE.get(), (t, side) -> t.energy);
        event.registerBlockEntity(Capabilities.Item.BLOCK, TILE.get(), (t, side) -> t.itemsFor(side)); // #436: by side
    }
}
