package dev.restjack.draconicascension.deco.client;

import codechicken.lib.colour.Colour;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.restjack.draconicascension.catalyst.client.CatalystModel;
import dev.restjack.draconicascension.celestial.CelestialLook;
import dev.restjack.draconicascension.celestial.client.PendantModel;
import dev.restjack.draconicascension.client.CachedGeo;
import dev.restjack.draconicascension.client.CrystalCache;
import dev.restjack.draconicascension.client.CrystalLook;
import dev.restjack.draconicascension.deco.DecoCrystalLook;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalModel;
import dev.restjack.draconicascension.fusion.RenderTileFusionConductor;
import dev.restjack.draconicascension.rift.client.RiftModel;
import dev.restjack.draconicascension.solar.client.SolarModel;
import dev.restjack.draconicascension.ward.client.WardModel;
import dev.restjack.draconicascension.weave.client.WeaveRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import dev.restjack.draconicascension.deco.DecoStaticGeo;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelDebugName;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.joml.Matrix4f;

import java.util.List;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #361: the Decorative Crystal's styles, each drawn by the real DA block's own look code: its model class (the same
 * {@link CrystalCache} crystal, crystal shader and far look, the same cached rings), its own placements in time, in the
 * tier colour ({@link DecoCrystalLook#COLOUR}), without the machine slab. One instance holds one model of each kind,
 * made when first needed, as the real renderers hold theirs. Extraction ({@link #extract}) takes this frame's crystal
 * (the shader's parameters, or a seat in the shared crystal shader draw, #260); {@link #submit} places every part.
 * <p>
 * Used by the block entity renderer ({@link DecoCrystalRenderer}) and the item ({@link DecoCrystalItemRenderer}).
 */
final class DecoLooks {
    private static final int FULL_BRIGHT = 0xF000F0;
    /** The Chaos Summoning Crystal's prism and tip without its base: DA's own block model (the real block's two parts). */
    static final StandaloneModelKey<BlockStateModelPart> CHAOS = new StandaloneModelKey<>(debug("deco/crystal/chaos"));

    private static ModelDebugName debug(String name) {
        return () -> MODID + ":" + name;
    }

    /** Loads the Chaos style's model with the others. */
    static void registerModels(ModelEvent.RegisterStandalone e) {
        e.register(CHAOS, SimpleUnbakedStandaloneModel.simpleModelWrapper(Identifier.fromNamespaceAndPath(MODID, "block/deco/crystal/chaos")));
    }

    private final boolean backfaced;
    private RiftModel rift;
    private FieldCrystalModel field;
    private WardModel ward;
    private SolarModel solar;
    private CatalystModel catalyst;
    private CrystalCache conductor;

    /** @param backfaced the item path's crystals (both sides), as the real item renderers use them */
    DecoLooks(boolean backfaced) {
        this.backfaced = backfaced;
    }

    /** One frame of one look: what extraction took and what submit needs. Reused by the block renderer's state. */
    static final class Frame {
        int style = -1, tier, light = FULL_BRIGHT;
        float time;
        boolean animated;
        CrystalLook crystal;
        RiftModel.Frame rift;
        ExtractedModel a, b, c, d;

        void clear() {
            style = -1;
            crystal = null;
            rift = null;
            a = b = c = d = null;
        }
    }

    /** Placement scratch: each matrix is copied into the pose at once (render thread only). */
    private static final Matrix4f MAT = new Matrix4f();

    /** The tier's Draconic Evolution crystal colour (the Rift table), 0xRRGGBB. */
    static int deRgb(int tier) {
        return RiftModel.TIER_COLOUR[Math.max(0, Math.min(3, tier))];
    }

    /** The colour a shader-drawn crystal gets for {@code rgb}: 0.8 of it, as the Rift Crystal passes its tier colour. */
    private static float aurora(int rgb, int shift) {
        return (rgb >> shift & 255) / 255F * 0.8F;
    }

    /**
     * This frame's look of {@code style} in {@code tier} at {@code time} ticks, {@code far} as {@link CrystalCache#far}
     * (1 = the far look). Call during extraction.
     */
    void extract(Frame f, int style, int tier, float time, float far, boolean animated, int light) {
        f.clear();
        f.style = style;
        f.tier = Math.max(0, Math.min(3, tier));
        f.time = time;
        f.animated = animated;
        f.light = light;
        int de = deRgb(f.tier);
        float r = aurora(de, 16), g = aurora(de, 8), b = aurora(de, 0);
        switch (style) {
            case DecoCrystalLook.RIFT -> {
                int rgb = RiftModel.crystalRgb(f.tier, false);
                f.rift = rift().frame(f.tier, rgb, rgb, true, time, far, 0);
            }
            case DecoCrystalLook.FIELD -> {
                f.crystal = field().crystal(far, r, g, b); // #370: DE tier colour, as the real block's tier strip
                f.a = field().ring();
            }
            case DecoCrystalLook.WARD -> {
                f.crystal = ward().crystal(far, r, g, b);
                f.a = ward().ring1();
                f.b = ward().ring2();
            }
            case DecoCrystalLook.SOLAR -> {
                f.crystal = solar().core(f.tier, far);
                f.a = solar().shell(f.tier);
                f.b = solar().posts();
                f.c = solar().ringUpright();
                f.d = solar().ringLevel();
            }
            case DecoCrystalLook.CATALYST -> {
                f.crystal = catalyst().crystal(far, r, g, b);
                f.a = catalyst().circle();
                f.b = catalyst().links();
                f.c = catalyst().dots(time);
                f.d = catalyst().sweep();
            }
            case DecoCrystalLook.CONDUCTOR -> {
                // far: its own facet texture, tinted by the tier colour (lifted toward white, as the ice look is pale)
                int tint = Colour.packRGBA(lift(de, 16), lift(de, 8), lift(de, 0), 1F);
                f.crystal = conductor().crystal(far, r, g, b, RenderTileFusionConductor.CRYSTAL, tint);
            }
            default -> { } // Weave, Celestial and Chaos have no shader crystal: drawn at submit time
        }
    }

    /**
     * #368: {@code f} for the GUI icon: {@link #extract} at full far look, and the Monitor's crystal in its tier colour
     * lifted toward white ({@link DecoStaticGeo#iconTint}), so it reads on the dark theme as well as the light one.
     */
    void extractIcon(Frame f, int style, int tier, float time, int light) {
        extract(f, style, tier, time, 1F, false, light);
        if (style == DecoCrystalLook.CATALYST) {
            int de = deRgb(f.tier);
            float k = DecoStaticGeo.FAR_TINT;
            f.crystal = catalyst().crystal(1F, DecoStaticGeo.iconTint((de >> 16 & 255) / 255F) / k,
                    DecoStaticGeo.iconTint((de >> 8 & 255) / 255F) / k, DecoStaticGeo.iconTint((de & 255) / 255F) / k);
        }
    }

    private static float lift(int rgb, int shift) {
        return 0.45F + 0.55F * ((rgb >> shift & 255) / 255F);
    }

    /** Draws {@code f} in the real block's space (the caller's pose is that block's corner). */
    void submit(Frame f, PoseStack pose, SubmitNodeCollector collector) {
        float t = f.time;
        switch (f.style) {
            case DecoCrystalLook.RIFT -> {
                if (f.rift != null) f.rift.submitCrystal(pose, collector);
            }
            case DecoCrystalLook.FIELD -> {
                CachedGeo.submit(pose, collector, f.crystal, FieldCrystalModel.crystalPose(t));
                CachedGeo.submit(pose, collector, f.a, FieldCrystalModel.ringPose(t));
            }
            case DecoCrystalLook.WARD -> {
                CachedGeo.submit(pose, collector, f.crystal, WardModel.crystalPose(t));
                CachedGeo.submit(pose, collector, f.a, WardModel.ring1Mat(t));
                CachedGeo.submit(pose, collector, f.b, WardModel.ring2Mat(t));
            }
            case DecoCrystalLook.SOLAR -> {
                // the Solar Crystal at full output by day standing upright: the gimbal turns at its full speed
                float ring = t * 0.05F;
                CachedGeo.submit(pose, collector, f.crystal, SolarModel.coreMat(0, t, MAT));
                CachedGeo.submit(pose, collector, f.a, SolarModel.shellMat(0, t, MAT));
                CachedGeo.submit(pose, collector, f.b, null);
                CachedGeo.submit(pose, collector, f.c, SolarModel.ringUprightMat(ring, MAT));
                CachedGeo.submit(pose, collector, f.d, SolarModel.ringLevelMat(ring, MAT));
            }
            case DecoCrystalLook.CATALYST -> {
                CachedGeo.submit(pose, collector, f.crystal, CatalystModel.crystalPose(t));
                CachedGeo.submit(pose, collector, f.a, null);
                CachedGeo.submit(pose, collector, f.b, CatalystModel.mapPose(t));
                CachedGeo.submit(pose, collector, f.c, null);
                CachedGeo.submit(pose, collector, f.d, CatalystModel.sweepPose(t));
            }
            case DecoCrystalLook.CONDUCTOR -> {
                // the conductor's idle look: its ring turns 2 degrees a tick, the crystal bobs
                float y = RenderTileFusionConductor.CY + (float) Math.sin(t / 20F) * 0.04F;
                CachedGeo.submit(pose, collector, f.crystal, RenderTileFusionConductor.crystalPose(t, y));
                RenderTileFusionConductor.submitRing(pose, collector, (t * 2F) % 360F, y);
            }
            case DecoCrystalLook.WEAVE -> {
                float alpha = f.animated ? 0.85F + 0.15F * (float) Math.sin(t * 0.2) : 1F;
                WeaveRenderer.submitIoGem(pose, collector, t, deRgb(f.tier), alpha, FULL_BRIGHT, true);
            }
            case DecoCrystalLook.CELESTIAL -> PendantModel.submit(pose, collector, f.tier, (t * CelestialLook.IDLE) % 360F, f.light);
            case DecoCrystalLook.CHAOS -> {
                BlockStateModelPart part = Minecraft.getInstance().getModelManager().getStandaloneModel(CHAOS);
                if (part != null)
                    collector.submitBlockModel(pose, Sheets.cutoutBlockSheet(), List.of(part), NO_TINT, f.light, OverlayTexture.NO_OVERLAY, 0);
            }
            default -> { }
        }
    }

    private static final int[] NO_TINT = new int[0];

    /**
     * #368: {@code f} as the GUI icon draws it: the look as {@link #submit} draws it, except the Monitor's crystal alone
     * ({@link DecoStaticGeo#iconCrystalOnly}: its network map is left out) and the Chaos prism with a light lift
     * ({@link DecoStaticGeo#iconLifted}: a shell just outside it adds red light, brighter on top, as its texture is nearly
     * black; #370: tinted a little toward the tier colour, {@link DecoStaticGeo#liftRgb}). Use with {@link #extractIcon}.
     */
    void submitIcon(Frame f, PoseStack pose, SubmitNodeCollector collector) {
        if (DecoStaticGeo.iconCrystalOnly(f.style)) {
            CachedGeo.submit(pose, collector, f.crystal, CatalystModel.crystalPose(f.time));
            return;
        }
        submit(f, pose, collector);
        if (DecoStaticGeo.iconLifted(f.style)) {
            int rgb = DecoStaticGeo.liftRgb(deRgb(f.tier)); // #370: a light tier tint, the base colour the tier picks
            collector.submitCustomGeometry(pose, RenderTypes.lightning(), (p, buf) -> {
                float o = DecoStaticGeo.LIFT_OUT;
                for (float[] b : DecoStaticGeo.CHAOS_BOXES)
                    liftBox(p, buf, rgb, (b[0] - o) / 16F, (b[1] - o) / 16F, (b[2] - o) / 16F, (b[3] + o) / 16F, (b[4] + o) / 16F, (b[5] + o) / 16F);
            });
        }
    }

    /** One lift shell: the six faces of a box, each with its face's light (added on top of what is there). */
    private static void liftBox(PoseStack.Pose p, com.mojang.blaze3d.vertex.VertexConsumer buf, int rgb, float x0, float y0, float z0, float x1, float y1, float z1) {
        float[] box = {x0, y0, z0, x1, y1, z1};
        for (int d = 0; d < 6; d++) {
            float l = DecoStaticGeo.LIFT[d];
            int c = DecoStaticGeo.shade(0xFF000000 | rgb, l);
            float[] q = DecoStaticGeo.boxFace(box, d);
            for (int k = 0; k < 4; k++) buf.addVertex(p, q[k * 3], q[k * 3 + 1], q[k * 3 + 2]).setColor(c);
        }
    }

    /**
     * The pose from the deco block's corner to the real look's space: the face it stands on (the blockstate's x / y turns,
     * the same steps as {@code DecoCrystalBlock.turn} and the hitbox), the lean about the foot, then the style's
     * {@link DecoCrystalLook#SHIFT}.
     */
    static void place(PoseStack pose, Direction facing, boolean tilted, int style) {
        int xs = switch (facing) { case UP -> 0; case DOWN -> 2; default -> 1; };
        int ys = switch (facing) { case SOUTH -> 2; case EAST -> 1; case WEST -> 3; default -> 0; };
        if (xs != 0 || ys != 0) {
            pose.translate(0.5F, 0.5F, 0.5F);
            if (ys != 0) pose.mulPose(Axis.YP.rotationDegrees(-90F * ys));
            if (xs != 0) pose.mulPose(Axis.XP.rotationDegrees(-90F * xs));
            pose.translate(-0.5F, -0.5F, -0.5F);
        }
        if (tilted) {
            float foot = (float) DecoCrystalLook.FOOT / 16F;
            pose.translate(0.5F, foot, 0.5F);
            pose.mulPose(Axis.XP.rotationDegrees((float) -DecoCrystalLook.TILT_DEG));
            pose.translate(-0.5F, -foot, -0.5F);
        }
        pose.translate(0F, DecoCrystalLook.SHIFT[Math.max(0, Math.min(DecoCrystalLook.SHIFT.length - 1, style))] / 16F, 0F);
    }

    private RiftModel rift() {
        if (rift == null) rift = new RiftModel(backfaced);
        return rift;
    }

    private FieldCrystalModel field() {
        if (field == null) field = new FieldCrystalModel(backfaced);
        return field;
    }

    private WardModel ward() {
        if (ward == null) ward = new WardModel(backfaced);
        return ward;
    }

    private SolarModel solar() {
        if (solar == null) solar = new SolarModel(backfaced);
        return solar;
    }

    private CatalystModel catalyst() {
        if (catalyst == null) catalyst = new CatalystModel(backfaced);
        return catalyst;
    }

    private CrystalCache conductor() {
        if (conductor == null) {
            var model = RenderTileFusionConductor.crystalModel();
            conductor = new CrystalCache(backfaced ? model.backfacedCopy() : model);
        }
        return conductor;
    }
}
