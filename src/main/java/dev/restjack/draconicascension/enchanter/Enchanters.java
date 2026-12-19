package dev.restjack.draconicascension.enchanter;

import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import dev.restjack.draconicascension.ui.BreakTimes;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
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
 * Draconic Enchanter tiers (#422; #602 Drake): Drake, Wyvern, Draconic and Chaotic, one block entity, one menu, a data component for the
 * stored OP on the item. Pick an enchantment and its level, pay OP and XP; merge books past the anvil's limit. The
 * Drake one is a draconium fusion of an Enchanting Table (#602), each next tier from the one below (it keeps its OP). Behind
 * the {@code enchanter} feature switch (recipes only; on by default). Only called with Draconic Evolution loaded.
 */
public final class Enchanters {
    private Enchanters() {}

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** Stored OP and (#434) the learned library of a broken Enchanter; copied by the loot table, carried up by the fusion upgrade. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> DATA = COMPONENTS.register("enchanter_data",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    /** Index = tier (#602, the DA scale: 0 Drake, 1 Wyvern, 2 Draconic, 3 Chaotic; the tier is in the id, so old ids keep theirs). */
    public static final List<DeferredHolder<Block, EnchanterBlock>> BLOCK_LIST = new ArrayList<>();
    public static final List<DeferredHolder<Item, EnchanterItem>> ITEM_LIST = new ArrayList<>();

    static {
        Rarity[] rarity = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int tier = 0; tier < EnchanterLogic.TIERS; tier++) {
            int t = tier;
            String name = EnchanterLogic.TIER_NAMES[t] + "_enchanter";
            var block = BLOCKS.register(name, id -> new EnchanterBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PURPLE).sound(SoundType.METAL)
                    .strength(BreakTimes.Table.MACHINE.hardness(BreakTimes.DRAKE + t), BreakTimes.Table.MACHINE.resistance(BreakTimes.DRAKE + t))
                    .requiresCorrectToolForDrops().lightLevel(s -> 7), t));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new EnchanterItem(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(rarity[t]))));
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<EnchanterTile>> TILE = TILES.register("enchanter",
            () -> new BlockEntityType<>(EnchanterTile::new, BLOCK_LIST.stream().map(DeferredHolder::get).toArray(Block[]::new)));

    public static final DeferredHolder<MenuType<?>, MenuType<EnchanterMenu>> MENU = MENUS.register("enchanter",
            () -> IMenuTypeExtension.create(EnchanterMenu::new));

    /** The block item: the fusion upgrade (lower tier as catalyst) carries the stored OP and the learned library (#434) onto the result. */
    public static final class EnchanterItem extends ItemBlockBCore implements IFusionDataTransfer {
        EnchanterItem(Block block, Item.Properties properties) {
            super(block, properties);
        }

        @Override
        public void transferIngredientData(ItemStack result, IFusionInventory inv, HolderLookup.Provider provider) {
            CustomData d = inv.getCatalystStack().get(DATA.get());
            if (d != null) result.set(DATA.get(), d);
        }
    }

    public static void register(IEventBus modBus) {
        // SERVER: NeoForge syncs it to every client, so the screen and tooltips show the server's caps and prices.
        modBus.addListener(ModConfigEvent.Loading.class, EnchanterConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, EnchanterConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, EnchanterConfig::onUnload);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        MENUS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(Enchanters::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEM_LIST.forEach(item -> e.accept(item.get()));
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityOP.OP, TILE.get(), (t, side) -> t.opStorage);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TILE.get(), (t, side) -> t.opStorage);
        event.registerBlockEntity(Capabilities.Item.BLOCK, TILE.get(), (t, side) -> t.itemsFor(side)); // #435: by side, all Off by default
    }
}
