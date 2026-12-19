package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.CreativeLook;
import dev.restjack.draconicascension.ui.ScreenClock;
import codechicken.lib.colour.Colour;
import codechicken.lib.math.MathHelper;
import codechicken.lib.render.CCModel;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.model.OBJParser;
import codechicken.lib.render.pipeline.attribute.NormalAttribute;
import codechicken.lib.vec.Matrix4;
import codechicken.lib.vec.Vector3;
import codechicken.lib.vec.Vertex5;
import com.brandon3055.brandonscore.api.TimeKeeper;
import com.brandon3055.draconicevolution.client.render.DEModelEmission;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.LookConfig;
import dev.restjack.draconicascension.client.CachedGeo;
import dev.restjack.draconicascension.client.LongKeyCache;
import dev.restjack.draconicascension.client.MeshWinding;
import dev.restjack.draconicascension.client.RenderLod;
import dev.restjack.draconicascension.client.SteelDraw;
import dev.restjack.draconicascension.compactcore.CompactCoreLogic;
import dev.restjack.draconicascension.compactcore.CompactCoreTile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;

/**
 * Compact Energy Core "mini core" (owner 2026-11-28, on top of mockup C2): above the slab (baked model) a small energy
 * core, sized by the fill (dim and small when empty), circled by no ring (Drake, #116), one (Wyvern), two (Draconic)
 * or three (Chaotic) like stabilizer rings. Chaotic is orange, the others cyan. The fill comes from the synced tile energy.
 * <p>
 * DA's own art since the #70 leftovers (tools/make_de_leftover_art.py): a plain sphere mesh with a pale plasma texture,
 * and a see-through swirl shell around it, both tinted here. It used to be Draconic's core model, textures and swirl
 * shader. The two layers (inner sphere, then the shell) keep Draconic's core idea. Since job 21 (R1) both are built
 * once and placed through the pose, each taking its colour as a tint. The shell is left out past
 * {@link RenderLod#CORE_SHELL} blocks.
 * <p>
 * #425 (200 empty cores cost about 15 ms a frame): each core wrote about 3,200 vertices on the CPU every frame (the two
 * 288-quad spheres and up to three 128-quad rings). The inner sphere and the rings are solid, so they now go to the GPU
 * steel draw ({@link dev.restjack.draconicascension.client.SteelDraw}, #359): built once, placed by the pose each frame.
 * The inner sphere keeps its per-frame tint and light (in the part's uniform block); the rings are kept for a steady
 * core ({@link CompactCoreLogic#steadyLook}). Only the see-through shell is still written each frame. Same look: same vertices, colours,
 * light and pose; with "GPU steel" off, outside the level or with a shader pack, the old path draws them.
 * <p>
 * #441 (owner picked mockup E): the inner texture is a nebula swirl (two soft spiral arms, thin bright filaments, star
 * specks; still pale and tinted here) and the sphere turns at half the old speed ({@link CompactCoreLogic#innerSpin}).
 * <p>
 * #468: the poses used to scale by -radius. That mirrors the sphere and turns its winding round, and the inner sphere's
 * render type culls back faces (on the GPU steel draw too), so the near half was culled and the player saw the inside of
 * the far half. Now the mesh is placed through its centre once at load ({@link #throughCentre}) and the poses scale by
 * +radius: every corner and its texture land where the -radius pose put them (the look of the #441 mockup, which drew
 * the outside), but the outside faces the camera. The face normals no longer come from the first edge, which has no
 * length on the pole quads.
 * <p>
 * #596 (200 Creative cores, held half full, cost about 13 ms a frame): a filling or draining core now keeps its rings
 * too, one mesh per look, ring and exact radius ({@link CompactCoreLogic#ringKey}, in a {@link LongKeyCache}): the
 * radius only changes when the synced fill does (one of 16 steps, at most every 10 ticks), and cores at the same fill
 * (every Creative core) share them. So in the level every core's inner sphere and rings are parts of the frame's shared
 * GPU steel draw, with no ring vertex written on the CPU. Same look: the same {@link LookGeo#band} vertices and pose as
 * the per-frame rings. The matrices are worked out in {@link #submit} from the state's numbers into this renderer's own
 * matrices (the same CCL maths and values as before), so a frame makes no matrix, pose stack or quaternion. The
 * see-through shell stays as it was (written each frame): on the card its quads would no longer be sorted with the
 * other see-through quads, which is not the same look ("GPU glass" puts it there, to compare). "Kept rings"
 * ({@link LookConfig#coreKeptRings}) off gives the old rings (kept only for a steady core).
 * <p>
 * #596 follow-up (owner: "Yes to both"): "GPU shell" ({@link LookConfig#coreGpuShell}, off by default) puts the shell on
 * the GPU glass draw too, as #431 did for the Solar Crystal's glass: the one captured shell mesh, placed by the same pose
 * and drawn with the core's tint and full light from the part's uniform block ({@link CachedGeo#submitTinted} with glass
 * on the card). Its quads then keep their order and draw after the other see-through features, farthest core first, so
 * where it overlaps glass, other shells or Solar glass the order can differ; the owner turns it on after a look check.
 * Past {@link RenderLod#CORE_SHELL} blocks the shell is still left out. Off, the shell is drawn exactly as before.
 */
