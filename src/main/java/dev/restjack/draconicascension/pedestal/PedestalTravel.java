package dev.restjack.draconicascension.pedestal;

import com.brandon3055.brandonscore.lib.TeleportUtils;
import com.brandon3055.brandonscore.utils.TargetPos;
import dev.restjack.draconicascension.ui.UiSounds;
import dev.restjack.draconicascension.ward.WardCrystalTile;
import dev.restjack.draconicascension.ward.WardFtb;
import dev.restjack.draconicascension.ward.WardIndex;
import dev.restjack.draconicascension.ward.WardLogic;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The world side of a trip: is the far side loaded and allowed, where to land safely, and the teleport itself (through
 * Brandon's Core's TeleportUtils, the same code Draconic's Dislocators and portals use, so mounts come along), with the
 * player's leashed mobs and own pets, and a short arrival cooldown so nobody bounces straight back.
 */
public final class PedestalTravel {
    private PedestalTravel() {}

    public static ResourceKey<Level> dimension(String id) {
        Identifier rl = Identifier.tryParse(id == null ? "" : id);
        return rl == null ? null : ResourceKey.create(Registries.DIMENSION, rl);
    }

    public static ServerLevel level(MinecraftServer server, String dim) {
        ResourceKey<Level> key = dimension(dim);
        return key == null ? null : server.getLevel(key);
    }

    /** The point's own block (feet). */
    public static BlockPos block(PedestalPoint p) {
        return new BlockPos(p.bx(), p.by(), p.bz());
    }

    /** The destination chunk (and the landing area around it) is loaded: entities can arrive. */
    public static boolean loaded(ServerLevel level, BlockPos pos) {
        return level.isLoaded(pos) && level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4));
    }

    // ------------------------------------------------------------------ rules

    /**
     * The blocked rule at the destination: another team's FTB claim (works unloaded), or a loaded ward with the player
     * teleport lock owned by someone not on {@code subject}'s team. A team that lists {@code subject} as an FTB ally
     * lets them in too. {@code subject} is the opener, the walker, or the pedestal owner whose rights an allowed
     * walker travels with ({@link PedestalLogic#rightsHolder}).
     */
    public static boolean blocked(ServerLevel level, BlockPos pos, UUID subject, boolean claims, boolean wards) {
        int cx = pos.getX() >> 4, cz = pos.getZ() >> 4;
        boolean claimed = false;
        if (claims && subject != null) {
            UUID mine = WardFtb.teamOf(subject);
            claimed = WardFtb.claim(level, cx, cz)
                    .map(c -> PedestalLogic.claimBlocks(c.team(), subject, mine, WardFtb.allied(c.team(), subject))).orElse(false);
        }
        boolean warded = false;
        if (wards) {
            for (WardCrystalTile w : WardIndex.at(level, cx, cz)) {
                if (!w.active() || !WardLogic.has(w.opts(), WardLogic.TP_PLAYER)) continue;
                if (subject == null) warded = true;
                else if (!dev.restjack.draconicascension.team.TeamAccess.who(level.getServer(), w.owner(), subject).friend()) warded = true; // #135: owner, team or FTB ally
            }
        }
        return PedestalLogic.blocked(claims, claimed, wards, warded);
    }

    // ------------------------------------------------------------------ landing

    private static boolean harmful(BlockState s) {
        return s.is(BlockTags.FIRE) || s.is(Blocks.SWEET_BERRY_BUSH) || s.is(Blocks.WITHER_ROSE) || s.is(Blocks.POWDER_SNOW)
                || s.is(Blocks.CACTUS) || s.is(Blocks.MAGMA_BLOCK) || s.is(BlockTags.CAMPFIRES) || s.is(Blocks.NETHER_PORTAL)
                || s.is(Blocks.END_PORTAL) || s.is(Blocks.END_GATEWAY) || s.getBlock() instanceof PedestalPortalBlock;
    }

    /** The world as the landing search sees it; cells in unloaded chunks or outside the build height are neither. */
    static PedestalLogic.Cells cells(ServerLevel level, BlockPos base) {
        return new PedestalLogic.Cells() {
            @Override
            public boolean open(int dx, int dy, int dz) {
                BlockPos p = base.offset(dx, dy, dz);
                if (level.isOutsideBuildHeight(p) || !level.isLoaded(p)) return false;
                BlockState s = level.getBlockState(p);
                return s.getCollisionShape(level, p).isEmpty() && level.getFluidState(p).isEmpty() && !harmful(s);
            }

            @Override
            public boolean floor(int dx, int dy, int dz) {
                BlockPos p = base.offset(dx, dy, dz);
                if (level.isOutsideBuildHeight(p) || !level.isLoaded(p)) return false;
                BlockState s = level.getBlockState(p);
                return s.isFaceSturdy(level, p, Direction.UP) && !harmful(s) && level.getFluidState(p).isEmpty();
            }
        };
    }

    /** Audit L19: is a landing found earlier still safe to stand on? */
    public static boolean landingOk(ServerLevel level, BlockPos landing) {
        return landing != null && PedestalLogic.landingOk(cells(level, landing));
    }

    /** Safe feet block near the point, or null. */
    public static BlockPos landing(ServerLevel level, PedestalPoint p, PedestalLogic.Tuning t) {
        BlockPos base = block(p);
        int[] hit = PedestalLogic.findLanding(cells(level, base), t.landingSearchRadius(), t.maxSafeFall());
        return hit == null ? null : base.offset(hit[0], hit[1], hit[2]);
    }

    // ------------------------------------------------------------------ arrival cooldown

    private static final Map<UUID, Long> ARRIVED = new HashMap<>();

    public static boolean coolingDown(Entity e) {
        Long until = ARRIVED.get(e.getUUID());
        if (until == null) return false;
        if (e.level().getServer().overworld().getGameTime() >= until) {
            ARRIVED.remove(e.getUUID());
            return false;
        }
        return true;
    }

    static void clear() {
        ARRIVED.clear();
        WHOOSHED.clear();
    }

    /** #162: one teleport whoosh per traveller per {@link UiSounds#TRAVEL_GAP_TICKS}; not saved. */
    private static final UiSounds.Gaps<UUID> WHOOSHED = new UiSounds.Gaps<>(UiSounds.TRAVEL_GAP_TICKS);

    // ------------------------------------------------------------------ Back point

    /**
     * Where the player leaves from becomes their Back point (facing away from the portal they walk into). Pedestal and
     * tablet trips both set it (job 07).
     */
    public static void saveBack(ServerPlayer sp) {
        PedestalPoint b = new PedestalPoint(UUID.nameUUIDFromBytes(("back:" + sp.getUUID()).getBytes(java.nio.charset.StandardCharsets.UTF_8)),
                "Back", sp.getX(), sp.getY(), sp.getZ(), sp.level().dimension().identifier().toString(),
                net.minecraft.util.Mth.wrapDegrees(sp.getYRot() + 180F), 0F);
        b.created = System.currentTimeMillis();
        PedestalData.get(sp.level().getServer()).setBack(sp.getUUID(), b);
    }

    // ------------------------------------------------------------------ teleport

    /**
     * Sends a player (with mount, leashed mobs and own pets) or a mob to {@code land} in {@code dest}. Returns the
     * entity as it is after the trip (a new instance for a mob that changed dimension). {@code pets}: this pedestal's
     * "Pets and leashed mobs" toggle (the config's bringPets is the server-wide maximum).
     */
    public static Entity send(Entity e, ServerLevel dest, BlockPos land, float yaw, float pitch, PedestalLogic.Tuning t, boolean pets) {
        double x = land.getX() + 0.5, y = land.getY(), z = land.getZ() + 0.5;
        List<Entity> along = new ArrayList<>();
        List<Boolean> leashed = new ArrayList<>();
        if (e instanceof ServerPlayer player && PedestalLogic.petsGo(t.bringPets(), pets)) {
            Entity root = player.getRootVehicle();
            ServerLevel here = player.level();
            for (Entity m : here.getEntities((Entity) null, player.getBoundingBox().inflate(t.leashRadius()),
                    m -> m instanceof Leashable l && l.getLeashHolder() == player && m != root)) {
                along.add(m);
                leashed.add(true);
            }
            for (TamableAnimal a : here.getEntitiesOfClass(TamableAnimal.class, player.getBoundingBox().inflate(t.petRadius()),
                    a -> a.isTame() && a.isOwnedBy(player) && !a.isOrderedToSit() && !a.isPassenger() && a != root)) {
                if (along.contains(a)) continue;
                along.add(a);
                leashed.add(false);
            }
        }
        Level from = e.level();
        double fx = e.getX(), fy = e.getY(), fz = e.getZ();
        Entity moved = new TargetPos(x, y, z, dest.dimension(), pitch, yaw).teleport(e);
        if (moved == null) return e;
        if (WHOOSHED.due(moved.getUUID(), moved.level().getServer().overworld().getGameTime())) { // #162: trips were silent
            UiSounds.whoosh(from, fx, fy, fz);
            UiSounds.whoosh(moved.level(), moved.getX(), moved.getY(), moved.getZ());
        }
        moved.setPortalCooldown();
        moved.fallDistance = 0;
        if (moved instanceof ServerPlayer) ARRIVED.put(moved.getUUID(), moved.level().getServer().overworld().getGameTime() + t.arrivalCooldown());
        for (int i = 0; i < along.size(); i++) {
            Entity m = along.get(i);
            if (!m.isAlive()) continue;
            if (m.level() != dest && !m.canTeleport(m.level(), dest)) continue;
            Entity n = TeleportUtils.teleportEntity(m, dest.dimension(), x, y, z, yaw, pitch);
            if (n == null) continue;
            n.setPortalCooldown();
            n.fallDistance = 0;
            if (leashed.get(i) && n instanceof Leashable l && n.level() == moved.level() && l.getLeashHolder() != moved) l.setLeashedTo(moved, true);
        }
        return moved;
    }
}
