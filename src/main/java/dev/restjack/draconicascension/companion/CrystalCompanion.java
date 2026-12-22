package dev.restjack.draconicascension.companion;

import dev.restjack.draconicascension.ui.Feedback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LeapAtTargetGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.OwnerHurtTargetGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import org.jspecify.annotations.Nullable;

import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;

/**
 * The Crystal Companion (#613): a tamable crystal creature that follows its owner like a wolf. Vanilla goals only, so
 * its server cost is a wolf's (or an Iron Golem's while guarding); target scans run on the vanilla goal intervals. No
 * breeding.
 * <p>
 * Right-click (owner, empty hand): sit or stand. Shift-right-click (owner, empty hand): picked up into the inventory as
 * its item with its id, name, health and role ({@link #toData}). On death it shatters into its Dormant Crystal Core
 * (part 3, {@link CompanionLoop}); amethyst shards heal it, and a Companion Charger heals it nearby.
 * <p>
 * Roles (part 2, {@link CompanionRules.Role}), set by the owner's right-click with an item: a sword makes it a
 * <b>Fighter</b> (defends its owner like a tamed wolf, with a pounce), a shield makes it <b>guard</b> the spot where it
 * stands (wanders a few blocks around its guard point and attacks hostile mobs that come in, like an Iron Golem; it
 * never follows or teleports to its owner then), a bone sets it back to <b>Follow</b> (never fights). The target
 * filter ({@link CompanionRules#mayTarget}) keeps it off players, pets, villagers, golems, companions and creepers.
 * <p>
 * Part 4: a hoe makes it a <b>Farmer</b> and a hopper a <b>Collector</b>, each linked to the nearest chest within
 * {@link CompanionRules#LINK_REACH} blocks ({@link #orderRole}). Both stay at their chest (its area is their home, like
 * a guard's) and work it ({@link CompanionWork}); far from the chest they follow their owner. It never tramples
 * farmland, in any role.
 */
public class CrystalCompanion extends TamableAnimal {
    private @Nullable UUID companionId;
    private int tier;
    private String ownerName = "";
    private CompanionRules.Role role = CompanionRules.Role.FOLLOW;
    /** Where a guard guards; null unless the role is Guard. */
    private @Nullable BlockPos guardPos;
    /** This holder's generation on the world's list of companions (part 3, {@link CompanionIdRules}). */
    private long gen;
    /** Checked against the list on its first server tick. */
    private boolean listed;
    /** An old copy: the list says the companion has moved on (its item, core or seed is newer). Runtime only. */
    private boolean stale;
    /** The linked chest of a Farmer or Collector (part 4), kept when the role changes; null when none was linked. */
    private @Nullable GlobalPos chest;
    /** XP points a Collector has picked up for its owner (given to them when they come near). */
    private int storedXp;
    /** True while a worker is at its chest (same dimension, near enough); checked once a second. */
    private boolean atWork;
    /** The Farmer and Collector's work (server side). */
    public final CompanionWork work = new CompanionWork(this);

    /** Ticks left of the farm pose (client, from entity event 10). */
    private int farmTicks;
    /** Entity event: the farm pose (head down, seeds from the snout). Vanilla's sheep eat-grass number, unused here. */
    private static final byte EVENT_FARM = 10;
    private static final int FARM_TICKS = 16;

    /** Ticks left of the pounce pose (client, from entity event 4). */
    private int pounceTicks;
    /** Entity event: the pounce pose (a leap or a bite). Not used by any vanilla living entity this extends. */
    private static final byte EVENT_POUNCE = 4;
    private static final int POUNCE_TICKS = 10;

    // the wolf's shake after leaving water, counted on both sides (the server starts it with event 8)
    private boolean isWet, isShaking;
    private float shakeAnim, shakeAnimO;
    /** Ticks sitting without a break, both sides (from the synced sitting flag): lies down after a while. */
    private int sitTicks;
    /** The tail's angle, eased towards its mood each tick (client only). */
    private float tailAngle = CompanionRules.Tail.LEVEL.angle, tailAngleO = tailAngle;

