package dev.restjack.draconicascension.laserdrill.client;

import codechicken.lib.vec.Vector3;
import dev.restjack.draconicascension.lance.client.BeamAnchor;
import dev.restjack.draconicascension.laserdrill.LaserDrillAim;
import dev.restjack.draconicascension.laserdrill.LaserDrillConfig;
import dev.restjack.draconicascension.laserdrill.LaserDrillHold;
import dev.restjack.draconicascension.laserdrill.LaserDrillItem;
import dev.restjack.draconicascension.laserdrill.LaserDrillLook;
import dev.restjack.draconicascension.laserdrill.LaserDrillMath;
import dev.restjack.draconicascension.laserdrill.LaserDrillNet;
import dev.restjack.draconicascension.laserdrill.LaserDrills;
import dev.restjack.draconicascension.laserdrill.LaserModules;
import dev.restjack.draconicascension.rift.client.RiftBeamFX;
import dev.restjack.draconicascension.ui.ScreenClock;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Crystal Laser Drill beams and the held drill's state on the client (#375).
 * <p>
 * Part 1: every player in the level who is using a drill gets one Rift beam ({@link RiftBeamFX#free}, hung on the Chaos
 * Lance's {@link BeamAnchor}) from the drill's crystal (#402, {@link #place}) to where that player's look hits, in the tier
 * colour. Built from what vanilla already sends to every client (who is using which item, where they look), so no packet.
 * <p>
 * Part 5, the look: the beam is thick and anchored to the player: it is re-aimed every frame at the frame's partial tick
 * ({@link RiftBeamFX.Follow}), so it stays on the hand while walking and turning; its start lags a little behind a turn
 * and it swells while moving, then settles ({@link LaserDrillLook#lag}, {@link LaserDrillLook#beamWidth}). Sparks, tier
 * dust and crumbs of the block fly at the hit point; the Chaotic drill adds red arcs ({@link DrillMarks}). The hum
 * ({@link DrillHum}) plays while it fires. The beam is not drawn while the drill waits on a chest or machine (the server's
 * "sneak to fire" rule, {@link LaserDrillItem#usable}). #406: while the server says a player's dig is locked (sneak while
 * firing, {@link LaserDrillNet.Lock}), that player's beam ends on the lock, not where they look. For every player holding a drill this also keeps the head's spin
 * ({@link #extra}): the rings spin up while drilling and slow down after, and (#402) the forward push ({@link #push},
 * drawn by {@link DrillHand}).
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
        /** #423: the Shears module is on, so the look stops on outlines ({@link LaserDrillAim}). */
        boolean shears;
        /** Spin factor 0..1 and the extra ring turn (this tick and the last, for the frame between). */
        float spin, extra, lastExtra;
        /** Movement 0..1, the start's lag sideways and up (blocks; only for the fallback start, see {@link #place}). */
        float motion, lagSide, lagUp;
        /** #402: the forward push 0..1 (this tick and the last). */
        float push, lastPush;
        /** #402: the crystal as last drawn on this player's body (third person), from the player's feet; when (ms). */
        double crystalX, crystalY, crystalZ;
        long crystalAt = Long.MIN_VALUE;
        BlockHitResult hit;
        ItemStack stack = ItemStack.EMPTY;
        /** #406: the server's sneak lock for this player (null = not locked): the beam ends at its end, not the look. */
        @Nullable LaserDrillNet.Lock lock;

        Held(Player player) {
            this.player = player;
        }
    }

    private static final Map<Integer, Held> HELD = new HashMap<>();
    /** #406: the locks the server told about, by player id, and when (client game time). */
    private static final Map<Integer, LaserDrillNet.Lock> LOCKS = new HashMap<>();
    private static final Map<Integer, Long> LOCK_TIME = new HashMap<>();
    /** #406: a lock not heard of for this long (ticks) is forgotten; the server says it again every second. */
    static final int LOCK_STALE = 50;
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
            h.rgb = drill.beamRgb(); // the tier's colour; the Creative pink on the Creative drill (#503)
            LaserModules.Fitted fitted = LaserModules.active(stack);
            h.range = LaserDrillMath.range(LaserDrillConfig.tuning(), drill.tier, LaserDrills.settings(stack).range(), fitted.rangeBonus());
            h.shears = fitted.shears(); // #423: the beam aims as the dig does (LaserDrillAim)
            h.right = (p.getMainArm() == HumanoidArm.RIGHT) == (!using || p.getUsedItemHand() == InteractionHand.MAIN_HAND);
            Vec3 eye = p.getEyePosition();
            // #406: a locked dig: the beam ends where the server's lock digs, wherever the player looks
            h.lock = using ? lock(p.getId(), now) : null;
            if (h.lock != null) {
                Direction f = Direction.from3DDataValue(h.lock.face());
                Vec3 end = new Vec3(h.lock.x(), h.lock.y(), h.lock.z());
                h.hit = new BlockHitResult(end, f, BlockPos.containing(end.subtract(f.getStepX() * 0.5, f.getStepY() * 0.5, f.getStepZ() * 0.5)), false);
            } else
                h.hit = LaserDrillAim.clip(level, p, eye, eye.add(p.getLookAngle().scale(h.range)), h.shears);
            boolean waits = h.lock == null && h.hit.getType() == HitResult.Type.BLOCK && !p.isShiftKeyDown() && LaserDrillItem.usable(level, h.hit.getBlockPos());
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
            // #402 part 2: the forward push while firing
            h.lastPush = h.push;
            h.push = LaserDrillHold.push(h.push, h.firing);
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
                // #419: the Muffler turns it down for everyone; #420: this computer's "Laser Drill sounds" on top
                float volume = LaserDrillLook.humVolume(LaserDrillMath.muffled(LaserModules.heardHum(stack), true,
                        dev.restjack.draconicascension.LookConfig.drillSoundPercent()));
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
     * Where the beam runs at {@code partial} (0..1 into the tick): from the drill's crystal to where the look hits within
     * range (looked up again, so the end follows the look between ticks too).
     * <p>
     * #402: the start is the crystal. Seen in first person it is worked out from the hand's pose ({@link #firstPerson});
     * on a body (third person, other players) it is where the item renderer last drew the crystal
     * ({@link #drawn}). Only when neither is known (the body not drawn this moment) does it fall back to part 5's spot a
     * little in front of the hand, moved by the lag.
     */
    static void place(Held h, float partial, Vector3 from, Vector3 to) {
        Player p = h.player;
        Vec3 eye = p.getEyePosition(partial);
        Vec3 dir = p.getViewVector(partial);
        Vec3 start = firstPerson(h, partial);
        if (start == null && ScreenClock.millis() - h.crystalAt < DRAWN_MS)
            start = p.getPosition(partial).add(h.crystalX, h.crystalY, h.crystalZ);
        if (start == null) {
            float yaw = p.getViewYRot(partial) * Mth.DEG_TO_RAD;
            Vec3 right = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw));
            start = eye.add(dir.scale(0.6)).add(right.scale((h.right ? 0.3 : -0.3) + h.lagSide)).add(0, -0.2 + h.lagUp, 0);
        }
        Vec3 end = h.lock != null ? new Vec3(h.lock.x(), h.lock.y(), h.lock.z()) // #406: locked, the beam stays on the lock
                : LaserDrillAim.clip(p.level(), p, eye, eye.add(dir.scale(h.range)), h.shears).getLocation();
        from.set(start.x, start.y, start.z);
        to.set(end.x, end.y, end.z);
    }

    /** A crystal drawn on a body is used for this long (ms) after; a frame or two late is fine, it is kept from the feet. */
    static final long DRAWN_MS = 200;

    /** Is {@code p} the player the camera looks out of, in first person. */
    static boolean inFirstPerson(Player p) {
        Minecraft mc = Minecraft.getInstance();
        Camera cam = mc.gameRenderer.getMainCamera();
        return p == mc.player && !cam.isDetached() && cam.entity() == p;
    }

    /**
     * #402: the crystal of the local player's drill in first person, as a world point on the same pixel as the drawn
     * crystal (see {@link LaserDrillHold}); null when the camera is not in this player's first person.
     */
    static @Nullable Vec3 firstPerson(Held h, float partial) {
        if (!inFirstPerson(h.player) || !(h.player instanceof LocalPlayer lp)) return null;
        Minecraft mc = Minecraft.getInstance();
        Camera cam = mc.gameRenderer.getMainCamera();
        float xBob = Mth.lerp(partial, lp.xBobO, lp.xBob), yBob = Mth.lerp(partial, lp.yBobO, lp.yBob);
        double[] sway = LaserDrillHold.sway(lp.getViewXRot(partial) - xBob, lp.getViewYRot(partial) - yBob);
        double[] bob = mc.options.bobView().get() ? LaserDrillHold.viewBob(lp.avatarState().getBackwardsInterpolatedWalkDistance(partial),
                lp.avatarState().getInterpolatedBob(partial)) : LaserDrillHold.identity();
        double[] hand = LaserDrillHold.handPose(h.right, DrillHand.equip(h.right), Mth.lerp(partial, h.lastPush, h.push));
        float t = (float) ((ScreenClock.millis() % 3_600_000L) / 50.0); // the item renderer's clock (its bob)
        double[] v = LaserDrillHold.firstPerson(hand, LaserDrillHold.crystalOnItem(t), sway, bob,
                LaserDrillHold.fovScale(cam.getFov(), DrillHand.hudFov()));
        Vector3f w = cam.rotation().transform(new Vector3f((float) v[0], (float) v[1], (float) v[2]));
        return cam.position().add(w.x, w.y, w.z);
    }

    /**
     * #402: the item renderer drew a held drill's crystal at {@code x, y, z} (from the camera, world axes). Kept for the
     * player holding that very stack, from their feet, unless it is the local player's own first-person hand or a
     * screen's player doll.
     */
    static void drawn(ItemStack stack, float x, float y, float z) {
        if (HELD.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) return;
        for (Held h : HELD.values()) {
            if (h.player.getMainHandItem() != stack && h.player.getOffhandItem() != stack) continue;
            if (inFirstPerson(h.player)) return;
            float partial = ScreenClock.partialTick(mc.getDeltaTracker().getGameTimeDeltaPartialTick(false));
            Vec3 cam = mc.gameRenderer.getMainCamera().position(), feet = h.player.getPosition(partial);
            h.crystalX = cam.x + x - feet.x;
            h.crystalY = cam.y + y - feet.y;
            h.crystalZ = cam.z + z - feet.z;
            h.crystalAt = ScreenClock.millis();
            return;
        }
    }

    /** #402: the forward push of {@code p}'s drill at {@code partial} (0..1), for the first-person hand. */
    static float push(Player p, float partial) {
        Held h = HELD.get(p.getId());
        if (h == null || h.player != p) return 0F;
        return Mth.lerp(partial, h.lastPush, h.push);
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

    /** #406: the server's lock message (on or off) for a player. */
    static void receive(LaserDrillNet.Lock msg) {
        Minecraft mc = Minecraft.getInstance();
        if (!msg.on()) {
            LOCKS.remove(msg.player());
            LOCK_TIME.remove(msg.player());
            return;
        }
        LOCKS.put(msg.player(), msg);
        LOCK_TIME.put(msg.player(), mc.level == null ? 0L : ScreenClock.ticks(mc.level.getGameTime()));
    }

    /** #406: the lock of the player with this id, unless not heard of for {@link #LOCK_STALE} ticks. */
    static @Nullable LaserDrillNet.Lock lock(int player, long now) {
        LaserDrillNet.Lock l = LOCKS.get(player);
        if (l == null) return null;
        Long at = LOCK_TIME.get(player);
        if (at == null || now - at > LOCK_STALE || now < at) {
            LOCKS.remove(player);
            LOCK_TIME.remove(player);
            return null;
        }
        return l;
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
        LOCKS.clear();
        LOCK_TIME.clear();
        anchor = null;
        LEVEL.reset();
        DrillMarks.clear();
    }
}
