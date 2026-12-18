package dev.restjack.draconicascension.chrono;

import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import dev.restjack.draconicascension.ui.BreakTimes;
import dev.restjack.draconicascension.ui.CreativeTier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Chrono Crystal registration (#512, idea I43): four tiers (Drake 2x, Wyvern 4x, Draconic 8x, Chaotic 16x) and a
 * Creative one, one block entity, one menu, the settings component of a broken crystal. Numbers in [chronoCrystal] of
 * the server config; recipes and the crystals' work behind the {@code chronoCrystal} feature switch (on by default).
 * #513: the Chrono Burst Module item, the {@code chrono_burst} component it leaves on a Shield Gauntlet, and the bursts
 * ({@link ChronoBurst}), behind the same switch.
 * Only called with Draconic Evolution loaded.
 */
public final class Chronos {
    private Chronos() {}

    /** The feature switch key. */
    public static final String FEATURE = "chronoCrystal";

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    private static final DeferredRegister<DataComponentType<?>> COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** OP and settings of a broken crystal; copied by the loot table. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> SETTINGS = COMPONENTS.register("chrono_crystal_settings",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    /** #513: a Shield Gauntlet with the Chrono Burst Module in it, and its burst times ({@link ChronoBurstData}). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<ChronoBurstData>> BURST = COMPONENTS.register("chrono_burst",
            () -> DataComponentType.<ChronoBurstData>builder().persistent(ChronoBurstData.CODEC).networkSynchronized(ChronoBurstData.STREAM).build());

    /** #513: the Chrono Burst Module, fitted into a worn Shield Gauntlet by using it. */
    public static final DeferredHolder<Item, ChronoBurstModuleItem> MODULE = ITEMS.register("chrono_burst_module",
            id -> new ChronoBurstModuleItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).rarity(Rarity.UNCOMMON)));

    /** BLOCK_LIST.get(tier), 0 Drake to 3 Chaotic. */
    public static final List<DeferredHolder<Block, ChronoCrystalBlock>> BLOCK_LIST = new ArrayList<>();
    public static final List<DeferredHolder<Item, ItemBlockBCore>> ITEM_LIST = new ArrayList<>();
    /** Creative Chrono Crystal: the server's multiplier cap, no power. Not in BLOCK_LIST (index = tier). */
    public static final DeferredHolder<Block, ChronoCrystalBlock> CREATIVE;

    static {
        Rarity[] rarity = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int tier = 0; tier < ChronoLogic.TIERS; tier++) {
            int t = tier;
            String name = ChronoLogic.TIER_NAMES[t] + "_chrono_crystal";
            var block = BLOCKS.register(name, id -> new ChronoCrystalBlock(props(id, t), t, false));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new ItemBlockBCore(block.get(), item(id).rarity(rarity[t]))));
        }
        String name = CreativeTier.id("chrono_crystal");
        CREATIVE = BLOCKS.register(name, id -> new ChronoCrystalBlock(props(id, BreakTimes.CREATIVE), CreativeTier.TIER, true));
        ITEM_LIST.add(ITEMS.register(name, id -> new ItemBlockBCore(CREATIVE.get(), item(id).rarity(Rarity.EPIC))));
    }

    /** {@code breakRow}: the crystal break-time row (BreakTimes: 0 Drake to 3 Chaotic, then Creative). */
    private static BlockBehaviour.Properties props(Identifier id, int breakRow) {
        return BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_LIGHT_BLUE)
                .strength(BreakTimes.Table.CRYSTAL.hardness(breakRow), BreakTimes.Table.CRYSTAL.resistance(breakRow))
                .requiresCorrectToolForDrops().noOcclusion().lightLevel(s -> 7);
    }

    private static Item.Properties item(Identifier id) {
        return new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix();
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChronoTile>> TILE = TILES.register("chrono_crystal",
            () -> new BlockEntityType<>(ChronoTile::new, Stream.concat(BLOCK_LIST.stream(), Stream.of(CREATIVE)).map(DeferredHolder::get).toArray(Block[]::new)));

    public static final DeferredHolder<MenuType<?>, MenuType<ChronoMenu>> MENU = MENUS.register("chrono_crystal",
            () -> IMenuTypeExtension.create(ChronoMenu::new));

    /** The block of a tier (0 Drake .. 3 Chaotic), or the Creative one for 4. */
    public static Block block(int tier) {
        return tier >= ChronoLogic.TIERS ? CREATIVE.get() : BLOCK_LIST.get(tier).get();
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(ModConfigEvent.Loading.class, ChronoConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, ChronoConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, ChronoConfig::onUnload);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        MENUS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(Chronos::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEM_LIST.forEach(item -> e.accept(item.get()));
            if (e.getTabKey() == CreativeModeTabs.COMBAT) e.accept(MODULE.get()); // #513: next to the Shield Gauntlets
        });
        ChronoBurst.registerEvents(); // #513
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> {
            ChronoIndex.clear();
            ChronoSpeed.clear(); // #587
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityOP.OP, TILE.get(), (t, side) -> t.opStorage);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TILE.get(), (t, side) -> t.opStorage);
    }
}
