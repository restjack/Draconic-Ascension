package dev.restjack.draconicascension.laserdrill.client;

import codechicken.lib.vec.Vector3;
import dev.restjack.draconicascension.lance.client.BeamAnchor;
import dev.restjack.draconicascension.laserdrill.LaserDrillConfig;
import dev.restjack.draconicascension.laserdrill.LaserDrillItem;
import dev.restjack.draconicascension.laserdrill.LaserDrillMath;
import dev.restjack.draconicascension.rift.client.RiftBeamFX;
import dev.restjack.draconicascension.ui.TierColours;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.Map;
import java.util.Set;

/**
 * Crystal Laser Drill beams on the client (#375 part 1): every player in the level who is using a drill gets one Rift
 * beam ({@link RiftBeamFX#free}, hung on the Chaos Lance's {@link BeamAnchor}) from a little in front of the holding
 * hand to where that player's look hits, up to the tier's range, in the tier colour, with a slight width wobble. Built
 * from what vanilla already sends to every client (who is using which item, where they look), so no packet. Re-aimed
 * every client tick; dropped when the player stops or the level changes. The thick player-anchored beam is part 5.
 */
public final class DrillBeams {
    private DrillBeams() {}

    /** Beam half-width (the Chaos Lance's flash is 0.08). */
    static final float WIDTH = 0.06F;

    private static final Map<Integer, RiftBeamFX<BeamAnchor>> BEAMS = new HashMap<>();
    private static BeamAnchor anchor;
    private static ClientLevel anchorLevel;

    static void tick() {
        ClientLevel level = Minecraft.getInstance().level;
        if (level != anchorLevel) {
            clear();
            if (level == null) return;
            anchorLevel = level;
        }
        Set<Integer> seen = new HashSet<>();
        for (Player p : level.players()) {
            if (!p.isUsingItem() || !(p.getUseItem().getItem() instanceof LaserDrillItem drill)) continue;
            seen.add(p.getId());
            if (anchor == null) anchor = new BeamAnchor();
            RiftBeamFX<BeamAnchor> fx = BEAMS.get(p.getId());
            if (fx == null || !fx.isAlive()) {
                fx = RiftBeamFX.free(level, anchor);
                BEAMS.put(p.getId(), fx);
            }
            Vec3 eye = p.getEyePosition();
            Vec3 dir = p.getLookAngle();
            Vec3 to = eye.add(dir.scale(LaserDrillMath.range(LaserDrillConfig.tuning(), drill.tier,
                    dev.restjack.draconicascension.laserdrill.LaserDrills.settings(p.getUseItem()).range(),
                    dev.restjack.draconicascension.laserdrill.LaserModules.fitted(p.getUseItem()).rangeBonus())));
            BlockHitResult hit = level.clip(new ClipContext(eye, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            Vec3 end = hit.getLocation();
            boolean right = (p.getMainArm() == HumanoidArm.RIGHT) == (p.getUsedItemHand() == InteractionHand.MAIN_HAND);
            float yaw = p.getYRot() * Mth.DEG_TO_RAD;
            Vec3 side = new Vec3(-Mth.cos(yaw), 0, -Mth.sin(yaw)).scale(right ? 0.3 : -0.3);
            Vec3 start = eye.add(dir.scale(0.6)).add(side).add(0, -0.2, 0);
            float wobble = 1F + 0.15F * Mth.sin((dev.restjack.draconicascension.ui.ScreenClock.ticks(level.getGameTime()) + p.getId()) * 0.9F);
            fx.aim(new Vector3(start.x, start.y, start.z), new Vector3(end.x, end.y, end.z), TierColours.rgb(drill.tier), WIDTH * wobble, 1F);
        }
        for (Iterator<Map.Entry<Integer, RiftBeamFX<BeamAnchor>>> it = BEAMS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Integer, RiftBeamFX<BeamAnchor>> e = it.next();
            if (seen.contains(e.getKey())) continue;
            e.getValue().remove();
            it.remove();
        }
    }

    /** Drops every beam (level change, logout). */
    public static void clear() {
        BEAMS.values().forEach(RiftBeamFX::remove);
        BEAMS.clear();
        anchor = null;
        anchorLevel = null;
    }
}
