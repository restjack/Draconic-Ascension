package dev.restjack.draconicascension.ward;

import dev.restjack.draconicascension.ui.BreakTimes;
import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Ward Crystal registration (DA 1.2.0): four tiers, one block entity, packets, events, ticket controller.
 * Only called when Draconic Evolution is loaded (every class here references DE or Brandon's Core).
 */
public final class WardCrystals {
    private WardCrystals() {}

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);

    public static final List<DeferredHolder<Block, WardCrystalBlock>> BLOCK_LIST = new ArrayList<>();
    public static final List<DeferredHolder<Item, ItemBlockBCore>> ITEM_LIST = new ArrayList<>();
    /** Creative Ward Crystal (#181): Chaotic range, no power. Not in BLOCK_LIST (index = tier). */
    public static final DeferredHolder<Block, WardCrystalBlock> CREATIVE;

    static {
        for (int tier = 0; tier < 4; tier++) {
            int t = tier;
            String name = WardLogic.TIER_NAMES[tier] + "_ward_crystal";
            var block = BLOCKS.register(name, id -> new WardCrystalBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PINK)
                    .strength(BreakTimes.Table.CRYSTAL.hardness(t), BreakTimes.Table.CRYSTAL.resistance(t)).requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 7), TechLevel.byIndex(t)));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new CrystalItem(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix())));
        }
        String name = dev.restjack.draconicascension.ui.CreativeTier.id("ward_crystal");
        CREATIVE = BLOCKS.register(name, id -> new WardCrystalBlock(BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PINK)
                .strength(BreakTimes.Table.CRYSTAL.hardness(BreakTimes.CREATIVE), BreakTimes.Table.CRYSTAL.resistance(BreakTimes.CREATIVE)).requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 7),
                TechLevel.byIndex(dev.restjack.draconicascension.ui.CreativeTier.TIER), true));
        ITEM_LIST.add(ITEMS.register(name, id -> new CrystalItem(CREATIVE.get(),
                new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(net.minecraft.world.item.Rarity.EPIC))));
    }

    private static final DeferredRegister<DataComponentType<?>> DATA = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);
    /**
     * DA 1.3.0: a broken crystal's settings (filters, toggles, chunk pattern relative to its own chunk), like a shulker box's
     * contents. Written by the loot table (copy_components), read back when placed, carried over by the fusion upgrade.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> SETTINGS = DATA.register("ward_settings",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    /** The crystal item; the fusion upgrade (lower tier as catalyst) copies the settings onto the higher tier. */
    static final class CrystalItem extends ItemBlockBCore implements IFusionDataTransfer {
        CrystalItem(Block block, Item.Properties properties) {
            super(block, properties);
        }

        @Override
        public void transferIngredientData(ItemStack result, IFusionInventory inv, HolderLookup.Provider provider) {
            CustomData d = inv.getCatalystStack().get(SETTINGS.get());
            if (d != null) result.set(SETTINGS.get(), d);
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WardCrystalTile>> TILE = TILES.register("ward_crystal",
            () -> new BlockEntityType<>(WardCrystalTile::new, java.util.stream.Stream.concat(BLOCK_LIST.stream(), java.util.stream.Stream.of(CREATIVE)).map(DeferredHolder::get).toArray(Block[]::new)));

    /** Set by the client code: opens the screen for the crystal at this position. No-op on a dedicated server. */
    public static Consumer<BlockPos> openScreen = pos -> {};

    public static void register(IEventBus modBus) {
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(BLOCKS); // old ids from the rename table
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(ITEMS);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        DATA.register(modBus);
        modBus.addListener(WardNet::register);
        modBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e) -> e.registerBlockEntity( // food input (#110, was the Field Crystal's)
                net.neoforged.neoforge.capabilities.Capabilities.Item.BLOCK, TILE.get(), (t, side) -> t.foodInput));
        modBus.addListener(WardTickets::register);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEM_LIST.forEach(item -> e.accept(item.get()));
        });
        WardEvents.register(NeoForge.EVENT_BUS);
    }
}
