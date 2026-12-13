package dev.restjack.draconicascension.laserdrill.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.gadget.client.LookGeo;
import dev.restjack.draconicascension.laserdrill.LaserAreaPreview;
import dev.restjack.draconicascension.laserdrill.LaserDrillAim;
import dev.restjack.draconicascension.laserdrill.LaserDrillConfig;
import dev.restjack.draconicascension.laserdrill.LaserDrillRestore;
import dev.restjack.draconicascension.laserdrill.LaserRestore;
import dev.restjack.draconicascension.laserdrill.LaserRestoreArea;
import dev.restjack.draconicascension.ui.BoxOutline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * #469: the Restore area's box in the world, drawn next to the hole highlight (#437b). While the local player holds a
 * Laser Drill whose {@code laser_drill_restore_area} has a first corner (Area on), the box from that corner to the block
 * they aim at shows, red and cut to {@code restoreAreaMaxSide} when too wide; while its job runs, the job's box shows.
 * Which box is {@link LaserAreaPreview}; the look is {@link BoxOutline} (tier colour, {@value BoxOutline#WIDTH} px lines).
 * Client only, no packet: the component is synced with the item. Cost: one box (12 lines) a frame, one ray while only
 * the first corner is marked; nothing while the drill has no area.
 */
public final class RestoreAreaMarks {
    private RestoreAreaMarks() {}

    /** Too wide: the server would refuse this corner. */
    static final int TOO_BIG = 0xFFFF3030;

    static void render(RenderLevelStageEvent.AfterTranslucentParticles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        DrillBeams.Held me = null;
        for (DrillBeams.Held h : DrillBeams.held()) if (h.player == mc.player) me = h;
        if (me == null) return; // drawn only while the drill is held
        LaserRestore.Area area = LaserDrillRestore.area(me.stack);
        if (area == null) return;
        LaserRestore.Corner aim = null;
        if (!area.running()) {
            // the server marks with the plain aim (no Shears outlines), so the preview does too
            BlockHitResult hit = me.hit;
            if (me.shears || me.lock != null || hit == null) {
                Vec3 eye = mc.player.getEyePosition();
                hit = LaserDrillAim.clip(mc.level, mc.player, eye, eye.add(mc.player.getLookAngle().scale(me.range)), false);
            }
            if (hit.getType() == HitResult.Type.BLOCK) {
                BlockPos p = hit.getBlockPos();
                aim = new LaserRestore.Corner(p.getX(), p.getY(), p.getZ());
            }
        }
        LaserAreaPreview.Box b = LaserAreaPreview.shown(area, LaserRestoreArea.on(me.stack), mc.level.dimension().identifier().toString(), aim,
                LaserDrillConfig.areaLimits().maxSide());
        if (b == null) return;
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        double e = 0.004; // camera-relative, just outside the blocks so the lines never fight their faces
        AABB box = new AABB(b.minX() - cam.x - e, b.minY() - cam.y - e, b.minZ() - cam.z - e,
                b.maxX() + 1 - cam.x + e, b.maxY() + 1 - cam.y + e, b.maxZ() + 1 - cam.z + e);
        int argb = b.tooBig() ? TOO_BIG : BoxOutline.colour(me.tier);
        PoseStack pose = event.getPoseStack();
        MultiBufferSource.BufferSource source = mc.renderBuffers().bufferSource();
        VertexConsumer vc = source.getBuffer(RenderTypes.lines());
        LookGeo.lineBox(vc, pose.last(), box, argb, BoxOutline.WIDTH);
        source.endBatch(RenderTypes.lines());
    }
}