    public CrystalCompanion(EntityType<? extends CrystalCompanion> type, Level level) {
        super(type, level);
        this.setTame(false, false);
        this.setPathfindingMalus(PathType.POWDER_SNOW, -1.0F);
        this.setPathfindingMalus(PathType.ON_TOP_OF_POWDER_SNOW, -1.0F);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Animal.createAnimalAttributes().add(Attributes.MOVEMENT_SPEED, 0.3F).add(Attributes.MAX_HEALTH, CompanionRules.BASE_HEALTH)
                .add(Attributes.ATTACK_DAMAGE, CompanionRules.BASE_DAMAGE);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
        // fighting (Fighter and Guard): the wolf's pounce and bite; the bite never chases outside a guard's area
        this.goalSelector.addGoal(4, new LeapAtTargetGoal(this, 0.4F) {
            @Override
            public boolean canUse() {
                return role.fights() && super.canUse();
            }

            @Override
            public void start() {
                super.start();
                level().broadcastEntityEvent(CrystalCompanion.this, EVENT_POUNCE);
            }
        });
        this.goalSelector.addGoal(5, new MeleeAttackGoal(this, 1.0, true) {
            @Override
            public boolean canUse() {
                return role.fights() && super.canUse();
            }
        });
        // part 4: a Farmer or Collector walks to its next job and does it
        this.goalSelector.addGoal(6, new WorkGoal());
        // Follow and Fighter follow the owner; a guard stays at its point and a worker at its chest (no follow, no
        // teleport); a worker far from its chest follows
        this.goalSelector.addGoal(6, new FollowOwnerGoal(this, 1.0, 10.0F, 2.0F) {
            @Override
            public boolean canUse() {
                return staysHome() == null && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return staysHome() == null && super.canContinueToUse();
            }
        });
        // a guard (or worker) outside its area walks back (the area is the mob's home, so strolls stay inside it too)
        this.goalSelector.addGoal(7, new MoveTowardsRestrictionGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return staysHome() != null && super.canUse();
            }
        });
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(10, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(10, new LookAtPlayerGoal(this, Mob.class, 6.0F, 0.01F));
        this.goalSelector.addGoal(11, new RandomLookAroundGoal(this));

        // targets, each through the filter (canAttack, wantsToAttack, setTarget)
        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return role == CompanionRules.Role.FIGHTER && super.canUse();
            }
        });
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this) {
            @Override
            public boolean canUse() {
                return role == CompanionRules.Role.FIGHTER && super.canUse();
            }
        });
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return role.fights() && super.canUse();
            }
        });
        // a guard looks for hostile mobs in its area like an Iron Golem (a scan every few ticks, the golem's interval)
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Mob.class, 5, true, false,
                (target, level) -> target instanceof Enemy) {
            @Override
            public boolean canUse() {
                return role == CompanionRules.Role.GUARD && super.canUse();
            }
        });
    }

    // ---- roles and the target filter (part 2) ----

    public CompanionRules.Role role() {
        return role;
    }

    /** The guard point, or null when not guarding. */
    public @Nullable BlockPos guardPos() {
        return guardPos;
    }

    /**
     * Sets the role. Guard guards where it stands now (a second shield click moves the point here). Stands it up and
     * drops any target, so a role change takes effect at once. A Farmer or Collector works at its linked chest
     * ({@link #link}).
     */
    public void setRole(CompanionRules.Role newRole) {
        role = newRole;
        guardPos = newRole == CompanionRules.Role.GUARD ? blockPosition() : null;
        setOrderedToSit(false);
        setInSittingPose(false);
        setTarget(null);
        navigation.stop();
        work.reset();
        updateAtWork();
        applyGuardArea();
    }

    /** Links the chest a Farmer or Collector works at (part 4). */
    public void link(@Nullable GlobalPos newChest) {
        chest = newChest;
        work.reset();
        updateAtWork();
        applyGuardArea();
    }

    /** The linked chest, or null. */
    public @Nullable GlobalPos chest() {
        return chest;
    }

    public int storedXp() {
        return storedXp;
    }

    void setStoredXp(int xp) {
        storedXp = Math.max(0, Math.min(xp, CompanionRules.XP_MAX));
    }

    /** Where a worker stands with its chest (none, too far, or at work); the rest of the status is {@link CompanionWork#status}. */
    CompanionRules.WorkStatus workPlace(ServerLevel level) {
        boolean same = chest != null && chest.dimension().equals(level.dimension());
        return CompanionRules.workStatus(chest != null, same, same ? chest.pos().distToCenterSqr(position()) : 0);
    }

    private void updateAtWork() {
        atWork = role.works() && level() instanceof ServerLevel sl && workPlace(sl) == CompanionRules.WorkStatus.WORKING;
    }

    /** The point it stays near (a guard's point, a working Farmer's or Collector's chest), or null when it follows. */
    private @Nullable BlockPos staysHome() {
        if (role == CompanionRules.Role.GUARD) return guardPos;
        return atWork && chest != null ? chest.pos() : null;
    }

    /**
     * The area is the mob's home: vanilla strolls stay inside it and target goals skip mobs outside it. A guard's is
     * its guard radius around its point, a worker's its work radius (and 2 blocks to reach the edge) around its chest.
     */
    private void applyGuardArea() {
        if (isLeashed()) return; // a lead sets its own home; the next check after unleashing puts the area back
        BlockPos home = staysHome();
        if (home != null) {
            int r = role == CompanionRules.Role.GUARD ? CompanionConfig.guardRadius() : CompanionConfig.workRadius() + 2;
            if (!hasHome() || !getHomePosition().equals(home) || getHomeRadius() != r) setHomeTo(home, r);
        } else if (hasHome()) {
            clearHome();
        }
    }

    /** The farm pose: head down, seeds (or bone meal) from its snout. */
    void farmPose(Item seed) {
        if (!(level() instanceof ServerLevel sl)) return;
        sl.broadcastEntityEvent(this, EVENT_FARM);
        CompanionWork.snoutParticles(sl, this, seed);
    }

    /** Never tramples farmland, in any role (a Farmer walks over its field). */
    @Override
    public boolean canTrample(ServerLevel level, BlockState state, BlockPos pos, double fallDistance) {
        return false;
    }

    /** Part 4: a Farmer or Collector walks to its job and does it; holds the move flag so strolls wait. */
    private final class WorkGoal extends Goal {
        WorkGoal() {
            setFlags(EnumSet.of(Goal.Flag.MOVE, Goal.Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return role.works() && atWork && !isOrderedToSit() && work.hasJob();
        }

        @Override
        public boolean canContinueToUse() {
            return canUse();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            if (level() instanceof ServerLevel sl) work.step(sl);
        }

        @Override
        public void stop() {
            navigation.stop();
        }
    }

    /** The role a right-click with {@code stack} sets, or null when the item sets none. */
    static CompanionRules.@Nullable Role roleFor(ItemStack stack) {
        CompanionRules.RoleItem kind = stack.is(ItemTags.SWORDS) ? CompanionRules.RoleItem.SWORD
                : stack.is(Tags.Items.TOOLS_SHIELD) ? CompanionRules.RoleItem.SHIELD
                : stack.is(Tags.Items.BONES) ? CompanionRules.RoleItem.BONE
                : stack.is(ItemTags.HOES) ? CompanionRules.RoleItem.HOE
                : stack.is(Items.HOPPER) ? CompanionRules.RoleItem.HOPPER : CompanionRules.RoleItem.OTHER;
        return CompanionRules.roleFor(kind);
    }

    /** What the target filter needs to know about {@code e}. */
    public CompanionRules.Target describe(LivingEntity e) {
        boolean tamed = e instanceof OwnableEntity pet && pet.getOwnerReference() != null;
        var ref = getOwnerReference();
        boolean owner = e == getOwner() || ref != null && ref.getUUID().equals(e.getUUID());
        return new CompanionRules.Target(e instanceof Mob, e instanceof Player, owner, tamed, e instanceof Npc,
                e instanceof IronGolem || e instanceof SnowGolem, e instanceof CrystalCompanion, e instanceof Creeper);
    }

    /** The target filter for this creature's role. */
    public boolean mayTarget(LivingEntity e) {
        return e != this && CompanionRules.mayTarget(role, describe(e));
    }

    @Override
    public boolean canAttack(LivingEntity target) {
        return mayTarget(target) && super.canAttack(target);
    }

    @Override
    public boolean wantsToAttack(LivingEntity target, LivingEntity owner) {
        return mayTarget(target);
    }

    @Override
    public void setTarget(@Nullable LivingEntity target) {
        // the last guard: whatever sets a target, the filter has the final word
        super.setTarget(target != null && mayTarget(target) ? target : null);
    }

    @Override
    public boolean doHurtTarget(ServerLevel level, Entity target) {
        // the damage is read live from the server config, so a change needs no restart
        var damage = getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) damage.setBaseValue(CompanionConfig.damage());
        boolean hurt = super.doHurtTarget(level, target);
        if (hurt) level.broadcastEntityEvent(this, EVENT_POUNCE);
        return hurt;
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (!listed) {
            // part 3: join the world's list (a creature from before it), or find out it is an old copy
            listed = true;
            var ref = getOwnerReference();
            stale = !CompanionIds.get(level.getServer()).adopt(companionId(), gen, ref == null ? null : ref.getUUID(), level, blockPosition());
        }
        if (role.works()) work.tick(level);
        // once a second: keep the guard area in step with the config and a lead, and let go of a target that left it
        if ((tickCount + getId()) % 20 != 0) return;
        updateAtWork();
        applyGuardArea();
        LivingEntity target = getTarget();
        if (target != null && role == CompanionRules.Role.GUARD && guardPos != null
                && CompanionRules.beyondGuard(target.distanceToSqr(Vec3.atBottomCenterOf(guardPos)), CompanionConfig.guardRadius()))
            setTarget(null);
    }

    // ---- data ----

    /** This creature's id, made on first use (a creature from /summon has none until then). */
    public UUID companionId() {
        if (companionId == null) companionId = UUID.randomUUID();
        return companionId;
    }

    public int tier() {
        return tier;
    }

    /** This holder's generation on the world's list (part 3). */
    public long gen() {
        return gen;
    }

    /** Set once it is on the list, by whatever put it in the world. */
    void setGen(long gen) {
        this.gen = gen;
        this.listed = true;
        this.stale = false;
    }

    /** True when it is an old copy of a companion that has moved on (part 3). */
    public boolean stale() {
        return stale;
    }

    /** The owner's name: the live player's when loaded, else the one last seen. */
    public String ownerName() {
        LivingEntity owner = getOwner();
        if (owner instanceof Player p) ownerName = p.getName().getString();
        return ownerName;
    }

    /** True when {@code player} owns this creature, by id (the owner need not be loaded or in this world). */
    public boolean ownedBy(Player player) {
        var ref = getOwnerReference();
        return ref != null && ref.getUUID().equals(player.getUUID());
    }

    /** This creature as item data; {@code health} 0 means full (a fresh start after death). */
    public CompanionData toData(float health) {
        var ref = getOwnerReference();
        Component name = getCustomName();
        return new CompanionData(companionId(), tier, health, name == null ? "" : name.getString(),
                ref == null ? Optional.empty() : Optional.of(ref.getUUID()), ownerName(), role, gen, Optional.ofNullable(chest));
    }

    /** Sets up a creature placed from its item by {@code player}, who owns it from now on. */
    public void place(CompanionData data, Player player) {
        companionId = data.id();
        tier = Math.max(0, Math.min(data.tier(), CompanionRules.TIER_NAMES.length - 1));
        setTame(true, true);
        setOwner(player);
        ownerName = player.getName().getString();
        setHealth(CompanionRules.placeHealth(data.health(), getMaxHealth()));
        if (!data.name().isEmpty()) setCustomName(Component.literal(data.name()));
        setPersistenceRequired();
        // a guard guards where it is placed (call after the creature is moved to its spot)
        role = data.role();
        guardPos = role == CompanionRules.Role.GUARD ? blockPosition() : null;
        chest = data.chest().orElse(null);
        updateAtWork();
        applyGuardArea();
    }

    /**
     * Sets up a creature regrown from its seed in a Companion Charger (part 3): the same id, name, tier and role, full
     * health, owned by the seed's owner (who need not be online). A guard guards where it regrows.
     */
    public void regrow(CompanionData data, long newGen) {
        companionId = data.id();
        tier = Math.max(0, Math.min(data.tier(), CompanionRules.TIER_NAMES.length - 1));
        setTame(true, true);
        data.owner().ifPresent(o -> setOwnerReference(net.minecraft.world.entity.EntityReference.of(o)));
        ownerName = data.ownerName();
        setHealth(getMaxHealth());
        if (!data.name().isEmpty()) setCustomName(Component.literal(data.name()));
        setPersistenceRequired();
        role = data.role();
        guardPos = role == CompanionRules.Role.GUARD ? blockPosition() : null;
        chest = data.chest().orElse(null);
        updateAtWork();
        applyGuardArea();
        setGen(newGen);
    }

    /** The item that holds this creature. */
    public ItemStack toItem(float health) {
        ItemStack stack = new ItemStack(Companions.ITEM.get());
        stack.set(Companions.DATA.get(), toData(health));
        return stack;
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.store("CompanionId", UUIDUtil.CODEC, companionId());
        output.putInt("Tier", tier);
        output.putString("OwnerName", ownerName);
        output.putString("Role", role.id);
        output.putLong("CompanionGen", gen);
        if (guardPos != null) output.store("GuardPos", BlockPos.CODEC, guardPos);
        if (chest != null) output.store("Chest", GlobalPos.CODEC, chest);
        if (storedXp > 0) output.putInt("StoredXp", storedXp);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        companionId = input.read("CompanionId", UUIDUtil.CODEC).orElse(null);
        tier = input.getIntOr("Tier", 0);
        gen = input.getLongOr("CompanionGen", 0L);
        ownerName = input.getStringOr("OwnerName", "");
        role = CompanionRules.Role.fromId(input.getStringOr("Role", CompanionRules.Role.FOLLOW.id));
        guardPos = role == CompanionRules.Role.GUARD ? input.read("GuardPos", BlockPos.CODEC).orElse(blockPosition()) : null;
        chest = input.read("Chest", GlobalPos.CODEC).orElse(null);
        storedXp = Math.max(0, input.getIntOr("StoredXp", 0));
        updateAtWork();
        applyGuardArea();
    }

    // ---- controls ----

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        // a sword, shield or bone sets the role; other items (name tags, leads) go on to vanilla; orders are given with
        // an empty main hand
        CompanionRules.Role newRole = hand == InteractionHand.MAIN_HAND && isTame() ? roleFor(player.getItemInHand(hand)) : null;
        if (newRole != null) return orderRole(player, newRole);
        if (isTame() && player.getItemInHand(hand).is(Items.AMETHYST_SHARD)) return feed(player, player.getItemInHand(hand));
        if (hand != InteractionHand.MAIN_HAND || !player.getItemInHand(hand).isEmpty()) return super.mobInteract(player, hand);
        if (!isTame()) return super.mobInteract(player, hand);
        if (!ownedBy(player)) {
            if (!level().isClientSide())
                Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.crystal_companion.not_yours", ownerName());
            return InteractionResult.SUCCESS;
        }
        if (level().isClientSide()) return InteractionResult.SUCCESS;
        if (player.isSecondaryUseActive()) {
            pickUp(player);
            return InteractionResult.SUCCESS_SERVER;
        }
        setOrderedToSit(!isOrderedToSit());
        setInSittingPose(isOrderedToSit());
        jumping = false;
        navigation.stop();
        setTarget(null);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** The owner's right-click with a role item: sets the role and says so on the action bar. */
    private InteractionResult orderRole(Player player, CompanionRules.Role newRole) {
        if (!ownedBy(player)) {
            if (!level().isClientSide())
                Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.crystal_companion.not_yours", ownerName());
            return InteractionResult.SUCCESS;
        }
        if (level().isClientSide()) return InteractionResult.SUCCESS;
        if (newRole.works()) {
            // part 4: links the nearest chest within reach; with none, the old link if its chest is still there
            ServerLevel sl = (ServerLevel) level();
            BlockPos near = CompanionWork.nearestChest(sl, blockPosition(), CompanionRules.LINK_REACH);
            GlobalPos to = near != null ? GlobalPos.of(sl.dimension(), near)
                    : chest != null && chest.dimension().equals(sl.dimension()) && CompanionWork.handlerAt(sl, chest.pos()) != null
                    && chest.pos().distToCenterSqr(position()) <= (double) CompanionRules.WORK_REACH * CompanionRules.WORK_REACH ? chest : null;
            if (to == null) {
                Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.crystal_companion.no_chest", CompanionRules.LINK_REACH);
                return InteractionResult.SUCCESS_SERVER;
            }
            chest = to;
        }
        setRole(newRole);
        int radius = newRole.works() ? CompanionConfig.workRadius() : CompanionConfig.guardRadius();
        Feedback.bar(player, Feedback.Kind.DONE, "msg.draconicascension.crystal_companion.role." + newRole.id, radius);
        playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, newRole == CompanionRules.Role.FIGHTER ? 0.8F : 1.4F);
        return InteractionResult.SUCCESS_SERVER;
    }

    /**
     * Part 3: anyone may feed it an amethyst shard while it is hurt: it heals {@link CompanionRules#SHARD_HEAL} and the
     * shard is used up (not in creative). A shard is never used on a companion at full health.
     */
    private InteractionResult feed(Player player, ItemStack shard) {
        if (!CompanionRules.eatsShard(getHealth(), getMaxHealth())) return InteractionResult.PASS;
        if (level().isClientSide()) return InteractionResult.SUCCESS;
        heal(CompanionRules.SHARD_HEAL);
        shard.consume(1, player);
        playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.6F);
        if (level() instanceof ServerLevel sl)
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + getBbHeight() * 0.7, getZ(), 5, 0.3, 0.2, 0.3, 0.0);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** Owner's shift-right-click: the creature goes into the player's inventory as its item and leaves the world. */
    public void pickUp(Player player) {
        if (isRemoved()) return; // never twice
        if (stale) {
            // an old copy can't become an item: its companion already lives on in a newer holder
            Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.crystal_companion.old_copy");
            return;
        }
        long next = level() instanceof ServerLevel sl ? CompanionIds.get(sl.getServer()).move(toData(0F), CompanionIdRules.State.ITEM, null) : gen;
        ItemStack stack = new ItemStack(Companions.ITEM.get());
        stack.set(Companions.DATA.get(), toData(getHealth()).withGen(next, getHealth()));
        if (isLeashed()) dropLeash();
        if (storedXp > 0 && level() instanceof ServerLevel sl) ExperienceOrb.award(sl, player.position(), storedXp); // a Collector's XP: to its owner
        storedXp = 0;
        discard();
        if (!player.getInventory().add(stack)) player.drop(stack, false);
        playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.2F);
    }

    // ---- death and the list (part 3) ----

    @Override
    public void die(DamageSource source) {
        boolean wasDead = dead;
        super.die(source);
        // It shatters and drops its Dormant Crystal Core with all its data (full health when it regrows). The core never
        // despawns, can't be destroyed and comes back from the void. Not through the loot rules, so it drops with mob
        // loot off too. An old copy (stale) only shatters: its companion lives on in a newer holder.
        if (!wasDead && dead && level() instanceof ServerLevel server && !isRemoved()) {
            CompanionLoop.shatter(server, position(), getBbHeight());
            if (stale) return;
            long next = CompanionIds.get(server.getServer()).move(toData(0F), CompanionIdRules.State.CORE, null);
            ItemEntity drop = spawnAtLocation(server, CompanionLoop.stack(CompanionLoop.CORE, toData(0F).withGen(next, 0F)));
            if (drop != null) drop.setUnlimitedLifetime();
            if (storedXp > 0) ExperienceOrb.award(server, position(), storedXp); // a Collector's XP drops where it fell
            storedXp = 0;
        }
    }

    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        if (!(level() instanceof ServerLevel server) || !listed || stale) return;
        // removed without dying (a command, another mod): the list stops counting it; chunk unloaded: remember where
        if (reason.shouldDestroy()) CompanionIds.get(server.getServer()).removed(companionId(), gen);
        else if (reason == RemovalReason.UNLOADED_TO_CHUNK && server.getServer().isRunning())
            CompanionIds.get(server.getServer()).seen(companionId(), server, blockPosition());
    }

    // ---- water ----

    @Override
    public boolean canBreatheUnderwater() {
        return true;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!level().isClientSide() && isWet && !isShaking && !isPathFinding() && onGround()) {
            isShaking = true;
            shakeAnim = 0;
            shakeAnimO = 0;
            level().broadcastEntityEvent(this, (byte) 8);
        }
    }

    @Override
    public void tick() {
        super.tick();
        sitTicks = isInSittingPose() ? sitTicks + 1 : 0;
        if (level().isClientSide()) {
            if (pounceTicks > 0) pounceTicks--;
            if (farmTicks > 0) farmTicks--;
            tailAngleO = tailAngle;
            float moving = (float) getDeltaMovement().horizontalDistanceSqr();
            float target = CompanionRules.tail(getHealth(), getMaxHealth(), isInSittingPose(), moving > 0.0004F).angle;
            tailAngle += (target - tailAngle) * 0.15F;
        }
        if (!isAlive()) return;
        if (isInWaterOrRain()) {
            isWet = true;
            if (isShaking && !level().isClientSide()) {
                level().broadcastEntityEvent(this, (byte) 56);
                cancelShake();
            }
        } else if (isShaking) {
            if (shakeAnim == 0) {
                playSound(SoundEvents.WOLF_SHAKE, getSoundVolume(), (random.nextFloat() - random.nextFloat()) * 0.2F + 1.2F);
                gameEvent(GameEvent.ENTITY_ACTION);
            }
            shakeAnimO = shakeAnim;
            shakeAnim += 0.05F;
            if (shakeAnimO >= 2.0F) {
                isWet = false;
                isShaking = false;
                shakeAnimO = 0;
                shakeAnim = 0;
            }
            if (shakeAnim > 0.4F && level().isClientSide()) {
                int count = (int) (Mth.sin((shakeAnim - 0.4F) * (float) Math.PI) * 7.0F);
                Vec3 move = getDeltaMovement();
                for (int i = 0; i < count; i++) {
                    float xo = (random.nextFloat() * 2 - 1) * getBbWidth() * 0.5F, zo = (random.nextFloat() * 2 - 1) * getBbWidth() * 0.5F;
                    level().addParticle(ParticleTypes.SPLASH, getX() + xo, getY() + 0.8, getZ() + zo, move.x, move.y, move.z);
                    // a few crystal sparkles
                    if (i % 3 == 0)
                        level().addParticle(new DustParticleOptions(i % 2 == 0 ? 0x9A6BFF : 0x6FD8FF, 0.6F), getX() + xo, getY() + 0.9, getZ() + zo, 0, 0.05, 0);
                }
            }
        }
    }

    private void cancelShake() {
        isShaking = false;
        shakeAnim = 0;
        shakeAnimO = 0;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == 8) {
            isShaking = true;
            shakeAnim = 0;
            shakeAnimO = 0;
        } else if (id == 56) {
            cancelShake();
        } else if (id == EVENT_POUNCE) {
            pounceTicks = POUNCE_TICKS;
        } else if (id == EVENT_FARM) {
            farmTicks = FARM_TICKS;
        } else {
            super.handleEntityEvent(id);
        }
    }

    // ---- for the renderer ----

    public float shakeAnim(float partial) {
        return Mth.lerp(partial, shakeAnimO, shakeAnim);
    }

    public float wetShade(float partial) {
        return !isWet ? 1.0F : Math.min(0.75F + Mth.lerp(partial, shakeAnimO, shakeAnim) / 2.0F * 0.25F, 1.0F);
    }

    public float tailAngle(float partial) {
        return Mth.lerp(partial, tailAngleO, tailAngle);
    }

    public int sitTicks() {
        return sitTicks;
    }

    /** The farm pose's weight (part 4): 0 to 1 and back over the pose, head down to the crop. */
    public float farm(float partial) {
        if (farmTicks <= 0) return 0F;
        float t = 1F - Math.max(0F, farmTicks - partial) / FARM_TICKS;
        return Mth.sin(t * Mth.PI);
    }

    /** The pounce pose's weight, 1 at the start of a leap or bite down to 0. */
    public float pounce(float partial) {
        return pounceTicks <= 0 ? 0F : Math.max(0F, pounceTicks - partial) / POUNCE_TICKS;
    }

    // ---- no breeding ----

    @Override
    public boolean isFood(ItemStack stack) {
        return false;
    }

    @Override
    public boolean canMate(Animal other) {
        return false;
    }

    @Override
    public @Nullable AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) {
        return null;
    }
}
