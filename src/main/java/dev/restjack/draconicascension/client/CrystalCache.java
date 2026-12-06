package dev.restjack.draconicascension.client;

import codechicken.lib.render.CCModel;
import codechicken.lib.render.CCRenderState;
import codechicken.lib.vec.Matrix4;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.brandon3055.draconicevolution.client.DEShaders;
import com.brandon3055.draconicevolution.client.render.DEModelEmission;
import com.brandon3055.draconicevolution.client.render.tile.RenderTileEnergyCrystal;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;

import java.util.HashMap;
import java.util.Map;

/**
 * One DE crystal OBJ (full or half) captured once in its own space (job 21 R1), for the block renderers that used to
 * run it through CCL's pipeline every frame: once for DE's energy-crystal shader, and once per colour for the plain
 * far-away texture. The renderer places it with the same CCL matrix as before, now applied through the pose
 * ({@code Matrix4.toMatrix4f()}).
 */
public final class CrystalCache {
    private final CCModel crystal;
    private CachedGeo shader;
    private final Map<Key, CachedGeo> plain = new HashMap<>();

    private record Key(RenderType type, int rgba) {}

    public CrystalCache(CCModel crystal) {
        this.crystal = crystal;
    }

    /** Near look: DE's shader in this colour and mipmap (the old {@code distance < 1} branch); call during extraction. */
    public ExtractedModel shader(float mipmap, float r, float g, float b) {
        DEShaders.ENERGY_CRYSTAL.setMipmap(mipmap);
        DEShaders.ENERGY_CRYSTAL.setColour(r, g, b);
        if (shader == null) shader = capture(RenderTileEnergyCrystal.crystalType, 0xFFFFFFFF);
        return shader.frame();
    }

    /** Far look: the plain texture in {@code type}, vertex colour {@code rgba} (CCL's RRGGBBAA, as baseColour took it). */
    public ExtractedModel plain(RenderType type, int rgba) {
        Key key = new Key(type, rgba);
        CachedGeo g = plain.get(key);
        if (g == null) {
            if (plain.size() > 256) plain.clear(); // Rift channel colours are free; keep the map small
            plain.put(key, g = capture(type, rgba));
        }
        return g.frame();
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
