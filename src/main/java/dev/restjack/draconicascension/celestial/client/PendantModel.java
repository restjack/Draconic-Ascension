package dev.restjack.draconicascension.celestial.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.restjack.draconicascension.ui.CreativeLook;
import dev.restjack.draconicascension.client.CachedGeo;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The Celestial Manipulator's crystal pendant (#72, "top loop removed, whole pendant turns"), drawn as a mesh because
 * the pyramid and the hex crystal can't be block-model cuboids. From the bottom up: an inverted square crystal pyramid
 * with a sharp tip, a flat 8x8 metal plate with a tier trim, a hexagonal metal collar with triangle windows the crystal
 * glows through, a hexagonal crystal with a rounded six-sided point, and a thin metal hoop rising from the plate's
 * corners and circling the crystal. It floats over the tier slab (block model) and turns about its upright axis.
 * <p>
 * Built in pendant pixels (16 = a block, tip at 0), scaled by {@link #SCALE}. Art is drawn here from scratch: metal
 * is a tinted vanilla iron block, the crystal DA's own crystal texture, both in the tier colours.
 */
public final class PendantModel {
    private PendantModel() {}

    private static final RenderType METAL = RenderTypes.entitySolid(Identifier.withDefaultNamespace("textures/block/iron_block.png"));
    private static final RenderType GLASS = RenderTypes.entityTranslucent(Identifier.fromNamespaceAndPath(MODID, "textures/block/crystal_far.png"));
    static final int FULL_BRIGHT = 0xF000F0;

    /** Pendant pixels to block pixels. */
    static final float SCALE = 0.75F;
    /** Tip height above the block's base, in block pixels: one pixel over the 5-pixel tier slab. */
    static final float TIP_Y = 6F;

    /**
     * Draws the pendant in block space: the caller's pose is the block's corner. {@code angle} is the turn in degrees,
     * {@code light} the packed light for the metal (the crystal always glows).
     */
    public static void submit(PoseStack pose, SubmitNodeCollector collector, int tier, float angle, int light) {
        int t = Math.max(0, Math.min(CreativeLook.LOOK, tier)); // 4: the Creative look (#503)
        pose.pushPose();
        pose.translate(0.5F, TIP_Y / 16F, 0.5F);
        pose.mulPose(Axis.YP.rotationDegrees(angle));
        float s = SCALE / 16F;
        pose.scale(s, s, s);
        // #426: the parts are built once; the metal and trim go to the GPU steel draw in the level (one mesh each for every
        // tier: the tier colour and the block light ride in the part's uniform block), the glass is placed as built
        metalGeo().submitTinted(pose, collector, PendantGeo.METAL_RGB[t], light);
        trimGeo().submitTinted(pose, collector, PendantGeo.TRIM_RGB[t], light);
        CachedGeo.submit(pose, collector, glassGeo(t).frame(), null);
        pose.popPose();
    }

    /**
     * #426: the pendant drew every face again each frame, about 1,400 vertices, 1,150 of them metal (most in the 32 thin
     * rods of the hoop). Now each part is captured once in pendant space: the plain metal and the trim (any colour and light,
     * drawn tinted: {@link CachedGeo#submitTinted}, the Compact Core's way from #425) and the glass per tier. The same
     * faces, corners, uv, normals, colours and light as before; the metal's two kinds are split into two parts, which
     * the depth test draws the same in any order.
     */
    private static CachedGeo metal, trim;
    private static final CachedGeo[] GLASS_GEO = new CachedGeo[CreativeLook.LOOK + 1];

    /** The capture's writer: the corner as {@link PendantGeo#emit} gives it, with no overlay, as the old draw wrote it. */
    private static PendantGeo.Sink into(VertexConsumer vc) {
        return (x, y, z, argb, u, v, light, nx, ny, nz) -> vc.addVertex(x, y, z).setColor(argb).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(nx, ny, nz);
    }

    private static CachedGeo metalGeo() {
        if (metal == null) metal = CachedGeo.capture(b -> PendantGeo.emit(into(b.getBuffer(METAL)), PendantGeo.K_METAL, -1, 0));
        return metal;
    }

    private static CachedGeo trimGeo() {
        if (trim == null) trim = CachedGeo.capture(b -> PendantGeo.emit(into(b.getBuffer(METAL)), PendantGeo.K_TRIM, -1, 0));
        return trim;
    }

    private static CachedGeo glassGeo(int tier) {
        if (GLASS_GEO[tier] == null) GLASS_GEO[tier] = CachedGeo.capture(b -> PendantGeo.emit(into(b.getBuffer(GLASS)), -1, tier, FULL_BRIGHT));
        return GLASS_GEO[tier];
    }

    /** The block-space corners the pendant can reach at any turn, for an item's extents. */
    public static void extents(Consumer<Vector3fc> out) {
        for (float x : new float[]{0F, 1F})
            for (float z : new float[]{0F, 1F})
                for (float y : new float[]{0F, 1F})
                    out.accept(new Vector3f(x, y, z));
    }
}
