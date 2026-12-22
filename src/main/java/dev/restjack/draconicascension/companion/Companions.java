package dev.restjack.draconicascension.companion;

import com.brandon3055.brandonscore.blocks.ItemBlockBCore;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import dev.restjack.draconicascension.ui.BreakTimes;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.UUID;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Crystal Companion registration (#613 part 1): the entity {@code crystal_companion}, its item (the creature while
 * picked up) and the item's data component. Part 3: the Dormant Crystal Core and Crystal Seed items and the Companion
 * Charger block. Part 5: the upgrade recipe type. Part 6: the Companion Whistle. The recipe is behind the {@code crystalCompanion} feature switch; the
 * entity and item are always registered, like every switched feature. Numbers in [crystalCompanion] of the server
 * config ({@link CompanionConfig}).
 */
public final class Companions {
    private Companions() {}

    /** The feature switch key. */
    public static final String FEATURE = "crystalCompanion";

    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<BlockEntityType<?>> TILES = DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    private static final DeferredRegister<net.minecraft.world.item.crafting.RecipeSerializer<?>> RECIPES = DeferredRegister.create(Registries.RECIPE_SERIALIZER, MODID);
    private static final DeferredRegister.DataComponents COMPONENTS = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** About 1 block tall and 1.5 long; the box is a little narrower so it fits through a one-block gap. */
    public static final DeferredHolder<EntityType<?>, EntityType<CrystalCompanion>> TYPE = ENTITIES.register("crystal_companion",
            id -> EntityType.Builder.<CrystalCompanion>of(CrystalCompanion::new, MobCategory.MISC)
                    .sized(0.8F, 1.0F).eyeHeight(0.8F).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, id)));

    /** The creature's data on its item. Synced, so the tooltip shows it. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<CompanionData>> DATA = COMPONENTS.registerComponentType("crystal_companion",
            b -> b.persistent(CompanionData.CODEC).networkSynchronized(CompanionData.STREAM_CODEC));

    /** The Crystal Companion item: a new one is crafted; a picked-up one holds its creature. Fire resistant, one a stack. */
    public static final DeferredHolder<Item, CompanionItem> ITEM = ITEMS.register("crystal_companion",
            id -> new CompanionItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).rarity(Rarity.UNCOMMON).stacksTo(1).fireResistant()));

    /** Part 3: the Dormant Crystal Core a companion leaves when it dies; holds all its data. */
    public static final DeferredHolder<Item, CompanionCoreItem> CORE = ITEMS.register("companion_core",
            id -> new CompanionCoreItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).rarity(Rarity.RARE).stacksTo(1).fireResistant(), CompanionLoop.CORE));

    /** Part 3: the Crystal Seed, a core after the water and glowstone ritual; regrows in a Companion Charger. */
    public static final DeferredHolder<Item, CompanionCoreItem> SEED = ITEMS.register("companion_seed",
            id -> new CompanionCoreItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).rarity(Rarity.RARE).stacksTo(1).fireResistant(), CompanionLoop.SEED));

    /** Part 6: the Companion Whistle, which calls its user's companions back to them. */
    public static final DeferredHolder<Item, CompanionWhistleItem> WHISTLE = ITEMS.register("companion_whistle",
            id -> new CompanionWhistleItem(new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).rarity(Rarity.UNCOMMON).stacksTo(1)));

    /** Part 3: the Companion Charger, a dark steel block that regrows a companion from its seed, for power. */
    public static final DeferredHolder<Block, CompanionChargerBlock> CHARGER = BLOCKS.register("companion_charger",
            id -> new CompanionChargerBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id)).mapColor(MapColor.COLOR_BLACK)
                    .sound(SoundType.METAL).strength(BreakTimes.untieredHardness(), BreakTimes.untieredResistance()).requiresCorrectToolForDrops()
                    .lightLevel(s -> 6)));

    public static final DeferredHolder<Item, ItemBlockBCore> CHARGER_ITEM = ITEMS.register("companion_charger",
            id -> new ItemBlockBCore(CHARGER.get(), new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id)).useBlockDescriptionPrefix().rarity(Rarity.UNCOMMON)));

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CompanionChargerTile>> CHARGER_TILE = TILES.register("companion_charger",
            () -> new BlockEntityType<>(CompanionChargerTile::new, CHARGER.get()));

    /** Part 5: the crafting upgrade (a picked-up companion and its tier's materials make it one tier up). */
    public static final DeferredHolder<net.minecraft.world.item.crafting.RecipeSerializer<?>, net.minecraft.world.item.crafting.RecipeSerializer<CompanionUpgradeRecipe>> UPGRADE_RECIPE =
            RECIPES.register("companion_upgrade", () -> CompanionUpgradeRecipe.SERIALIZER);

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        RECIPES.register(modBus);
        ITEMS.register(modBus);
        BLOCKS.register(modBus);
        TILES.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(TYPE.get(), CrystalCompanion.createAttributes().build()));
        modBus.addListener((RegisterCapabilitiesEvent e) -> {
            e.registerBlockEntity(CapabilityOP.OP, CHARGER_TILE.get(), (t, side) -> t.opStorage);
            e.registerBlockEntity(Capabilities.Energy.BLOCK, CHARGER_TILE.get(), (t, side) -> t.opStorage);
        });
        CompanionLoop.register();
    }

    /**
     * {@code player}'s companions out in the world, for the limit: the world's list (unloaded chunks too), or the loaded
     * ones when more (a creature from before the list joins it on its first tick).
     */
    public static int outFor(MinecraftServer server, UUID player) {
        return Math.max(CompanionIds.get(server).aliveOwned(player), ownedBy(server, player));
    }

    /** {@code player}'s companions out in loaded chunks, every dimension. */
    public static int ownedBy(MinecraftServer server, UUID player) {
        int n = 0;
        for (ServerLevel level : server.getAllLevels())
            n += level.getEntities(TYPE.get(), c -> c.isAlive() && c.getOwnerReference() != null && player.equals(c.getOwnerReference().getUUID())).size();
        return n;
    }

    /** True when a creature with id {@code id} is alive in a loaded chunk of any dimension. */
    public static boolean alive(MinecraftServer server, UUID id) {
        for (ServerLevel level : server.getAllLevels())
            if (!level.getEntities(TYPE.get(), c -> c.isAlive() && id.equals(c.companionId())).isEmpty()) return true;
        return false;
    }
}
