package dev.restjack.draconicascension.chaoscrop;

import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.advancement.DATriggers;
import net.minecraft.core.component.DataComponentGetter;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Chaos crop: a Mystical Agriculture crop that grows Chaos Essence (729 = 1 Chaos Shard) on a powered Chaos Crux, or
 * in an AgriTech Evolved planter next to a powered Chaos Planter Feeder. Only called with Mystical Agriculture loaded.
 * <p>
 * Soft dependencies: Mystical Agriculture, Cucumber and AgriTech types live only in {@code chaoscrop.ma} and
 * {@code chaoscrop.agritech}. MA loads {@code ma.DAMysticalPlugin} itself (annotation scan), which registers the crop
 * (block {@code mysticalagriculture:chaos_crop}, items {@code mysticalagriculture:chaos_seeds} / {@code chaos_essence})
 * and hands the crop block and items to this class as plain Minecraft types.
 */
public final class ChaosCrop {
    private ChaosCrop() {}

    /** MA's crop id, used by the {@code mysticalagriculture:crop_enabled} recipe condition. */
    public static final Identifier CROP_ID = Identifier.fromNamespaceAndPath(MODID, "chaos");
    public static final String AGRITECH = "agritechevolved";

    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MODID);
    private static final DeferredRegister<DataComponentType<?>> DATA = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** OP stored in a broken Chaos Crux or Chaos Planter Feeder ({@code {op: <long>}}); the loot tables copy it onto the item. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CustomData>> OP_DATA = DATA.register("chaos_crop_data",
            () -> DataComponentType.<CustomData>builder().persistent(CustomData.CODEC).networkSynchronized(CustomData.STREAM_CODEC).build());

    public static final DeferredHolder<Block, ChaosCruxBlock> CRUX = BLOCKS.register("chaos_crux", id -> new ChaosCruxBlock(props(id)));
    public static final DeferredHolder<Block, ChaosFeederBlock> FEEDER = BLOCKS.register("chaos_feeder", id -> new ChaosFeederBlock(props(id)));

    public static final DeferredHolder<Item, ItemBlockBCore> CRUX_ITEM = ITEMS.register("chaos_crux", id -> new ItemBlockBCore(CRUX.get(),
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(Rarity.EPIC)));
    public static final DeferredHolder<Item, ItemBlockBCore> FEEDER_ITEM = ITEMS.register("chaos_feeder", id -> new ItemBlockBCore(FEEDER.get(),
            new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(Rarity.EPIC)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChaosCruxTile>> CRUX_TILE = TILES.register("chaos_crux",
            () -> new BlockEntityType<>(ChaosCruxTile::new, CRUX.get()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<ChaosFeederTile>> FEEDER_TILE = TILES.register("chaos_feeder",
            () -> new BlockEntityType<>(ChaosFeederTile::new, FEEDER.get()));

    /** DA's counters on an AgriTech planter growing Chaos Seeds. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<PlanterState>> PLANTER = ATTACHMENTS.register("chaos_planter",
            () -> AttachmentType.builder(PlanterState::new).serialize(PlanterState.CODEC).build());

    /** AgriTech's planter block entity types (basic and advanced). */
    private static final Set<Identifier> PLANTER_TYPES = Set.of(Identifier.fromNamespaceAndPath(AGRITECH, "planter_block_be"),
            Identifier.fromNamespaceAndPath(AGRITECH, "advanced_planter_block_be"));

    private static volatile boolean active;
    private static volatile Block cropBlock;
    private static volatile Supplier<Item> essence = () -> Items.AIR, seeds = () -> Items.AIR;
    private static volatile Consumer<Boolean> enabledHook = b -> {};

    private static BlockBehaviour.Properties props(Identifier id) {
        return BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_RED)
                .sound(SoundType.METAL).strength(20F, 1200F).requiresCorrectToolForDrops()
                .lightLevel(s -> s.hasProperty(ChaosCruxBlock.POWERED) && s.getValue(ChaosCruxBlock.POWERED) ? 7 : 0);
    }

    public static void register(IEventBus modBus, ModContainer container) {
        active = true;
        container.registerConfig(ModConfig.Type.COMMON, CropConfig.SPEC, MODID + "-chaoscrop.toml");
        modBus.addListener(ModConfigEvent.Loading.class, CropConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, CropConfig::onConfig);
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TILES.register(modBus);
        ATTACHMENTS.register(modBus);
        DATA.register(modBus);
        modBus.addListener(ChaosCrop::capabilities);
        ChaosRecipeReload.register(); // drops other mods' recipes that make Chaos Essence (MA's Farmer)
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, ChaosCrop::onBreak); // "Chaos crop harvested" advancement (issue #13)
        if (ModList.get().isLoaded(AGRITECH)) dev.restjack.draconicascension.chaoscrop.agritech.PlanterHooks.register();
        DraconicAscension.LOG.info("Chaos crop on (Mystical Agriculture found{})", ModList.get().isLoaded(AGRITECH) ? ", AgriTech planters too" : "");
    }

    // ------------------------------------------------------------------ stored OP on the item

    /** Puts the tile's OP on the dropped item (none when empty, so an empty block stacks with new ones). */
    static void saveOp(DataComponentMap.Builder components, long op) {
        if (op > 0) {
            CompoundTag tag = new CompoundTag();
            tag.putLong("op", op);
            components.set(OP_DATA.get(), CustomData.of(tag));
        }
    }

    /** OP saved on an item (0 if none). */
    public static long savedOp(DataComponentGetter components) {
        CustomData d = components.get(OP_DATA.get());
        return d == null ? 0 : Math.max(0, d.copyTag().getLongOr("op", 0L));
    }

    /** Sets the buffer to {@code op}, growing the capacity if the saved OP is more than it holds. */
    static void setOp(OPStorage storage, long op) {
        long e = Math.max(0, op);
        if (e > storage.getMaxOPStored()) storage.setCapacity(e);
        storage.modifyEnergyStored(e - storage.getOPStored());
    }

    private static void capabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(CapabilityOP.OP, CRUX_TILE.get(), (t, side) -> t.opStorage);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, CRUX_TILE.get(), (t, side) -> t.opStorage);
        event.registerBlockEntity(CapabilityOP.OP, FEEDER_TILE.get(), (t, side) -> t.opStorage);
        event.registerBlockEntity(Capabilities.Energy.BLOCK, FEEDER_TILE.get(), (t, side) -> t.opStorage);
    }

    // ------------------------------------------------------------------ hand-off from the MA plugin (plain types only)

    /** True once {@link #register} ran (Mystical Agriculture is loaded). */
    public static boolean active() {
        return active;
    }

    /** Called by the crop block's constructor. */
    public static void bindCropBlock(Block block) {
        cropBlock = block;
    }

    /** Called by the MA plugin: our essence and seeds (registered by MA), and how to switch the crop on or off. */
    public static void bind(Supplier<Item> essenceItem, Supplier<Item> seedsItem, Consumer<Boolean> onEnabled) {
        essence = essenceItem;
        seeds = seedsItem;
        enabledHook = onEnabled;
        onEnabled.accept(CropConfig.enabled());
    }

    static void applyEnabled(boolean on) {
        enabledHook.accept(on);
    }

    /** A fully grown Chaos crop: breaking it is a harvest. */
    public static boolean isRipe(BlockState state) {
        return isCrop(state) && state.getBlock() instanceof CropBlock cb && cb.isMaxAge(state);
    }

    private static void onBreak(BreakBlockEvent event) {
        if (event.isCanceled() || !(event.getPlayer() instanceof ServerPlayer player) || !isRipe(event.getState())) return;
        DATriggers.fire(DATriggers.CHAOS_CROP_HARVESTED, player);
    }

    public static boolean isCrop(BlockState state) {
        Block b = cropBlock;
        return b != null && state.is(b);
    }

    public static Item essence() {
        Item i = essence.get();
        return i == null ? Items.AIR : i;
    }

    public static Item seeds() {
        Item i = seeds.get();
        return i == null ? Items.AIR : i;
    }

    public static boolean isSeeds(ItemStack stack) {
        Item s = seeds();
        return s != Items.AIR && stack.is(s);
    }

    public static boolean isEssence(ItemStack stack) {
        Item e = essence();
        return e != Items.AIR && stack.is(e);
    }

    /** An AgriTech planter, found by block entity type so no AgriTech class is needed here. */
    public static boolean isPlanter(BlockEntity be) {
        if (be == null) return false;
        Identifier id = BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(be.getType());
        return id != null && PLANTER_TYPES.contains(id);
    }
}
