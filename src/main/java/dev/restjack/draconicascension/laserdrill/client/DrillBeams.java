package dev.restjack.draconicascension.laserdrill.client;

import codechicken.lib.vec.Vector3;
import dev.restjack.draconicascension.lance.client.BeamAnchor;
import dev.restjack.draconicascension.laserdrill.LaserDrillConfig;
import dev.restjack.draconicascension.laserdrill.LaserDrillItem;
import dev.restjack.draconicascension.laserdrill.LaserDrillLook;
import dev.restjack.draconicascension.laserdrill.LaserDrillMath;
import dev.restjack.draconicascension.laserdrill.LaserDrills;
import dev.restjack.draconicascension.laserdrill.LaserModules;
import dev.restjack.draconicascension.rift.client.RiftBeamFX;
import dev.restjack.draconicascension.ui.ScreenClock;
import dev.restjack.draconicascension.ui.TierColours;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Crystal Laser Drill beams and the held drill's state on the client (#375).
 * <p>
 * Part 1: every player in the level who is using a drill gets one Rift beam ({@link RiftBeamFX#free}, hung on the Chaos
 * Lance's {@link BeamAnchor}) from a little in front of the holding hand to where that player's look hits, in the tier
 * colour. Built from what vanilla already sends to every client (who is using which item, where they look), so no packet.
 * <p>
 * Part 5, the look: the beam is thick and anchored to the player: it is re-aimed every frame at the frame's partial tick
 * ({@link RiftBeamFX.Follow}), so it stays on the hand while walking and turning; its start lags a little behind a turn
 * and it swells while moving, then settles ({@link LaserDrillLook#lag}, {@link LaserDrillLook#beamWidth}). Sparks, tier
 * dust and crumbs of the block fly at the hit point; the Chaotic drill adds red arcs ({@link DrillMarks}). The hum
 * ({@link DrillHum}) plays while it fires. The beam is not drawn while the drill waits on a chest or machine (the server's
 * "sneak to fire" rule, {@link LaserDrillItem#usable}). For every player holding a drill this also keeps the head's spin
 * ({@link #extra}): the rings spin up while drilling and slow down after.
 */
public final class DrillBeams {
    private DrillBeams() {}

    /** One player holding a drill. */
    static final class Held {
        final Player player;
        RiftBeamFX<BeamAnchor> fx;
        DrillHum hum;
        int tier, rgb;
        float range;
        boolean right, firing;
        /** Spin factor 0..1 and the extra ring turn (this tick and the last, for the frame between). */
        float spin, extra, lastExtra;
        /** Movement 0..1, the start's lag sideways and up (blocks). */
        float motion, lagSide, lagUp;
        BlockHitResult hit;
        ItemStack stack = ItemStack.EMPTY;

        Held(Player player) {
            this.player = player;
        }
    }

    private static final Map<Integer, Held> HELD = new HashMap<>();
    private static BeamAnchor anchor;
    private static final LevelSwitch<ClientLevel> LEVEL = new LevelSwitch<>();

    static void tick() {
        // #383: the level is null on the title screen and while no world is loaded; then nothing is drawn
        ClientLevel level = LEVEL.tick(Minecraft.getInstance().level, DrillBeams::clear);
        if (level == null) return;
        long now = ScreenClock.ticks(level.getGameTime());
        Set<Integer> seen = new HashSet<>();
        for (Player p : level.players()) {
            boolean using = p.isUsingItem() && p.getUseItem().getItem() instanceof LaserDrillItem;
            ItemStack stack = using ? p.getUseItem() : held(p);
            if (!(stack.getItem() instanceof LaserDrillItem drill)) continue;
            seen.add(p.getId());
            Held h = HELD.get(p.getId());
            if (h == null || h.player != p) {
                drop(h);
                HELD.put(p.getId(), h = new Held(p));
            }
            h.stack = stack;
            h.tier = drill.tier;
            h.rgb = TierColours.rgb(drill.tier);
            h.range = LaserDrillMath.range(LaserDrillConfig.tuning(), drill.tier, LaserDrills.settings(stack).range(),
                    LaserModules.active(stack).rangeBonus());
            h.right = (p.getMainArm() == HumanoidArm.RIGHT) == (!using || p.getUsedItemHand() == InteractionHand.MAIN_HAND);
            Vec3 eye = p.getEyePosition();
            h.hit = level.clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(h.range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            boolean waits = h.hit.getType() == HitResult.Type.BLOCK && !p.isShiftKeyDown() && LaserDrillItem.usable(level, h.hit.getBlockPos());
            h.firing = using && !waits;
            // the head's spin
            h.lastExtra = h.extra;
            h.spin = LaserDrillLook.spinUp(h.spin, h.firing);
            h.extra += LaserDrillLook.extraTurn(h.spin);
            if (h.extra > 1000F) { // keep the float small; both by whole turns, so the frame between stays smooth
                float turns = (float) (Math.PI * 2) * (int) (h.extra / (Math.PI * 2));
                h.extra -= turns;
                h.lastExtra -= turns;
            }
            // sway: how much the player turned and walked this tick
            float dyaw = Mth.wrapDegrees(p.getYRot() - p.yRotO), dpitch = p.getXRot() - p.xRotO;
            float walked = (float) Math.sqrt((p.getX() - p.xo) * (p.getX() - p.xo) + (p.getZ() - p.zo) * (p.getZ() - p.zo));
            h.motion = LaserDrillLook.ease(h.motion, LaserDrillLook.motion((float) Math.sqrt(dyaw * dyaw + dpitch * dpitch), walked), LaserDrillLook.SWAY_EASE);
            h.lagSide = LaserDrillLook.ease(h.lagSide, LaserDrillLook.lag(dyaw), LaserDrillLook.SWAY_EASE);
            h.lagUp = LaserDrillLook.ease(h.lagUp, -LaserDrillLook.lag(dpitch), LaserDrillLook.SWAY_EASE);
            if (!h.firing) {
                stopBeam(h);
                continue;
            }
            if (anchor == null) anchor = new BeamAnchor();
            if (h.fx == null || !h.fx.isAlive()) {
                h.fx = RiftBeamFX.free(level, anchor);
                Held follow = h;
                h.fx.follow((partial, from, to) -> place(follow, ScreenClock.partialTick(partial), from, to));
            }
            Vector3 from = new Vector3(), to = new Vector3();
            place(h, 1F, from, to);
            h.fx.aim(from, to, h.rgb, LaserDrillLook.beamWidth(now, p.getId(), h.motion), 1F);
            if (h.hit.getType() == HitResult.Type.BLOCK) sparks(level, h, now);
            if (h.hum == null || h.hum.isStopped()) {
                float volume = LaserDrillLook.humVolume(LaserDrills.settings(stack).volume());
                if (volume > 0) Minecraft.getInstance().getSoundManager().play(h.hum = new DrillHum(p, h.tier, volume));
            }
        }
        for (Iterator<Map.Entry<Integer, Held>> it = HELD.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, Held> e = it.next();
            if (seen.contains(e.getKey())) continue;
            drop(e.getValue());
            it.remove();
        }
        DrillMarks.tick(level);
    }

    /** The drill in a hand (main hand first), or empty. */
    private static ItemStack held(Player p) {
        for (InteractionHand hand : InteractionHand.values()) if (p.getItemInHand(hand).getItem() instanceof LaserDrillItem) return p.getItemInHand(hand);
        return ItemStack.EMPTY;
    }

    /**
     * Where the beam runs at {@code partial} (0..1 into the tick): from a little in front of the holding hand, moved by
     * the lag, to where the look hits within range (looked up again, so the end follows the look between ticks too).
     */
    static void place(Held h, float partial, Vector3 from, Vector3 to) {
        Player p = h.player;
        Vec3 eye = p.getEyePosition(partial);
        Vec3 dir = p.getViewVector(partial);
        float yaw = p.getViewYRot(partial) * Mth.DEG_TO_RAD;
        Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
        Vec3 start = eye.add(dir.scale(0.6)).add(right.scale((h.right ? 0.3 : -0.3) + h.lagSide)).add(0, -0.2 + h.lagUp, 0);
        Vec3 end = p.level().clip(new ClipContext(eye, eye.add(dir.scale(h.range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p)).getLocation();
        from.set(start.x, start.y, start.z);
        to.set(end.x, end.y, end.z);
    }

    /** Hit point: tier dust every tick, an electric spark every other tick, a crumb of the block every third. */
    private static void sparks(ClientLevel level, Held h, long now) {
        BlockHitResult hit = h.hit;
        Vec3 at = hit.getLocation();
        Direction face = hit.getDirection();
        RandomSource r = level.getRandom();
        double x = at.x + face.getStepX() * 0.05, y = at.y + face.getStepY() * 0.05, z = at.z + face.getStepZ() * 0.05;
        level.addParticle(new DustParticleOptions(h.rgb, 0.8F), x, y, z, 0, 0, 0);
        if (now % 2 == 0)
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, x, y, z, face.getStepX() * 0.1 + (r.nextDouble() - 0.5) * 0.2,
                    face.getStepY() * 0.1 + (r.nextDouble() - 0.5) * 0.2, face.getStepZ() * 0.1 + (r.nextDouble() - 0.5) * 0.2);
        BlockPos pos = hit.getBlockPos();
        BlockState state = level.getBlockState(pos);
        if (now % 3 == 0 && !state.isAir())
            level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state), x, y, z, face.getStepX() * 0.08, 0.05, face.getStepZ() * 0.08);
    }

    /**
     * The extra ring turn of the drill {@code stack} (the item renderer asks): the spin its holder's drilling has added,
     * at this frame's partial tick; 0 when nobody holds that very stack (a drill on an armour stand or in a list).
     */
    static float extra(ItemStack stack) {
        if (HELD.isEmpty()) return 0F;
        for (Held h : HELD.values()) {
            if (h.player.getMainHandItem() != stack && h.player.getOffhandItem() != stack) continue;
            float partial = ScreenClock.partialTick(Minecraft.getInstance().getDeltaTracker().getGameTimeDeltaPartialTick(false));
            return h.lastExtra + (h.extra - h.lastExtra) * partial;
        }
        return 0F;
    }

    /** Every player holding a drill (for {@link DrillMarks}: the local player's outline, the Chaotic arcs). */
    static Iterable<Held> held() {
        return HELD.values();
    }

    /** Is this player's drill firing (the hum stops when it isn't). */
    static boolean firing(Player p) {
        Held h = HELD.get(p.getId());
        return h != null && h.player == p && h.firing;
    }

    private static void stopBeam(Held h) {
        if (h.fx != null) {
            h.fx.follow(null);
            h.fx.remove();
            h.fx = null;
        }
        if (h.hum != null) {
            h.hum.end();
            h.hum = null;
        }
    }

    private static void drop(Held h) {
        if (h != null) stopBeam(h);
    }

    /** Drops every beam and hum (level change, logout). */
    public static void clear() {
        HELD.values().forEach(DrillBeams::drop);
        HELD.clear();
        anchor = null;
        LEVEL.reset();
        DrillMarks.clear();
    }
}
