package dev.restjack.draconicascension.companion;

import dev.restjack.draconicascension.ui.Feedback;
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
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.FollowOwnerGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.SitWhenOrderedToGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import org.jspecify.annotations.Nullable;

import java.util.Optional;
import java.util.UUID;

/**
 * The Crystal Companion (#613 part 1): a tamable crystal creature that follows its owner like a wolf. Vanilla goals only
 * (float, sit, follow the owner, a short stroll, look at players and mobs, look around), so its server cost is a
 * wolf's. No fighting and no breeding yet.
 * <p>
 * Right-click (owner, empty hand): sit or stand. Shift-right-click (owner, empty hand): picked up into the inventory as
 * its item with its id, name and health ({@link #toData}). On death it drops that item (until part 3's core).
 */
public class CrystalCompanion extends TamableAnimal {
    private @Nullable UUID companionId;
    private int tier;
    private String ownerName = "";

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
        return Animal.createAnimalAttributes().add(Attributes.MOVEMENT_SPEED, 0.3F).add(Attributes.MAX_HEALTH, CompanionRules.BASE_HEALTH);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(1, new FloatGoal(this));
        this.goalSelector.addGoal(2, new SitWhenOrderedToGoal(this));
        this.goalSelector.addGoal(6, new FollowOwnerGoal(this, 1.0, 10.0F, 2.0F));
        this.goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.8));
        this.goalSelector.addGoal(10, new LookAtPlayerGoal(this, Player.class, 8.0F));
        this.goalSelector.addGoal(10, new LookAtPlayerGoal(this, Mob.class, 6.0F, 0.01F));
        this.goalSelector.addGoal(11, new RandomLookAroundGoal(this));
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
                ref == null ? Optional.empty() : Optional.of(ref.getUUID()), ownerName());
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
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        companionId = input.read("CompanionId", UUIDUtil.CODEC).orElse(null);
        tier = input.getIntOr("Tier", 0);
        ownerName = input.getStringOr("OwnerName", "");
    }

    // ---- controls ----

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        // items (name tags, leads) go on to vanilla; orders are given with an empty main hand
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

    /** Owner's shift-right-click: the creature goes into the player's inventory as its item and leaves the world. */
    public void pickUp(Player player) {
        if (isRemoved()) return; // never twice
        ItemStack stack = toItem(getHealth());
        if (isLeashed()) dropLeash();
        discard();
        if (!player.getInventory().add(stack)) player.drop(stack, false);
        playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.2F);
    }

    // ---- death (until part 3) ----

    @Override
    public void die(DamageSource source) {
        super.die(source);
        // Until part 3's core: the item drops so the creature is never lost. Full health on the next place, never
        // despawns, fire resistant (the item). Not through the loot rules, so it drops with mob loot off too.
        if (dead && level() instanceof ServerLevel server && !isRemoved()) {
            ItemEntity drop = spawnAtLocation(server, toItem(0F));
            if (drop != null) drop.setUnlimitedLifetime();
        }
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
