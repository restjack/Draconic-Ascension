package dev.restjack.draconicascension.companion;

import com.brandon3055.brandonscore.api.power.OPStorage;
import com.brandon3055.brandonscore.blocks.TileBCore;
import dev.restjack.draconicascension.team.TeamAccess;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryOps;
import net.minecraft.server.MinecraftServer;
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
import java.util.UUID;

/**
 * Companion Charger (#613 part 3). Holds one Crystal Seed. While it has power it pays the regrow energy a little each
 * tick ({@link CompanionRules#regrowEnergy}: 1M OP for Draconium over 30 seconds by default, 4 times more per tier); no
 * power, no progress. When the time is up it regrows the same companion (id, name, tier, role, owner) on top of it at
 * full health, once there is room (two free blocks), the world's list allows it ({@link CompanionIds}: an old copy or a
 * companion already out is refused) and its owner is under the per-player limit.
 * <p>
 * <p>
 * Part 5, upgrades: it also takes a picked-up companion or a Dormant Crystal Core. With the next tier's upgrade
 * material added ({@link CompanionUpgrade#material}: right-click it with the material while it holds one) it regrows the
 * companion one tier up, at that tier's cost; without the material only a seed regrows (at its own tier), and a core or
 * picked-up companion waits for the material. Name, role, chest, pouch and owner stay; the id list's generation moves
 * on when the holder goes in, so an old copy of it is refused from then on.
 * <p>
 * Healing: once a second it looks for hurt companions within {@link CompanionRules#HEAL_RADIUS} blocks and heals one
 * point every 5 seconds near it, every second on top of it, for {@code healEnergy} OP a point. One box search a
 * second, nothing else.
 */
public class CompanionChargerTile extends TileBCore implements dev.restjack.draconicascension.weave.WeaveBuiltIn {
    public final OPStorage opStorage;
    /** The companion inside (a seed, core or picked-up companion), or null. */
    private @Nullable CompanionData held;
    /** What it came in as: {@link CompanionLoop#SEED}, {@link CompanionLoop#CORE} or {@link CompanionLoop#ITEM}. */
    private String kind = CompanionLoop.SEED;
    /** The upgrade material added (part 5), or EMPTY. */
    private ItemStack material = ItemStack.EMPTY;
    /** The registries of the world being loaded, for the pouch's items (before the level is set). */
    private @Nullable HolderLookup.Provider loadLookup;
    /** Ticks of regrowth done (with power). */
    private int progress;
    private Status status = Status.EMPTY;
    /** #669: the Weave Relay this charger is linked to with the Crystal Binder (saved), or null; what its port last gave. */
    private @Nullable BlockPos weaveRelay;
    private int weaveSent = -1;

    /** What the charger is doing, for the right-click line. */
    public enum Status { EMPTY, GROWING, UPGRADING, NEEDS_MATERIAL, NO_POWER, NO_SPACE, LIMIT, REFUSED }

    public CompanionChargerTile(BlockPos pos, BlockState state) {
        super(Companions.CHARGER_TILE.get(), pos, state);
        long cap = capacity();
        opStorage = new OPStorage(this, cap, cap, 0);
        opStorage.setReceiveOnly();
        installIOTracker(opStorage);
    }

    /** The buffer ({@link CompanionRules#chargerCapacity}): a Draconium regrowth, at least one tick of any regrowth. */
    static long capacity() {
        return CompanionRules.chargerCapacity(CompanionConfig.regrowEnergy(), regrowTicks(), CompanionConfig.healEnergy());
    }

    public @Nullable CompanionData held() {
        return held;
    }

    public int progress() {
        return progress;
    }

    /** What the companion inside came in as (seed, core or item). */
    public String kind() {
        return kind;
    }

    /** The upgrade material inside, or EMPTY. */
    public ItemStack material() {
        return material;
    }

    /** The tier it regrows at: one up with the material in, else its own. */
    public int targetTier() {
        if (held == null) return 0;
        return material.isEmpty() ? held.tier() : CompanionRules.clampTier(held.tier() + 1);
    }

    /** True when it can grow now: a seed always (at its tier), a core or picked-up companion only with its material. */
    private boolean canGrow() {
        return held != null && (CompanionLoop.SEED.equals(kind) || !material.isEmpty());
    }

    public Status status() {
        return status;
    }

    /** Regrowth done, 0 to 100. */
    public int percent() {
        return held == null ? 0 : Math.min(100, progress * 100 / Math.max(1, regrowTicks()));
    }

