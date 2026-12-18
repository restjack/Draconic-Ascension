package dev.restjack.draconicascension.quarry.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.client.LineGeo;
import dev.restjack.draconicascension.quarry.Quarries;
import dev.restjack.draconicascension.quarry.QuarryControllerBlock;
import dev.restjack.draconicascension.quarry.QuarryGhostParts;
import dev.restjack.draconicascension.quarry.QuarryTile;
import dev.restjack.draconicascension.ui.BoxOutline;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

import java.util.HashMap;
import java.util.Map;

/**
 * #578: the build helper on the client ({@link QuarryGhostParts}): a see-through box on each spot of an unformed
 * quarry's multiblock, green where the right part is, red where it is missing or another block is in the way. Shown for
 * {@value QuarryGhostParts#SHOW_TICKS} ticks after using the controller, and while holding a quarry part near it. Cost:
 * nine small boxes a quarry, only for unformed controllers the client ticks; nothing while none shows.
 */
final class QuarryGhost {
    private QuarryGhost() {}

    static final int GOOD = 0xFF50E070, BAD = 0xFFFF4848, FACE_ALPHA = 0x30;

    /** An unformed controller the client ticks: when it was last seen and when it was last used ({@link Long#MIN_VALUE}: not). */
    private static final class Seen {
        long seen, used = Long.MIN_VALUE;
    }

    private static final Map<BlockPos, Seen> ALL = new HashMap<>();
    private static ClientLevel level;

    private static long now(ClientLevel l) {
        return dev.restjack.draconicascension.ui.ScreenClock.ticks(l.getGameTime());
    }

    /** The controller ticked on the client: kept while not formed, dropped once formed. */
    static void seen(QuarryTile t) {
        if (!(t.getLevel() instanceof ClientLevel l)) return;
        if (l != level) {
            ALL.clear();
            level = l;
        }
        if (t.isFormed()) {
            ALL.remove(t.getBlockPos());
            return;
        }
        ALL.computeIfAbsent(t.getBlockPos().immutable(), p -> new Seen()).seen = now(l);
    }

    /** The player used the unformed controller (or a part of it): show its outline for a while. */
    static void used(QuarryTile t) {
        if (!(t.getLevel() instanceof ClientLevel l) || t.isFormed()) return;
        seen(t);
        Seen s = ALL.get(t.getBlockPos());
        if (s != null) s.used = now(l);
    }

    static void clear() {
        ALL.clear();
        level = null;
    }

    /** A Quarry Casing, a Quarry Crystal or a Quarry Controller in either hand. */
    static boolean holdingPart(Player p) {
        for (InteractionHand h : InteractionHand.values()) {
            ItemStack s = p.getItemInHand(h);
            if (s.is(Quarries.CASING_ITEM.get()) || s.is(Quarries.CRYSTAL_ITEM.get())) return true;
            if (s.getItem() instanceof BlockItem b && b.getBlock() instanceof QuarryControllerBlock) return true;
        }
        return false;
    }

