package dev.restjack.draconicascension.launchpad;

import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import dev.restjack.draconicascension.ui.CreativeTier;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Launch Pad (#357), one per tier (Drake to Chaotic) and a Creative one: a low plate that flings a player who steps on
 * it, aimed where it faces ({@link #FACING}, set from where the placer looks) at one of five angles ({@link #ANGLE},
 * 90 down to 30 degrees). Right-click with an empty hand: the next strength step; sneak + right-click: the next angle.
 * A redstone signal sets the strength while it is there (signal 15 = the tier's top step).
 * <p>
 * Each launch costs a little energy from the pad's buffer (none on Creative); with too little it gives a soft click and
 * smoke instead. Players get no fall damage until they land ({@link LaunchGuard}). Mobs and dropped items only fly when
 * the server's {@code flingMobsAndItems} switch is on. A sneaking player stands on it safely.
 * <p>
 * Performance (docs/plans/performance-pass.md): entities are found by {@link #stepOn}, never by a scan; a per-entity
 * cooldown stops one step from firing every tick; the block state changes only on a click and the block entity never
 * ticks.
 */
public class LaunchPadBlock extends EntityBlockBCore {
    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final IntegerProperty ANGLE = IntegerProperty.create("angle", 0, LaunchMath.ANGLES.length - 1);
    public static final IntegerProperty STRENGTH = IntegerProperty.create("strength", 1, LaunchMath.MAX_STEPS);
    /** The plate: 4 pixels high, so players and mobs step up onto it. */
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 4, 16);
    /** Ticks between two "no power" sounds for the same entity. */
    static final int FAIL_GAP = 20;
    /** The tier colours of the launch sparks (deco_hd.py TIERS); Creative: the shared Creative pink (#503; it cycled through all four). */
    static final int[] COLOURS = {0x48B8FF, 0xA564FF, 0xFF9D3E, 0xE93851};

    public static final KeyHints HINTS = KeyHints.of().rightClick("tooltip.draconicascension.launch_pad.strength")
            .sneakRightClick("tooltip.draconicascension.launch_pad.angle");

    /** 0 Drake to 3 Chaotic (Creative: 3, the Chaotic numbers). */
    public final int tier;
    public final boolean creative;

    public LaunchPadBlock(Properties properties, int tier, boolean creative) {
        super(properties);
        this.tier = tier;
        this.creative = creative;
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(ANGLE, LaunchMath.DEFAULT_ANGLE).setValue(STRENGTH, 1));
        setBlockEntity(() -> LaunchPads.TILE.get(), false); // never ticks
    }

    public int steps() {
        return LaunchMath.steps(LaunchConfig.tuning(), tier);
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, ANGLE, STRENGTH);
    }

    /** Aims away from the placer (where they look), at 60 degrees and the middle strength step. */
    @Override
    public @Nullable BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection())
                .setValue(STRENGTH, LaunchMath.clampStep((steps() + 1) / 2, steps()));
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    // ---------------------------------------------------------------- settings

    /** Empty hand: the next strength step; sneak (both hands empty): the next angle. Holding an item: placed as usual. */
    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty()) return InteractionResult.PASS;
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        BlockState next;
        Component line;
        if (player.isSecondaryUseActive()) {
            next = state.setValue(ANGLE, LaunchMath.nextAngle(state.getValue(ANGLE)));
            line = Feedback.line(Feedback.Kind.DONE, "msg.draconicascension.launch_pad.angle", LaunchMath.degrees(next.getValue(ANGLE)));
        } else {
            int steps = steps();
            next = state.setValue(STRENGTH, LaunchMath.nextStep(state.getValue(STRENGTH), steps));
            int signal = level.getBestNeighborSignal(pos);
            line = signal > 0
                    ? Feedback.line(Feedback.Kind.NOTICE, "msg.draconicascension.launch_pad.strength_redstone", next.getValue(STRENGTH), steps,
                    LaunchMath.redstoneStep(signal, steps))
                    : Feedback.line(Feedback.Kind.DONE, "msg.draconicascension.launch_pad.strength", next.getValue(STRENGTH), steps);
        }
        level.setBlock(pos, next, Block.UPDATE_CLIENTS); // only the settings change: no neighbour updates
        level.playSound(null, pos, SoundEvents.COMPARATOR_CLICK, SoundSource.BLOCKS, 0.5F,
                0.8F + 0.6F * next.getValue(STRENGTH) / Math.max(1, steps()));
        if (player instanceof ServerPlayer sp) Feedback.bar(sp, line);
        return InteractionResult.SUCCESS;
    }

    // ---------------------------------------------------------------- the launch

    /** What a step on the pad did (GameTests read it). */
    public enum Result { LAUNCHED, NO_POWER, COOLDOWN, SKIPPED }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        super.stepOn(level, pos, state, entity);
        if (level instanceof ServerLevel sl) launch(sl, pos, state, entity);
    }

    /** May this entity be launched at all: players (not sneaking, not spectators), and with the switch on mobs and items. */
    static boolean eligible(Entity e, boolean flingAll) {
        if (e.isRemoved() || e.isSpectator() || e.isIgnoringBlockTriggers() || e.isPassenger()) return false;
        if (e instanceof Player p) return !p.isSteppingCarefully() && !p.getAbilities().flying;
        return flingAll && (e instanceof LivingEntity || e instanceof ItemEntity);
    }

    /** Launches {@code e} from the pad at {@code pos} if it may go and the pad can pay. Server only. */
    public static Result launch(ServerLevel level, BlockPos pos, BlockState state, Entity e) {
        if (!(state.getBlock() instanceof LaunchPadBlock pad) || !(level.getBlockEntity(pos) instanceof LaunchPadTile tile)) return Result.SKIPPED;
        LaunchMath.Tuning u = LaunchConfig.tuning();
        boolean flingAll = tile.flingAllForTest != null ? tile.flingAllForTest : u.flingAll();
        if (!eligible(e, flingAll)) return Result.SKIPPED;
        long now = level.getGameTime();
        LaunchGuard.State s = LaunchGuard.of(e);
        if (LaunchMath.coolingDown(now, s.lastLaunch, u.cooldown())) return Result.COOLDOWN;
        long cost = LaunchMath.cost(u, pad.tier, pad.creative);
        if (!tile.canPay(cost)) {
            if (!LaunchMath.coolingDown(now, s.lastFail, FAIL_GAP)) {
                s.lastFail = now;
                noPower(level, pos, e, cost);
            }
            return Result.NO_POWER;
        }
        int steps = LaunchMath.steps(u, pad.tier);
        int step = LaunchMath.effectiveStep(state.getValue(STRENGTH), level.getBestNeighborSignal(pos), steps);
        Direction f = state.getValue(FACING);
        double[] v = LaunchMath.velocity(f.getStepX(), f.getStepZ(), state.getValue(ANGLE), step);
        tile.pay(cost);
        s.lastLaunch = now;
        e.setOnGround(false); // no ground friction on its first tick in the air
        e.setDeltaMovement(v[0], v[1], v[2]);
        e.resetFallDistance();
        e.hurtMarked = true; // sends the new motion to the clients (a player's own client too)
        if (e instanceof Player) LaunchGuard.guard(e, u.guardTicks());
        launched(level, pos, pad, step, steps, v);
        return Result.LAUNCHED;
    }

    /** The launch: a gust and a crystal chime, a ring of tier sparks on the plate and a trail up the launch line. */
    private static void launched(ServerLevel level, BlockPos pos, LaunchPadBlock pad, int step, int steps, double[] v) {
        float k = (float) step / Math.max(1, steps);
        level.playSound(null, pos, SoundEvents.BREEZE_JUMP, SoundSource.BLOCKS, 0.7F, 0.9F + 0.4F * k);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.4F, 1.2F + 0.4F * k);
        double x = pos.getX() + 0.5, y = pos.getY() + 0.3, z = pos.getZ() + 0.5;
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12;
            int c = pad.creative ? dev.restjack.draconicascension.ui.CreativeLook.RGB : COLOURS[pad.tier]; // #503: Creative pink
            level.sendParticles(new DustParticleOptions(c, 1.0F), x + Math.cos(a) * 0.45, y, z + Math.sin(a) * 0.45, 1, 0, 0.02, 0, 0);
        }
        double len = Math.max(1e-6, Math.sqrt(v[0] * v[0] + v[1] * v[1] + v[2] * v[2]));
        for (int i = 1; i <= 4; i++)
            level.sendParticles(ParticleTypes.END_ROD, x + v[0] / len * 0.4 * i, y + v[1] / len * 0.4 * i, z + v[2] / len * 0.4 * i, 1, 0.05, 0.05, 0.05, 0.01);
    }

    /** Too little energy: a soft click and a puff of smoke; a player also reads why on the action bar. */
    private static void noPower(ServerLevel level, BlockPos pos, Entity e, long cost) {
        level.playSound(null, pos, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 0.4F, 1.4F);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.35, pos.getZ() + 0.5, 4, 0.2, 0.02, 0.2, 0.01);
        if (e instanceof ServerPlayer sp)
            Feedback.bar(sp, Feedback.Kind.FAIL, "msg.draconicascension.launch_pad.no_power", NumberFormat.full(cost));
    }

    // ---------------------------------------------------------------- tooltip

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        LaunchMath.Tuning u = LaunchConfig.tuning();
        int steps = LaunchMath.steps(u, tier);
        double[] up = LaunchMath.flight(0, steps), far = LaunchMath.flight(3, steps);
        tip.add(Component.translatable("tooltip.draconicascension.launch_pad.what").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.launch_pad.stats", steps, Math.round(up[0]), Math.round(far[1]))
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        if (creative) CreativeTier.tooltip(tip.details(), "launch_pad");
        else tip.detail(Component.translatable("tooltip.draconicascension.launch_pad.energy", NumberFormat.full(LaunchMath.cost(u, tier, false)),
                NumberFormat.full(LaunchMath.buffer(u, tier))).withStyle(ChatFormatting.GOLD));
        HINTS.lines((k, a) -> Component.translatable(k, a).withStyle(ChatFormatting.GRAY)).forEach(tip::detail);
        tip.detail(Component.translatable("tooltip.draconicascension.launch_pad.redstone").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.launch_pad.safe").withStyle(ChatFormatting.DARK_GRAY));
        if (!creative && tier < LaunchMath.CHAOTIC) tip.detail(Component.translatable("tooltip.draconicascension.launch_pad.upgrade").withStyle(ChatFormatting.DARK_GRAY));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}
