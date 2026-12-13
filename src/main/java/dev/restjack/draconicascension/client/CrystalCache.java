package dev.restjack.draconicascension.client;

import codechicken.lib.render.CCModel;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.vec.Matrix4;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.brandon3055.draconicevolution.client.render.DEModelEmission;
import dev.restjack.draconicascension.LookConfig;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

import java.util.HashMap;
import java.util.Map;

/**
 * One crystal OBJ (full or half) captured once in its own space (job 21 R1), for the block renderers that used to run it
 * through CCL's pipeline every frame: once for DA's crystal shader (#174, {@link AuroraShader}; was Draconic Evolution's
 * energy-crystal shader), and once per colour for the plain fallback texture. The renderer places it with the same CCL
 * matrix as before, now applied through the pose ({@code Matrix4.toMatrix4f()}).
 * <p>
 * The item paths draw the crystal straight through CCL instead; {@link #bind} picks the same look for them.
 */
public final class CrystalCache {
    private final CCModel crystal;
    private final boolean upsideDown;
    private CachedGeo aurora;
    /** #260: the crystal shader's cached vertices for the shared draw ({@link AuroraBatch}). */
    private float[] auroraXyzuv;
    private final Map<Key, Plain> plain = new HashMap<>();

    /** A far-look model and its look, made once (no allocation a frame). */
    private record Plain(CachedGeo geo, CrystalLook look) {}

    private record Key(RenderType type, int rgba) {}

    public CrystalCache(CCModel crystal) {
        this(crystal, false);
    }

    /** @param upsideDown the renderer's placement flips the crystal's y (the Rift crystal), so the ribbons are flipped back */
    public CrystalCache(CCModel crystal, boolean upsideDown) {
        this.crystal = crystal;
        this.upsideDown = upsideDown;
    }

    /** Distance factor for a crystal {@code distSq} blocks squared away: 0 close, 1 at "Animated range" (#223; 64 was DE's crystal renderer's). */
    public static float far(double distSq) {
        return far(distSq, LookConfig.animatedRange());
    }

    /** #223: {@link RenderLod#crystalFar} at {@code range} blocks. */
    public static float far(double distSq, int range) {
        return RenderLod.crystalFar(distSq, range);
    }

    /** Crystal shader (true) or the plain fallback texture: far away, or with "Animated crystals" off in the client config. */
    public static boolean animated(float far) {
        return far < 1 && LookConfig.animatedCrystals();
    }

    /**
     * This frame's crystal for the block renderers: the crystal shader in this tier colour when {@link #animated}, else the plain
     * texture {@code fallback} in vertex colour {@code fallbackRgba} (CCL's RRGGBBAA). Call during extraction; place it
     * with {@link CachedGeo#submit}. With "Batched draws" on (#260) the crystal shader joins the frame's shared draw (if the
     * loaded Brandon's Core has it, port.7).
     */
    public CrystalLook crystal(float far, float r, float g, float b, RenderType fallback, int fallbackRgba) {
        if (!animated(far)) return plainEntry(fallback, fallbackRgba).look();
        if (!LookConfig.batchedDraws() || !AuroraBatch.available()) return CrystalLook.of(aurora(far, r, g, b));
        if (auroraXyzuv == null) {
            if (aurora == null) aurora = capture(AuroraShader.type(), 0xFFFFFFFF);
            auroraXyzuv = aurora.shaderXyzuv();
        }
        return CrystalLook.batched(auroraXyzuv, r, g, b, far, upsideDown);
    }

    /** Near look: DA's crystal shader in this colour; call during extraction (its parameters are taken here). */
    public ExtractedModel aurora(float far, float r, float g, float b) {
        AuroraShader.AURORA.set(r, g, b, far, AuroraShader.cached(upsideDown));
        if (aurora == null) aurora = capture(AuroraShader.type(), 0xFFFFFFFF);
        return aurora.frame();
    }

    /** Far look: the plain texture in {@code type}, vertex colour {@code rgba} (CCL's RRGGBBAA, as baseColour took it). */
    public ExtractedModel plain(RenderType type, int rgba) {
        return plainEntry(type, rgba).geo().frame();
    }

    private Plain plainEntry(RenderType type, int rgba) {
        Key key = new Key(type, rgba);
        Plain p = plain.get(key);
        if (p == null) {
            if (plain.size() > 256) plain.clear(); // Rift channel colours are free; keep the map small
            CachedGeo g = capture(type, rgba);
            plain.put(key, p = new Plain(g, CrystalLook.of(g.frame())));
        }
        return p;
    }

    /**
     * The item paths: binds {@code ccrs} for a crystal drawn through
     * {@code mat}, crystal shader or fallback by the same rule as {@link #crystal}. Draw it next with
     * {@code DEModelEmission.render(crystal, ccrs, mat)}; set {@code ccrs.baseColour = -1} after.
     */
    public static void bind(CCRenderState ccrs, MultiBufferSource buffers, Matrix4 mat, float far, float r, float g, float b,
                            RenderType fallback, int fallbackRgba) {
        if (animated(far)) {
            ccrs.baseColour = 0xFFFFFFFF;
            AuroraShader.AURORA.set(r, g, b, far, AuroraShader.placed(mat.toMatrix4f()));
            ccrs.bind(AuroraShader.type(), buffers);
        } else {
            ccrs.baseColour = fallbackRgba;
            ccrs.bind(fallback, buffers);
        }
    }

    private CachedGeo capture(RenderType type, int rgba) {
        return CachedGeo.capture(buffers -> {
            CCRenderState ccrs = CCRenderState.instance();
            ccrs.reset();
            ccrs.brightness = 240;
            ccrs.overlay = OverlayTexture.NO_OVERLAY;
            ccrs.baseColour = rgba;
            ccrs.bind(type, buffers);
            DEModelEmission.render(crystal, ccrs, new Matrix4());
            ccrs.baseColour = -1;
        });
    }
}