    /** Energy one tick of regrowth takes for the seed inside (0 when empty). */
    public long perTick() {
        return held == null ? 0 : CompanionRules.regrowPerTick(CompanionRules.regrowEnergy(CompanionConfig.regrowEnergy(), targetTier()), regrowTicks());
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
        if (held != null) grow(sl, now);
        if (Math.floorMod(now + worldPosition.hashCode(), 20) == 0) {
            heal(sl, now);
            if (weaveRelay != null) dev.restjack.draconicascension.weave.WeaveBuiltIns.check(sl, worldPosition, this); // #669
        }
        weaveTick(sl);
    }

    // ------------------------------------------------------------------ #669: a built-in crystal on the Crystal Weave

    /** Each tick after the status is set: its Relay hears when the growing port changes. */
    private void weaveTick(ServerLevel sl) {
        if (weaveRelay == null) return;
        int now = weaveSignal(dev.restjack.draconicascension.weave.WeaveBuiltIns.CHARGER_GROWING);
        if (now == weaveSent) return;
        weaveSent = now;
        dev.restjack.draconicascension.weave.WeaveBuiltIns.changed(sl, worldPosition, this);
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (level instanceof ServerLevel sl) dev.restjack.draconicascension.weave.WeaveBuiltIns.changed(sl, worldPosition, this); // #669: its Relay reads it again
    }

    @Override
    public dev.restjack.draconicascension.weave.WeaveBuiltIns.Kind weaveKind() {
        return dev.restjack.draconicascension.weave.WeaveBuiltIns.CHARGER;
    }

    /** One block for every tier: the Relay's own range decides. */
    @Override
    public int weaveTier() {
        return dev.restjack.draconicascension.weave.WeaveBuiltIns.NO_TIER;
    }

    @Override
    public @Nullable BlockPos weaveRelay() {
        return weaveRelay;
    }

    @Override
    public void setWeaveRelay(@Nullable BlockPos relay) {
        weaveRelay = relay == null ? null : relay.immutable();
        weaveSent = -1;
        setChanged();
    }

    /** The charger has no owner: anyone the Binder's protection check lets use the block may link it. */
    @Override
    public boolean weaveMayEdit(net.minecraft.server.level.ServerPlayer p) {
        return true;
    }

    @Override
    public String weaveOwnerName() {
        return "";
    }

    @Override
    public int weaveSignal(int port) {
        return port == dev.restjack.draconicascension.weave.WeaveBuiltIns.CHARGER_GROWING ? dev.restjack.draconicascension.weave.WeaveBuiltIns.chargerGrowing(status.name()) : 0;
    }

    // ------------------------------------------------------------------ regrowth

    private void grow(ServerLevel sl, long now) {
        int ticks = regrowTicks();
        if (!canGrow()) {
            status = Status.NEEDS_MATERIAL;
            return;
        }
        if (progress < ticks) {
            long per = CompanionRules.regrowPerTick(CompanionRules.regrowEnergy(CompanionConfig.regrowEnergy(), targetTier()), ticks);
            if (opStorage.getOPStored() < per) {
                status = Status.NO_POWER;
                return;
            }
            if (per > 0) opStorage.modifyEnergyStored(-per);
            progress++;
            status = material.isEmpty() ? Status.GROWING : Status.UPGRADING;
            if (progress % 5 == 0) {
                Vec3 top = Vec3.atBottomCenterOf(worldPosition.above());
                sl.sendParticles(ParticleTypes.REVERSE_PORTAL, top.x, top.y + 0.2, top.z, 4, 0.25, 0.1, 0.25, 0.02);
                sl.sendParticles(ParticleTypes.GLOW, top.x, top.y + 0.1, top.z, 1, 0.2, 0.05, 0.2, 0.0);
            }
            if (progress % 20 == 0) setChanged();
            if (progress < ticks) return;
        } else if (Math.floorMod(now + worldPosition.hashCode(), waitTicks(status)) != 0) {
            return; // finished but waiting (no room, limit, refused): try again once a second, every few for the list
        }
        regrow(sl);
    }

    /** Ticks between tries of a finished regrowth: a refused or over-the-limit one asks the list less often (#623). */
    static int waitTicks(Status status) {
        return status == Status.REFUSED || status == Status.LIMIT ? 60 : 20;
    }

