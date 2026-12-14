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
import com.mojang.math.Axis;
import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.client.CachedGeo;
import dev.restjack.draconicascension.client.MeshWinding;
import dev.restjack.draconicascension.client.RenderLod;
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

import java.util.HashMap;
import java.util.Map;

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
 */
public class CoreRenderer implements BlockEntityRenderer<CompactCoreTile, CoreRenderer.State> {
    private static final float ORB_Y = 0.66F;
    private static final RenderType INNER = RenderTypes.entitySolid(id("textures/block/compact_core_inner.png"));
    private static final RenderType OUTER = RenderTypes.entityTranslucentEmissive(id("textures/block/compact_core_shell.png"));
    /** Shell tint (ARGB): pale cyan, or warm orange for Chaotic. */
    private static final int SHELL = 0xFF8AE6FF, SHELL_CHAOTIC = 0xFFFFB866, SHELL_CREATIVE = 0xFF000000 | CreativeLook.LITE;
    private static final int FULL_BRIGHT = 0xF000F0;
    private static CCModel model;
    private CachedGeo innerGeo, shellGeo;
    /**
     * #425: the rings of a steady core (empty or full, so their size never changes), built once per look, ring and
     * radius ({@link CompactCoreLogic#ringKey}); at most 5 looks (#503: Creative) x 3 rings x 2 sizes. A core that is filling or draining keeps the
     * per-frame rings, so no new mesh is made each tick.
     */
    private final Map<Long, CachedGeo> ringGeo = new HashMap<>();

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
        Matrix4f innerMat, shellMat;
        int innerColour, innerLight, shellColour;
        /** false past the shell's LOD distance */
        boolean shell;
        /** #425: empty or full ({@link CompactCoreLogic#steadyLook}) */
        boolean steady;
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
        var player = Minecraft.getInstance().player;
        double d = player == null ? 0 : player.distanceToSqr(tile.getBlockPos().getCenter());
        extractCore(s, RenderLod.within(d, RenderLod.CORE_SHELL));
    }

    /**
     * The mini core (inner sphere + swirl shell) at the orb's place, like Draconic's energy core at a tiny scale.
     * The geometry is the cached sphere; this works out where it goes and how it is lit this frame.
     */
    private void extractCore(State s, boolean shell) {
        float rotation = CompactCoreLogic.innerSpin(s.time);
        double y = ORB_Y + Math.sin(s.time * 0.075) * 0.02;
        boolean chaotic = s.tier >= CompactCoreLogic.CHAOTIC;
        // inner sphere: dim when empty, Draconic's pulsing brightness when it holds power
        int pulse = (int) Math.abs(Math.sin(s.time / 100F) * 100F);
        float lit = 0.25F + 0.75F * s.fill;
        boolean creative = s.look == CreativeLook.LOOK;
        float[] inner = unpack(creative ? CreativeLook.RGB : chaotic ? 0xFF8020 : 0x30C8FF); // #503: the Creative pink
        int rgba = Colour.packRGBA(inner[0] * lit, inner[1] * lit, inner[2] * lit, 1F);
        s.innerColour = (rgba & 0xFF) << 24 | rgba >>> 8; // CCL's RRGGBBAA as the ARGB DEModelEmission wrote
        s.innerLight = 140 + pulse;
        Matrix4 core = new Matrix4(new PoseStack());
        core.translate(0.5, y, 0.5);
        core.scale(s.radius, s.radius, s.radius); // #468: + (the mesh is placed through its centre)
        core.rotate(rotation * MathHelper.torad, new Vector3(0F, 1F, 0.5F).normalize());
        s.innerMat = core.toMatrix4f();
        if (innerGeo == null) innerGeo = capture(INNER, 0xFFFFFFFF);
        s.shell = shell;
        if (!shell) return;
        // swirl shell: DA's see-through swirl texture in the tier's shell colour, turning the other way
        s.shellColour = creative ? SHELL_CREATIVE : chaotic ? SHELL_CHAOTIC : SHELL;
        Matrix4 mat = new Matrix4(new PoseStack());
        mat.translate(0.5, y, 0.5);
        double r = s.radius * 1.08;
        mat.scale(r, r, r); // #468: + as the inner sphere (same places; the shell draws both sides)
        mat.rotate(rotation * 0.5F * MathHelper.torad, new Vector3(0F, -1F, -0.5F).normalize());
        s.shellMat = mat.toMatrix4f();
        if (shellGeo == null) shellGeo = capture(OUTER, 0xFFFFFFFF);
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

    private static float[] unpack(int colour) {
        return new float[]{((colour >> 16) & 0xFF) / 255F, ((colour >> 8) & 0xFF) / 255F, (colour & 0xFF) / 255F};
    }

    @Override
    public void submit(State s, PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera) {
        if (innerGeo != null && s.innerMat != null) {
            pose.pushPose();
            pose.mulPose(s.innerMat);
            innerGeo.submitTinted(pose, collector, s.innerColour, s.innerLight);
            pose.popPose();
        }
        if (shellGeo != null && s.shell && s.shellMat != null) {
            pose.pushPose();
            pose.mulPose(s.shellMat);
            shellGeo.submitTinted(pose, collector, s.shellColour, FULL_BRIGHT);
            pose.popPose();
        }
        int look = s.look, lite = LookGeo.LITE[look]; // the look index (0 Drake .. 3 Chaotic, 4 Creative #503)
        float r = s.radius, t = s.time;
        pose.pushPose();
        pose.translate(0.5F, ORB_Y + (float) Math.sin(t * 0.075) * 0.02F, 0.5F);
        // stabilizer-style rings: flat, then leaning either way, alternate spin; silver / tier light
        float[] leanX = {0, 0.35F, -0.2F}, leanZ = {0, 0.1F, 0.35F};
        for (int k = 0; k < CompactCoreLogic.rings(s.tier); k++) {
            float rr = r + 0.08F + k * 0.05F, spin = t * (0.05F + k * 0.025F) * (k % 2 == 0 ? 1 : -1);
            int col = k % 2 == 0 ? LookGeo.SILVER : lite;
            pose.pushPose();
            pose.mulPose(Axis.XP.rotation(leanX[k]));
            pose.mulPose(Axis.ZP.rotation(leanZ[k]));
            pose.mulPose(Axis.YP.rotation(spin));
            CachedGeo ring = s.steady ? ring(look, k, rr, col) : null;
            if (ring != null) CachedGeo.submit(pose, collector, ring.frame(), null);
            else collector.submitCustomGeometry(pose, LookGeo.METAL, (p, vc) -> LookGeo.band(vc, p, rr, RING_W, RING_H, 0xFF000000 | col, LookGeo.FULL_BRIGHT));
            pose.popPose();
        }
        pose.popPose();
    }

    /** Ring band width and half height. */
    private static final float RING_W = 0.018F, RING_H = 0.006F;

    /** The ring, captured once in its own space (the same {@link LookGeo#band} call, through no pose). */
    private CachedGeo ring(int look, int k, float rr, int col) {
        return ringGeo.computeIfAbsent(CompactCoreLogic.ringKey(look, k, rr), key -> CachedGeo.capture(buffers -> LookGeo.band(buffers.getBuffer(LookGeo.METAL),
                new PoseStack().last(), rr, RING_W, RING_H, 0xFF000000 | col, LookGeo.FULL_BRIGHT)));
    }

    @Override
    public AABB getRenderBoundingBox(CompactCoreTile tile) {
        return new AABB(tile.getBlockPos());
    }
}
