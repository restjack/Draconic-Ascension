package dev.restjack.draconicascension.sensor;

import dev.restjack.draconicascension.ui.BreakTimes;
import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Draconic Sensor registration (job 09): four tiers (Drake, Wyvern, Draconic, Chaotic), one block entity, the settings
 * component the item and the fusion tier-up carry, its own config file. The screen goes through GadgetNet.
 */
public final class Sensors {
    private Sensors() {}

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<DataComponentType<?>> DATA = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** Settings of a broken sensor; copied by the loot table, carried over by the fusion upgrade. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> SENSOR_DATA = DATA.register("sensor_data",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    public static final List<DeferredHolder<Block, SensorBlock>> BLOCK_LIST = new ArrayList<>();
    public static final List<DeferredHolder<Item, SensorItem>> ITEM_LIST = new ArrayList<>();

    static {
        for (int tier = 0; tier < 4; tier++) {
            int t = tier;
            String name = SensorLogic.TIER_NAMES[t] + "_sensor";
            var block = BLOCKS.register(name, id -> new SensorBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                    .mapColor(MapColor.COLOR_PURPLE).sound(SoundType.METAL).strength(BreakTimes.Table.MACHINE.hardness(t), BreakTimes.Table.MACHINE.resistance(t)).requiresCorrectToolForDrops()
                    .noOcclusion().lightLevel(s -> s.getValue(SensorBlock.ACTIVE) ? 7 : 0), t));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new SensorItem(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix())));
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SensorTile>> TILE = TILES.register("draconic_sensor",
            () -> new BlockEntityType<>(SensorTile::new, BLOCK_LIST.stream().map(DeferredHolder::get).toArray(Block[]::new)));

    /** The block item: the fusion upgrade (lower tier as catalyst) copies the saved settings onto the result. */
    public static final class SensorItem extends ItemBlockBCore implements IFusionDataTransfer {
        SensorItem(Block block, Item.Properties properties) {
            super(block, properties);
        }

        @Override
        public void transferIngredientData(ItemStack result, IFusionInventory inv, HolderLookup.Provider provider) {
            CustomData d = inv.getCatalystStack().get(SENSOR_DATA.get());
            if (d != null) result.set(SENSOR_DATA.get(), d);
        }
    }

    public static void register(IEventBus modBus, ModContainer container) {
        // SERVER (issue #9): synced to every player, so tooltips show the server's ranges. Same file in config/.
        container.registerConfig(ModConfig.Type.SERVER, SensorConfig.SPEC, MODID + "-sensor.toml");
        modBus.addListener(ModConfigEvent.Loading.class, SensorConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, SensorConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, SensorConfig::onUnload);
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(BLOCKS); // old ids from the rename table
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(ITEMS);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        DATA.register(modBus);
        modBus.addListener(Sensors::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.REDSTONE_BLOCKS) ITEM_LIST.forEach(item -> e.accept(item.get()));
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        if (ModList.get().isLoaded("computercraft")) dev.restjack.draconicascension.compat.DAComputers.registerSensor(event);
    }
}
