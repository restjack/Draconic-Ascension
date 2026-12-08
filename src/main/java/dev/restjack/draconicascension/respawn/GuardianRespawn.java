package dev.restjack.draconicascension.respawn;

import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ConfigBuilders;
import dev.restjack.draconicascension.ConfigFiles;
import com.brandon3055.brandonscore.worldentity.WorldEntityHandler;
import com.brandon3055.draconicevolution.DEConfig;
import com.brandon3055.draconicevolution.blocks.tileentity.TileChaosCrystal;
import com.brandon3055.draconicevolution.entity.guardian.DraconicGuardianEntity;
import com.brandon3055.draconicevolution.entity.guardian.GuardianFightManager;
import com.brandon3055.draconicevolution.init.DEContent;
import com.brandon3055.draconicevolution.world.ChaosIslandFeature;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.block.BreakBlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

import static dev.restjack.draconicascension.DraconicAscension.MODID;
import static dev.restjack.draconicascension.respawn.RespawnLogic.*;

/**
 * Chaos Guardian respawn (DA 1.7.0). Four Chaos Summoning Crystals at the compass points around a beaten Chaos
 * Island's centre regrow its Chaos Crystal and reset Draconic's fight, the same two steps as Draconic's op command
 * {@code /respawn_draconic_guardian}. The player then walks to the centre to start Draconic's own spawn sequence.
 * <p>
 * Centres: recorded when a beaten island's Chaos Crystal is broken ({@link IslandData}, per dimension). Islands beaten
 * before this feature are found from Draconic's island grid ({@link ChaosIslandFeature#getClosestSpawn}), which is
 * where world generation put them, as long as {@code chaosIslandSeparation} hasn't changed since.
 * <p>
 * Repeat fights can be harder (config, off by default): health through a MAX_HEALTH modifier, shield through the
 * fork's per-entity cap ({@link DraconicGuardianEntity#setMaxShield}).
 */
public final class GuardianRespawn {
    private GuardianRespawn() {}

    // ------------------------------------------------------------------ config: [guardianRespawn] in draconicascension-server.toml (#134)
    private static final ModConfigSpec.Builder B = ConfigBuilders.SERVER
            .comment("Chaos Guardian respawn: four Chaos Summoning Crystals around a beaten Chaos Island bring its Chaos Guardian back.",
                    ConfigFiles.LIVE)
            .push("guardianRespawn");
    public static final ModConfigSpec.BooleanValue ENABLED = B
            .comment("Master switch: when false, Chaos Summoning Crystals do nothing.")
            .define("enabled", true);
    public static final ModConfigSpec.IntValue COOLDOWN_HOURS = B
            .comment("Real-world hours after an island's Chaos Crystal is broken before that island can be summoned again (also for islands already waiting).")
            .defineInRange("cooldownHours", 24, 0, 720);
    public static final ModConfigSpec.BooleanValue SCALE = B
            .comment("Make repeat fights on the same island harder (more health and shield). Off: every fight is the same, like the vanilla Ender Dragon.",
                    "The scaling numbers apply from the next Chaos Guardian summoned.")
            .define("scaleRepeatFights", false);
    public static final ModConfigSpec.IntValue SCALE_STEP = B
            .comment("With scaleRepeatFights: extra health and shield, in percent, for each repeat fight on an island.")
            .defineInRange("scaleStepPercent", 25, 0, 1000);
    public static final ModConfigSpec.IntValue SCALE_CAP = B
            .comment("With scaleRepeatFights: the most extra health and shield, in percent.")
            .defineInRange("scaleCapPercent", 100, 0, 10_000);

    static {
        B.pop();
    }

