package dev.restjack.draconicascension.lance;

import com.brandon3055.draconicevolution.api.crafting.IFusionDataTransfer;
import com.brandon3055.draconicevolution.api.crafting.IFusionInventory;
import dev.restjack.draconicascension.scythe.ScytheItem;
import dev.restjack.draconicascension.scythe.ScytheMath;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.npc.Npc;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * The Chaos Lance (#374): a hand-held beam weapon, Drake to Chaotic. Right-click fires a beam straight where the player
 * looks, at once (no projectile): it stops at the first solid block or at the tier's range, and hurts up to the tier's
 * number of living things along the way, nearest first ({@link LanceMath#pick}). It never breaks blocks. Each shot
 * costs the tier's energy from the lance (hit or miss; none in creative mode), then the player waits the cooldown (the
 * hotbar shows it). The charge is {@link LanceEnergy}: receive only, so Rift Chargers, Charge Pads and other chargers
 * fill it. The beam is drawn on each nearby client by the Rift beam renderer ({@link LanceNet}, {@code LanceClient}).
 * Fusion to the next tier keeps the charge.
 * <p>#428: the Creative Chaos Lance is this item with {@link #creative} set: its own numbers
 * ({@link LanceMath#creative}), no energy cost, no charge bar, a pink beam (#503) and the config's wait (none by default).
 */
public class ChaosLanceItem extends Item implements IFusionDataTransfer, dev.restjack.draconicascension.SteadyInHand {
    public final int tier;
    /** #428: the Creative Chaos Lance (its own numbers, no energy). */
    public final boolean creative;

    /** At most one "not enough power" line a second per player. */
    static final int FAIL_GAP = 20;
    /** Hit boxes are this much bigger for the beam, so a thin beam still hits what the crosshair is on. */
    static final double HIT_MARGIN = 0.3;

    public ChaosLanceItem(Properties properties, int tier) {
        this(properties, tier, false);
    }

    public ChaosLanceItem(Properties properties, int tier, boolean creative) {
        super(properties);
        this.tier = tier;
        this.creative = creative;
    }

    /** The numbers a shot of this lance uses; {@code creativeMode}: the player is in creative mode (no cost). */
    public LanceMath.Stats stats(boolean creativeMode) {
        LanceMath.Tuning u = LanceConfig.tuning();
        return creative ? LanceMath.creative(u, LanceConfig.creative()) : LanceMath.stats(u, tier, creativeMode);
    }

    /** The look index for the beam and sparks: the tier, or #428 {@link LanceMath#CREATIVE}. */
    public int look() {
        return creative ? LanceMath.CREATIVE : tier;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            Shot shot = fire(sp, stack, hand);
            return shot.result() == Result.FIRED ? InteractionResult.CONSUME : InteractionResult.FAIL;
        }
        return InteractionResult.SUCCESS;
    }

    // ------------------------------------------------------------------ the shot

    /** What a trigger pull did. */
    public enum Result { FIRED, COOLDOWN, NO_POWER }

    /** {@code hits}: living things hurt; {@code end}: where the beam stopped (null when it did not fire). */
    public record Shot(Result result, int hits, Vec3 end) {}

    /** Fires {@code stack} (a Chaos Lance in the main hand) for {@code p}. */
    public static Shot fire(ServerPlayer p, ItemStack stack) {
        return fire(p, stack, InteractionHand.MAIN_HAND);
    }

    /** The server side of a shot: cooldown, energy, the hits, the effects and the beam packet. */
    public static Shot fire(ServerPlayer p, ItemStack stack, InteractionHand hand) {
        if (!(stack.getItem() instanceof ChaosLanceItem lance)) return new Shot(Result.NO_POWER, 0, null);
        ServerLevel level = p.level();
        LanceMath.Tuning u = LanceConfig.tuning();
        LanceMath.Stats st = lance.stats(p.getAbilities().instabuild);
        long now = level.getGameTime();
        ChaosLances.State s = ChaosLances.of(p);
        if (LanceMath.coolingDown(now, s.lastShot, st.cooldown())) return new Shot(Result.COOLDOWN, 0, null);
        long cost = st.cost();
        if (!LanceEnergy.spend(stack, cost)) {
            refuse(level, p, s, now, cost);
            return new Shot(Result.NO_POWER, 0, null);
        }
        s.lastShot = now;
        // the hotbar's cooldown shade; the server checks its own time. #428: none when there is no wait
        if (st.cooldown() > 0) p.getCooldowns().addCooldown(stack, st.cooldown());

        Vec3 from = p.getEyePosition();
        Vec3 dir = p.getLookAngle();
        Vec3 to = from.add(dir.scale(st.range()));
        BlockHitResult block = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (block.getType() != HitResult.Type.MISS) to = block.getLocation();

        record OnLine(LivingEntity e, double distSq, Vec3 at) {}
        List<OnLine> line = new ArrayList<>();
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(from, to).inflate(1 + HIT_MARGIN), e -> e != p)) {
            Optional<Vec3> at = e.getBoundingBox().inflate(HIT_MARGIN).clip(from, to);
            if (at.isPresent()) line.add(new OnLine(e, from.distanceToSqr(at.get()), at.get()));
            else if (e.getBoundingBox().contains(from)) line.add(new OnLine(e, 0, from)); // the eye is inside it
        }
        line.sort(Comparator.comparingDouble(OnLine::distSq));
        List<ScytheMath.Target> facts = new ArrayList<>(line.size());
        for (OnLine o : line) facts.add(describe(p, o.e()));
        int pierce = st.pierce();
        List<Integer> picked = LanceMath.pick(facts, pierce, u.hitPlayers());

        float damage = (float) st.damage();
        int hits = 0;
        for (int i : picked) {
            LivingEntity e = line.get(i).e();
            if (e.hurtServer(level, level.damageSources().playerAttack(p), damage)) hits++;
            spark(level, line.get(i).at(), lance.look());
        }
        Vec3 end = picked.size() >= pierce ? line.get(picked.get(picked.size() - 1)).at() : to;
        effects(level, p, hand, end, lance.look(), block.getType() != HitResult.Type.MISS && end == to);
        return new Shot(Result.FIRED, hits, end);
    }

    /** Facts about one living thing on the beam's line, for {@link LanceMath#mayHit} (the scythe's checks). */
    private static ScytheMath.Target describe(Player player, LivingEntity e) {
        boolean isPlayer = e instanceof Player;
        boolean pet = (e instanceof OwnableEntity o && o.getOwnerReference() != null)
                || (e instanceof IronGolem g && g.isPlayerCreated()) || e instanceof SnowGolem;
        return new ScytheMath.Target(
                e == player,
                false,
                ScytheItem.ally(player, e),
                player.isPassengerOfSameVehicle(e) || e.hasPassenger(player) || player.hasPassenger(e),
                !e.isAlive() || e.isInvulnerable() || e.isSpectator(),
                e instanceof ArmorStand,
                isPlayer,
                isPlayer && player.canHarmPlayer((Player) e),
                pet,
                e instanceof Npc,
                e.hasCustomName());
    }

    /**
     * The look of a shot: a bright chime at the lance, sparks where it stopped, and the beam itself, sent to every
     * nearby player ({@link LanceNet}); it starts a little in front of the hand that holds the lance.
     */
    private static void effects(ServerLevel level, ServerPlayer p, InteractionHand hand, Vec3 end, int look, boolean hitBlock) {
        Vec3 eye = p.getEyePosition();
        Vec3 dir = p.getLookAngle();
        boolean right = (p.getMainArm() == HumanoidArm.RIGHT) == (hand == InteractionHand.MAIN_HAND);
        float yaw = p.getYRot() * Mth.DEG_TO_RAD;
        Vec3 side = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw)).scale(right ? 0.3 : -0.3);
        Vec3 start = eye.add(dir.scale(0.6)).add(side).add(0, -0.2, 0);
        level.playSound(null, p.getX(), p.getEyeY(), p.getZ(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.5F, 1.4F + 0.15F * look);
        level.playSound(null, end.x, end.y, end.z, SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.5F, 1.6F);
        if (hitBlock) spark(level, end, look);
        LanceNet.send(level, start, end, look);
    }

    /** A small burst in the tier colour (#503: the Creative pink for the Creative lance) and a few end-rod sparks. */
    private static void spark(ServerLevel level, Vec3 at, int look) {
        level.sendParticles(new DustParticleOptions(LanceMath.beamRgb(look), 1.0F), at.x, at.y, at.z, 8, 0.15, 0.15, 0.15, 0);
        level.sendParticles(ParticleTypes.END_ROD, at.x, at.y, at.z, 3, 0.05, 0.05, 0.05, 0.05);
    }

    /** A soft click and why on the action bar, at most once a second per player. */
    private static void refuse(ServerLevel level, ServerPlayer p, ChaosLances.State s, long now, long cost) {
        if (LanceMath.coolingDown(now, s.lastFail, FAIL_GAP)) return;
        s.lastFail = now;
        level.playSound(null, p.getX(), p.getEyeY(), p.getZ(), SoundEvents.DISPENSER_FAIL, SoundSource.PLAYERS, 0.4F, 1.4F);
        Feedback.bar(p, Feedback.Kind.FAIL, "msg.draconicascension.chaos_lance.no_power", NumberFormat.full(cost));
    }

    // ------------------------------------------------------------------ charge bar

    /** #428: the Creative lance has no charge, so no bar. */
    @Override
    public boolean isBarVisible(ItemStack stack) {
        return !creative;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        long cap = LanceEnergy.capacity(stack);
        return cap <= 0 ? 0 : (int) Math.round(13.0 * LanceEnergy.stored(stack) / cap);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        long cap = LanceEnergy.capacity(stack);
        float f = cap <= 0 ? 0 : (float) LanceEnergy.stored(stack) / cap;
        return Mth.hsvToRgb(0.75F - 0.1F * f, 0.8F, 1.0F);
    }

    // ------------------------------------------------------------------ tooltip

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        var tips = new dev.restjack.draconicascension.ui.ShiftTooltip();
        String k = "tooltip.draconicascension.chaos_lance.";
        LanceMath.Tuning u = LanceConfig.tuning();
        if (creative) { // #428: its own numbers, no charge
            LanceMath.Stats st = stats(false);
            tips.add(Component.translatable(k + "creative.what").withStyle(ChatFormatting.GRAY));
            tips.detail(Component.translatable(k + "stats", fmt(st.damage()), st.range(), st.pierce()).withStyle(ChatFormatting.LIGHT_PURPLE));
            tips.detail((st.cooldown() > 0 ? Component.translatable(k + "creative.wait", NumberFormat.seconds(st.cooldown()))
                    : Component.translatable(k + "creative.no_wait")).withStyle(ChatFormatting.GOLD));
            tips.detail(Component.translatable(k + "creative").withStyle(ChatFormatting.DARK_GRAY));
            KeyHints.of().rightClick(k + "use").lines((key, a) -> Component.translatable(key, a).withStyle(ChatFormatting.GRAY)).forEach(tips::detail);
            tips.into(tip);
            return;
        }
        tips.add(Component.translatable(k + "what").withStyle(ChatFormatting.GRAY));
        tips.add(Component.translatable(k + "charge", NumberFormat.full(LanceEnergy.stored(stack)), NumberFormat.full(LanceEnergy.capacity(stack)))
                .withStyle(ChatFormatting.AQUA));
        tips.detail(Component.translatable(k + "stats", fmt(LanceMath.damage(u, tier)), LanceMath.range(u, tier), LanceMath.pierce(u, tier))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tips.detail(Component.translatable(k + "energy", NumberFormat.full(LanceMath.cost(u, tier, false)), NumberFormat.seconds(u.cooldown()))
                .withStyle(ChatFormatting.GOLD));
        tips.detail(Component.translatable(k + "charging").withStyle(ChatFormatting.DARK_GRAY));
        if (tier < LanceMath.CHAOTIC) tips.detail(Component.translatable(k + "upgrade").withStyle(ChatFormatting.DARK_GRAY));
        KeyHints.of().rightClick(k + "use").lines((key, a) -> Component.translatable(key, a).withStyle(ChatFormatting.GRAY)).forEach(tips::detail);
        tips.into(tip);
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }

    // ------------------------------------------------------------------ fusion upgrade

    /** The next tier keeps the charge (capped to the new tier's capacity when read). */
    @Override
    public void transferIngredientData(ItemStack result, IFusionInventory inv, HolderLookup.Provider provider) {
        Long op = inv.getCatalystStack().get(ChaosLances.OP.get());
        if (op != null) result.set(ChaosLances.OP.get(), op);
    }
}
