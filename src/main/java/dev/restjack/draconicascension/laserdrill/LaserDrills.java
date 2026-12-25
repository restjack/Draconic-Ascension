package dev.restjack.draconicascension.laserdrill;

import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.capability.CapabilityOP;
import com.brandon3055.draconicevolution.api.DataComponentAccessor;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.modules.lib.ModularOPStorage;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleHostImpl;
import com.brandon3055.draconicevolution.init.TechProperties;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.Block;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.access.ItemAccess;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Crystal Laser Drill registration (#375): four items {@code <tier>_laser_drill} (Drake, Wyvern, Draconic, Chaotic),
 * the module host / OP / FE capabilities (Draconic gives them only to its own items, so they are registered here the
 * way the Scythe and Drake gear do), the per-player mining state (never saved) and the immune tag. Numbers in
 * [laserDrill] of the server config; recipes behind the {@code laserDrill} feature switch, the items are always
 * registered. Only called with Draconic Evolution loaded.
 */
public final class LaserDrills {
    private LaserDrills() {}

    /** The feature switch key. */
    public static final String FEATURE = "laserDrill";

    /** Blocks the drill never mines, besides unbreakable ones (empty by default; packs add to it). */
    public static final TagKey<Block> IMMUNE = TagKey.create(Registries.BLOCK, Identifier.fromNamespaceAndPath(MODID, "laser_drill_immune"));

    private static final TechLevel[] LEVELS = {TechLevel.DRACONIUM, TechLevel.WYVERN, TechLevel.DRACONIC, TechLevel.CHAOTIC};
    private static final Rarity[] RARITY = {Rarity.COMMON, Rarity.UNCOMMON, Rarity.RARE, Rarity.EPIC};

    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, MODID);
    private static final DeferredRegister<DataComponentType<?>> DATA = DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, MODID);

    /** Part 2: the strip's settings, saved by name so later parts can add more; a missing field takes its default. */
    static final Codec<LaserDrillMath.Settings> SETTINGS_CODEC = RecordCodecBuilder.create(b -> b.group(
            Codec.INT.optionalFieldOf("mode", LaserDrillMath.Settings.DEFAULT.mode()).forGetter(LaserDrillMath.Settings::mode),
            Codec.INT.optionalFieldOf("depth", LaserDrillMath.Settings.DEFAULT.depth()).forGetter(LaserDrillMath.Settings::depth),
            Codec.INT.optionalFieldOf("length", LaserDrillMath.Settings.DEFAULT.length()).forGetter(LaserDrillMath.Settings::length),
            Codec.INT.optionalFieldOf("range", LaserDrillMath.Settings.DEFAULT.range()).forGetter(LaserDrillMath.Settings::range),
            Codec.BOOL.optionalFieldOf("keep_floor", LaserDrillMath.Settings.DEFAULT.keepFloor()).forGetter(LaserDrillMath.Settings::keepFloor),
            Codec.INT.optionalFieldOf("volume", LaserDrillMath.Settings.DEFAULT.volume()).forGetter(LaserDrillMath.Settings::volume),
            Codec.BOOL.optionalFieldOf("magnet", LaserDrillMath.Settings.DEFAULT.magnet()).forGetter(LaserDrillMath.Settings::magnet),
            Codec.BOOL.optionalFieldOf("chest", LaserDrillMath.Settings.DEFAULT.chest()).forGetter(LaserDrillMath.Settings::chest),
            Codec.BOOL.optionalFieldOf("light", LaserDrillMath.Settings.DEFAULT.light()).forGetter(LaserDrillMath.Settings::light),
            Codec.INT.optionalFieldOf("fill", LaserDrillMath.Settings.DEFAULT.fill()).forGetter(LaserDrillMath.Settings::fill),
            Codec.INT.optionalFieldOf("tank", LaserDrillMath.Settings.DEFAULT.tank()).forGetter(LaserDrillMath.Settings::tank),
            // #403: a drill saved before has no "hum": it takes the old "volume" (LaserDrillMath.hum)
            Codec.INT.optionalFieldOf("hum").forGetter(s -> java.util.Optional.of(s.hum())),
            Codec.BOOL.optionalFieldOf("muted", false).forGetter(LaserDrillMath.Settings::muted)
    ).apply(b, (m, d, l, r, f, v, mg, ch, li, fi, ta, hu, mu) ->
            new LaserDrillMath.Settings(m, d, l, r, f, v, mg, ch, li, fi, ta, LaserDrillMath.hum(hu.orElse(null), v), mu).clamped()));
    /** By hand: thirteen fields are more than {@code StreamCodec.composite} takes. */
    static final StreamCodec<RegistryFriendlyByteBuf, LaserDrillMath.Settings> SETTINGS_STREAM = StreamCodec.of((buf, s) -> {
        buf.writeVarInt(s.mode());
        buf.writeVarInt(s.depth());
        buf.writeVarInt(s.length());
        buf.writeVarInt(s.range());
        buf.writeBoolean(s.keepFloor());
        buf.writeVarInt(s.volume());
        buf.writeBoolean(s.magnet());
        buf.writeBoolean(s.chest());
        buf.writeBoolean(s.light());
        buf.writeVarInt(s.fill());
        buf.writeVarInt(s.tank());
        buf.writeVarInt(s.hum());
        buf.writeBoolean(s.muted());
    }, buf -> new LaserDrillMath.Settings(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean(), buf.readVarInt(),
            buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(), buf.readBoolean()));
    /**
     * Part 2: mode, depth, tunnel length, range, keep floor and volume (the size is Draconic's "Mining AOE" grid setting).
     * Part 3: Magnet and Chest (a drill saved before part 3 reads them as on). Part 3b: Light, Fill and Tank (a drill
     * saved before reads Light on, Fill cobblestone, Tank fluids). #403: the old Volume became the break sounds and a
     * new Laser hum ("hum", a drill saved before takes its Volume) and Mute ("muted", off).
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LaserDrillMath.Settings>> SETTINGS = DATA.register("laser_drill_settings",
            () -> DataComponentType.<LaserDrillMath.Settings>builder().persistent(SETTINGS_CODEC).networkSynchronized(SETTINGS_STREAM).build());

    /** Part 3: the container a Rift Link module sends drops to (none on a new drill). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LaserDrillLink.Link>> LINK = DATA.register("laser_drill_link",
            () -> DataComponentType.<LaserDrillLink.Link>builder().persistent(LaserDrillLink.Link.CODEC).networkSynchronized(LaserDrillLink.Link.STREAM_CODEC).build());

    /** Part 3b: the Rift Tank channel a Tank Link module sends lava, water and XP to (none on a new drill). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LaserDrillTank.TankLink>> TANK = DATA.register("laser_drill_tank",
            () -> DataComponentType.<LaserDrillTank.TankLink>builder().persistent(LaserDrillTank.TankLink.CODEC).networkSynchronized(LaserDrillTank.TankLink.STREAM_CODEC).build());

    /** Part 4: the Filter module's boxes and rules ({@link LaserFilters}); kept when the module comes out and through fusion. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LaserFilter.Filter>> FILTER = DATA.register("laser_drill_filter",
            () -> DataComponentType.<LaserFilter.Filter>builder().persistent(LaserFilters.CODEC).networkSynchronized(LaserFilters.STREAM).build());

    /**
     * #400: the module kinds switched off on the strip's Modules tab (Draconic module type names, sorted). Missing on a
     * new drill and on one saved before #400: every module on.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<List<String>>> OFF = DATA.register("laser_drill_off",
            () -> DataComponentType.<List<String>>builder().persistent(Codec.STRING.listOf())
                    .networkSynchronized(ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(64))).build());

    /**
     * #437: the Restore module's settings ({@link LaserRestore.Settings}: the Material), saved by name so 437b and 437c
     * can add theirs beside it; missing on a new drill (Dirt and stone).
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LaserRestore.Settings>> RESTORE = DATA.register("laser_drill_restore",
            () -> DataComponentType.<LaserRestore.Settings>builder().persistent(LaserDrillRestore.SETTINGS_CODEC)
                    .networkSynchronized(LaserDrillRestore.SETTINGS_STREAM).build());

    /**
     * #437 (437c): the Restore store, the dirt and stone the drill keeps for filling ({@link LaserRestore.Store}); missing
     * on a new drill and when empty. Kept when the module comes out, so nothing in it is lost.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LaserRestore.Store>> RESTORE_STORE = DATA.register("laser_drill_restore_store",
            () -> DataComponentType.<LaserRestore.Store>builder().persistent(LaserDrillRestore.STORE_CODEC)
                    .networkSynchronized(LaserDrillRestore.STORE_STREAM).build());

    /**
     * #438: the drill's area restore (a first corner, or the job between two corners), saved on the drill so a job
     * goes on after a restart; sent to its holder for the tooltip.
     */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<LaserRestore.Area>> RESTORE_AREA = DATA.register("laser_drill_restore_area",
            () -> DataComponentType.<LaserRestore.Area>builder().persistent(LaserDrillRestore.AREA_CODEC)
                    .networkSynchronized(LaserDrillRestore.AREA_STREAM).build());

    private static final DeferredRegister<net.minecraft.sounds.SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MODID);
    /** Part 5: the hum while the beam fires (sounds.json points it at vanilla's beacon hum; DA ships no sound files). */
    public static final DeferredHolder<net.minecraft.sounds.SoundEvent, net.minecraft.sounds.SoundEvent> HUM = SOUNDS.register("item.laser_drill.hum",
            id -> net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id));

    private static final DeferredRegister<net.minecraft.world.inventory.MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, MODID);
    /** Part 4: the filter screen (player inventory only; the boxes are ghost boxes). */
    public static final DeferredHolder<net.minecraft.world.inventory.MenuType<?>, net.minecraft.world.inventory.MenuType<LaserFilterMenu>> FILTER_MENU =
            MENUS.register("laser_filter", () -> net.neoforged.neoforge.common.extensions.IMenuTypeExtension.create(LaserFilterMenu::new));

    /** The drill's strip settings (the defaults on a new drill). */
    public static LaserDrillMath.Settings settings(ItemStack stack) {
        return stack.getOrDefault(SETTINGS.get(), LaserDrillMath.Settings.DEFAULT).clamped();
    }

    public static void setSettings(ItemStack stack, LaserDrillMath.Settings s) {
        stack.set(SETTINGS.get(), s.clamped());
    }

    /** ITEM_LIST.get(tier), 0 Drake to 3 Chaotic. */
    public static final List<DeferredHolder<Item, LaserDrillItem>> ITEM_LIST = new ArrayList<>();

    static {
        for (int tier = 0; tier < LaserDrillMath.TIERS; tier++) {
            int t = tier;
            ITEM_LIST.add(ITEMS.register(LaserDrillMath.TIER_NAMES[t] + "_laser_drill", id -> {
                TechProperties p = new TechProperties(LEVELS[t]);
                p.rarity(RARITY[t]).stacksTo(1).fireResistant();
                p.setId(ResourceKey.create(Registries.ITEM, id));
                return new LaserDrillItem(LEVELS[t], p, t);
            }));
        }
    }

    /**
     * #401: the Creative Laser Drill: the Chaotic drill (tier 3) with every module built in ({@link LaserDrillBuiltIn})
     * and no energy cost. Creative tab only; no recipe makes it.
     */
    public static final DeferredHolder<Item, LaserDrillItem> CREATIVE = ITEMS.register("creative_laser_drill", id -> {
        TechProperties p = new TechProperties(TechLevel.CHAOTIC);
        p.rarity(Rarity.EPIC).stacksTo(1).fireResistant();
        p.setId(ResourceKey.create(Registries.ITEM, id));
        return new LaserDrillItem(TechLevel.CHAOTIC, p, LaserDrillMath.CHAOTIC, true);
    });

    /** Every drill item: the four tiers and #401 the Creative one. */
    public static List<LaserDrillItem> all() {
        List<LaserDrillItem> out = new ArrayList<>();
        for (DeferredHolder<Item, LaserDrillItem> h : ITEM_LIST) out.add(h.get());
        out.add(CREATIVE.get());
        return out;
    }

    /** One block the beam is working on. */
    static final class Work {
        final int id;
        double done;
        int needed;
        int stage = -1;

        Work(int id) {
            this.id = id;
        }
    }

    /**
     * One player's drilling: the blocks in progress, their crack ids, the last refusal and bar times, and (part 2) the
     * locked vein or tunnel.
     */
    public static final class State {
        final Map<BlockPos, Work> blocks = new HashMap<>();
        int nextId;
        long lastFail = Long.MIN_VALUE;
        /** Part 2: the last mining bar and the last low-energy warning (game time). */
        long lastBar = Long.MIN_VALUE, lastLow = Long.MIN_VALUE;
        /** #679: the blocks left shown on the last bar, and how often it was counted (tests). */
        int left, leftCounts;
        /** Part 3: the last note (a usable block in the way, a full or far linked chest). */
        long lastNote = Long.MIN_VALUE;
        /** #608: when each Rift Link fallback reason was last said (game time), and the last one said (tests). */
        final java.util.Map<LaserDrillLink.Status, Long> linkReasons = new java.util.EnumMap<>(LaserDrillLink.Status.class);
        LaserDrillLink.Status lastLinkReason;
        /** Part 2: the low-energy warning was given and the drill has not been above the line since. */
        boolean lowWarned;
        /** Part 2, Vein: the vein being mined (null = none). */
        java.util.Set<BlockPos> vein;
        Block veinBlock;
        /** Part 2, Tunnel: where it started, its axis and way, size and length (null start = none). */
        BlockPos tunnelStart;
        net.minecraft.core.Direction tunnelFace;
        int tunnelRadius, tunnelLength;
        /** Part 3b: the Light Placer's last torches (for the spacing), oldest first. */
        final java.util.ArrayDeque<BlockPos> torches = new java.util.ArrayDeque<>();
        /** Part 3b: the last Ore Ping (game time) and how many ores it found. */
        long lastPing = Long.MIN_VALUE;
        int lastPingFound;
        /** #402: the last tick a drill in a hand ticked, the summary line last worked out, one waiting, how many sent (tests). */
        long lastHeld = Long.MIN_VALUE;
        Object lastSummary;
        boolean summaryPending;
        int summaries;
        /** Part 3b: what the world modules did in the last tick (tests). */
        LaserDrillWorld.Done lastWorld = LaserDrillWorld.Done.NONE;

        /**
         * #484: GameTest-only numbers for this player's drill ({@code null} = the config's, always in play; never saved).
         * Tests set these instead of the shared config, which another test's config save can reload mid-test (#483).
         */
        public LaserDrillMath.Extras testExtras;
        public LaserDrillMath.Tuning testTuning;
        public Boolean testOneBreakSound;

        /** #406: the sneak lock ({@link LaserDrillLock}): its phase, the block and face it started at, its box and the beam's end. */
        LaserDrillLock.Phase lock = LaserDrillLock.Phase.OFF;
        BlockPos lockAt;
        net.minecraft.core.Direction lockFace;
        int[] lockBox;
        net.minecraft.world.phys.Vec3 lockTarget;
        /** #406: what the watchers were last told (phase on, the beam's end) and when (game time). */
        boolean lockSentOn;
        net.minecraft.world.phys.Vec3 lockSentTarget;
        long lockSentAt = Long.MIN_VALUE;
        /** #406: lock messages made (tests). */
        int locksSent;

        /** #418: the last digs the undo can put back (never saved: gone on logout), the last undo and what the client was told. */
        final LaserUndo.History<net.minecraft.world.level.block.state.BlockState> undo = new LaserUndo.History<>();
        long lastUndo = Long.MIN_VALUE;
        int undoSentDigs = -1, undoSentBlocks = -1;
        /** #438: when the strip was last told (a running area job's count goes at most once a second). */
        long undoSentAt = Long.MIN_VALUE;

        /** #418: digs that can be undone now (tests). */
        public int undoDigs() {
            return undo.size();
        }

        /** #437: the restores the undo can take back (never saved), as {@link #undo} keeps digs. */
        final LaserUndo.History<LaserDrillRestore.Placed> restoreUndo = new LaserUndo.History<>();
        /** #437: a GameTest's seed copies for this player (null: the level's own, {@link SeedTerrain#of}). */
        public SeedTerrain.Source restoreSource;
        /** #437: what the last restore tick did (tests). */
        public LaserDrillRestore.Done lastRestore = LaserDrillRestore.Done.NONE;
        /** #437: structure boxes per chunk for this tick (cleared each tick). */
        final java.util.Map<Long, java.util.List<net.minecraft.world.level.levelgen.structure.BoundingBox>> restoreGuards = new java.util.HashMap<>();
        /** #489: per run of a restore, whether a 16x16x16 section may hold a stop block (section key to answer). */
        final it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap restoreStop = new it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap();

        /**
         * #438: the area job running now (ahead of what is saved on its drill), when it last ticked and was saved, when it
         * may try again after a stop; a job Undo or cancel stopped ({@code areaCancel}, its id: its drill drops it).
         */
        LaserRestore.Area area;
        long areaTicked = Long.MIN_VALUE, areaSaved = Long.MIN_VALUE, areaRetry = Long.MIN_VALUE;
        long areaCancel;
        /** #438: the job {@link #areaUndo} belongs to. */
        long areaUndoId;
        /** #438: the last area job's Undo (one entry for the whole job; never saved), and a take-back in progress. */
        LaserUndo.Entry<LaserDrillRestore.Placed> areaUndo;
        LaserRestoreArea.TakeBack areaTakeBack;
        /** #476: blocks the job {@link #areaVaultId} took from the linked Rift Vault since it was picked up (never saved). */
        long areaVaultId;
        int areaFromVault;
        /** #438: GameTests' own limits for this player (null: the config's), and which chunks count as loaded (null: the level's). */
        public LaserRestore.Limits areaLimits;
        public java.util.function.LongPredicate areaLoaded;

        /** #438: the area job running now (tests). */
        public LaserRestore.Area area() {
            return area;
        }

        /** #438: blocks the last area job's Undo keeps (tests). */
        public int areaUndoBlocks() {
            return areaUndo == null ? 0 : areaUndo.size();
        }

        /** #437 (437b): when the hole highlight was last worked out, and how many spots were sent then. */
        long holesAt = Long.MIN_VALUE;
        int holesSent;
        /** #478: the last Restore preview sent for the grid (null: none), and the area box's count while one is shown. */
        RestorePlan.Result planSent;
        RestorePlan.AreaCount areaCount;
        boolean areaPlanSent;
        /**
         * #489: the hand grid's count going on (null: none), the grid of the last one done (null: nothing shown), and
         * when that one started (game time).
         */
        LaserDrillRestore.GridCount gridCount;
        LaserDrillRestore.GridAim gridAim;
        long gridAt = Long.MIN_VALUE;

        /** #437: restores that can be undone now (tests). */
        public int restoreUndos() {
            return restoreUndo.size();
        }

        /** Forgets the locked vein and tunnel (the aim's memory; not the sneak lock). */
        void unlock() {
            vein = null;
            veinBlock = null;
            tunnelStart = null;
            tunnelFace = null;
        }

        /** Starts over: {@link #unlock} and #406 the sneak lock too. */
        void release() {
            unlock();
            lock = LaserDrillLock.Phase.OFF;
            lockAt = null;
            lockFace = null;
            lockBox = null;
            lockTarget = null;
        }

        /** #406: is the dig locked to its box (tests). */
        public boolean locked() {
            return lock == LaserDrillLock.Phase.ON;
        }

        /** #406: the sneak lock's phase (tests). */
        public LaserDrillLock.Phase lockPhase() {
            return lock;
        }

        /** Blocks in progress (for tests). */
        public int working() {
            return blocks.size();
        }
    }

    /** Per-player state. No serializer and no copy handler: never saved. */
    public static final DeferredHolder<AttachmentType<?>, AttachmentType<State>> STATE = ATTACHMENTS.register("laser_drill_state",
            () -> AttachmentType.builder(State::new).build());

    public static State of(Entity e) {
        return e.getData(STATE.get());
    }

    public static void register(IEventBus modBus) {
        modBus.addListener(ModConfigEvent.Loading.class, LaserDrillConfig::onConfig);
        modBus.addListener(ModConfigEvent.Reloading.class, LaserDrillConfig::onConfig);
        modBus.addListener(ModConfigEvent.Unloading.class, LaserDrillConfig::onUnload);
        dev.restjack.draconicascension.DraconicAscension.aliasRenamed(ITEMS);
        ITEMS.register(modBus);
        ATTACHMENTS.register(modBus);
        DATA.register(modBus);
        MENUS.register(modBus); // part 4: the filter screen
        SOUNDS.register(modBus); // part 5: the hum
        modBus.addListener(LaserDrillNet::register);
        modBus.addListener(LaserDrills::capabilities);
        LaserModules.register(modBus); // part 3: DA modules
        // #437: the Restore module's seed copies go with the server
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> SeedTerrain.clear());
        // #438: an area restore's Undo goes back a share a tick
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.tick.PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof net.minecraft.server.level.ServerPlayer p) LaserRestoreArea.playerTick(p);
        });
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeModeTabs.TOOLS_AND_UTILITIES) return;
            ITEM_LIST.forEach(item -> e.accept(item.get()));
            e.accept(LaserDrillBuiltIn.stack()); // #401: with its modules in
        });
    }

    // ------------------------------------------------------------------ capabilities (copy of Draconic's CapabilityData)

    private static void capabilities(RegisterCapabilitiesEvent event) {
        for (LaserDrillItem item : all()) {
            event.registerItem(DECapabilities.Host.ITEM, (stack, v) -> hostCap(stack), item);
            event.registerItem(CapabilityOP.ITEM, (stack, access) -> opCap(stack), item);
            event.registerItem(Capabilities.Energy.ITEM, (stack, access) -> new ItemEnergy(item, access), item);
        }
    }

    private static ModuleHostImpl hostCap(ItemStack stack) {
        ModuleHostImpl host = ((LaserDrillItem) stack.getItem()).createHostCapForRegistration(stack);
        host.updateDataAccess(DataComponentAccessor.itemStack(stack));
        return host;
    }

    static ModularOPStorage opCap(ItemStack stack) {
        ModularOPStorage storage = ((LaserDrillItem) stack.getItem()).createOPCapForRegistration(stack);
        storage.updateDataAccess(DataComponentAccessor.itemStack(stack));
        return storage;
    }

    /** Forge Energy view of the drill's OP (Draconic's private ModularItemEnergy, copied). Receive only, as the OP store. */
    private record ItemEnergy(Item validItem, ItemAccess access) implements EnergyHandler {
        @Override
        public long getAmountAsLong() {
            ItemResource current = access.getResource();
            return current.is(validItem) ? opCap(current.toStack()).getOPStored() : 0;
        }

        @Override
        public long getCapacityAsLong() {
            ItemResource current = access.getResource();
            return current.is(validItem) ? opCap(current.toStack()).getMaxOPStored() : 0;
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonNegative(amount);
            ItemResource current = access.getResource();
            if (amount == 0 || !current.is(validItem)) return 0;
            ItemStack updated = current.toStack();
            int moved = (int) opCap(updated).receiveOP(amount, false);
            if (moved <= 0) return 0;
            ItemResource next = ItemResource.of(updated);
            return current.equals(next) ? moved : access.exchange(next, 1, transaction) * moved;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            TransferPreconditions.checkNonNegative(amount);
            return 0;
        }
    }
}
