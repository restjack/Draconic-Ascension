package dev.restjack.draconicascension.ward;

import com.brandon3055.brandonscore.api.TechLevel;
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

    static {
        float[][] strength = {{3F, 8F}, {5F, 16F}, {8F, 32F}, {12F, 64F}}; // same as DE's crystals and our Field Crystals
        for (int tier = 0; tier < 4; tier++) {
            int t = tier;
            String name = WardLogic.TIER_NAMES[tier] + "_ward_crystal";
            var block = BLOCKS.register(name, id -> new WardCrystalBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PINK)
                    .strength(strength[t][0], strength[t][1]).noOcclusion().lightLevel(s -> 7), TechLevel.byIndex(t)));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new ItemBlockBCore(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix())));
        }
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WardCrystalTile>> TILE = TILES.register("ward_crystal",
            () -> new BlockEntityType<>(WardCrystalTile::new, BLOCK_LIST.stream().map(DeferredHolder::get).toArray(Block[]::new)));

    /** Set by the client code: opens the screen for the crystal at this position. No-op on a dedicated server. */
    public static Consumer<BlockPos> openScreen = pos -> {};

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        modBus.addListener(WardNet::register);
        modBus.addListener(WardTickets::register);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEM_LIST.forEach(item -> e.accept(item.get()));
        });
        WardEvents.register(NeoForge.EVENT_BUS);
    }
}
