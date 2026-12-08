package dev.restjack.draconicascension.solar;

import dev.restjack.draconicascension.ui.BreakTimes;
import com.brandon3055.brandonscore.api.TechLevel;
import dev.restjack.draconicascension.gadget.Gadgets;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Solar Crystal registration (DA 1.5.0): four tiers, one block entity, one menu, its own config file.
 * Only called when Draconic Evolution is loaded.
 */
public final class SolarCrystals {
    private SolarCrystals() {}

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    private static final DeferredRegister<DataComponentType<?>> DATA = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** Settings of a broken crystal (#106); copied by the loot table, carried over by the fusion upgrade. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> SETTINGS = DATA.register("solar_crystal_settings",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    public static final List<DeferredHolder<Block, SolarCrystalBlock>> BLOCK_LIST = new ArrayList<>();
    public static final List<DeferredHolder<Item, Gadgets.GadgetItem>> ITEM_LIST = new ArrayList<>();

    static {
        for (int tier = 0; tier < 4; tier++) {
            int t = tier;
            String name = SolarLogic.TIER_NAMES[tier] + "_solar_crystal";
            var block = BLOCKS.register(name, id -> new SolarCrystalBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_ORANGE)
                    .strength(BreakTimes.Table.CRYSTAL.hardness(t), BreakTimes.Table.CRYSTAL.resistance(t)).requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 9), TechLevel.byIndex(t)));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new Gadgets.GadgetItem(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix(), SETTINGS)));
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SolarCrystalTile>> TILE = TILES.register("solar_crystal",
            () -> new BlockEntityType<>(SolarCrystalTile::new, BLOCK_LIST.stream().map(DeferredHolder::get).toArray(Block[]::new)));

    public static final DeferredHolder<MenuType<?>, MenuType<SolarMenu>> MENU = MENUS.register("solar_crystal",
            () -> IMenuTypeExtension.create(SolarMenu::new));

    public static void register(IEventBus modBus, ModContainer container) {
        container.registerConfig(ModConfig.Type.COMMON, SolarConfig.SPEC, MODID + "-solar.toml");
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(BLOCKS); // old ids from the rename table
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(ITEMS);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        MENUS.register(modBus);
        DATA.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEM_LIST.forEach(item -> e.accept(item.get()));
        });
    }
}
