package dev.restjack.draconicascension.laserdrill;

import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.inventory.BlockToStackHelper;
import com.brandon3055.brandonscore.inventory.InventoryDynamic;
import com.brandon3055.brandonscore.utils.EnergyUtils;
import com.brandon3055.draconicevolution.api.capability.DECapabilities;
import com.brandon3055.draconicevolution.api.capability.ModuleHost;
import com.brandon3055.draconicevolution.api.config.ConfigProperty;
import com.brandon3055.draconicevolution.api.config.IntegerProperty;
import com.brandon3055.draconicevolution.api.modules.ModuleCategory;
import com.brandon3055.draconicevolution.api.modules.ModuleHelper;
import com.brandon3055.draconicevolution.api.modules.ModuleTypes;
import com.brandon3055.draconicevolution.api.modules.data.AOEData;
import com.brandon3055.draconicevolution.api.modules.data.SpeedData;
import com.brandon3055.draconicevolution.api.modules.lib.ModularOPStorage;
import com.brandon3055.draconicevolution.api.modules.lib.ModuleHostImpl;
import com.brandon3055.draconicevolution.init.ModuleCfg;
import com.brandon3055.draconicevolution.init.TechProperties;
import com.brandon3055.draconicevolution.items.equipment.IModularEnergyItem;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.TierColours;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * The Crystal Laser Drill (#375 part 1), Drake to Chaotic: hold use to send a beam at blocks; every block in the area
 * cracks at once and breaks when its own time is done ({@link LaserDrillMath#breakTicks}), for the tier's OP a block.
 * <p>
 * A Draconic modular energy item (module grid, OP, fusion data transfer) that takes Draconic's {@code ENERGY} and
 * {@code MINING_TOOL} modules: Energy (more OP), Speed (faster), AOE (the size, capped by the tier), Junk Filter and
 * Ender Collection (the drops). It is not a Draconic mining tool, so a left-click is a plain hand hit and never
 * Draconic's instant AOE break. Its OP store is receive only: Rift charging and any charger fill it, nothing drains it.
 */
public class LaserDrillItem extends Item implements IModularEnergyItem {
    /** Property id of the size slider in the module grid's config screen: Draconic's own, so its lang applies. */
    public static final String SIZE_PROP = "mining_aoe";
    /** At most one "out of energy" line a second per player. */
    static final int FAIL_GAP = 20;
    /** Hit point sparks every this many ticks. */
    static final int SPARK_GAP = 4;

    public final int tier;
    private final TechLevel level;

    public LaserDrillItem(TechLevel level, TechProperties props, int tier) {
        super(props);
        this.level = level;
        this.tier = tier;
    }

    @Override
    public TechLevel getTechLevel() {
        return level;
    }

    @Override
    public @NotNull ModuleHostImpl instantiateHost(ItemStack stack) {
        int g = LaserDrillMath.GRID[tier];
        ModuleHostImpl host = new ModuleHostImpl(level, g, g, "da_laser_drill", ModuleCfg.removeInvalidModules);
        host.addCategories(ModuleCategory.MINING_TOOL);
        host.addPropertyBuilder(props -> {
            AOEData aoe = host.getModuleData(ModuleTypes.AOE);
            int max = aoe == null ? 0 : LaserDrillMath.radius(LaserDrillConfig.tuning(), tier, aoe.aoe(), -1);
            if (max > 0) props.add(new IntegerProperty(SIZE_PROP, max).range(0, max).setFormatter(ConfigProperty.IntegerFormatter.AOE));
        });
        return host;
    }

    /** The tier's built-in OP plus Draconic Energy modules; receive only. */
    @Override
    public @NotNull ModularOPStorage instantiateOPStorage(ItemStack stack, Supplier<ModuleHost> host) {
        LaserDrillMath.Tuning u = LaserDrillConfig.tuning();
        return new ModularOPStorage(host, LaserDrillMath.capacity(u, tier), LaserDrillMath.receive(u, tier), 0).setIOMode(false, true);
    }

    // ------------------------------------------------------------------ using

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResult.CONSUME;
    }

    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return 72000;
    }

    @Override
    public ItemUseAnimation getUseAnimation(ItemStack stack) {
        return ItemUseAnimation.NONE;
    }

    @Override
    public void onUseTick(Level level, LivingEntity entity, ItemStack stack, int remaining) {
        if (entity instanceof ServerPlayer p) {
            Tick t = drillTick(p, stack);
            if (t.result() == Result.NO_POWER) p.stopUsingItem();
        }
    }

    @Override
    public void onStopUsing(ItemStack stack, LivingEntity entity, int count) {
        if (entity instanceof ServerPlayer p) clear(p.level(), LaserDrills.of(p));
    }

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return oldStack.getItem() != newStack.getItem() || slotChanged;
    }

    /** What one tick of drilling did. */
    public enum Result { WORKING, MISS, NO_POWER }

    /** {@code broken}: blocks broken this tick; {@code refused}: blocks the break event cancelled; {@code end}: beam end. */
    public record Tick(Result result, int broken, int refused, Vec3 end) {}

    /**
     * One tick of drilling for {@code p} holding {@code stack} (server only; what holding use runs every tick). Picks
     * the area where the player looks, advances every block's timer, breaks the ones that are done (one block's OP
     * each) and hands the drops to Draconic's collection (Junk Filter, Ender Collection, then the player's feet).
     */
    public static Tick drillTick(ServerPlayer p, ItemStack stack) {
        if (!(stack.getItem() instanceof LaserDrillItem drill)) return new Tick(Result.MISS, 0, 0, null);
        ServerLevel level = p.level();
        LaserDrillMath.Tuning u = LaserDrillConfig.tuning();
        LaserDrills.State s = LaserDrills.of(p);
        boolean creative = p.getAbilities().instabuild;
        long cost = LaserDrillMath.cost(u, drill.tier, creative);
        if (cost > 0 && drill.getEnergyStored(stack) < cost) {
            clear(level, s);
            refuse(level, p, s, cost);
            return new Tick(Result.NO_POWER, 0, 0, null);
        }

        Vec3 from = p.getEyePosition();
        Vec3 to = from.add(p.getLookAngle().scale(LaserDrillMath.range(u, drill.tier)));
        BlockHitResult hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
        if (hit.getType() == HitResult.Type.MISS) {
            clear(level, s);
            return new Tick(Result.MISS, 0, 0, to);
        }

        int aoe = 0, setting = -1;
        double speedModules = 0;
        try (ModuleHost host = DECapabilities.getHost(stack)) {
            if (host != null) {
                aoe = host.getModuleData(ModuleTypes.AOE, new AOEData(0)).aoe();
                if (host.hasInt(SIZE_PROP)) setting = host.getInt(SIZE_PROP).getValue();
                SpeedData speed = host.getModuleData(ModuleTypes.SPEED);
                if (speed != null) speedModules = speed.speedMultiplier();
            }
        }
        int radius = LaserDrillMath.radius(u, drill.tier, aoe, setting);
        Direction face = hit.getDirection();
        BlockPos c = hit.getBlockPos();
        List<LaserDrillMath.P> area = LaserDrillMath.area(new LaserDrillMath.P(c.getX(), c.getY(), c.getZ()),
                face.getAxis().ordinal(), face.getAxisDirection() == Direction.AxisDirection.POSITIVE, radius, 1);

        Set<BlockPos> working = new HashSet<>();
        InventoryDynamic drops = new InventoryDynamic();
        int broken = 0, refused = 0;
        boolean outOfPower = false;
        for (LaserDrillMath.P q : area) {
            BlockPos pos = new BlockPos(q.x(), q.y(), q.z());
            BlockState state = level.getBlockState(pos);
            if (!mineable(level, p, pos, state, u)) continue;
            working.add(pos);
            LaserDrills.Work w = s.blocks.computeIfAbsent(pos, k -> new LaserDrills.Work(crackId(p, s.nextId++)));
            w.needed = LaserDrillMath.breakTicks(u, drill.tier, state.getDestroySpeed(level, pos), speedModules);
            w.done += 1;
            if (w.done < w.needed) {
                int stage = LaserDrillMath.stage(w.done, w.needed);
                if (stage != w.stage) {
                    w.stage = stage;
                    level.destroyBlockProgress(w.id, pos, stage);
                }
                continue;
            }
            if (cost > 0 && drill.getEnergyStored(stack) < cost) {
                outOfPower = true;
                break;
            }
            level.destroyBlockProgress(w.id, pos, -1);
            s.blocks.remove(pos);
            working.remove(pos);
            if (breakBlock(level, p, pos, state, drops)) {
                drill.extractEnergy(p, stack, cost);
                broken++;
            } else {
                refused++;
            }
        }
        // blocks that left the area lose their progress
        s.blocks.entrySet().removeIf(e -> {
            if (working.contains(e.getKey())) return false;
            level.destroyBlockProgress(e.getValue().id, e.getKey(), -1);
            return true;
        });
        if (!drops.isEmpty() || drops.xp > 0) {
            try (ModuleHost host = DECapabilities.getHost(stack)) {
                if (host != null) ModuleHelper.handleItemCollection(p, host, EnergyUtils.getStorage(stack), drops);
            }
        }
        Vec3 end = hit.getLocation();
        if (level.getGameTime() % SPARK_GAP == 0)
            level.sendParticles(new DustParticleOptions(TierColours.rgb(drill.tier), 0.8F), end.x, end.y, end.z, 3, 0.1, 0.1, 0.1, 0);
        if (outOfPower) {
            clear(level, s);
            refuse(level, p, s, cost);
            return new Tick(Result.NO_POWER, broken, refused, end);
        }
        return new Tick(Result.WORKING, broken, refused, end);
    }

    /**
     * May the beam work on this block: not air or a fluid, breakable (hardness 0 or more), not tagged
     * {@code draconicascension:laser_drill_immune}, no block entity unless {@code mineTileEntities}, and never a block
     * the player stands on. Not {@code minecraft:dragon_immune}: that tag holds obsidian, which the drill should mine
     * (slowly); the blocks in it that matter (bedrock, portal frames) are unbreakable anyway.
     */
    static boolean mineable(ServerLevel level, Player p, BlockPos pos, BlockState state, LaserDrillMath.Tuning u) {
        if (state.isAir() || state.getBlock() instanceof LiquidBlock) return false;
        if (state.getDestroySpeed(level, pos) < 0) return false;
        if (state.is(LaserDrills.IMMUNE)) return false;
        if (!u.mineTileEntities() && state.hasBlockEntity()) return false;
        return !underFeet(p, pos);
    }

    /** Is {@code pos} one of the blocks right under the player's feet (keep floor). */
    static boolean underFeet(Player p, BlockPos pos) {
        AABB b = p.getBoundingBox();
        return pos.getY() == Mth.floor(b.minY - 1e-3)
                && pos.getX() >= Mth.floor(b.minX) && pos.getX() <= Mth.floor(b.maxX - 1e-7)
                && pos.getZ() >= Mth.floor(b.minZ) && pos.getZ() <= Mth.floor(b.maxZ - 1e-7);
    }

    /**
     * Breaks one block as the player: spawn protection, then the block-break event (claims and other mods can cancel
     * it), then a normal player break with the held tool (sound and particles, vanilla XP); the drops go to {@code into}.
     */
    static boolean breakBlock(ServerLevel level, ServerPlayer p, BlockPos pos, BlockState state, InventoryDynamic into) {
        if (!level.mayInteract(p, pos)) return false;
        if (CommonHooks.fireBlockBreak(level, p.gameMode.getGameModeForPlayer(), p, pos, state).isCanceled()) return false;
        level.levelEvent(null, 2001, pos, Block.getId(state));
        BlockToStackHelper.breakAndCollectWithPlayer(level, pos, into, p, 0);
        return true;
    }

    /** A crack id per block in progress: negative, so it is never an entity's id; unique per player. */
    static int crackId(Player p, int n) {
        return -(1 + (p.getId() & 0xFFFFF) * 1024 + (n & 1023));
    }

    /** Drops every block in progress and its cracks. */
    static void clear(ServerLevel level, LaserDrills.State s) {
        s.blocks.forEach((pos, w) -> level.destroyBlockProgress(w.id, pos, -1));
        s.blocks.clear();
    }

    /** A fizzle and why on the action bar, at most once a second per player. */
    private static void refuse(ServerLevel level, ServerPlayer p, LaserDrills.State s, long cost) {
        long now = level.getGameTime();
        if (s.lastFail != Long.MIN_VALUE && now - s.lastFail < FAIL_GAP) return;
        s.lastFail = now;
        level.playSound(null, p.getX(), p.getEyeY(), p.getZ(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.4F, 1.6F);
        Feedback.bar(p, Feedback.Kind.FAIL, "msg.draconicascension.laser_drill.no_power", NumberFormat.full(cost));
    }

    // ------------------------------------------------------------------ bar and tooltip

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return damageBarVisible(stack);
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return damageBarWidth(stack);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return damageBarColour(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tip, TooltipFlag flag) {
        String k = "tooltip.draconicascension.laser_drill.";
        LaserDrillMath.Tuning u = LaserDrillConfig.tuning();
        int w = 2 * LaserDrillMath.maxRadius(u, tier) + 1;
        tip.accept(Component.translatable(k + "what").withStyle(ChatFormatting.GRAY));
        tip.accept(Component.translatable(k + "stats", w, w, LaserDrillMath.range(u, tier), fmt(LaserDrillMath.speed(u, tier)))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        tip.accept(Component.translatable(k + "energy", NumberFormat.full(LaserDrillMath.cost(u, tier, false))).withStyle(ChatFormatting.GOLD));
        tip.accept(Component.translatable(k + "modules").withStyle(ChatFormatting.DARK_AQUA));
        tip.accept(Component.translatable(k + "charging").withStyle(ChatFormatting.DARK_GRAY));
        KeyHints.of().rightClick(k + "use").lines((key, a) -> Component.translatable(key, a).withStyle(ChatFormatting.GRAY)).forEach(tip);
        List<Component> de = new ArrayList<>();
        addModularItemInformation(stack, context, de, flag);
        de.forEach(tip);
    }

    private static String fmt(double v) {
        return v == Math.rint(v) ? String.valueOf((long) v) : String.format(Locale.ROOT, "%.2f", v).replaceAll("0+$", "").replaceAll("\\.$", "");
    }
}
