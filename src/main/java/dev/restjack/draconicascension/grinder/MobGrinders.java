package dev.restjack.draconicascension.grinder;

import dev.restjack.draconicascension.ui.BreakTimes;
import com.brandon3055.brandonscore.blocks.BlockBCore;
import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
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
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Mob Grinder tiers (job 12): Wyvern, Draconic and Chaotic grinders above Draconic Evolution's own Grinder (the Drake
 * tier), one block entity, one menu, their own config file. Each is made by fusion from the tier below. Only called with
 * Draconic Evolution loaded.
 */
public final class MobGrinders {
    private MobGrinders() {}

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    private static final DeferredRegister<DataComponentType<?>> DATA = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** Settings, filter, energy and XP of a broken grinder; copied by the loot table, carried up by the fusion upgrade. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> GRINDER_DATA = DATA.register("mob_grinder_data",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    public static final List<DeferredHolder<Block, MobGrinderBlock>> BLOCK_LIST = new ArrayList<>();
    public static final List<DeferredHolder<Item, GrinderItem>> ITEM_LIST = new ArrayList<>();
    /** Creative Mob Grinder (#181): the Chaotic grinder's numbers, runs with no power. Not in BLOCK_LIST (index = tier). */
    public static final DeferredHolder<Block, MobGrinderBlock> CREATIVE;

    static {
        Rarity[] rarity = {Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};
        for (int tier = 0; tier < GrinderLogic.TIERS; tier++) {
            int t = tier;
            String name = GrinderLogic.TIER_NAMES[t] + "_mob_grinder";
            var block = BLOCKS.register(name, id -> new MobGrinderBlock(BlockBehaviour.Properties.of()
                    .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_GRAY).sound(SoundType.METAL)
                    .strength(BreakTimes.Table.MACHINE.hardness(BreakTimes.WYVERN + t), BreakTimes.Table.MACHINE.resistance(BreakTimes.WYVERN + t)).noOcclusion().requiresCorrectToolForDrops(), t));
            BLOCK_LIST.add(block);
            ITEM_LIST.add(ITEMS.register(name, id -> new GrinderItem(block.get(),
                    new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(rarity[t]))));
        }
        String name = dev.restjack.draconicascension.ui.CreativeTier.id("mob_grinder");
        CREATIVE = BLOCKS.register(name, id -> new MobGrinderBlock(BlockBehaviour.Properties.of()
                .setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_GRAY).sound(SoundType.METAL)
                .strength(BreakTimes.Table.MACHINE.hardness(BreakTimes.CREATIVE), BreakTimes.Table.MACHINE.resistance(BreakTimes.CREATIVE)).noOcclusion().requiresCorrectToolForDrops(),
                GrinderLogic.TIERS - 1, true)); // the grinder's own index: 2 = Chaotic
        ITEM_LIST.add(ITEMS.register(name, id -> new GrinderItem(CREATIVE.get(),
                new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(Rarity.EPIC))));
    }

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MobGrinderTile>> TILE = TILES.register("mob_grinder",
            () -> new BlockEntityType<>(MobGrinderTile::new, java.util.stream.Stream.concat(BLOCK_LIST.stream(), java.util.stream.Stream.of(CREATIVE)).map(DeferredHolder::get).toArray(Block[]::new)));

    public static final DeferredHolder<MenuType<?>, MenuType<GrinderMenu>> MENU = MENUS.register("mob_grinder",
            () -> IMenuTypeExtension.create(GrinderMenu::new));

    /** The block item: the fusion upgrade (lower tier as catalyst) copies the saved settings onto the result. */
    public static final class GrinderItem extends ItemBlockBCore implements IFusionDataTransfer {
        GrinderItem(Block block, Item.Properties properties) {
            super(block, properties);
        }

        @Override
        public void transferIngredientData(ItemStack result, IFusionInventory inv, HolderLookup.Provider provider) {
            ItemStack catalyst = inv.getCatalystStack();
            CustomData d = catalyst.get(GRINDER_DATA.get());
            if (d != null) {
                result.set(GRINDER_DATA.get(), d);
                return;
            }
            // Draconic Evolution's Grinder (the Wyvern catalyst): Brandon's Core saved its data on the item when broken.
            CompoundTag de = fromDeGrinder(catalyst, GrinderConfig.tuning().xpTank()[((MobGrinderBlock) getBlock()).tier]);
            if (de != null) result.set(GRINDER_DATA.get(), CustomData.of(de));
        }
    }

    /** XP stored on a broken Draconic Evolution Grinder item (0 when none). */
    public static int deGrinderXp(ItemStack stack) {
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null) return 0;
        return Math.max(0, custom.copyTag().getCompoundOrEmpty(BlockBCore.BC_TILE_DATA_TAG)
                .getCompoundOrEmpty(BlockBCore.BC_MANAGED_DATA_FLAG).getIntOr("stored_xp", 0));
    }

    /**
     * Our settings tag from a broken Draconic Evolution Grinder item, or null when it carries nothing. Brandon's Core
     * writes a broken block's data into {@code custom_data.bc_tile_data}: managed fields saved to the item under
     * {@code bc_managed_data} (DE's {@code stored_xp}), item-saved objects by name ({@code entity_filter}, the same
     * Brandon's Core filter NBT our tiers use) and capabilities under {@code bc_caps} ({@code energy}, {@code inventory}:
     * slot 0 power, slot 1 weapon, as ours). XP above our tank is lost.
     */
    static @Nullable CompoundTag fromDeGrinder(ItemStack stack, int tank) {
        CustomData custom = stack.get(DataComponents.CUSTOM_DATA);
        if (custom == null) return null;
        CompoundTag de = custom.copyTag().getCompoundOrEmpty(BlockBCore.BC_TILE_DATA_TAG);
        if (de.isEmpty()) return null;
        CompoundTag t = new CompoundTag();
        int xp = deGrinderXp(stack);
        long kept = GrinderLogic.carriedXp(xp, tank)[0];
        if (kept > 0) t.putInt("xp", (int) kept);
        de.getCompound("entity_filter").filter(f -> !f.isEmpty()).ifPresent(f -> t.put("filter", f.copy()));
        CompoundTag caps = de.getCompoundOrEmpty("bc_caps");
        long energy = caps.getCompoundOrEmpty("energy").getLongOr("energy", 0L);
        if (energy > 0) t.putLong("e", energy);
        caps.getCompound("inventory").filter(i -> !i.isEmpty()).ifPresent(i -> t.put("inv", i.copy()));
        return t.isEmpty() ? null : t;
    }

    public static void register(IEventBus modBus, ModContainer container) {
        // SERVER: in config/ (NeoForge 26.1), and NeoForge sends the server's copy to each player at login and on
        // every change, so screens and tooltips show the server's numbers.
        modBus.addListener(ModConfigEvent.Loading.class, GrinderConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, GrinderConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, GrinderConfig::onUnload);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        MENUS.register(modBus);
        DATA.register(modBus);
        modBus.addListener(MobGrinders::capabilities);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) ITEM_LIST.forEach(item -> e.accept(item.get()));
        });
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityOP.OP, TILE.get(), (t, side) -> t.opStorage);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, TILE.get(), (t, side) -> t.opStorage);
        event.registerBlockEntity(Capabilities.Item.BLOCK, TILE.get(), (t, side) -> t.automation);
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, TILE.get(), (t, side) -> t.fluid());
    }
}
