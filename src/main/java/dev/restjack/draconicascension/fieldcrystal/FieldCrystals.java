package dev.restjack.draconicascension.fieldcrystal;

import dev.restjack.draconicascension.ui.BreakTimes;
import com.brandon3055.brandonscore.api.TechLevel;
import dev.restjack.draconicascension.gadget.Gadgets;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.item.component.CustomData;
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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Field Crystal registration. Only called when Draconic Evolution is loaded: every class in this package
 * references DE or Brandon's Core, so nothing here may be touched from DraconicAscension without that check.
 */
public final class FieldCrystals {
    private FieldCrystals() {}

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<DataComponentType<?>> DATA = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** Settings of a broken crystal (#106); copied by the loot table, carried over by the fusion upgrade. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> SETTINGS = DATA.register("field_crystal_settings",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    public static final List<DeferredHolder<Block, FieldCrystalBlock>> BLOCK_LIST = new ArrayList<>();
    public static final List<DeferredHolder<Item, Gadgets.GadgetItem>> ITEM_LIST = new ArrayList<>();
    /** Creative Field Crystal (#181): Chaotic reach, no power needed. Not in BLOCK_LIST (index = tier). */
    public static final DeferredHolder<Block, FieldCrystalBlock> CREATIVE;

    static {
        // Break time: the crystal table (#142), same as DE's own crystal tiers.
        for (int tier = 0; tier < 4; tier++) {
            int t = tier;
            String name = FieldLogic.TIER_NAMES[tier] + "_field_crystal";
            var block = BLOCKS.register(name, id -> new FieldCrystalBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_CYAN)
                    .strength(BreakTimes.Table.CRYSTAL.hardness(t), BreakTimes.Table.CRYSTAL.resistance(t)).requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 7), TechLevel.byIndex(t)));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new Gadgets.GadgetItem(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix(), SETTINGS)));
        }
        String name = dev.restjack.draconicascension.ui.CreativeTier.id("field_crystal");
        CREATIVE = BLOCKS.register(name, id -> new FieldCrystalBlock(BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_CYAN)
                .strength(BreakTimes.Table.CRYSTAL.hardness(BreakTimes.CREATIVE), BreakTimes.Table.CRYSTAL.resistance(BreakTimes.CREATIVE)).requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 7),
                TechLevel.byIndex(dev.restjack.draconicascension.ui.CreativeTier.TIER), true));
        ITEM_LIST.add(ITEMS.register(name, id -> new Gadgets.GadgetItem(CREATIVE.get(),
                new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(net.minecraft.world.item.Rarity.EPIC), SETTINGS)));
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FieldCrystalTile>> TILE = TILES.register("field_crystal",
            () -> new BlockEntityType<>(FieldCrystalTile::new, java.util.stream.Stream.concat(BLOCK_LIST.stream(), java.util.stream.Stream.of(CREATIVE)).map(DeferredHolder::get).toArray(Block[]::new)));

    /** Set by the client code: opens the screen for the crystal at this position. No-op on a dedicated server. */
    public static Consumer<BlockPos> openScreen = pos -> {};

    public static void register(IEventBus modBus) {
        // Evo Tweaks registered these before the split (2026-11-27).
        for (String tier : FieldLogic.TIER_NAMES) {
            dev.restjack.draconicascension.DraconicAscension.aliasFrom("evotweaks", BLOCKS, tier + "_field_crystal");
            dev.restjack.draconicascension.DraconicAscension.aliasFrom("evotweaks", ITEMS, tier + "_field_crystal");
        }
        dev.restjack.draconicascension.DraconicAscension.aliasFrom("evotweaks", TILES, "field_crystal");
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(BLOCKS); // old ids from the rename table
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(ITEMS);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        DATA.register(modBus);
        modBus.addListener(FieldNet::register);
        modBus.addListener(FieldCrystals::creativeTab);
    }

    private static void creativeTab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEM_LIST.forEach(item -> event.accept(item.get()));
    }
}