public class CoreRenderer implements BlockEntityRenderer<CompactCoreTile, CoreRenderer.State> {
    private static final float ORB_Y = 0.66F;
    private static final RenderType INNER = RenderTypes.entitySolid(id("textures/block/compact_core_inner.png"));
    private static final RenderType OUTER = RenderTypes.entityTranslucentEmissive(id("textures/block/compact_core_shell.png"));
    /** Shell tint (ARGB): pale cyan, or warm orange for Chaotic. */
    private static final int SHELL = 0xFF8AE6FF, SHELL_CHAOTIC = 0xFFFFB866, SHELL_CREATIVE = 0xFF000000 | CreativeLook.LITE;
    private static final int FULL_BRIGHT = 0xF000F0;
    /** The inner sphere's and the shell's turning axes (were made and normalised each frame; the same values). */
    private static final Vector3 INNER_AXIS = new Vector3(0F, 1F, 0.5F).normalize(), SHELL_AXIS = new Vector3(0F, -1F, -0.5F).normalize();
    /** The rings' leans (were new arrays each frame). */
    private static final float[] LEAN_X = {0, 0.35F, -0.2F}, LEAN_Z = {0, 0.1F, 0.35F};
    /** #596: rings kept (every look, ring and fill in view), and how long (ticks) an unused one stays once the table is full. */
    static final int RING_CACHE = 384, RING_STALE_TICKS = 100;
    private static CCModel model;
    private CachedGeo innerGeo, shellGeo;
    /**
     * #425: the rings of a steady core (empty or full), built once per look, ring and radius
     * ({@link CompactCoreLogic#ringKey}). #596: also those of a filling or draining core (one per synced fill), so the
     * table is bounded: a ring not drawn for {@link #RING_STALE_TICKS} ticks makes room (its GPU mesh freed), and with
     * no room a ring is drawn the old way that frame.
     */
    private final LongKeyCache<CachedGeo> ringGeo = new LongKeyCache<>(RING_CACHE, RING_STALE_TICKS, g -> SteelDraw.forget(g.frame()));
    /** Render thread scratch for {@link #submit}: the CCL matrix and its float copy, and the rings' turn. */
    private final Matrix4 ccl = new Matrix4();
    private final Matrix4f placed = new Matrix4f();
    private final Quaternionf turn = new Quaternionf();

    public CoreRenderer(BlockEntityRendererProvider.Context context) {}

    private static CCModel model() {
        if (model == null) {
            CCModel m = CCModel.combine(new OBJParser(id("models/block/compact_core_sphere.obj"))
                    .quads().ignoreMtl().parse().values());
            throughCentre(m);
            model = m;
        }
        return model;
    }

    /**
     * #468: each face placed through the centre and turned round ({@link MeshWinding#throughCentre}), with its normal from
     * every edge ({@link MeshWinding#faceNormal}; CCL's {@code computeNormals} gave the top pole quads none). Drawn at
     * +radius this is the old -radius sphere, still wound counter-clockwise from outside.
     */
    private static void throughCentre(CCModel m) {
        int vp = m.vp;
        int[] order = MeshWinding.reversed(vp);
        Vertex5[] in = m.verts, out = new Vertex5[in.length];
        Vector3[] normals = m.getOrAllocate(NormalAttribute.attributeKey);
        double[][] corners = new double[vp][];
        for (int k = 0; k + vp <= in.length; k += vp) {
            for (int i = 0; i < vp; i++) {
                Vertex5 v = in[k + order[i]].copy();
                v.vec = new Vector3(-v.vec.x, -v.vec.y, -v.vec.z);
                out[k + i] = v;
                corners[i] = new double[]{v.vec.x, v.vec.y, v.vec.z};
            }
            double[] n = MeshWinding.faceNormal(corners);
            for (int i = 0; i < vp; i++) normals[k + i] = new Vector3(n[0], n[1], n[2]);
        }
        m.verts = out;
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(DraconicAscension.MODID, path);
    }

