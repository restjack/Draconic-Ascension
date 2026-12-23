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
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import org.jspecify.annotations.Nullable;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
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
        CompanionSounds.register(modBus); // #613 polish: its own sounds
        modBus.addListener((EntityAttributeCreationEvent e) -> e.put(TYPE.get(), CrystalCompanion.createAttributes().build()));
        modBus.addListener((RegisterCapabilitiesEvent e) -> {
            e.registerBlockEntity(CapabilityOP.OP, CHARGER_TILE.get(), (t, side) -> t.opStorage);
            e.registerBlockEntity(Capabilities.Energy.BLOCK, CHARGER_TILE.get(), (t, side) -> t.opStorage);
        });
        CompanionLoop.register();
        modBus.addListener(CompanionNet::register); // #671: the settings screen
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent e) -> CompanionScreen.forget(e.getEntity().getUUID()));
        // #626: "last seen" is written at every level save and when the server stops, not only when a chunk unloads
        // while the server runs, so after a restart it never points to an old chunk
        NeoForge.EVENT_BUS.addListener((LevelEvent.Save e) -> {
            if (e.getLevel() instanceof ServerLevel sl) noteSeen(sl.getServer(), sl);
        });
        NeoForge.EVENT_BUS.addListener((ServerStoppingEvent e) -> noteSeen(e.getServer(), null));
        // #621: a player's thrown items and death drops carry that player's id, so a Collector of someone else leaves them
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.item.ItemTossEvent e) -> CompanionWork.tagDrop(e.getEntity(), e.getPlayer()));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingDropsEvent e) -> {
            if (e.getEntity() instanceof net.minecraft.world.entity.player.Player p)
                for (net.minecraft.world.entity.item.ItemEntity drop : e.getDrops()) CompanionWork.tagDrop(drop, p);
        });
    }

    /** #626: every loaded companion of {@code level} (null: every level) writes where it is to the world's list. */
    static void noteSeen(MinecraftServer server, @Nullable ServerLevel level) {
        for (CrystalCompanion c : loaded(server))
            if (level == null || c.level() == level) c.noteSeen();
    }

    /**
     * {@code player}'s companions out in the world, for the limit: the world's list (unloaded chunks too), or the loaded
     * ones when more (a creature from before the list joins it on its first tick).
     */
    public static int outFor(MinecraftServer server, UUID player) {
        return Math.max(CompanionIds.get(server).aliveOwned(player), ownedBy(server, player));
    }

    /** {@code player}'s companions out in loaded chunks, every dimension (old copies left out, #615). */
    public static int ownedBy(MinecraftServer server, UUID player) {
        return owned(server, player).size();
    }

    /** {@code player}'s companions out in loaded chunks, every dimension (old copies left out). */
    public static List<CrystalCompanion> owned(MinecraftServer server, UUID player) {
        List<CrystalCompanion> out = new ArrayList<>();
        for (CrystalCompanion c : loaded(server))
            if (!c.stale() && player.equals(c.ownerId())) out.add(c);
        return out;
    }

    /** True when a creature with id {@code id} (not an old copy, #615) is alive in a loaded chunk of any dimension. */
    public static boolean alive(MinecraftServer server, UUID id) {
        for (CrystalCompanion c : loaded(server))
            if (!c.stale() && id.equals(c.companionId())) return true;
        return false;
    }

    // ---- the loaded companions (#623) ----

    /**
     * Every Crystal Companion the server has added to a level and not yet removed. A short list (a few per player), so
     * the "is it out?" checks look through it instead of every entity of every level. A creature whose chunk is no
     * longer loaded with its entities stays in it until it is removed, but {@link #loaded} leaves it out.
     */
    private static final Set<CrystalCompanion> LOADED = Collections.newSetFromMap(new IdentityHashMap<>());

    /** A creature joined a server level (placed, regrown, loaded with its chunk, or after a dimension change). */
    static void track(CrystalCompanion c) {
        if (c.level() instanceof ServerLevel) LOADED.add(c);
    }

    /** A creature left the world (died, picked up, unloaded with its chunk, or another removal). */
    static void untrack(CrystalCompanion c) {
        LOADED.remove(c);
    }

    /**
     * The live creatures in loaded chunks of {@code server}, every dimension, old copies too (the same ones a search of
     * every level's entities finds). Callers that count companions leave out {@link CrystalCompanion#stale old copies}.
     */
    public static List<CrystalCompanion> loaded(MinecraftServer server) {
        List<CrystalCompanion> out = new ArrayList<>();
        for (Iterator<CrystalCompanion> it = LOADED.iterator(); it.hasNext(); ) {
            CrystalCompanion c = it.next();
            if (c.isRemoved()) {
                it.remove();
                continue;
            }
            if (c.isAlive() && c.level() instanceof ServerLevel sl && sl.getServer() == server && sl.getEntity(c.getId()) == c) out.add(c);
        }
        return out;
    }
}
