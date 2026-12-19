package dev.restjack.draconicascension.disenchanter;

import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import dev.restjack.draconicascension.ui.BreakTimes;
import net.minecraft.core.registries.Registries;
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
 * Disenchanter registration (#499): four tiers (Drake (#602), Wyvern, Draconic, Chaotic), one block entity, one menu. Numbers in
 * [disenchanter] of the server config; recipes behind the {@code disenchanter} feature switch (on by default).
 */
public final class Disenchanters {
    private Disenchanters() {}

    /** The feature switch key. */
    public static final String FEATURE = "disenchanter";

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);

    /** BLOCK_LIST.get(tier), 0 Drake to 3 Chaotic (#602, the DA scale; the tier is in the id, so old ids keep theirs). */
    public static final List<DeferredHolder<Block, DisenchanterBlock>> BLOCK_LIST = new ArrayList<>();
    public static final List<DeferredHolder<Item, ItemBlockBCore>> ITEM_LIST = new ArrayList<>();

    static {
        Rarity[] rarity = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int tier = 0; tier < DisenchantLogic.TIERS; tier++) {
            int t = tier;
            String name = DisenchantLogic.TIER_NAMES[t] + "_disenchanter";
            var block = BLOCKS.register(name, id -> new DisenchanterBlock(props(id, BreakTimes.DRAKE + t), t));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new ItemBlockBCore(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(rarity[t]))));
        }
    }

    /** {@code breakRow}: the break-time row (BreakTimes: 0 Drake to 3 Chaotic). */
    private static BlockBehaviour.Properties props(Identifier id, int breakRow) {
        return BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_PURPLE)
                .sound(SoundType.METAL).strength(BreakTimes.Table.MACHINE.hardness(breakRow), BreakTimes.Table.MACHINE.resistance(breakRow))
                .requiresCorrectToolForDrops();
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DisenchanterTile>> TILE = TILES.register("disenchanter",
            () -> new BlockEntityType<>(DisenchanterTile::new, BLOCK_LIST.stream().map(DeferredHolder::get).toArray(Block[]::new)));

    public static final DeferredHolder<MenuType<?>, MenuType<DisenchanterMenu>> MENU = MENUS.register("disenchanter",
            () -> IMenuTypeExtension.create(DisenchanterMenu::new));

    public static void register(IEventBus modBus) {
        modBus.addListener(ModConfigEvent.Loading.class, DisenchanterConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, DisenchanterConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, DisenchanterConfig::onUnload);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        MENUS.register(modBus);
        modBus.addListener(Disenchanters::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEM_LIST.forEach(item -> e.accept(item.get()));
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityOP.OP, TILE.get(), (t, side) -> t.energy);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TILE.get(), (t, side) -> t.energy);
        event.registerBlockEntity(Capabilities.Item.BLOCK, TILE.get(), (t, side) -> t.itemsFor(side)); // by side, as the Repair Station (#436)
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TILE.get(), (t, side) -> t.xpFluid); // #499 step 3: liquid XP in and out
    }
}