    public static class State extends BlockEntityRenderState {
        int tier;
        /** #503: the look index: the tier, or {@link CreativeLook#LOOK} on the Creative core (still Chaotic numbers). */
        int look;
        float fill, time, radius;
        /** #596: the orb's height and turn (degrees), from which {@link #submit} places the sphere and shell */
        double y;
        float rotation;
        int innerColour, innerLight, shellColour;
        /** false past the shell's LOD distance */
        boolean shell;
        /** #425: empty or full ({@link CompactCoreLogic#steadyLook}) */
        boolean steady;
        /** #596: the rings come from {@link #ringGeo} (a steady core, or "Kept rings" on) */
        boolean keepRings;
        /** #596: the client tick, for the kept rings' last use */
        long tick;
        /** #596 follow-up: the shell from GPU buffers ("GPU shell", {@link LookConfig#coreGpuShell}) */
        boolean shellOnCard;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(CompactCoreTile tile, State s, float partialTicks, Vec3 cameraPosition, ModelFeatureRenderer.CrumblingOverlay breakProgress) {
        BlockEntityRenderer.super.extractRenderState(tile, s, partialTicks, cameraPosition, breakProgress);
        long max = tile.energy.getMaxOPStored();
        s.fill = max <= 0 ? 0 : (float) Math.min(1, (double) tile.energy.getOPStored() / max);
        s.tier = tile.tier();
        s.look = CreativeLook.look(tile.creative(), s.tier);
        s.time = ScreenClock.ticks(TimeKeeper.getClientTick()) + partialTicks;
        s.radius = 0.10F + 0.14F * s.fill;
        s.steady = CompactCoreLogic.steadyLook(s.fill);
        s.keepRings = s.steady || LookConfig.coreKeptRings();
        s.tick = ScreenClock.ticks(TimeKeeper.getClientTick()); // frozen in a screen export (no ring then goes stale)
        var player = Minecraft.getInstance().player;
        double d = 0;
        if (player != null) { // player.distanceToSqr(pos.getCenter()), without the Vec3
            var pos = tile.getBlockPos();
            double dx = player.getX() - (pos.getX() + 0.5), dy = player.getY() - (pos.getY() + 0.5), dz = player.getZ() - (pos.getZ() + 0.5);
            d = dx * dx + dy * dy + dz * dz;
        }
        extractCore(s, RenderLod.within(d, RenderLod.CORE_SHELL));
    }

    /**
     * The mini core (inner sphere + swirl shell) at the orb's place, like Draconic's energy core at a tiny scale.
     * The geometry is the cached sphere; this works out how it is lit this frame (where it goes: {@link #place}).
     */
    private void extractCore(State s, boolean shell) {
        s.rotation = CompactCoreLogic.innerSpin(s.time);
        s.y = ORB_Y + Math.sin(s.time * 0.075) * 0.02;
        boolean chaotic = s.tier >= CompactCoreLogic.CHAOTIC;
        // inner sphere: dim when empty, Draconic's pulsing brightness when it holds power
        int pulse = (int) Math.abs(Math.sin(s.time / 100F) * 100F);
        float lit = 0.25F + 0.75F * s.fill;
        boolean creative = s.look == CreativeLook.LOOK;
        int inner = creative ? CreativeLook.RGB : chaotic ? 0xFF8020 : 0x30C8FF; // #503: the Creative pink
        int rgba = Colour.packRGBA(channel(inner, 16) * lit, channel(inner, 8) * lit, channel(inner, 0) * lit, 1F);
        s.innerColour = (rgba & 0xFF) << 24 | rgba >>> 8; // CCL's RRGGBBAA as the ARGB DEModelEmission wrote
        s.innerLight = 140 + pulse;
        if (innerGeo == null) innerGeo = capture(INNER, 0xFFFFFFFF);
        s.shell = shell;
        if (!shell) return;
        // swirl shell: DA's see-through swirl texture in the tier's shell colour, turning the other way
        s.shellColour = creative ? SHELL_CREATIVE : chaotic ? SHELL_CHAOTIC : SHELL;
        if (shellGeo == null) shellGeo = capture(OUTER, 0xFFFFFFFF);
        s.shellOnCard = LookConfig.coreGpuShell();
    }

