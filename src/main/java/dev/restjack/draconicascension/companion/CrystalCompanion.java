package dev.restjack.draconicascension.companion;

import dev.restjack.draconicascension.ui.Feedback;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.NonNullList;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.minecraft.world.item.component.ItemContainerContents;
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
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * The Crystal Companion (#613): a tamable crystal creature that follows its owner like a wolf. Vanilla goals only, so
 * its server cost is a wolf's (or an Iron Golem's while guarding); target scans run on the vanilla goal intervals. No
 * breeding.
 * <p>
 * Right-click (owner, empty hand): sit or stand. Sneak and right-click (owner, empty hand, #671): its settings screen
 * ({@link CompanionScreen}), where Pick up puts it into the inventory as its item with its id, name, health, role and
 * settings ({@link #toData}). On death it shatters into its Dormant Crystal Core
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
 * <p>
 * Part 5: the tier ({@link CompanionRules#TIERS}, synced for the renderer) sets its size, health, speed, bite and work
 * radius. A Wyvern bite slows, a Draconic bite knocks back, a Chaos bite deals chaos damage through armour and knocks
 * back. Draconic and Chaos have a <b>last stand</b> once a day ({@link #die}). A Farmer or Collector of Wyvern or above
 * has a carry pouch ({@link #toPouch}) for what its chest can't take.
 */
public class CrystalCompanion extends TamableAnimal {
    private @Nullable UUID companionId;
    /** The tier, synced so the client draws the right size, shards and colours (part 5). */
    private static final EntityDataAccessor<Integer> DATA_TIER = SynchedEntityData.defineId(CrystalCompanion.class, EntityDataSerializers.INT);
    /** The dye colour of its crystals (part 6), synced for the renderer; {@link CompanionData#NO_DYE} for the tier's own. */
    private static final EntityDataAccessor<Integer> DATA_DYE = SynchedEntityData.defineId(CrystalCompanion.class, EntityDataSerializers.INT);
    /** #671: the look settings ({@link CompanionSettings#lookBits}) and its own colour (RGB, or -1), synced for the renderer. */
    private static final EntityDataAccessor<Integer> DATA_LOOK = SynchedEntityData.defineId(CrystalCompanion.class, EntityDataSerializers.INT),
            DATA_RGB = SynchedEntityData.defineId(CrystalCompanion.class, EntityDataSerializers.INT),
            DATA_AREA_R = SynchedEntityData.defineId(CrystalCompanion.class, EntityDataSerializers.INT);
    /** #671: the middle of the area "Show area" draws (a guard's point, a worker's chest), synced for the renderer. */
    private static final EntityDataAccessor<Optional<BlockPos>> DATA_AREA = SynchedEntityData.defineId(CrystalCompanion.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    /** #671: its settings from its screen. */
    private CompanionSettings settings = CompanionSettings.DEFAULT;
    /** The Chaos bite's damage type (part 5): in DE's chaotic tag, and it goes through armour. */
    public static final ResourceKey<DamageType> CHAOS_BITE = ResourceKey.create(Registries.DAMAGE_TYPE,
            Identifier.fromNamespaceAndPath(dev.restjack.draconicascension.DraconicAscension.MODID, "companion_chaos"));
    /** Game time of its last stand, {@link CompanionRules#NEVER} when never used (part 5). */
    private long lastStand = CompanionRules.NEVER;
    /** A worker's carry pouch (part 5): only the first {@link CompanionRules#pouchSlots} slots take new items. */
    private final NonNullList<ItemStack> pouch = NonNullList.withSize(CompanionRules.MAX_POUCH, ItemStack.EMPTY);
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
    /**
     * When the chest was linked (game time; -1: not known yet, set at the next look): a stranger's Ward Crystal painted
     * after that does not stop the work there ({@link CompanionWork#chestGuarded}). Saved; a companion placed from its
     * item counts from then.
     */
    private long chestSince = -1;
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

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(DATA_TIER, 0);
        builder.define(DATA_DYE, CompanionData.NO_DYE);
        builder.define(DATA_LOOK, CompanionSettings.DEFAULT_LOOK);
        builder.define(DATA_RGB, CompanionSettings.NO_RGB);
        builder.define(DATA_AREA_R, 0);
        builder.define(DATA_AREA, Optional.empty());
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
                return role.fights() && !stale && super.canUse();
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
                return role.fights() && !stale && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !stale && super.canContinueToUse();
            }
        });
        // part 4: a Farmer or Collector walks to its next job and does it
        this.goalSelector.addGoal(6, new WorkGoal());
        // Follow and Fighter follow the owner; a guard stays at its point and a worker at its chest (no follow, no
        // teleport); a worker far from its chest follows
        // #671: how close it stays is a setting (start and stop checked here, so the goal's own are 0)
        this.goalSelector.addGoal(6, new FollowOwnerGoal(this, 1.0, 0F, 0F) {
            @Override
            public boolean canUse() {
                return staysHome() == null && !stale && super.canUse() && ownerFartherThan(settings.followStart());
            }

            @Override
            public boolean canContinueToUse() {
                return staysHome() == null && !stale && super.canContinueToUse() && ownerFartherThan(settings.followStop());
            }
        });
        // a guard (or worker) outside its area walks back (the area is the mob's home, so strolls stay inside it too)
        this.goalSelector.addGoal(7, new MoveTowardsRestrictionGoal(this, 1.0) {
            @Override
            public boolean canUse() {
                return staysHome() != null && !stale && super.canUse();
            }
        });
        // #622: an old copy sits still: no strolls either (it still floats and looks around)
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.8) {
            @Override
            public boolean canUse() {
                return !stale && super.canUse();
            }

            @Override
            public boolean canContinueToUse() {
                return !stale && super.canContinueToUse();
            }
        });
        this.goalSelector.addGoal(10, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(10, new LookAtPlayerGoal(this, Mob.class, 6.0F, 0.01F));
        this.goalSelector.addGoal(11, new RandomLookAroundGoal(this));

        // targets, each through the filter (canAttack, wantsToAttack, setTarget)
        // #671: the Fighter's "defend me" and "attack what I attack" are settings (both on by default, as before)
        this.targetSelector.addGoal(1, new OwnerHurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return role == CompanionRules.Role.FIGHTER && settings.defend() && super.canUse();
            }
        });
        this.targetSelector.addGoal(2, new OwnerHurtTargetGoal(this) {
            @Override
            public boolean canUse() {
                return role == CompanionRules.Role.FIGHTER && settings.assist() && super.canUse();
            }
        });
        this.targetSelector.addGoal(3, new HurtByTargetGoal(this) {
            @Override
            public boolean canUse() {
                return role.fights() && super.canUse();
            }
        });
        // a guard looks for hostile mobs in its area like an Iron Golem (a scan every few ticks, the golem's interval)
        // #671: a Fighter with "attack hostiles nearby" on looks for them the same way (around itself, near its owner)
        this.targetSelector.addGoal(4, new NearestAttackableTargetGoal<>(this, Mob.class, 5, true, false,
                (target, level) -> target instanceof Enemy) {
            @Override
            public boolean canUse() {
                return (role == CompanionRules.Role.GUARD || role == CompanionRules.Role.FIGHTER && settings.hostiles()) && super.canUse();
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
        setChest(newChest);
        work.reset();
        updateAtWork();
        applyGuardArea();
    }

    /** The linked chest, or null. */
    public @Nullable GlobalPos chest() {
        return chest;
    }

    /** Links {@code to}; a different chest than before counts as linked now. */
    private void setChest(@Nullable GlobalPos to) {
        if (!java.util.Objects.equals(to, chest)) chestSince = level().getGameTime();
        chest = to;
    }

    /** When the chest was linked (game time); one from an older save or a placed item counts from the first look. */
    long chestSince() {
        if (chestSince < 0) chestSince = level().getGameTime();
        return chestSince;
    }

    /** GameTests: the chest counts as linked at game time {@code t}. */
    void chestSinceForTest(long t) {
        chestSince = t;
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
            int r = role == CompanionRules.Role.GUARD ? guardRadius() : workRadius() + 2;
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
            return role.works() && atWork && !stale && !isOrderedToSit() && work.hasJob();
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
        boolean owner = e == getOwner() || e.getUUID().equals(ownerId());
        return new CompanionRules.Target(e instanceof Mob, e instanceof Player, owner, tamed, e instanceof Npc,
                e instanceof IronGolem || e instanceof SnowGolem, e instanceof CrystalCompanion, e instanceof Creeper);
    }

    /** The target filter for this creature's role. */
    public boolean mayTarget(LivingEntity e) {
        // #622: an old copy never fights; #671: nor one that retreats at low health
        return e != this && !stale && !retreating() && CompanionRules.mayTarget(role, describe(e));
    }

    /** #671: "retreat at low health" is on and its health is low: it stops fighting and follows its owner. */
    public boolean retreating() {
        return role.fights() && settings.retreats(getHealth(), getMaxHealth());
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
        // the damage is read live from the server config, so a change needs no restart; the tier multiplies it
        double dmg = CompanionRules.damage(CompanionConfig.damage(), tier());
        var damage = getAttribute(Attributes.ATTACK_DAMAGE);
        if (damage != null) damage.setBaseValue(dmg);
        CompanionRules.Bite bite = CompanionRules.stats(tier()).bite();
        boolean hurt;
        if (bite == CompanionRules.Bite.CHAOS) {
            // part 5: chaos damage (DE's chaotic tag, through armour) in place of the plain bite
            hurt = target.hurtServer(level, chaosBite(level), (float) dmg);
            if (hurt) {
                setLastHurtMob(target);
                playAttackSound();
            }
        } else {
            hurt = super.doHurtTarget(level, target);
        }
        if (hurt) {
            level.broadcastEntityEvent(this, EVENT_POUNCE);
            biteEffect(level, target, bite);
        }
        return hurt;
    }

    /** The Chaos bite's damage source, from this companion. */
    public DamageSource chaosBite(ServerLevel level) {
        return new DamageSource(level.registryAccess().lookupOrThrow(Registries.DAMAGE_TYPE).getOrThrow(CHAOS_BITE), this);
    }

    /** Part 5: what a bite does by tier besides its damage: Wyvern slows, Draconic and Chaos knock back. */
    private void biteEffect(ServerLevel level, Entity target, CompanionRules.Bite bite) {
        if (!(target instanceof LivingEntity living) || !living.isAlive()) return;
        switch (bite) {
            case SLOW -> living.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, CompanionRules.SLOW_TICKS, 0), this);
            case KNOCKBACK, CHAOS -> {
                living.knockback(CompanionRules.BITE_KNOCKBACK, getX() - living.getX(), getZ() - living.getZ());
                living.hurtMarked = true;
                if (bite == CompanionRules.Bite.CHAOS)
                    level.sendParticles(new DustParticleOptions(0xFF2A1E, 1.0F), living.getX(), living.getY() + living.getBbHeight() * 0.6, living.getZ(), 8, 0.25, 0.25, 0.25, 0.0);
            }
            case PLAIN -> { }
        }
    }

    @Override
    protected void customServerAiStep(ServerLevel level) {
        super.customServerAiStep(level);
        if (!listed) join(level);
        // #622: an old copy sits still: no work, no fighting, no following (the list is checked again once a second)
        if ((tickCount + getId()) % 20 == 0) oldCopyNow();
        if (stale) {
            if (getTarget() != null) super.setTarget(null);
            if (!navigation.isDone()) navigation.stop();
            return;
        }
        if (role.works()) work.tick(level);
        // once a second: keep the guard area in step with the config and a lead, and let go of a target that left it
        if ((tickCount + getId()) % 20 != 0) return;
        updateAtWork();
        applyGuardArea();
        LivingEntity target = getTarget();
        if (target != null && role == CompanionRules.Role.GUARD && guardPos != null
                && CompanionRules.beyondGuard(target.distanceToSqr(Vec3.atBottomCenterOf(guardPos)), guardRadius()))
            setTarget(null);
        if (target != null && retreating()) super.setTarget(null); // #671: it backs off at low health
        syncArea();
    }

    /**
     * Part 3: joins the world's list (a creature from before it), or finds out it is an old copy. On its first server
     * tick, or before a pick-up or a death that comes first (#626). #626: a second creature with the same id and
     * generation (entity cloning) is an old copy when the first one joined already.
     */
    private void join(ServerLevel level) {
        listed = true;
        boolean twin = false;
        for (CrystalCompanion c : Companions.loaded(level.getServer()))
            if (c != this && c.listed && !c.stale && c.gen >= gen && companionId().equals(c.companionId())) twin = true;
        long held = CompanionIds.get(level.getServer()).adopt(companionId(), gen, ownerId(), twin, level, blockPosition());
        stale = held < 0;
        if (!stale) gen = held; // part 6: a cleared id taken over gets a number above every older holder
    }

    /**
     * #626: true when it is an old copy, checked against the list now (not only on its first tick): a creature whose AI
     * has not run yet (no AI, or used on the tick it loads) joins first, and a list that moved on above its number
     * makes it an old copy. On the client: the flag as it is.
     */
    boolean oldCopyNow() {
        if (!(level() instanceof ServerLevel sl)) return stale;
        if (!listed) join(sl);
        if (!stale && CompanionIds.get(sl.getServer()).oldCopy(companionId(), gen)) stale = true;
        return stale;
    }

    /** #626: remembers where it is on the world's list (a level save or the server stopping); not an old copy. */
    void noteSeen() {
        if (listed && !stale && level() instanceof ServerLevel sl) CompanionIds.get(sl.getServer()).seen(companionId(), sl, blockPosition());
    }

    // ---- data ----

    /** This creature's id, made on first use (a creature from /summon has none until then). */
    public UUID companionId() {
        if (companionId == null) companionId = UUID.randomUUID();
        return companionId;
    }

    public int tier() {
        return entityData.get(DATA_TIER);
    }

    /**
     * Sets the tier (part 5) and its numbers: size (the scale attribute, so the hitbox grows too), max health and
     * speed. Health above the new max is cut down; a higher tier keeps its health (it heals up to the new max).
     */
    public void setTier(int newTier) {
        int t = CompanionRules.clampTier(newTier);
        entityData.set(DATA_TIER, t);
        CompanionRules.TierStats st = CompanionRules.stats(t);
        var a = getAttribute(Attributes.MAX_HEALTH);
        if (a != null) a.setBaseValue(st.health());
        a = getAttribute(Attributes.MOVEMENT_SPEED);
        if (a != null) a.setBaseValue(st.speed());
        a = getAttribute(Attributes.SCALE);
        if (a != null) a.setBaseValue(st.scale());
        refreshDimensions(); // at once (the attribute change would only do it on the next tick)
        if (getHealth() > getMaxHealth()) setHealth(getMaxHealth());
    }

    /** The dye colour id of its crystals (part 6), or {@link CompanionData#NO_DYE}. */
    public int dye() {
        return entityData.get(DATA_DYE);
    }

    public void setDye(int dye) {
        entityData.set(DATA_DYE, CompanionRules.clampDye(dye));
    }

    /** The Farmer and Collector's work radius: the server's, with the tier's bonus; #671: or less, as set on its screen. */
    public int workRadius() {
        return settings.workRadius(maxWorkRadius());
    }

    /** #671: the most a work radius may be: the server's, with the tier's bonus. */
    public int maxWorkRadius() {
        return CompanionRules.workRadius(CompanionConfig.workRadius(), tier());
    }

    /** #671: the guard radius: the server's, or less, as set on its screen. */
    public int guardRadius() {
        return settings.guardRadius(CompanionConfig.guardRadius());
    }

    // ---- #671: the settings screen's settings ----

    public CompanionSettings settings() {
        return settings;
    }

    /** Sets its settings (already checked and kept in range) and passes the look to the renderer. */
    public void setSettings(CompanionSettings s) {
        settings = s == null ? CompanionSettings.DEFAULT : s;
        entityData.set(DATA_LOOK, settings.lookBits());
        entityData.set(DATA_RGB, settings.rgb());
        applyGuardArea();
        syncArea();
    }

    /** The synced look bits ({@link CompanionSettings#lookBits}), on both sides. */
    public int lookBits() {
        return entityData.get(DATA_LOOK);
    }

    /** Its own crystal colour (RGB), or -1, on both sides. */
    public int ownColour() {
        return entityData.get(DATA_RGB);
    }

    /** The middle of the area "Show area" draws, or null (on both sides). */
    public @Nullable BlockPos areaCentre() {
        return entityData.get(DATA_AREA).orElse(null);
    }

    /** The radius of the area "Show area" draws (on both sides). */
    public int areaRadius() {
        return entityData.get(DATA_AREA_R);
    }

    /** The area it keeps to (a guard's point, a worker's chest in this dimension) and its radius, for the renderer. */
    private void syncArea() {
        if (level().isClientSide()) return;
        BlockPos at = role == CompanionRules.Role.GUARD ? guardPos
                : role.works() && chest != null && chest.dimension().equals(level().dimension()) ? chest.pos() : null;
        int r = at == null ? 0 : role == CompanionRules.Role.GUARD ? guardRadius() : workRadius();
        if (!java.util.Objects.equals(entityData.get(DATA_AREA).orElse(null), at)) entityData.set(DATA_AREA, Optional.ofNullable(at));
        if (entityData.get(DATA_AREA_R) != r) entityData.set(DATA_AREA_R, r);
    }

    /** #671: the guard spot moves to where it stands now (a guard only). */
    public boolean guardHere() {
        if (role != CompanionRules.Role.GUARD) return false;
        guardPos = blockPosition();
        setTarget(null);
        applyGuardArea();
        syncArea();
        return true;
    }

    /** True when its owner is loaded and farther than {@code blocks} away. */
    private boolean ownerFartherThan(float blocks) {
        LivingEntity owner = getOwner();
        return owner != null && distanceToSqr(owner) > (double) blocks * blocks;
    }

    /** #671: teleports to its owner only with the setting on, and from the set distance (vanilla: 12 blocks, always). */
    @Override
    public boolean shouldTryTeleportToOwner() {
        LivingEntity owner = getOwner();
        return owner != null && settings.teleportsAt(distanceToSqr(owner));
    }

    /** #671: every sound it makes at the set volume (off: none). */
    @Override
    public void playSound(SoundEvent sound, float volume, float pitch) {
        float v = volume * CompanionSettings.volumeOf(lookBits());
        if (v > 0) super.playSound(sound, v, pitch);
    }

    /** Game time of its last stand, or {@link CompanionRules#NEVER}. */
    public long lastStand() {
        return lastStand;
    }

    /** GameTests: set when the last stand was used. */
    void setLastStand(long time) {
        lastStand = time;
    }

    // ---- the carry pouch (part 5) ----

    /** The pouch's slots (all {@link CompanionRules#MAX_POUCH}; only the tier's first ones take new items). */
    public NonNullList<ItemStack> pouch() {
        return pouch;
    }

    /** Slots in use. */
    public int pouchUsed() {
        int n = 0;
        for (ItemStack s : pouch) if (!s.isEmpty()) n++;
        return n;
    }

    /**
     * Puts as much of {@code stack} into the pouch as fits (topping up like stacks first, then the tier's free slots)
     * and returns the rest; {@code stack} is not changed.
     */
    public ItemStack toPouch(ItemStack stack) {
        ItemStack rest = stack.copy();
        int slots = CompanionRules.pouchSlots(tier());
        for (int i = 0; i < pouch.size() && !rest.isEmpty(); i++) {
            ItemStack in = pouch.get(i);
            if (in.isEmpty() || !ItemStack.isSameItemSameComponents(in, rest)) continue;
            int add = Math.min(rest.getCount(), in.getMaxStackSize() - in.getCount());
            if (add <= 0) continue;
            in.grow(add);
            rest.shrink(add);
        }
        for (int i = 0; i < slots && !rest.isEmpty(); i++) {
            if (!pouch.get(i).isEmpty()) continue;
            int add = Math.min(rest.getCount(), rest.getMaxStackSize());
            pouch.set(i, rest.copyWithCount(add));
            rest.shrink(add);
        }
        return rest;
    }

    /** Takes everything out of the pouch (copies), leaving it empty. */
    List<ItemStack> takePouch() {
        List<ItemStack> out = new java.util.ArrayList<>();
        for (int i = 0; i < pouch.size(); i++) {
            if (!pouch.get(i).isEmpty()) out.add(pouch.get(i));
            pouch.set(i, ItemStack.EMPTY);
        }
        return out;
    }

    private void loadPouch(ItemContainerContents contents) {
        for (int i = 0; i < pouch.size(); i++) pouch.set(i, ItemStack.EMPTY);
        int i = 0;
        // whatever the stored slots were, every item finds a slot here (never lost; a stored pouch is at most 9 slots)
        for (ItemStack s : contents.nonEmptyItemCopyStream().toList()) {
            if (i < pouch.size()) pouch.set(i++, s);
            else if (level() instanceof ServerLevel sl) spawnAtLocation(sl, s);
        }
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

    /** Its owner's player id, or null when it has none (#625). */
    public @Nullable UUID ownerId() {
        var ref = getOwnerReference();
        return ref == null ? null : ref.getUUID();
    }

    /** True when {@code player} owns this creature, by id (the owner need not be loaded or in this world). */
    public boolean ownedBy(Player player) {
        return player.getUUID().equals(ownerId());
    }

    /** This creature as item data; {@code health} 0 means full (a fresh start after death). */
    public CompanionData toData(float health) {
        Component name = getCustomName();
        return new CompanionData(companionId(), tier(), health, name == null ? "" : name.getString(),
                Optional.ofNullable(ownerId()), ownerName(), role, gen, Optional.ofNullable(chest),
                lastStand, ItemContainerContents.fromItems(pouch), dye(), settings);
    }

    /** Sets up a creature placed from its item by {@code player}, who owns it from now on. */
    public void place(CompanionData data, Player player) {
        setUp(data, player, data.health());
    }

    /**
     * Sets up a creature regrown from its seed in a Companion Charger (part 3): the same id, name, tier and role, full
     * health, owned by the seed's owner (who need not be online). A guard guards where it regrows. Part 5: also from
     * a picked-up companion or core with an upgrade, keeping its pouch and last stand.
     */
    public void regrow(CompanionData data, long newGen) {
        setUp(data, null, 0F);
        setGen(newGen);
    }

    /**
     * Place and regrow (#625): the creature takes {@code data}'s id, tier, last stand, pouch, dye, name, role and chest.
     * Owned by {@code owner}, or by the data's owner when null. {@code health} 0 means full. A guard guards where it is
     * set up (call after the creature is moved to its spot).
     */
    private void setUp(CompanionData data, @Nullable Player owner, float health) {
        companionId = data.id();
        setTier(data.tier());
        lastStand = data.lastStand();
        loadPouch(data.pouch());
        setDye(data.dye());
        setTame(true, true);
        if (owner != null) {
            setOwner(owner);
            ownerName = owner.getName().getString();
        } else {
            data.owner().ifPresent(o -> setOwnerReference(net.minecraft.world.entity.EntityReference.of(o)));
            ownerName = data.ownerName();
        }
        setHealth(CompanionRules.placeHealth(health, getMaxHealth()));
        if (!data.name().isEmpty()) setCustomName(Component.literal(data.name()));
        setPersistenceRequired();
        role = data.role();
        guardPos = role == CompanionRules.Role.GUARD ? blockPosition() : null;
        chest = data.chest().orElse(null);
        setSettings(data.settings()); // #671
        updateAtWork();
        applyGuardArea();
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
        output.putInt("Tier", tier());
        if (lastStand != CompanionRules.NEVER) output.putLong("LastStand", lastStand);
        ItemContainerContents p = ItemContainerContents.fromItems(pouch);
        if (!p.equals(ItemContainerContents.EMPTY)) output.store("Pouch", ItemContainerContents.CODEC, p);
        output.putString("OwnerName", ownerName);
        output.putString("Role", role.id);
        output.putLong("CompanionGen", gen);
        if (guardPos != null) output.store("GuardPos", BlockPos.CODEC, guardPos);
        if (chest != null) output.store("Chest", GlobalPos.CODEC, chest);
        if (chest != null && chestSince >= 0) output.putLong("ChestSince", chestSince);
        if (storedXp > 0) output.putInt("StoredXp", storedXp);
        if (dye() != CompanionData.NO_DYE) output.putInt("Dye", dye());
        if (!settings.equals(CompanionSettings.DEFAULT)) output.store("Settings", CompanionSettings.Saved.CODEC, settings); // #671
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        companionId = input.read("CompanionId", UUIDUtil.CODEC).orElse(null);
        setTier(input.getIntOr("Tier", 0));
        lastStand = input.getLongOr("LastStand", CompanionRules.NEVER);
        loadPouch(input.read("Pouch", ItemContainerContents.CODEC).orElse(ItemContainerContents.EMPTY));
        gen = input.getLongOr("CompanionGen", 0L);
        ownerName = input.getStringOr("OwnerName", "");
        role = CompanionRules.Role.fromId(input.getStringOr("Role", CompanionRules.Role.FOLLOW.id));
        guardPos = role == CompanionRules.Role.GUARD ? input.read("GuardPos", BlockPos.CODEC).orElse(blockPosition()) : null;
        chest = input.read("Chest", GlobalPos.CODEC).orElse(null);
        chestSince = input.getLongOr("ChestSince", -1L);
        storedXp = Math.max(0, input.getIntOr("StoredXp", 0));
        setDye(input.getIntOr("Dye", CompanionData.NO_DYE));
        setSettings(input.read("Settings", CompanionSettings.Saved.CODEC).orElse(CompanionSettings.DEFAULT)); // #671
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
        if (isTame() && hand == InteractionHand.MAIN_HAND && player.getItemInHand(hand).getItem() instanceof net.minecraft.world.item.DyeItem)
            return dyeWith(player, player.getItemInHand(hand));
        if (hand != InteractionHand.MAIN_HAND || !player.getItemInHand(hand).isEmpty()) return super.mobInteract(player, hand);
        if (!isTame()) return super.mobInteract(player, hand);
        if (refuseStranger(player)) return InteractionResult.SUCCESS;
        if (level().isClientSide()) return InteractionResult.SUCCESS;
        if (player.isSecondaryUseActive()) {
            // #671: sneak and right-click opens its settings screen (Pick up is a button there); an old copy has none
            if (oldCopyNow()) Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.crystal_companion.old_copy");
            else if (player instanceof ServerPlayer sp) CompanionScreen.open(sp, this);
            return InteractionResult.SUCCESS_SERVER;
        }
        setOrderedToSit(!isOrderedToSit());
        setInSittingPose(isOrderedToSit());
        jumping = false;
        navigation.stop();
        setTarget(null);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** True (and says so to {@code player}, server side) when {@code player} is not its owner. */
    private boolean refuseStranger(Player player) {
        if (ownedBy(player)) return false;
        if (!level().isClientSide())
            Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.crystal_companion.not_yours", ownerName());
        return true;
    }

    /** The owner's right-click with a role item: sets the role and says so on the action bar. */
    InteractionResult orderRole(Player player, CompanionRules.Role newRole) {
        if (refuseStranger(player)) return InteractionResult.SUCCESS;
        if (level().isClientSide()) return InteractionResult.SUCCESS;
        if (newRole.works()) {
            // part 4: links the nearest chest within reach; with none, the old link if its chest is still there
            // #619: a chest a claim or protection keeps from its owner is never linked (the next nearest is)
            ServerLevel sl = (ServerLevel) level();
            UUID owner = ownerId();
            String name = ownerName();
            BlockPos near = CompanionWork.nearestChest(sl, blockPosition(), CompanionRules.LINK_REACH, true, owner, name);
            boolean oldThere = chest != null && chest.dimension().equals(sl.dimension()) && CompanionWork.handlerAt(sl, chest.pos()) != null
                    && chest.pos().distToCenterSqr(position()) <= (double) CompanionRules.WORK_REACH * CompanionRules.WORK_REACH;
            boolean oldBlocked = near == null && oldThere && CompanionWork.chestBlocked(sl, chest.pos(), owner, name);
            GlobalPos to = near != null ? GlobalPos.of(sl.dimension(), near) : oldThere && !oldBlocked ? chest : null;
            if (to == null) {
                boolean blocked = oldBlocked || CompanionWork.nearestChest(sl, blockPosition(), CompanionRules.LINK_REACH, false, owner, name) != null;
                if (blocked) Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.crystal_companion.chest_protected");
                else Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.crystal_companion.no_chest", CompanionRules.LINK_REACH);
                return InteractionResult.SUCCESS_SERVER;
            }
            setChest(to);
        }
        setRole(newRole);
        int radius = newRole.works() ? workRadius() : guardRadius();
        Feedback.bar(player, Feedback.Kind.DONE, "msg.draconicascension.crystal_companion.role." + newRole.id, radius);
        playSound(CompanionSounds.ROLE.get(), 1.0F, (newRole == CompanionRules.Role.FIGHTER ? 0.8F : 1.4F) * tierPitch());
        return InteractionResult.SUCCESS_SERVER;
    }

    /**
     * Part 6: the owner right-clicks it with a dye: its crystals and their glow take the dye's colour (one dye is used,
     * not in creative); sneaking washes the colour off again (no dye used). It keeps the colour when picked up, as a
     * core and a seed, and when it regrows or is upgraded.
     */
    private InteractionResult dyeWith(Player player, ItemStack stack) {
        if (refuseStranger(player)) return InteractionResult.SUCCESS;
        net.minecraft.world.item.DyeColor colour = stack.get(net.minecraft.core.component.DataComponents.DYE);
        if (colour == null) return InteractionResult.PASS;
        boolean wash = player.isSecondaryUseActive();
        // #671: a colour picked on its screen (any colour, rainbow) gives way to the dye, and a wash takes it off too
        boolean own = ownColour() >= 0 || CompanionSettings.rainbowOf(lookBits());
        if (!own && !CompanionRules.dyeChanges(dye(), colour.getId(), wash)) return InteractionResult.PASS;
        if (level().isClientSide()) return InteractionResult.SUCCESS;
        setDye(CompanionRules.dyeAfter(colour.getId(), wash));
        if (own) setSettings(settings.withColour(CompanionSettings.NO_RGB, false));
        if (!wash) stack.consume(1, player);
        playSound(wash ? SoundEvents.BUCKET_EMPTY : SoundEvents.DYE_USE, 1.0F, 1.0F);
        Feedback.bar(player, Feedback.Kind.DONE, wash ? "msg.draconicascension.crystal_companion.dye.washed" : "msg.draconicascension.crystal_companion.dye.set",
                Component.translatable("color.minecraft." + colour.getSerializedName()));
        return InteractionResult.SUCCESS_SERVER;
    }

    /**
     * Part 6: the whistle calls it to {@code owner}: it jumps to a free spot 2 or 3 blocks from them (the vanilla
     * teleport rules: walkable ground, no leaves, room for its box), drops its target and stops walking. False when no
     * spot was free.
     */
    public boolean callTo(Player owner) {
        BlockPos at = owner.blockPosition();
        int far = CompanionRules.CALL_RING_MAX, near = CompanionRules.CALL_RING_MIN;
        for (int attempt = 0; attempt < CompanionRules.CALL_TRIES; attempt++) {
            int dx = random.nextIntBetweenInclusive(-far, far), dz = random.nextIntBetweenInclusive(-far, far);
            if (Math.abs(dx) < near && Math.abs(dz) < near) continue;
            BlockPos p = at.offset(dx, random.nextIntBetweenInclusive(-1, 1), dz);
            if (!canStandAt(p)) continue;
            setTarget(null);
            navigation.stop();
            snapTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, getYRot(), getXRot());
            if (level() instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY() + getBbHeight() * 0.5, getZ(), 12, 0.3, 0.4, 0.3, 0.02);
                CompanionIds.get(sl.getServer()).seen(companionId(), sl, p);
            }
            playSound(CompanionSounds.ARRIVE.get(), 1.0F, tierPitch());
            return true;
        }
        return false;
    }

    /** The vanilla tamed-animal teleport check: walkable, not on leaves, room for its box. */
    private boolean canStandAt(BlockPos p) {
        if (net.minecraft.world.level.pathfinder.WalkNodeEvaluator.getPathTypeStatic(this, p) != PathType.WALKABLE) return false;
        if (level().getBlockState(p.below()).getBlock() instanceof net.minecraft.world.level.block.LeavesBlock) return false;
        return level().noCollision(this, getBoundingBox().move(p.subtract(blockPosition())));
    }

    /**
     * Part 6: an op adopted this old copy ({@code /da companion adopt}): the list moved on to it ({@code newGen}), so it
     * can be picked up and leaves a core again.
     */
    public void adopted(long newGen) {
        setGen(newGen);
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
        playSound(CompanionSounds.EAT.get(), 1.0F, tierPitch());
        if (level() instanceof ServerLevel sl)
            sl.sendParticles(ParticleTypes.HAPPY_VILLAGER, getX(), getY() + getBbHeight() * 0.7, getZ(), 5, 0.3, 0.2, 0.3, 0.0);
        return InteractionResult.SUCCESS_SERVER;
    }

    /** #671: ticks until its last stand is ready again (0: ready), for its screen. */
    public long lastStandLeft() {
        return CompanionRules.lastStandLeft(level().getGameTime(), lastStand);
    }

    /** The Pick up button of its screen (#671; it was the owner's shift-right-click): the creature goes into the player's inventory as its item and leaves the world. */
    public void pickUp(Player player) {
        if (isRemoved()) return; // never twice
        if (oldCopyNow()) {
            // an old copy can't become an item: its companion already lives on in a newer holder
            Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.crystal_companion.old_copy");
            return;
        }
        long next = level() instanceof ServerLevel sl ? CompanionIds.get(sl.getServer()).move(toData(0F), CompanionIdRules.State.ITEM, null) : gen;
        ItemStack stack = new ItemStack(Companions.ITEM.get());
        stack.set(Companions.DATA.get(), toData(getHealth()).withGen(next, getHealth()));
        if (isLeashed()) dropLeash();
        if (storedXp > 0 && level() instanceof ServerLevel sl) CompanionWork.giveOrbs(sl, player.position(), storedXp); // a Collector's XP: to its owner
        storedXp = 0;
        discard();
        if (!player.getInventory().add(stack)) player.drop(stack, false);
        playSound(CompanionSounds.PICK_UP.get(), 1.0F, tierPitch());
    }

    // ---- death and the list (part 3) ----

    /**
     * Part 5: Draconic and Chaos have a last stand: once a day a killing blow leaves it at 1 health with a moment of
     * Resistance IV, a burst of light and a chime, instead of dying. Not against the void or /kill (damage that
     * bypasses invulnerability), and never for an old copy.
     */
    private boolean tryLastStand(DamageSource source) {
        if (!lastStandWouldSave(source) || !(level() instanceof ServerLevel sl)) return false;
        long now = sl.getGameTime();
        lastStand = now;
        setHealth(1F);
        removeAllEffects();
        addEffect(new MobEffectInstance(MobEffects.RESISTANCE, CompanionRules.LAST_STAND_TICKS, 3));
        double y = getY() + getBbHeight() * 0.5;
        sl.sendParticles(ParticleTypes.TOTEM_OF_UNDYING, getX(), y, getZ(), 40, 0.4, 0.5, 0.4, 0.3);
        sl.sendParticles(ParticleTypes.END_ROD, getX(), y, getZ(), 12, 0.3, 0.4, 0.3, 0.05);
        playSound(CompanionSounds.LAST_STAND.get(), 1.5F, tierPitch()); // 1.5: carries 24 blocks
        playSound(SoundEvents.BEACON_POWER_SELECT, 1.0F, 1.6F);
        if (getOwner() instanceof ServerPlayer owner)
            Feedback.bar(owner, Feedback.Kind.INFO, "msg.draconicascension.crystal_companion.last_stand", getDisplayName());
        if (ownerId() != null) CompanionAdvancements.fire(sl.getServer(), ownerId(), CompanionAdvancements.LAST_STAND); // part 6
        return true;
    }

    /** True when a killing blow from {@code source} now would end in a last stand instead of death. */
    boolean lastStandWouldSave(DamageSource source) {
        return level() instanceof ServerLevel sl && !isRemoved() && !dead && !oldCopyNow() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)
                && CompanionRules.lastStandReady(tier(), sl.getGameTime(), lastStand);
    }

    /** The damage being dealt right now ({@link #hurtServer}), for the death sound; null between hits. */
    private @Nullable DamageSource hurting;

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float damage) {
        if (refusesPlayerHurt(level, source)) return false; // #671: "Players can hurt it"
        DamageSource before = hurting;
        hurting = source;
        try {
            return super.hurtServer(level, source, damage);
        } finally {
            hurting = before;
        }
    }

    /**
     * #671: true when {@code source} is a player (or a player's arrow or other thrown thing) its "Players can hurt it"
     * setting keeps off: Nobody, Not me (its owner), and other players while the server has PvP off. Mobs always can;
     * damage that goes through everything (the void, /kill) always does.
     */
    boolean refusesPlayerHurt(ServerLevel level, DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY) || !(source.getEntity() instanceof Player p)) return false;
        return !CompanionSettings.mayHurt(settings.hurt(), ownedBy(p), level.isPvpAllowed());
    }

    /**
     * #618: vanilla plays the death sound just before {@link #die}, where the last stand happens (its own hook for
     * "saved from death" is private). So no death sound when the blow being dealt ends in a last stand.
     */
    @Override
    protected @Nullable SoundEvent getDeathSound() {
        return deathSoundFor(hurting);
    }

    /** The death sound for a killing blow from {@code source} (null: none, a last stand follows). */
    @Nullable SoundEvent deathSoundFor(@Nullable DamageSource source) {
        if (source != null && lastStandWouldSave(source)) return null;
        return CompanionSounds.DEATH.get();
    }

    // ---- its own sounds (#613 polish): vanilla amethyst sounds through DA's sound events, deeper for a bigger tier ----

    /** The tier's pitch factor ({@link CompanionRules#tierPitch}). */
    float tierPitch() {
        return CompanionRules.tierPitch(tier());
    }

    @Override
    public float getVoicePitch() {
        return super.getVoicePitch() * tierPitch();
    }

    @Override
    protected @Nullable SoundEvent getAmbientSound() {
        return CompanionSounds.AMBIENT.get();
    }

    @Override
    public int getAmbientSoundInterval() {
        return CompanionRules.AMBIENT_INTERVAL;
    }

    @Override
    protected @Nullable SoundEvent getHurtSound(DamageSource source) {
        return CompanionSounds.HURT.get();
    }

    @Override
    protected void playStepSound(BlockPos pos, net.minecraft.world.level.block.state.BlockState state) {
        playSound(CompanionSounds.STEP.get(), 0.15F, tierPitch());
    }

    @Override
    public void die(DamageSource source) {
        if (!dead) oldCopyNow(); // #626: an old copy is never taken for the companion, even before its first tick
        if (tryLastStand(source)) return;
        boolean wasDead = dead;
        super.die(source);
        // It shatters and drops its Dormant Crystal Core with all its data (full health when it regrows). The core never
        // despawns, can't be destroyed and comes back from the void. Not through the loot rules, so it drops with mob
        // loot off too. An old copy (stale) only shatters: its companion lives on in a newer holder.
        if (!wasDead && dead && level() instanceof ServerLevel server && !isRemoved()) {
            CompanionLoop.shatter(server, position(), getBbHeight());
            if (storedXp > 0) ExperienceOrb.award(server, position(), storedXp); // a Collector's XP drops where it fell
            storedXp = 0;
            // part 5: the pouch's items drop where it fell, with the core (they never vanish with it); an old copy's too (#616)
            for (ItemStack s : takePouch()) spawnAtLocation(server, s);
            if (stale) return; // no core from an old copy
            long next = CompanionIds.get(server.getServer()).move(toData(0F), CompanionIdRules.State.CORE, null);
            ItemEntity drop = spawnAtLocation(server, CompanionLoop.stack(CompanionLoop.CORE, toData(0F).withoutPouch().withGen(next, 0F)));
            if (drop != null) drop.setUnlimitedLifetime();
        }
    }

    @Override
    public void onAddedToLevel() {
        super.onAddedToLevel();
        Companions.track(this); // #623: the short list of loaded companions
    }

    @Override
    public void onRemoval(RemovalReason reason) {
        super.onRemoval(reason);
        Companions.untrack(this);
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