    // ------------------------------------------------------------------ block + item
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(Registries.BLOCK, MODID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(Registries.ITEM, MODID);

    public static final DeferredHolder<Block, SummoningCrystalBlock> CRYSTAL = BLOCKS.register("chaos_summoning_crystal",
            id -> new SummoningCrystalBlock(BlockBehaviour.Properties.of().setId(ResourceKey.create(Registries.BLOCK, id))
                    .mapColor(MapColor.COLOR_RED).strength(3F, 1200F).noOcclusion().lightLevel(s -> 10).sound(SoundType.AMETHYST)));
    public static final DeferredHolder<Item, BlockItem> ITEM = ITEMS.register("chaos_summoning_crystal",
            id -> new BlockItem(CRYSTAL.get(), new Item.Properties().setId(ResourceKey.create(Registries.ITEM, id))
                    .useBlockDescriptionPrefix().rarity(Rarity.EPIC)) {
                @Override
                public void appendHoverText(net.minecraft.world.item.ItemStack stack, Item.TooltipContext context,
                        net.minecraft.world.item.component.TooltipDisplay display,
                        java.util.function.Consumer<net.minecraft.network.chat.Component> tooltip, net.minecraft.world.item.TooltipFlag flag) {
                    tooltip.accept(net.minecraft.network.chat.Component.translatable("tooltip.draconicascension.chaos_summoning_crystal.what")
                            .withStyle(net.minecraft.ChatFormatting.GRAY));
                }
            });

    private static final Identifier HEALTH_ID = Identifier.fromNamespaceAndPath(MODID, "repeat_fight_health");

    public static void register(IEventBus modBus, ModContainer container) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, GuardianRespawn::onBreak);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, GuardianRespawn::onExplosion);
        NeoForge.EVENT_BUS.addListener(GuardianRespawn::onJoin);
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> tickRituals());
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> {
            RITUALS.clear();
            EVIDENCE.clear();
            STATUS.clear();
        });
    }

    // ------------------------------------------------------------------ remembering centres

    private static void onBreak(BreakBlockEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level)) return;
        recordIfCrystal(level, event.getPos(), event.getPlayer() != null && event.getPlayer().getAbilities().instabuild, "crystal broken");
    }

    /** An explosion strong enough to break a beaten island's Chaos Crystal starts the cooldown too. */
    private static void onExplosion(ExplosionEvent.Detonate event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        for (BlockPos p : event.getAffectedBlocks()) recordIfCrystal(level, p, false, "crystal blown up");
    }

    private static void recordIfCrystal(ServerLevel level, BlockPos pos, boolean creative, String why) {
        if (!(level.getBlockEntity(pos) instanceof TileChaosCrystal tile)) return;
        if (tile.parentPos.notNull()) {
            if (!(level.getBlockEntity(tile.parentPos.get()) instanceof TileChaosCrystal parent)) return;
            tile = parent;
        }
        if (!tile.guardianDefeated.get() && !creative) return; // Draconic refuses the break: the guardian still lives
        BlockPos c = tile.getBlockPos();
        IslandData data = IslandData.get(level);
        data.store.recordBroken(c.getX(), c.getY(), c.getZ(), System.currentTimeMillis());
        data.changed();
        DraconicAscension.LOG.info("Chaos Island centre recorded in {} ({})", level.dimension().identifier(), why);
    }

    /** The island centre a crystal at {@code pos} belongs to: a recorded one, else Draconic's grid point. Null if none fits. */
    private static BlockPos findCentre(ServerLevel level, BlockPos pos) {
        IslandData data = IslandData.get(level);
        for (IslandStore.Island i : data.store.near(pos.getX(), pos.getZ(), MAX_DIST + AXIS_TOLERANCE))
            if (compassPoint(pos.getX() - i.x, pos.getY() - i.y, pos.getZ() - i.z) != null) return new BlockPos(i.x, i.y, i.z);
        if (level.dimension() != Level.END) return null;
        ChunkPos spawn = ChaosIslandFeature.getClosestSpawn(new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4));
        if (spawn.x() == 0 && spawn.z() == 0) return null; // the main End island has no Chaos Island
        BlockPos grid = spawn.getBlockAt(0, DEConfig.chaosIslandYPosition, 0);
        if (compassPoint(pos.getX() - grid.getX(), pos.getY() - grid.getY(), pos.getZ() - grid.getZ()) == null) return null;
        return islandAt(level, grid) ? grid : null;
    }

    /** Evidence results per grid centre, {game time it runs out, 1 = island}: the scan is a few thousand block reads. */
    private static final Map<String, long[]> EVIDENCE = new HashMap<>();
    private static final int EVIDENCE_TICKS = 600;

    /**
     * Audit M5: a grid point is a Chaos Island only with real island under it, enough End Stone columns around it
     * ({@link RespawnLogic#islandEvidence}). With a pregenerated End or a changed separation many grid points are empty
     * space, and one placed block used to be enough to summon there with no cooldown. Refusals are logged.
     */
    private static boolean islandAt(ServerLevel level, BlockPos centre) {
        String k = key(level, centre);
        long now = level.getGameTime();
        long[] hit = EVIDENCE.get(k);
        if (hit != null && hit[0] > now) return hit[1] == 1;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        boolean ok = islandEvidence(evidenceColumns(), (dx, dz) -> {
            for (int dy = EVIDENCE_ABOVE; dy >= -EVIDENCE_DEPTH; dy--)
                if (level.getBlockState(p.set(centre.getX() + dx, centre.getY() + dy, centre.getZ() + dz)).is(Blocks.END_STONE)) return true;
            return false;
        });
        EVIDENCE.put(k, new long[]{now + EVIDENCE_TICKS, ok ? 1 : 0});
        if (!ok) DraconicAscension.LOG.info("Chaos Guardian respawn refused at a grid point in {}: fewer than {} End Stone columns, no island there",
                level.dimension().identifier(), EVIDENCE_MIN_COLUMNS);
        return ok;
    }

    private static boolean crystalOrFightAt(ServerLevel level, BlockPos c) {
        for (int dy = -2; dy <= 2; dy++) {
            BlockState s = level.getBlockState(c.above(dy));
            if (s.is(DEContent.CHAOS_CRYSTAL.get()) || s.is(DEContent.CHAOS_CRYSTAL_PART.get())) return true;
        }
        return WorldEntityHandler.getWorldEntities().stream()
                .anyMatch(e -> e instanceof GuardianFightManager f && c.equals(f.getArenaOrigin()) && e.getLevel() == level);
    }

    // ------------------------------------------------------------------ the ritual

    private record Ritual(ServerLevel level, BlockPos centre, Map<Point, BlockPos> crystals, int[] ticks) {}

    private static final Map<String, Ritual> RITUALS = new HashMap<>();

    private static String key(ServerLevel level, BlockPos c) {
        return level.dimension().identifier() + "|" + c.asLong();
    }

    private static void hint(Player player, String key, Object... args) {
        if (player instanceof ServerPlayer sp)
            Feedback.bar(sp, key.equals("count") || key.equals("started") ? Feedback.Kind.INFO : Feedback.Kind.FAIL, "msg.draconicascension.guardian_respawn." + key, args);
    }

    /** What the ritual at a summoning crystal would do now. Shared by {@link #tryStart} and the Jade lines. */
    public enum State { DISABLED, OFF_CENTRE, HAS_GUARDIAN, CHARGING, COOLDOWN, READY }

    /**
     * The ritual's state for a crystal at {@code pos}. {@code left} is ticks left while CHARGING and milliseconds left
     * while COOLDOWN, else 0. {@code found} holds the summoning crystals on the island's compass arms (empty when the
     * crystal has no island centre).
     */
    public record Status(State state, BlockPos centre, long left, Map<Point, BlockPos> found) {
        /** How many compass points have a summoning crystal (0 to 4). */
        public int crystals() { return covered(found.keySet()); }
    }

    /** Audit L14: Jade's status per centre, {game time it was made, Status}; the arm scan reads about 4k blocks. */
    private static final Map<String, Object[]> STATUS = new HashMap<>();
    private static final int STATUS_TICKS = 20;

    /** {@link #status} for Jade: the same answer for every crystal of one centre for up to 20 ticks. */
    public static Status cachedStatus(ServerLevel level, BlockPos pos) {
        BlockPos c = ENABLED.get() ? findCentre(level, pos) : null;
        if (c == null) return status(level, pos);
        String k = key(level, c);
        long now = level.getGameTime();
        Object[] hit = STATUS.get(k);
        if (hit != null && now - (Long) hit[0] < STATUS_TICKS && now >= (Long) hit[0]) return (Status) hit[1];
        if (STATUS.size() > 256) STATUS.values().removeIf(v -> now - (Long) v[0] >= STATUS_TICKS);
        Status st = status(level, pos);
        STATUS.put(k, new Object[]{now, st});
        return st;
    }

    public static Status status(ServerLevel level, BlockPos pos) {
        Map<Point, BlockPos> found = new EnumMap<>(Point.class);
        if (!ENABLED.get()) return new Status(State.DISABLED, null, 0, found);
        BlockPos c = findCentre(level, pos);
        if (c == null) return new Status(State.OFF_CENTRE, null, 0, found);
        scanArms(level, c, found);
        if (crystalOrFightAt(level, c)) return new Status(State.HAS_GUARDIAN, c, 0, found);
        Ritual running = RITUALS.get(key(level, c));
        if (running != null) return new Status(State.CHARGING, c, Math.max(0, RITUAL_TICKS - running.ticks()[0]), found);
        IslandData data = IslandData.get(level);
        IslandStore.Island island = data.store.get(c.getX(), c.getY(), c.getZ());
        long now = System.currentTimeMillis();
        if (stampFirstSeen(island != null, island == null ? 0 : island.brokenAt)) {
            // audit M5: a beaten island DA never saw broken starts its cooldown now, not "free forever"
            island = data.store.recordBroken(c.getX(), c.getY(), c.getZ(), now);
            data.changed();
            DraconicAscension.LOG.info("Chaos Island centre first seen without its crystal in {}: cooldown starts now", level.dimension().identifier());
        }
        long left = cooldownLeft(island.brokenAt, now, COOLDOWN_HOURS.get());
        if (left > 0) return new Status(State.COOLDOWN, c, left, found);
        return new Status(State.READY, c, 0, found);
    }

    /** Summoning crystals on the four compass arms around the centre: the only places {@link RespawnLogic#compassPoint} accepts. */
    private static void scanArms(ServerLevel level, BlockPos c, Map<Point, BlockPos> found) {
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int along = MIN_DIST; along <= MAX_DIST; along++)
            for (int side = -AXIS_TOLERANCE; side <= AXIS_TOLERANCE; side++)
                for (int dy = -MAX_DY; dy <= MAX_DY; dy++)
                    for (int[] d : new int[][]{{side, -along}, {along, side}, {side, along}, {-along, side}}) {
                        p.set(c.getX() + d[0], c.getY() + dy, c.getZ() + d[1]);
                        if (!level.getBlockState(p).is(CRYSTAL.get())) continue;
                        Point pt = compassPoint(d[0], dy, d[1]);
                        if (pt != null) found.putIfAbsent(pt, p.immutable());
                    }
    }

    /** Called when a summoning crystal is placed or right-clicked. Starts the ritual if everything is in place. */
    static void tryStart(ServerLevel level, BlockPos pos, Player player) {
        Status st = status(level, pos);
        switch (st.state()) {
            case DISABLED -> hint(player, "disabled");
            case OFF_CENTRE -> hint(player, "off_centre");
            case HAS_GUARDIAN -> hint(player, "not_beaten");
            case CHARGING -> hint(player, "running");
            case COOLDOWN -> hint(player, "cooldown", NumberFormat.duration((st.left() + 999) / 1000));
            case READY -> {
                if (!allFour(st.found().keySet())) { hint(player, "count", st.crystals()); return; }
                BlockPos c = st.centre();
                RITUALS.put(key(level, c), new Ritual(level, c, st.found(), new int[]{0}));
                level.playSound(null, c, SoundEvents.END_PORTAL_SPAWN, SoundSource.HOSTILE, 4F, 0.8F);
                hint(player, "started");
            }
        }
    }

    private static void tickRituals() {
        for (Iterator<Ritual> it = RITUALS.values().iterator(); it.hasNext(); ) {
            Ritual r = it.next();
            int t = ++r.ticks()[0];
            // an unloaded crystal counts as gone: never load a chunk from the tick just to look
            boolean intact = r.crystals().values().stream().allMatch(p -> r.level().isLoaded(p) && r.level().getBlockState(p).is(CRYSTAL.get()));
            if (!intact) {
                it.remove();
                tell(r, "broken");
                continue;
            }
            if (t % 2 == 0) beams(r, t);
            if (t < RITUAL_TICKS) continue;
            it.remove();
            finish(r);
        }
    }

    /** Particles from each crystal toward the centre; the front of each beam moves in as the ritual runs. */
    private static void beams(Ritual r, int t) {
        double cx = r.centre().getX() + 0.5, cy = r.centre().getY() + 0.5, cz = r.centre().getZ() + 0.5;
        double reach = Math.min(1.0, t / (double) (RITUAL_TICKS - 20));
        for (BlockPos p : r.crystals().values()) {
            double sx = p.getX() + 0.5, sy = p.getY() + 0.7, sz = p.getZ() + 0.5;
            for (int i = 0; i <= 12; i++) {
                double f = reach * i / 12.0;
                r.level().sendParticles(ParticleTypes.END_ROD, sx + (cx - sx) * f, sy + (cy - sy) * f, sz + (cz - sz) * f, 1, 0, 0, 0, 0);
            }
        }
        if (t > RITUAL_TICKS - 20) r.level().sendParticles(ParticleTypes.REVERSE_PORTAL, cx, cy, cz, 20, 0.6, 0.6, 0.6, 0.05);
    }

    private static void finish(Ritual r) {
        ServerLevel level = r.level();
        BlockPos c = r.centre();
        if (crystalOrFightAt(level, c)) { tell(r, "not_beaten"); return; }
        for (BlockPos p : r.crystals().values()) level.removeBlock(p, false);
        // the same steps as Draconic's world generation and TileChaosCrystal.detonate: place, validate, new fight
        level.setBlock(c, DEContent.CHAOS_CRYSTAL.get().defaultBlockState(), 3);
        if (level.getBlockEntity(c) instanceof TileChaosCrystal tile) {
            tile.onValidPlacement();
            tile.guardianDefeated.set(false);
        }
        WorldEntityHandler.addWorldEntity(level, new GuardianFightManager(c));
        IslandData data = IslandData.get(level);
        IslandStore.Island island = data.store.getOrAdd(c.getX(), c.getY(), c.getZ());
        island.fights++;
        island.brokenAt = System.currentTimeMillis(); // audit M5: if this crystal later vanishes unseen, the island is already on cooldown
        data.changed();
        // #162: local on purpose, not a global event like vanilla's Wither: islands share the End with other players
        level.playSound(null, c, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 4F, 0.6F);
        level.sendParticles(ParticleTypes.EXPLOSION_EMITTER, c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5, 1, 0, 0, 0, 0);
        tell(r, "done");
        // the "Guardian respawned" advancement (issue #13): everyone who saw the ritual, the same 128 blocks as the chat line
        for (ServerPlayer p : level.players())
            if (p.distanceToSqr(c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5) < 128 * 128)
                dev.restjack.draconicascension.advancement.DATriggers.fire(dev.restjack.draconicascension.advancement.DATriggers.GUARDIAN_RESPAWNED, p);
        DraconicAscension.LOG.info("Chaos Guardian respawn ritual done in {} (fight {} on that island)", level.dimension().identifier(), island.fights);
    }

    /** Chat line to every player within 128 blocks of the centre. */
    private static void tell(Ritual r, String key) {
        Component msg = Feedback.line(key.equals("broken") ? Feedback.Kind.NOTICE : Feedback.Kind.INFO, "msg.draconicascension.guardian_respawn." + key);
        BlockPos c = r.centre();
        for (ServerPlayer p : r.level().players())
            if (p.distanceToSqr(c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5) < 128 * 128) Feedback.chat(p, Feedback.from("guardian"), msg);
    }

    // ------------------------------------------------------------------ repeat-fight scaling

    private static void onJoin(EntityJoinLevelEvent event) {
        if (event.loadedFromDisk() || !(event.getEntity() instanceof DraconicGuardianEntity g) || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos origin = g.getArenaOrigin();
        if (origin == null) return;
        IslandStore.Island island = IslandData.get(level).store.get(origin.getX(), origin.getY(), origin.getZ());
        int bonus = bonusPercent(SCALE.get(), island == null ? 1 : island.fights, SCALE_STEP.get(), SCALE_CAP.get());
        if (bonus <= 0) return;
        AttributeInstance health = g.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) {
            health.addOrReplacePermanentModifier(new AttributeModifier(HEALTH_ID, bonus / 100.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
            g.setHealth(g.getMaxHealth());
        }
        g.setMaxShield((float) (DEConfig.guardianShield * multiplier(bonus)));
        DraconicAscension.LOG.info("Chaos Guardian repeat fight {}: +{}% health and shield", island.fights, bonus);
    }
}
