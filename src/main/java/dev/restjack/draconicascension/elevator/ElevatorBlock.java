package dev.restjack.draconicascension.elevator;

import com.brandon3055.brandonscore.blocks.EntityBlockBCore;
import dev.restjack.draconicascension.ui.CreativeTier;
import dev.restjack.draconicascension.ui.Feedback;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.UiSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Relative;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.util.FakePlayer;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * Elevator Crystal (#358), one per tier (Drake to Chaotic) and a Creative one: a full block to stand on. Jump on it to
 * go to the next Elevator Crystal straight above, sneak to go to the next one straight below ({@link ElevatorMath#find}:
 * the nearest one in the tier's range, through at most {@code floorBlocks} solid blocks, with two free blocks above it;
 * any tier counts as a target).
 * <p>
 * Input: vanilla has no server-side jump event, so the client watches the jump and sneak keys only while its player
 * stands on an Elevator Crystal ({@code ElevatorClient}) and sends {@link ElevatorNet.Use}; {@link #use} checks
 * everything again. Each use costs a little energy from the crystal the player leaves (none on Creative); short of it,
 * or with no target, a soft click and an action bar line instead.
 * <p>
 * Performance: no ticking, no scans; one column search per accepted key press, and a per-player gap between tries.
 */
public class ElevatorBlock extends EntityBlockBCore {
    /** Ticks between two refusal lines (no power, no target) for the same player. */
    static final int FAIL_GAP = 20;
    /** Ticks between two tries the server answers for the same player (a flood of packets does one search each gap). */
    static final int TRY_GAP = 4;
    /** The tier colours of the sparks (deco_hd.py TIERS); Creative: the shared Creative pink (#503; it cycled through all four). */
    static final int[] COLOURS = {0x48B8FF, 0xA564FF, 0xFF9D3E, 0xE93851};

    /** 0 Drake to 3 Chaotic (Creative: 3, the Chaotic numbers). */
    public final int tier;
    public final boolean creative;

    public ElevatorBlock(Properties properties, int tier, boolean creative) {
        super(properties);
        this.tier = tier;
        this.creative = creative;
        setBlockEntity(() -> Elevators.TILE.get(), false); // never ticks
    }

    // ---------------------------------------------------------------- the move

    /** What a use did (GameTests read it). */
    public enum Result { MOVED, NO_POWER, NO_TARGET, BLOCKED, COOLDOWN, SKIPPED }

    /** May this player use an elevator now at all: alive, not a spectator, not riding, not flying or asleep. */
    static boolean eligible(ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && !p.isPassenger() && !p.getAbilities().flying && !p.isSleeping();
    }

    /**
     * The Elevator Crystal under the player, or null. The packet may come a tick into a jump, so the block just under
     * the feet is tried first, then the one below it while the feet are at most 1.3 blocks above its top.
     */
    public static @Nullable BlockPos under(ServerPlayer p) {
        BlockGetter level = p.level();
        BlockPos feet = BlockPos.containing(p.getX(), p.getY() - 0.2, p.getZ());
        if (level.getBlockState(feet).getBlock() instanceof ElevatorBlock) return feet;
        BlockPos below = feet.below();
        if (level.getBlockState(below).getBlock() instanceof ElevatorBlock && p.getY() - (below.getY() + 1) <= 1.3) return below;
        return null;
    }

    /** One height of the column for the search. */
    static ElevatorMath.Cell cell(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof ElevatorBlock) return ElevatorMath.Cell.ELEVATOR;
        return s.getCollisionShape(level, pos).isEmpty() ? ElevatorMath.Cell.OPEN : ElevatorMath.Cell.SOLID;
    }

    /** The jump ({@code up}) or sneak key from {@link ElevatorNet}: moves the player if everything checks out. Server only. */
    public static Result use(ServerPlayer p, boolean up) {
        if (!(p.level() instanceof ServerLevel level) || !eligible(p)) return Result.SKIPPED;
        BlockPos from = under(p);
        if (from == null || !(level.getBlockState(from).getBlock() instanceof ElevatorBlock el)
                || !(level.getBlockEntity(from) instanceof ElevatorTile tile)) return Result.SKIPPED;
        ElevatorMath.Tuning u = ElevatorConfig.tuning();
        long now = level.getGameTime();
        Elevators.State s = Elevators.of(p);
        if (ElevatorMath.coolingDown(now, s.lastUse, u.cooldown()) || ElevatorMath.coolingDown(now, s.lastTry, TRY_GAP)) return Result.COOLDOWN;
        s.lastTry = now;
        ElevatorMath.Target t = ElevatorMath.find(from.getY(), up, ElevatorMath.range(u, el.tier), u.floor(),
                level.getMinY(), level.getMaxY(), y -> cell(level, new BlockPos(from.getX(), y, from.getZ())));
        if (!t.found()) {
            boolean blocked = t.outcome() == ElevatorMath.Outcome.BLOCKED;
            refuse(level, from, p, s, now, blocked ? "msg.draconicascension.elevator.blocked" : "msg.draconicascension.elevator.none",
                    Component.translatable(up ? "msg.draconicascension.elevator.above" : "msg.draconicascension.elevator.below"));
            return blocked ? Result.BLOCKED : Result.NO_TARGET;
        }
        long cost = ElevatorMath.cost(u, el.tier, el.creative);
        if (!tile.canPay(cost)) {
            refuse(level, from, p, s, now, "msg.draconicascension.elevator.no_power", NumberFormat.full(cost));
            return Result.NO_POWER;
        }
        tile.pay(cost);
        s.lastUse = now;
        double x = from.getX() + 0.5, y = t.y() + 1, z = from.getZ() + 0.5;
        BlockPos to = new BlockPos(from.getX(), t.y(), from.getZ());
        moved(level, from, el, up);
        p.stopFallFlying();
        p.teleportTo(level, x, y, z, Relative.ROTATION, 0, 0, false); // keeps yaw and pitch; no motion carried over
        if (p instanceof FakePlayer) p.snapTo(x, y, z); // a fake player's connection drops teleports (GameTests, machines)
        p.resetFallDistance();
        if (level.getBlockState(to).getBlock() instanceof ElevatorBlock dest) moved(level, to, dest, up);
        return Result.MOVED;
    }

    /** The move, at both ends: the teleport whoosh, a soft chime and a ring of tier sparks with a few end rods. */
    private static void moved(ServerLevel level, BlockPos pos, ElevatorBlock el, boolean up) {
        double x = pos.getX() + 0.5, y = pos.getY() + 1.05, z = pos.getZ() + 0.5;
        UiSounds.whoosh(level, x, y, z);
        level.playSound(null, pos, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.4F, up ? 1.5F : 1.1F);
        for (int i = 0; i < 12; i++) {
            double a = Math.PI * 2 * i / 12;
            int c = el.creative ? dev.restjack.draconicascension.ui.CreativeLook.RGB : COLOURS[el.tier]; // #503: Creative pink
            level.sendParticles(new DustParticleOptions(c, 1.0F), x + Math.cos(a) * 0.45, y, z + Math.sin(a) * 0.45, 1, 0, 0.02, 0, 0);
        }
        level.sendParticles(ParticleTypes.END_ROD, x, y + 0.6, z, 4, 0.15, 0.5, 0.15, up ? 0.02 : -0.02);
    }

    /** A soft click and a puff of smoke, and why on the action bar, at most once a second per player. */
    private static void refuse(ServerLevel level, BlockPos pos, ServerPlayer p, Elevators.State s, long now, String key, Object arg) {
        if (ElevatorMath.coolingDown(now, s.lastFail, FAIL_GAP)) return;
        s.lastFail = now;
        level.playSound(null, pos, SoundEvents.DISPENSER_FAIL, SoundSource.BLOCKS, 0.4F, 1.4F);
        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 4, 0.2, 0.02, 0.2, 0.01);
        Feedback.bar(p, Feedback.Kind.FAIL, key, arg);
    }

    // ---------------------------------------------------------------- tooltip

    @Override
    public void appendHoverText(ItemStack stack, List<Component> tooltip) {
        var tip = new dev.restjack.draconicascension.ui.ShiftTooltip();
        ElevatorMath.Tuning u = ElevatorConfig.tuning();
        tip.add(Component.translatable("tooltip.draconicascension.elevator_crystal.what").withStyle(ChatFormatting.GRAY));
        tip.detail(Component.translatable("tooltip.draconicascension.elevator_crystal.stats", ElevatorMath.range(u, tier), u.floor())
                .withStyle(ChatFormatting.LIGHT_PURPLE));
        if (creative) CreativeTier.tooltip(tip.details(), "elevator_crystal");
        else tip.detail(Component.translatable("tooltip.draconicascension.elevator_crystal.energy", NumberFormat.full(ElevatorMath.cost(u, tier, false)),
                NumberFormat.full(ElevatorMath.buffer(u, tier))).withStyle(ChatFormatting.GOLD));
        tip.detail(Component.translatable("tooltip.draconicascension.elevator_crystal.room").withStyle(ChatFormatting.DARK_GRAY));
        if (!creative && tier < ElevatorMath.CHAOTIC) tip.detail(Component.translatable("tooltip.draconicascension.elevator_crystal.upgrade").withStyle(ChatFormatting.DARK_GRAY));
        tip.into(tooltip::add);
        super.appendHoverText(stack, tooltip);
    }
}
