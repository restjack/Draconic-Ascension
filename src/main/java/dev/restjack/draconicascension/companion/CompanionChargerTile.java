package dev.restjack.draconicascension.companion;

import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Companion Charger (#613 part 3). Holds one Crystal Seed. While it has power it pays the regrow energy a little each
 * tick ({@link CompanionRules#regrowEnergy}: 1M OP for Draconium over 30 seconds by default, 4 times more per tier); no
 * power, no progress. When the time is up it regrows the same companion (id, name, tier, role, owner) on top of it at
 * full health, once there is room (two free blocks), the world's list allows it ({@link CompanionIds}: an old copy or a
 * companion already out is refused) and its owner is under the per-player limit.
 * <p>
 * Healing: once a second it looks for hurt companions within {@link CompanionRules#HEAL_RADIUS} blocks and heals one
 * point every 5 seconds near it, every second on top of it, for {@code healEnergy} OP a point. One box search a
 * second, nothing else.
 */
public class CompanionChargerTile extends TileBCore {
    public final OPStorage opStorage;
    /** The seed inside, or null. */
    private @Nullable CompanionData seed;
    /** Ticks of regrowth done (with power). */
    private int progress;
    private Status status = Status.EMPTY;

    /** What the charger is doing, for the right-click line. */
    public enum Status { EMPTY, GROWING, NO_POWER, NO_SPACE, LIMIT, REFUSED }

    public CompanionChargerTile(BlockPos pos, BlockState state) {
        super(Companions.CHARGER_TILE.get(), pos, state);
        long cap = capacity();
        opStorage = new OPStorage(this, cap, cap, 0);
        opStorage.setReceiveOnly();
        installIOTracker(opStorage);
    }

    /** The buffer: the Draconium regrow energy (so a full buffer regrows one), at least a few heals. */
    private static long capacity() {
        return Math.max(1_000L, Math.max(CompanionRules.regrowEnergy(CompanionConfig.regrowEnergy(), 0), CompanionConfig.healEnergy() * 20));
    }

    public @Nullable CompanionData seed() {
        return seed;
    }

    public int progress() {
        return progress;
    }

    public Status status() {
        return status;
    }

    /** Regrowth done, 0 to 100. */
    public int percent() {
        return seed == null ? 0 : Math.min(100, progress * 100 / Math.max(1, regrowTicks()));
    }

    /** Energy one tick of regrowth takes for the seed inside (0 when empty). */
    public long perTick() {
        return seed == null ? 0 : CompanionRules.regrowPerTick(CompanionRules.regrowEnergy(CompanionConfig.regrowEnergy(), seed.tier()), regrowTicks());
    }

    /** GameTests: jump the regrowth to {@code ticks} done, so a test needs not wait the whole time. */
    void progressTo(int ticks) {
        progress = Math.max(0, ticks);
    }

    /** Ticks a regrowth takes. */
    public static int regrowTicks() {
        return CompanionConfig.regrowSeconds() * 20;
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level instanceof ServerLevel sl)) return;
        long cap = capacity();
        if (opStorage.getMaxOPStored() != cap) opStorage.setCapacity(Math.max(cap, opStorage.getOPStored())).setMaxReceive(cap);
        long now = sl.getGameTime();
        if (seed != null) grow(sl, now);
        if (Math.floorMod(now + worldPosition.hashCode(), 20) == 0) heal(sl, now);
    }

    // ------------------------------------------------------------------ regrowth

    private void grow(ServerLevel sl, long now) {
        int ticks = regrowTicks();
        if (progress < ticks) {
            long per = CompanionRules.regrowPerTick(CompanionRules.regrowEnergy(CompanionConfig.regrowEnergy(), seed.tier()), ticks);
            if (opStorage.getOPStored() < per) {
                status = Status.NO_POWER;
                return;
            }
            if (per > 0) opStorage.modifyEnergyStored(-per);
            progress++;
            status = Status.GROWING;
            if (progress % 5 == 0) {
                Vec3 top = Vec3.atBottomCenterOf(worldPosition.above());
                sl.sendParticles(ParticleTypes.REVERSE_PORTAL, top.x, top.y + 0.2, top.z, 4, 0.25, 0.1, 0.25, 0.02);
                sl.sendParticles(ParticleTypes.GLOW, top.x, top.y + 0.1, top.z, 1, 0.2, 0.05, 0.2, 0.0);
            }
            if (progress % 20 == 0) setChanged();
            if (progress < ticks) return;
        } else if (Math.floorMod(now + worldPosition.hashCode(), 20) != 0) {
            return; // finished but waiting (no room, limit, refused): try again once a second
        }
        regrow(sl);
    }

    /** Regrows the companion on top, or says why it waits. */
    private void regrow(ServerLevel sl) {
        BlockPos top = worldPosition.above();
        if (!sl.getBlockState(top).getCollisionShape(sl, top).isEmpty() || !sl.getBlockState(top.above()).getCollisionShape(sl, top.above()).isEmpty()) {
            status = Status.NO_SPACE;
            return;
        }
        if (CompanionItem.listRefusal(sl.getServer(), seed) != null) {
            status = Status.REFUSED;
            return;
        }
        int limit = CompanionConfig.maxPerPlayer();
        if (seed.owner().isPresent() && !CompanionRules.mayPlace(Companions.outFor(sl.getServer(), seed.owner().get()), limit)) {
            status = Status.LIMIT;
            return;
        }
        CrystalCompanion creature = Companions.TYPE.get().create(sl, EntitySpawnReason.MOB_SUMMONED);
        if (creature == null) return;
        Vec3 at = Vec3.atBottomCenterOf(top);
        creature.snapTo(at.x, at.y, at.z, sl.getRandom().nextFloat() * 360F, 0F);
        creature.yHeadRot = creature.getYRot();
        creature.yBodyRot = creature.getYRot();
        creature.regrow(seed, seed.gen());
        if (!sl.addFreshEntity(creature)) return;
        CompanionIds ids = CompanionIds.get(sl.getServer());
        creature.setGen(ids.move(seed, CompanionIdRules.State.ALIVE, null));
        ids.seen(seed.id(), sl, top);
        seed = null;
        progress = 0;
        status = Status.EMPTY;
        setChanged();
        sl.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.5, at.z, 30, 0.3, 0.5, 0.3, 0.08);
        sl.sendParticles(ParticleTypes.GLOW, at.x, at.y + 0.5, at.z, 15, 0.4, 0.4, 0.4, 0.05);
        sl.playSound(null, top, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.BLOCKS, 1.2F, 0.9F);
        sl.playSound(null, top, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.8F, 1.5F);
    }

    /** A player puts a seed in. The world's list must allow it (no copy of a companion that moved on or is out). */
    public void insert(Player player, ItemStack stack) {
        if (seed != null) {
            Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.companion_charger.full");
            return;
        }
        CompanionData data = stack.get(Companions.DATA.get());
        if (data == null) {
            Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.companion_charger.empty_seed");
            return;
        }
        Component no = level instanceof ServerLevel sl ? CompanionItem.listRefusal(sl.getServer(), data) : null;
        if (no != null) {
            Feedback.bar(player, Feedback.line(Feedback.Kind.FAIL, no));
            return;
        }
        seed = data;
        progress = 0;
        status = Status.GROWING;
        stack.shrink(1); // always, also in creative: one companion, one holder
        setChanged();
        long cost = CompanionRules.regrowEnergy(CompanionConfig.regrowEnergy(), data.tier());
        Feedback.bar(player, Feedback.Kind.DONE, "msg.draconicascension.companion_charger.inserted", NumberFormat.shortNum(cost), NumberFormat.duration(CompanionConfig.regrowSeconds()));
        level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_PLACE, SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    /** Sneak-right-click with an empty hand: the seed comes back out; the regrowth so far is lost. */
    public void takeOut(Player player) {
        if (seed == null) {
            tellStatus(player);
            return;
        }
        ItemStack s = CompanionLoop.stack(CompanionLoop.SEED, seed);
        seed = null;
        progress = 0;
        status = Status.EMPTY;
        setChanged();
        if (!player.getInventory().add(s)) player.drop(s, false);
        level.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_HIT, SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    /** The right-click line: what it is doing. */
    public void tellStatus(Player player) {
        Feedback.bar(player, status == Status.EMPTY || status == Status.GROWING ? Feedback.Kind.INFO : Feedback.Kind.FAIL,
                statusKey(status), statusArg(status, percent(), perTick()));
    }

    /** The lang key of a status line (the right-click line and Jade). */
    public static String statusKey(Status st) {
        return switch (st) {
            case EMPTY -> "msg.draconicascension.companion_charger.status.empty";
            case GROWING -> "msg.draconicascension.companion_charger.status.growing";
            case NO_POWER -> "msg.draconicascension.companion_charger.status.no_power";
            case NO_SPACE -> "msg.draconicascension.companion_charger.status.no_space";
            case LIMIT -> "msg.draconicascension.companion_charger.status.limit";
            case REFUSED -> "msg.draconicascension.companion_charger.status.refused";
        };
    }

    /** The status line's argument: the percent while growing, the energy a tick while waiting for power. */
    public static Object statusArg(Status st, int percent, long perTick) {
        return st == Status.NO_POWER ? NumberFormat.shortNum(perTick) : percent;
    }

    // ------------------------------------------------------------------ healing

    private void heal(ServerLevel sl, long now) {
        long cost = CompanionConfig.healEnergy();
        if (opStorage.getOPStored() < cost) return;
        Vec3 centre = Vec3.atCenterOf(worldPosition);
        List<CrystalCompanion> hurt = sl.getEntitiesOfClass(CrystalCompanion.class, new AABB(worldPosition).inflate(CompanionRules.HEAL_RADIUS),
                c -> c.isAlive() && c.getHealth() < c.getMaxHealth());
        long second = now / 20;
        for (CrystalCompanion c : hurt) {
            int every = CompanionRules.healEvery(onTop(c), c.distanceToSqr(centre));
            if (every <= 0 || second % Math.max(1, every / 20) != 0) continue;
            if (opStorage.getOPStored() < cost) break;
            if (cost > 0) opStorage.modifyEnergyStored(-cost);
            c.heal(1F);
            sl.sendParticles(ParticleTypes.HEART, c.getX(), c.getY() + c.getBbHeight() + 0.2, c.getZ(), 1, 0.1, 0.1, 0.1, 0.0);
        }
    }

    /** True when {@code c} stands on top of this charger. */
    public boolean onTop(CrystalCompanion c) {
        AABB top = new AABB(worldPosition.above()).setMaxY(worldPosition.getY() + 1.5);
        return top.contains(c.getX(), c.getY(), c.getZ());
    }

    // ------------------------------------------------------------------ save

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        // broken: the seed drops (it never despawns and comes back from the void)
        if (seed != null && level instanceof ServerLevel sl) {
            ItemEntity drop = new ItemEntity(sl, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, CompanionLoop.stack(CompanionLoop.SEED, seed));
            drop.setUnlimitedLifetime();
            sl.addFreshEntity(drop);
            seed = null;
        }
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    public boolean saveToItem() {
        return false; // a broken charger drops plain; its seed drops on its own
    }

    @Override
    public void writeToItemStack(CompoundTag nbt, boolean willHarvest) {}

    @Override
    public void writeExtraNBT(CompoundTag tag) {
        super.writeExtraNBT(tag);
        tag.putLong("da_op", opStorage.getOPStored());
        tag.putInt("da_progress", progress);
        if (seed != null) CompanionData.CODEC.encodeStart(NbtOps.INSTANCE, seed).result().ifPresent(t -> tag.put("da_seed", t));
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        long e = Math.max(0, tag.getLongOr("da_op", 0L));
        if (e > opStorage.getMaxOPStored()) opStorage.setCapacity(e);
        opStorage.modifyEnergyStored(e - opStorage.getOPStored());
        progress = Math.max(0, tag.getIntOr("da_progress", 0));
        var t = tag.get("da_seed");
        seed = t == null ? null : CompanionData.CODEC.parse(NbtOps.INSTANCE, t).result().orElse(null);
        status = seed == null ? Status.EMPTY : Status.GROWING;
    }
}
