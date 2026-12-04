package dev.restjack.draconicascension.ward;

import dev.restjack.draconicascension.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.hurtingprojectile.LargeFireball;
import net.minecraft.world.entity.projectile.hurtingprojectile.WitherSkull;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityMobGriefingEvent;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * Every Ward Crystal hook. Each one is a single {@link WardIndex} hash lookup for the chunk involved; a level with no
 * wards returns at once. Only wards that are paying ({@link WardCrystalTile#active()}) act.
 */
public final class WardEvents {
    private WardEvents() {}

    static void register(IEventBus bus) {
        bus.addListener(EventPriority.LOW, WardEvents::positionCheck);
        bus.addListener(EventPriority.LOW, WardEvents::finalizeSpawn);
        bus.addListener(WardEvents::enderTeleport);
        bus.addListener(WardEvents::pearl);
        bus.addListener(WardEvents::chorus);
        bus.addListener(WardEvents::grief);
        bus.addListener(WardEvents::detonate);
        bus.addListener((ServerStoppedEvent e) -> {
            WardIndex.clear();
            WardTickets.clear();
        });
    }

    // ------------------------------------------------------------------ spawns

    static int reason(EntitySpawnReason r) {
        return switch (r) {
            case NATURAL, CHUNK_GENERATION, PATROL, REINFORCEMENT -> WardLogic.REASON_NATURAL;
            case SPAWNER, TRIAL_SPAWNER -> WardLogic.REASON_SPAWNER;
            default -> WardLogic.REASON_OTHER; // eggs, breeding, commands, buckets, conversions, events, structures...
        };
    }

    public static int group(EntityType<?> type) {
        MobCategory c = type.getCategory();
        if (c == MobCategory.MONSTER) return WardLogic.GROUP_HOSTILE;
        if (c == MobCategory.MISC) return WardLogic.GROUP_NONE;
        return WardLogic.GROUP_PASSIVE; // creatures, ambient (bats), water, axolotls
    }

    static boolean boss(EntityType<?> type) {
        if (type.builtInRegistryHolder().is(Tags.EntityTypes.BOSSES) || type == EntityType.ENDER_DRAGON || type == EntityType.WITHER) return true;
        var id = net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(type);
        return id.getNamespace().equals("draconicevolution") && id.getPath().contains("guardian"); // Chaos Guardian (+ its crystals)
    }

    /** First active ward over this chunk that blocks the spawn, or null. */
    private static WardCrystalTile blocker(Level level, int chunkX, int chunkZ, EntityType<?> type, EntitySpawnReason why) {
        int r = reason(why);
        if (r == WardLogic.REASON_OTHER) return null;
        WardCrystalTile[] wards = WardIndex.at(level, chunkX, chunkZ);
        if (wards.length == 0) return null;
        int g = group(type);
        boolean boss = boss(type);
        for (WardCrystalTile w : wards) if (w.active() && w.blocksSpawn(type, g, r, boss)) return w;
        return null;
    }

    private static void positionCheck(MobSpawnEvent.PositionCheck e) {
        if (e.getResult() == MobSpawnEvent.PositionCheck.Result.FAIL) return;
        Mob mob = e.getEntity();
        ServerLevel level = e.getLevel().getLevel();
        if (!onServerThread(level) || !WardIndex.any(level)) return;
        int x = Mth_floor(e.getX()) >> 4, z = Mth_floor(e.getZ()) >> 4;
        WardCrystalTile w = blocker(level, x, z, mob.getType(), e.getSpawnType());
        if (w == null) return;
        e.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        w.countBlocked(x, z, mob.getType());
    }

    private static void finalizeSpawn(FinalizeSpawnEvent e) {
        if (e.isSpawnCancelled()) return;
        Mob mob = e.getEntity();
        ServerLevel level = e.getLevel().getLevel();
        if (!onServerThread(level) || !WardIndex.any(level)) return;
        if (mob.hasCustomName() || mob instanceof OwnableEntity o && o.getOwnerReference() != null) return;
        int x = Mth_floor(e.getX()) >> 4, z = Mth_floor(e.getZ()) >> 4;
        WardCrystalTile w = blocker(level, x, z, mob.getType(), e.getSpawnType());
        if (w == null) return;
        e.setSpawnCancelled(true);
        w.countBlocked(x, z, mob.getType());
    }

    /**
     * M6: CHUNK_GENERATION spawns fire on worldgen threads, but {@link WardIndex} and the ward tiles are server-thread
     * only. Those spawns are skipped (the chunk's later natural spawns are still checked).
     */
    private static boolean onServerThread(ServerLevel level) {
        return level.getServer() != null && level.getServer().isSameThread();
    }

    private static int Mth_floor(double v) {
        return net.minecraft.util.Mth.floor(v);
    }

    // ------------------------------------------------------------------ teleports

    /** OR of the options of every active ward over this chunk; -1 bit pattern never used, 0 = no active ward. */
    private static int activeOpts(Level level, double x, double z) {
        WardCrystalTile[] wards = WardIndex.at(level, Mth_floor(x) >> 4, Mth_floor(z) >> 4);
        int o = 0;
        boolean any = false;
        for (WardCrystalTile w : wards)
            if (w.active()) {
                o |= w.opts();
                any = true;
            }
        return any ? o | Integer.MIN_VALUE : 0; // high bit = "warded"
    }

    private static boolean warded(int activeOpts) {
        return activeOpts != 0;
    }

    static boolean spared(Entity e) {
        return e.hasCustomName() || e instanceof OwnableEntity o && o.getOwnerReference() != null;
    }

    private static void enderTeleport(EntityTeleportEvent.EnderEntity e) {
        LivingEntity mob = e.getEntityLiving();
        Level level = mob.level();
        if (level.isClientSide() || !WardIndex.any(level) || spared(mob)) return;
        int from = activeOpts(level, e.getPrevX(), e.getPrevZ()), to = activeOpts(level, e.getTargetX(), e.getTargetZ());
        if (WardLogic.blocksEnderTeleport(from, warded(from), to, warded(to))) e.setCanceled(true);
    }

    private static boolean playerBlocked(Player p, double tx, double tz) {
        Level level = p.level();
        if (level.isClientSide() || !WardIndex.any(level)) return false;
        int from = activeOpts(level, p.getX(), p.getZ()), to = activeOpts(level, tx, tz);
        return WardLogic.blocksPlayerTeleport(Config.ward(), from, warded(from), to, warded(to));
    }

    private static void pearl(EntityTeleportEvent.EnderPearl e) {
        if (playerBlocked(e.getPlayer(), e.getTargetX(), e.getTargetZ())) e.setCanceled(true);
    }

    private static void chorus(EntityTeleportEvent.ItemConsumption e) {
        if (e.getEntityLiving() instanceof Player p && playerBlocked(p, e.getTargetX(), e.getTargetZ())) e.setCanceled(true);
    }

    // ------------------------------------------------------------------ griefing

    private static boolean blastSource(Entity e) {
        return e instanceof Creeper || e instanceof LargeFireball || e instanceof WitherSkull || e instanceof WitherBoss;
    }

    private static void grief(EntityMobGriefingEvent e) {
        Entity ent = e.getEntity();
        if (ent == null || ent instanceof Player || !e.canGrief()) return;
        Level level = ent.level();
        if (level.isClientSide() || !WardIndex.any(level)) return;
        int o = activeOpts(level, ent.getX(), ent.getZ());
        int flag = blastSource(ent) ? WardLogic.GRIEF_BLAST : WardLogic.GRIEF_PICK;
        if (WardLogic.has(o, flag)) e.setCanGrief(false);
    }

    private static void detonate(ExplosionEvent.Detonate e) {
        Level level = e.getLevel();
        if (level.isClientSide() || !WardIndex.any(level)) return;
        Entity direct = e.getExplosion().getDirectSourceEntity();
        LivingEntity cause = e.getExplosion().getIndirectSourceEntity();
        boolean mobCaused = (cause != null && !(cause instanceof Player)) || (cause == null && direct != null && blastSource(direct));
        if (!mobCaused) return; // player TNT, beds, anchors: untouched
        e.getAffectedBlocks().removeIf((BlockPos p) -> WardLogic.has(activeOpts(level, p.getX() + 0.5, p.getZ() + 0.5), WardLogic.GRIEF_BLAST));
    }

    // ------------------------------------------------------------------ clear on start

    /** Hostiles "clear on start" may remove: natural monsters only, never tamed, named, persistent or bosses. */
    static boolean clearable(Mob m) {
        return m.getType().getCategory() == MobCategory.MONSTER && !spared(m) && !m.isPersistenceRequired() && !boss(m.getType())
                && !(m instanceof EnderDragon) && !(m instanceof WitherBoss) && m.isAlive();
    }
}
