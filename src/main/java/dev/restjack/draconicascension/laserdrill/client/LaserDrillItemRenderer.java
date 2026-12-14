package dev.restjack.draconicascension.laserdrill.client;

import codechicken.lib.render.CCModel;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.model.OBJParser;
import codechicken.lib.vec.Matrix4;
import codechicken.lib.vec.Vector3;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.brandon3055.draconicevolution.client.render.DEModelEmission;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.restjack.draconicascension.client.CrystalCache;
import dev.restjack.draconicascension.laserdrill.LaserDrillHold;
import dev.restjack.draconicascension.laserdrill.LaserDrillLook;
import dev.restjack.draconicascension.rift.client.RiftModel;
import dev.restjack.draconicascension.ui.ScreenClock;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The Crystal Laser Drill's head in the hand (#375 part 5, Look A "Rift emitter"): the Rift Crystal's own crystal (the
 * same model and crystal shader, in the tier's Rift colour) floating at the end of the shaft, held in two crossed steel
 * rings (the Rift Crystal's ring band; the Chaotic drill's are black steel). The crystal turns slowly and bobs along the
 * shaft; the rings turn about the shaft, and spin up fast while the holder drills ({@link DrillBeams#extra}). The shaft
 * is the item model's flat layer ({@code <tier>_laser_drill_held}); in a GUI slot, on the ground and in a frame the
 * item shows its flat icon instead (the item definition's display-context select), so this runs only for held drills.
 * <p>
 * #402: the crystal's spot ({@link LaserDrillHold#crystalOnItem}) is also where the beam starts: drawn on a body, the
 * spot is handed to {@link DrillBeams#drawn}; in first person {@link DrillBeams} works it out from the hand's pose.
 * <p>
 * Cost: one crystal and two 32-segment rings per held drill per frame, the same as a held Rift Crystal. Every number is
 * in {@link LaserDrillLook}; the time comes from {@link ScreenClock}.
 */
public record LaserDrillItemRenderer(CCModel crystal, int tier, boolean creative) implements SpecialModelRenderer<LaserDrillItemRenderer.Drawn> {

    /** #402: what one held drill draws, and which stack it is and where its crystal sits (item units), for the beam's start. */
    public record Drawn(ExtractedModel model, ItemStack stack, float cx, float cy, float cz) {}

    private static final RenderType FALLBACK = RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath(MODID, "textures/block/crystal_far.png"));
    private static final Vector3 AXIS = new Vector3(LaserDrillLook.AXIS_X, LaserDrillLook.AXIS_Y, LaserDrillLook.AXIS_Z);
    private static final Vector3 Z_AXIS = new Vector3(0, 0, 1);

    /** {@code creative} (#401): the Creative drill's pink crystal (#503). */
    public record Unbaked(int tier, boolean creative) implements SpecialModelRenderer.Unbaked<Drawn> {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(b -> b.group(
                Codec.INT.optionalFieldOf("tier", 0).forGetter(Unbaked::tier),
                Codec.BOOL.optionalFieldOf("creative", false).forGetter(Unbaked::creative)).apply(b, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public SpecialModelRenderer<Drawn> bake(SpecialModelRenderer.BakingContext context) {
            CCModel full = CCModel.combine(new OBJParser(Identifier.fromNamespaceAndPath(MODID, "models/block/crystal.obj")).quads().ignoreMtl().parse().values());
            return new LaserDrillItemRenderer(full.backfacedCopy(), tier, creative);
        }
    }

    @Override
    public Drawn extractArgument(ItemStack stack) {
        ExtractedModel.Capture capture = new ExtractedModel.Capture();
        float t = (float) ((ScreenClock.millis() % 3_600_000L) / 50.0); // ticks, smooth between ticks
        emit(capture, t, DrillBeams.extra(stack));
        double[] c = LaserDrillHold.crystalOnItem(t);
        return new Drawn(capture.finish(), stack, (float) c[0], (float) c[1], (float) c[2]);
    }

    /** The crystal and its two rings at time {@code t} (ticks), the rings {@code extra} further on (drilling spin). */
    private void emit(MultiBufferSource buffers, float t, float extra) {
        double[] c = LaserDrillHold.crystalOnItem(t); // the crystal's spot, also the beam's start (#402)
        float cx = (float) c[0], cy = (float) c[1], cz = (float) c[2];
        CCRenderState ccrs = CCRenderState.instance();
        ccrs.reset();
        ccrs.brightness = 240;
        ccrs.overlay = OverlayTexture.NO_OVERLAY;
        // the crystal: upright along the shaft, turning about it (the OBJ stands on y; -scale as the Rift Crystal)
        Matrix4 mat = new Matrix4();
        mat.setIdentity();
        mat.translate(cx, cy, cz);
        mat.rotate(LaserDrillLook.crystalAngle(t, extra), AXIS);
        mat.rotate(-Math.PI / 4, Z_AXIS);
        mat.scale(-LaserDrillLook.CRYSTAL_SCALE);
        int rgb = creative ? LaserDrillLook.CREATIVE_RGB : RiftModel.crystalRgb(tier, false);
        float r = (rgb >> 16 & 255) / 255F, g = (rgb >> 8 & 255) / 255F, b = (rgb & 255) / 255F;
        CrystalCache.bind(ccrs, buffers, mat, 0F, r * 0.8F, g * 0.8F, b * 0.8F, FALLBACK,
                codechicken.lib.colour.Colour.packRGBA(Math.min(1, r * 1.3F), Math.min(1, g * 1.3F), Math.min(1, b * 1.3F), 1F));
        DEModelEmission.render(crystal, ccrs, mat);
        ccrs.baseColour = -1;
        // two crossed rings through the shaft line, turning about it the opposite ways
        VertexConsumer vc = buffers.getBuffer(RiftModel.steel());
        float ring = LaserDrillLook.ringAngle(t, extra);
        int tint = LaserDrillLook.ringTint(tier);
        float[] o = LaserDrillLook.RING_OUTER, i = LaserDrillLook.RING_INNER;
        RiftModel.ring(vc, ringMatrix(cx, cy, cz, ring), o[0], o[1], o[2], tint);
        RiftModel.ring(vc, ringMatrix(cx, cy, cz, (float) (Math.PI / 2) - ring * 0.8F), i[0], i[1], i[2], tint);
    }

    /** A ring whose plane holds the shaft line, turned {@code angle} about it (the band is drawn flat in x / z). */
    private static Matrix4f ringMatrix(float cx, float cy, float cz, float angle) {
        return new Matrix4f().translate(cx, cy, cz).rotate(angle, LaserDrillLook.AXIS_X, LaserDrillLook.AXIS_Y, LaserDrillLook.AXIS_Z)
                .rotateX((float) (Math.PI / 2));
    }

    @Override
    public void submit(Drawn drawn, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean hasFoil, int outlineColor) {
        if (drawn == null) return;
        drawn.model().submit(pose, collector);
        // #402: where the crystal is drawn on a body (third person), for the beam's start
        Vector3f at = pose.last().pose().transformPosition(drawn.cx(), drawn.cy(), drawn.cz(), new Vector3f());
        DrillBeams.drawn(drawn.stack(), at.x, at.y, at.z);
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        float e = LaserDrillLook.RING_OUTER[0] + 0.05F;
        for (float x : new float[]{-e, e})
            for (float y : new float[]{-e, e})
                for (float z : new float[]{-e, e})
                    output.accept(new Vector3f(LaserDrillLook.HEAD_X + x, LaserDrillLook.HEAD_Y + y, LaserDrillLook.HEAD_Z + z));
    }
}