    /** Regrows the companion on top, or says why it waits. */
    private void regrow(ServerLevel sl) {
        BlockPos top = worldPosition.above();
        if (!sl.getBlockState(top).getCollisionShape(sl, top).isEmpty() || !sl.getBlockState(top.above()).getCollisionShape(sl, top.above()).isEmpty()) {
            status = Status.NO_SPACE;
            return;
        }
        if (CompanionItem.listRefusal(sl.getServer(), held) != null) {
            status = Status.REFUSED;
            return;
        }
        int limit = CompanionConfig.maxPerPlayer();
        if (held.owner().isPresent() && !CompanionRules.mayPlace(Companions.outFor(sl.getServer(), held.owner().get()), limit)) {
            status = Status.LIMIT;
            return;
        }
        CrystalCompanion creature = Companions.TYPE.get().create(sl, EntitySpawnReason.MOB_SUMMONED);
        if (creature == null) return;
        Vec3 at = Vec3.atBottomCenterOf(top);
        creature.snapTo(at.x, at.y, at.z, sl.getRandom().nextFloat() * 360F, 0F);
        creature.yHeadRot = creature.getYRot();
        creature.yBodyRot = creature.getYRot();
        boolean upgraded = !material.isEmpty();
        CompanionData out = held.withTier(targetTier());
        creature.regrow(out, out.gen());
        if (!sl.addFreshEntity(creature)) return;
        CompanionIds ids = CompanionIds.get(sl.getServer());
        creature.setGen(ids.move(out, CompanionIdRules.State.ALIVE, null));
        ids.seen(out.id(), sl, top);
        held = null;
        material = ItemStack.EMPTY;
        kind = CompanionLoop.SEED;
        progress = 0;
        status = Status.EMPTY;
        setChanged();
        sl.sendParticles(ParticleTypes.END_ROD, at.x, at.y + 0.5, at.z, 30, 0.3, 0.5, 0.3, 0.08);
        sl.sendParticles(ParticleTypes.GLOW, at.x, at.y + 0.5, at.z, 15, 0.4, 0.4, 0.4, 0.05);
        sl.playSound(null, top, CompanionSounds.CHARGER_REGROWN.get(), SoundSource.BLOCKS, 1.2F, CompanionRules.tierPitch(out.tier()));
        sl.playSound(null, top, SoundEvents.BEACON_POWER_SELECT, SoundSource.BLOCKS, 0.8F, 1.5F);
        // part 6: the milestones for its owner: a regrowth, and the tier it reached
        UUID owner = out.owner().orElse(null);
        CompanionAdvancements.fire(sl.getServer(), owner, CompanionAdvancements.REGROWN);
        CompanionAdvancements.tier(sl.getServer(), owner, out.tier());
        if (upgraded) {
            sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, at.x, at.y + 0.6, at.z, 30, 0.4, 0.6, 0.4, 0.2);
            sl.playSound(null, top, CompanionSounds.CHARGER_UPGRADED.get(), SoundSource.BLOCKS, 1.0F, CompanionRules.tierPitch(out.tier()));
            sl.playSound(null, top, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.5F, 1.2F);
        }
    }

    /**
     * #620: true when {@code player} may put {@code data} in, add material to it or take it out: its owner or the
     * owner's team (the same team check as other DA machines, {@link TeamAccess#sameTeam}). A holder with no owner yet
     * (or no data) is open to all.
     */
    public static boolean mayHandle(@Nullable MinecraftServer server, @Nullable CompanionData data, Player player) {
        if (data == null || data.owner().isEmpty()) return true;
        return TeamAccess.sameTeam(server, data.owner().get(), player.getUUID());
    }

    /** #620: refuses (with "This belongs to ...'s team" on the action bar) a player who may not handle {@code data}. */
    private boolean refuseStranger(Player player, @Nullable CompanionData data) {
        if (mayHandle(level instanceof ServerLevel sl ? sl.getServer() : null, data, player)) return false;
        Feedback.bar(player, TeamAccess.blocked(data.ownerName()));
        return true;
    }

    /** The holder kind of {@code stack}: seed, core or a picked-up companion item; null for anything else. */
    static @Nullable String kindOf(ItemStack stack) {
        if (stack.is(Companions.SEED.get())) return CompanionLoop.SEED;
        if (stack.is(Companions.CORE.get())) return CompanionLoop.CORE;
        if (stack.is(Companions.ITEM.get())) return CompanionLoop.ITEM;
        return null;
    }

    private static CompanionIdRules.State state(String kind) {
        return switch (kind) {
            case CompanionLoop.CORE -> CompanionIdRules.State.CORE;
            case CompanionLoop.ITEM -> CompanionIdRules.State.ITEM;
            default -> CompanionIdRules.State.SEED;
        };
    }

    /**
     * A player puts a seed, a core or a picked-up companion in. The world's list must allow it (no copy of a companion
     * that moved on or is out); the holder moves on to the next generation, so a copy of it is refused from now on. A
     * core or companion item at the highest tier is refused: only a seed regrows without an upgrade.
     */
    public void insert(Player player, ItemStack stack) {
        if (refuseStranger(player, stack.get(Companions.DATA.get()))) return; // #620
        if (held != null) {
            Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.companion_charger.full");
            return;
        }
        String k = kindOf(stack);
        CompanionData data = stack.get(Companions.DATA.get());
        if (data == null || k == null) {
            Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.companion_charger.empty_seed");
            return;
        }
        if (CompanionItem.isExample(stack)) { // #629: the recipe viewer's example is no real companion
            Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.crystal_companion.example");
            return;
        }
        if (!CompanionLoop.SEED.equals(k) && CompanionRules.upgradeTo(data.tier()) < 0) {
            Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.companion_charger.max_tier");
            return;
        }
        if (!(level instanceof ServerLevel sl)) return;
        Component no = CompanionItem.listRefusal(sl.getServer(), data);
        if (no != null) {
            Feedback.bar(player, Feedback.line(Feedback.Kind.FAIL, no));
            return;
        }
        long gen = CompanionIds.get(sl.getServer()).move(data, state(k), null);
        held = data.withGen(gen, data.health());
        kind = k;
        material = ItemStack.EMPTY;
        progress = 0;
        stack.shrink(1); // always, also in creative: one companion, one holder
        setChanged();
        level.playSound(null, worldPosition, CompanionSounds.CHARGER_INSERT.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        if (CompanionLoop.SEED.equals(k)) {
            status = Status.GROWING;
            long cost = CompanionRules.regrowEnergy(CompanionConfig.regrowEnergy(), data.tier());
            Feedback.bar(player, Feedback.Kind.DONE, "msg.draconicascension.companion_charger.inserted", NumberFormat.shortNum(cost), NumberFormat.duration(CompanionConfig.regrowSeconds()));
        } else {
            status = Status.NEEDS_MATERIAL;
            Feedback.bar(player, Feedback.Kind.INFO, "msg.draconicascension.companion_charger.add_material", CompanionUpgrade.materialName(CompanionRules.upgradeTo(data.tier())));
        }
    }

    /**
     * Part 5: a player adds the upgrade material for the companion inside: the next tier's material
     * ({@link CompanionUpgrade#material}). One is used (not in creative); the regrowth starts again at the higher tier's
     * cost. Returns false when the stack is not an upgrade material at all (the click goes on).
     */
    public boolean addMaterial(Player player, ItemStack stack) {
        int forTier = CompanionUpgrade.materialTier(stack);
        if (forTier < 0) return false;
        if (refuseStranger(player, held)) return true; // #620
        if (held == null) {
            Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.companion_charger.material_first");
            return true;
        }
        if (!material.isEmpty()) {
            Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.companion_charger.has_material");
            return true;
        }
        int target = CompanionRules.upgradeTo(held.tier());
        if (target < 0) {
            Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.companion_charger.max_tier");
            return true;
        }
        if (!stack.is(CompanionUpgrade.material(target))) {
            Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.companion_charger.wrong_material", CompanionUpgrade.materialName(target));
            return true;
        }
        material = stack.copyWithCount(1);
        stack.consume(1, player);
        progress = 0;
        status = Status.UPGRADING;
        setChanged();
        long cost = CompanionRules.regrowEnergy(CompanionConfig.regrowEnergy(), target);
        Feedback.bar(player, Feedback.Kind.DONE, "msg.draconicascension.companion_charger.upgrading",
                Component.translatable("tooltip.draconicascension.crystal_companion.tier." + CompanionRules.tierName(target)),
                NumberFormat.shortNum(cost), NumberFormat.duration(CompanionConfig.regrowSeconds()));
        level.playSound(null, worldPosition, CompanionSounds.CHARGER_UPGRADE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
        return true;
    }

    /**
     * Sneak-right-click with an empty hand: the companion inside (seed, core or companion item) comes back out, with the
     * upgrade material; the regrowth so far is lost.
     */
    public void takeOut(Player player) {
        if (held == null) {
            tellStatus(player);
            return;
        }
        if (refuseStranger(player, held)) return; // #620
        ItemStack s = CompanionLoop.stack(kind, held);
        ItemStack m = material;
        held = null;
        material = ItemStack.EMPTY;
        kind = CompanionLoop.SEED;
        progress = 0;
        status = Status.EMPTY;
        setChanged();
        if (!player.getInventory().add(s)) player.drop(s, false);
        if (!m.isEmpty() && !player.getInventory().add(m)) player.drop(m, false);
        level.playSound(null, worldPosition, CompanionSounds.CHARGER_REMOVE.get(), SoundSource.BLOCKS, 1.0F, 1.0F);
    }

    /** The right-click line: what it is doing. */
    public void tellStatus(Player player) {
        Feedback.bar(player, fine(status) ? Feedback.Kind.INFO : Feedback.Kind.FAIL,
                statusKey(status), statusArg(status, percent(), perTick()));
    }

    /** The lang key of a status line (the right-click line and Jade). */
    public static String statusKey(Status st) {
        return switch (st) {
            case EMPTY -> "msg.draconicascension.companion_charger.status.empty";
            case GROWING -> "msg.draconicascension.companion_charger.status.growing";
            case UPGRADING -> "msg.draconicascension.companion_charger.status.upgrading";
            case NEEDS_MATERIAL -> "msg.draconicascension.companion_charger.status.needs_material";
            case NO_POWER -> "msg.draconicascension.companion_charger.status.no_power";
            case NO_SPACE -> "msg.draconicascension.companion_charger.status.no_space";
            case LIMIT -> "msg.draconicascension.companion_charger.status.limit";
            case REFUSED -> "msg.draconicascension.companion_charger.status.refused";
        };
    }

    /** True for the statuses that are not a problem (empty, growing, upgrading). */
    public static boolean fine(Status st) {
        return st == Status.EMPTY || st == Status.GROWING || st == Status.UPGRADING;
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
        // broken: the seed (core, companion item) drops (it never despawns and comes back from the void), and the material
        if (held != null && level instanceof ServerLevel sl) {
            ItemEntity drop = new ItemEntity(sl, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, CompanionLoop.stack(kind, held));
            drop.setUnlimitedLifetime();
            sl.addFreshEntity(drop);
            if (!material.isEmpty()) sl.addFreshEntity(new ItemEntity(sl, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, material));
            held = null;
            material = ItemStack.EMPTY;
        }
        if (level instanceof ServerLevel sl) dev.restjack.draconicascension.weave.WeaveBuiltIns.broken(sl, worldPosition, this); // #669: its Weave link goes on both ends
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
        if (weaveRelay != null) tag.putLong("da_weave", weaveRelay.asLong()); // #669
        if (held != null) {
            CompanionData.CODEC.encodeStart(ops(), held).result().ifPresent(t -> tag.put("da_seed", t));
            tag.putString("da_kind", kind);
        }
        if (!material.isEmpty()) tag.putString("da_material", BuiltInRegistries.ITEM.getKey(material.getItem()).toString());
    }

    /** NBT with the registries (the pouch's items can carry enchantments and the like). */
    private RegistryOps<net.minecraft.nbt.Tag> ops() {
        HolderLookup.Provider p = level != null ? level.registryAccess()
                : loadLookup != null ? loadLookup : RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        return RegistryOps.create(NbtOps.INSTANCE, p);
    }

    @Override
    protected void loadAdditional(net.minecraft.world.level.storage.ValueInput input) {
        loadLookup = input.lookup();
        super.loadAdditional(input);
    }

    @Override
    public void readExtraNBT(CompoundTag tag) {
        super.readExtraNBT(tag);
        long e = Math.max(0, tag.getLongOr("da_op", 0L));
        if (e > opStorage.getMaxOPStored()) opStorage.setCapacity(e);
        opStorage.modifyEnergyStored(e - opStorage.getOPStored());
        progress = Math.max(0, tag.getIntOr("da_progress", 0));
        weaveRelay = tag.getLong("da_weave").map(BlockPos::of).orElse(null); // #669
        var t = tag.get("da_seed");
        held = t == null ? null : CompanionData.CODEC.parse(ops(), t).result().orElse(null);
        String k = tag.getStringOr("da_kind", CompanionLoop.SEED);
        kind = CompanionLoop.CORE.equals(k) || CompanionLoop.ITEM.equals(k) ? k : CompanionLoop.SEED;
        String m = tag.getStringOr("da_material", "");
        Identifier mid = m.isEmpty() ? null : Identifier.tryParse(m);
        material = mid == null ? ItemStack.EMPTY : BuiltInRegistries.ITEM.getOptional(mid).map(ItemStack::new).orElse(ItemStack.EMPTY);
        status = held == null ? Status.EMPTY : !canGrow() ? Status.NEEDS_MATERIAL : material.isEmpty() ? Status.GROWING : Status.UPGRADING;
    }
}
