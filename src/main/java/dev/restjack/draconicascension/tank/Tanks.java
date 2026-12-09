package dev.restjack.draconicascension.tank;

import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import dev.restjack.draconicascension.ui.BreakTimes;
import net.minecraft.core.registries.Registries;
import net.minecraft.core.component.DataComponentType;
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
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Rift Tanks (#11): the four tank blocks (Drake to Chaotic), the Fluid Filter Card, the Bucket Card, the block entity,
 * the menu, the data components and the {@code [riftTank]} config section. Feature switch {@code riftTank} (recipes).
 * Only called with Draconic Evolution loaded.
 */
public final class Tanks {
    private Tanks() {}

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    private static final DeferredRegister<DataComponentType<?>> DATA = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** A broken tank's colours and settings (the fluid stays on the channel, #7). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> TANK_DATA = DATA.register("rift_tank_data",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());
    /** A Fluid Filter Card's list and mode, or a Bucket Card's link (#12, #13). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> CARD_DATA = DATA.register("rift_tank_card",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    public static final List<DeferredHolder<Block, TankBlock>> BLOCK_LIST = new ArrayList<>();
    public static final List<DeferredHolder<Item, ItemBlockBCore>> ITEM_LIST = new ArrayList<>();

    static {
        Rarity[] rarity = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int tier = 0; tier < 4; tier++) {
            int t = tier;
            String name = TankLogic.TIER_NAMES[t] + "_rift_tank";
            var block = BLOCKS.register(name, id -> new TankBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                    .mapColor(MapColor.COLOR_GRAY).sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops()
                    .strength(BreakTimes.Table.MACHINE.hardness(t), BreakTimes.Table.MACHINE.resistance(t))
                    .lightLevel(s -> s.getValue(TankBlock.LIGHT)), t));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new ItemBlockBCore(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(rarity[t]))));
        }
    }

    public static final DeferredHolder<Item, TankFilterCard> FILTER_CARD = ITEMS.register("fluid_filter_card",
            id -> new TankFilterCard(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(1)));
    public static final DeferredHolder<Item, BucketCard> BUCKET_CARD = ITEMS.register("bucket_card",
            id -> new BucketCard(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).stacksTo(1)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TankTile>> TILE = TILES.register("rift_tank",
            () -> new BlockEntityType<>(TankTile::new, BLOCK_LIST.stream().map(DeferredHolder::get).toArray(Block[]::new)));

    public static final DeferredHolder<MenuType<?>, MenuType<TankMenu>> MENU = MENUS.register("rift_tank",
            () -> IMenuTypeExtension.create(TankMenu::new));

    public static TankBlock block(int tier) {
        return BLOCK_LIST.get(TankLogic.tier(tier)).get();
    }

    public static void register(IEventBus modBus, ModContainer container) {
        modBus.addListener(ModConfigEvent.Loading.class, TankConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, TankConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, TankConfig::onUnload);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        MENUS.register(modBus);
        DATA.register(modBus);
        modBus.addListener(Tanks::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) {
                ITEM_LIST.forEach(item -> e.accept(item.get()));
                e.accept(FILTER_CARD.get());
                e.accept(BUCKET_CARD.get());
            }
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TILE.get(), TankTile::fluidHandler);
        event.registerBlockEntity(CapabilityOP.OP, TILE.get(), (t, side) -> t.opStorage);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TILE.get(), (t, side) -> t.opStorage);
    }
}