    static void render(RenderLevelStageEvent.AfterTranslucentParticles event) {
        if (ALL.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.level != level) {
            clear();
            return;
        }
        long now = now(mc.level);
        ALL.values().removeIf(s -> now - s.seen > 40 || now < s.seen); // not ticking here any more
        if (ALL.isEmpty()) return;
        boolean holding = holdingPart(mc.player);
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        PoseStack.Pose pose = event.getPoseStack().last();
        MultiBufferSource.BufferSource source = mc.renderBuffers().bufferSource();
        VertexConsumer faces = null, lines = null;
        boolean any = false;
        double range = QuarryGhostParts.HOLD_RANGE * QuarryGhostParts.HOLD_RANGE;
        for (Map.Entry<BlockPos, Seen> e : ALL.entrySet()) {
            BlockPos c = e.getKey();
            boolean show = QuarryGhostParts.showing(e.getValue().used, now) || holding && mc.player.distanceToSqr(c.getCenter()) <= range;
            if (!show) continue;
            if (faces == null) faces = source.getBuffer(RenderTypes.debugQuads());
            for (QuarryGhostParts.Spot s : QuarryGhostParts.SPOTS) {
                BlockPos p = c.offset(s.dx(), s.dy(), s.dz());
                BlockState st = mc.level.getBlockState(p);
                boolean right = st.is(s.crystal() ? Quarries.CRYSTAL.get() : Quarries.CASING.get());
                int argb = right ? GOOD : BAD;
                float in = right ? 0.02F : 0.12F; // a missing part: a smaller box, easier to see from outside
                box(faces, pose, p, cam, in, FACE_ALPHA << 24 | (argb & 0xFFFFFF));
                any = true;
            }
        }
        if (!any) return;
        source.endBatch(RenderTypes.debugQuads());
        lines = source.getBuffer(RenderTypes.lines());
        for (Map.Entry<BlockPos, Seen> e : ALL.entrySet()) {
            BlockPos c = e.getKey();
            boolean show = QuarryGhostParts.showing(e.getValue().used, now) || holding && mc.player.distanceToSqr(c.getCenter()) <= range;
            if (!show) continue;
            for (QuarryGhostParts.Spot s : QuarryGhostParts.SPOTS) {
                BlockPos p = c.offset(s.dx(), s.dy(), s.dz());
                boolean right = mc.level.getBlockState(p).is(s.crystal() ? Quarries.CRYSTAL.get() : Quarries.CASING.get());
                edges(lines, pose, p, cam, right ? 0.02F : 0.12F, right ? GOOD : BAD);
            }
        }
        source.endBatch(RenderTypes.lines());
    }

    /** A block's box, {@code in} smaller on each side, its six faces both ways. */
    private static void box(VertexConsumer vc, PoseStack.Pose p, BlockPos b, Vec3 cam, float in, int c) {
        float x0 = (float) (b.getX() - cam.x) + in, y0 = (float) (b.getY() - cam.y) + in, z0 = (float) (b.getZ() - cam.z) + in;
        float x1 = x0 + 1 - 2 * in, y1 = y0 + 1 - 2 * in, z1 = z0 + 1 - 2 * in;
        quad(vc, p, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, c);
        quad(vc, p, x0, y1, z0, x0, y1, z1, x1, y1, z1, x1, y1, z0, c);
        quad(vc, p, x0, y0, z0, x0, y1, z0, x1, y1, z0, x1, y0, z0, c);
        quad(vc, p, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, c);
        quad(vc, p, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, c);
        quad(vc, p, x1, y0, z0, x1, y1, z0, x1, y1, z1, x1, y0, z1, c);
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose p, float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz,
                             float dx, float dy, float dz, int c) {
        vc.addVertex(p, ax, ay, az).setColor(c);
        vc.addVertex(p, bx, by, bz).setColor(c);
        vc.addVertex(p, cx, cy, cz).setColor(c);
        vc.addVertex(p, dx, dy, dz).setColor(c);
        vc.addVertex(p, dx, dy, dz).setColor(c);
        vc.addVertex(p, cx, cy, cz).setColor(c);
        vc.addVertex(p, bx, by, bz).setColor(c);
        vc.addVertex(p, ax, ay, az).setColor(c);
    }

    /** The box's twelve edges. */
    private static void edges(VertexConsumer vc, PoseStack.Pose p, BlockPos b, Vec3 cam, float in, int c) {
        float x0 = (float) (b.getX() - cam.x) + in, y0 = (float) (b.getY() - cam.y) + in, z0 = (float) (b.getZ() - cam.z) + in;
        float x1 = x0 + 1 - 2 * in, y1 = y0 + 1 - 2 * in, z1 = z0 + 1 - 2 * in, w = BoxOutline.WIDTH;
        for (float y : new float[]{y0, y1}) {
            LineGeo.line(vc, p, x0, y, z0, x1, y, z0, c, w);
            LineGeo.line(vc, p, x0, y, z1, x1, y, z1, c, w);
            LineGeo.line(vc, p, x0, y, z0, x0, y, z1, c, w);
            LineGeo.line(vc, p, x1, y, z0, x1, y, z1, c, w);
        }
        for (float x : new float[]{x0, x1})
            for (float z : new float[]{z0, z1}) LineGeo.line(vc, p, x, y0, z, x, y1, z, c, w);
    }
}