    /**
     * The sphere's (or shell's) matrix: the CCL maths the old extraction ran on a new {@code Matrix4(new PoseStack())}
     * (an identity), now on this renderer's own matrices. #468: scaled by + (the mesh is placed through its centre).
     */
    private Matrix4f place(double y, double scale, float degrees, Vector3 axis) {
        ccl.setIdentity();
        ccl.translate(0.5, y, 0.5);
        ccl.scale(scale, scale, scale);
        ccl.rotate(degrees * MathHelper.torad, axis);
        return CachedGeo.toMatrix4f(ccl, placed);
    }

    /** The sphere once, in its own space (colour and light are replaced at submit time). */
    private static CachedGeo capture(RenderType type, int baseColour) {
        return CachedGeo.capture(buffers -> {
            CCRenderState ccrs = CCRenderState.instance();
            ccrs.reset();
            ccrs.overlay = OverlayTexture.NO_OVERLAY;
            if (baseColour != -1) ccrs.baseColour = baseColour;
            ccrs.bind(type, buffers);
            DEModelEmission.render(model(), ccrs, new Matrix4());
            ccrs.reset();
        });
    }

    /** One colour channel as 0-1 (was a new array a frame). */
    private static float channel(int colour, int shift) {
        return ((colour >> shift) & 0xFF) / 255F;
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (innerGeo != null) {
            pose.pushPose();
            pose.mulPose(place(s.y, s.radius, s.rotation, INNER_AXIS));
            innerGeo.submitTinted(pose, collector, s.innerColour, s.innerLight);
            pose.popPose();
        }
        if (shellGeo != null && s.shell) {
            pose.pushPose();
            pose.mulPose(place(s.y, s.radius * 1.08, s.rotation * 0.5F, SHELL_AXIS)); // the shell draws both sides
            shellGeo.submitTinted(pose, collector, s.shellColour, FULL_BRIGHT, s.shellOnCard); // #596 follow-up: "GPU shell"
            pose.popPose();
        }
        int look = s.look, lite = LookGeo.LITE[look]; // the look index (0 Drake .. 3 Chaotic, 4 Creative #503)
        float r = s.radius, t = s.time;
        pose.pushPose();
        pose.translate(0.5F, ORB_Y + (float) Math.sin(t * 0.075) * 0.02F, 0.5F);
        // stabilizer-style rings: flat, then leaning either way, alternate spin; silver / tier light
        for (int k = 0; k < CompactCoreLogic.rings(s.tier); k++) {
            float rr = r + 0.08F + k * 0.05F, spin = t * (0.05F + k * 0.025F) * (k % 2 == 0 ? 1 : -1);
            int col = k % 2 == 0 ? LookGeo.SILVER : lite;
            pose.pushPose();
            pose.mulPose(turn.rotationX(LEAN_X[k])); // Axis.XP / ZP / YP.rotation, without a new quaternion each
            pose.mulPose(turn.rotationZ(LEAN_Z[k]));
            pose.mulPose(turn.rotationY(spin));
            CachedGeo ring = s.keepRings ? ring(look, k, rr, col, s.tick) : null;
            if (ring != null) CachedGeo.submit(pose, collector, ring.frame(), null);
            else collector.submitCustomGeometry(pose, LookGeo.METAL, (p, vc) -> LookGeo.band(vc, p, rr, RING_W, RING_H, 0xFF000000 | col, LookGeo.FULL_BRIGHT));
            pose.popPose();
        }
        pose.popPose();
    }

    /** Ring band width and half height. */
    private static final float RING_W = 0.018F, RING_H = 0.006F;

    /**
     * The ring, captured once in its own space (the same {@link LookGeo#band} call, through no pose); null when the table
     * has no room (then the caller draws it the old way).
     */
    private CachedGeo ring(int look, int k, float rr, int col, long tick) {
        long key = CompactCoreLogic.ringKey(look, k, rr);
        CachedGeo g = ringGeo.get(key, tick);
        if (g != null || !ringGeo.room(tick)) return g;
        g = CachedGeo.capture(buffers -> LookGeo.band(buffers.getBuffer(LookGeo.METAL), new PoseStack().last(), rr, RING_W, RING_H,
                0xFF000000 | col, LookGeo.FULL_BRIGHT));
        ringGeo.put(key, g, tick);
        return g;
    }

    @Override
    public AABB getRenderBoundingBox(CompactCoreTile tile) {
        return new AABB(tile.getBlockPos());
    }
}
