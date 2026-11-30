package dev.restjack.draconicascension.generator.client;

import codechicken.lib.vec.uv.IconTransformation;
import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.export.ShapeWriter;
import dev.restjack.draconicascension.generator.CompactGeneratorTile;
import dev.restjack.draconicascension.generator.GeneratorLogic;
import dev.restjack.draconicascension.rift.client.ShapeExport;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.Direction;

import java.util.List;

/**
 * Shape export source (see {@link ShapeExport}): the Compact Generator's spinning fan (Draconic Evolution's model, so
 * private viewer only) at Normal speed, facing north. The block model itself is a plain resource pack model. The fan's
 * block-atlas UVs are written as 0..1 on {@code generator_2.png}, named in the meta with the fan speed of every mode.
 */
public final class GeneratorShapes {
    private GeneratorShapes() {}

    private static final int MODE = GeneratorLogic.NORMAL, LIGHT = 0xF000F0;
    private static final Direction FACING = Direction.NORTH;

    public static List<ShapeExport.Source> sources() {
        return List.of(new Fan());
    }

    private static final class Fan implements ShapeExport.Source {
        private final TextureAtlasSprite sprite = Minecraft.getInstance().getAtlasManager()
                .get(new net.minecraft.client.resources.model.sprite.SpriteId(net.minecraft.client.renderer.texture.TextureAtlas.LOCATION_BLOCKS, GeneratorRenderer.TEXTURE));
        private final IconTransformation icon = new IconTransformation(sprite);

        @Override
        public String name() {
            return "compact_generator";
        }

        @Override
        public void head(JsonObject meta) {
            meta.addProperty("block", "compact_generator");
            meta.addProperty("facing", FACING.getSerializedName());
            meta.addProperty("mode", GeneratorLogic.MODE_KEYS[MODE]);
            JsonObject speeds = new JsonObject();
            for (int m = 0; m < GeneratorLogic.MODE_KEYS.length; m++) speeds.addProperty(GeneratorLogic.MODE_KEYS[m], CompactGeneratorTile.FAN_SPEED[m]);
            meta.add("fanSpeed", speeds); // radians a tick, per mode
            meta.addProperty("texture", GeneratorRenderer.TEXTURE.getNamespace() + ":textures/" + GeneratorRenderer.TEXTURE.getPath() + ".png");
        }

        @Override
        public void emit(MultiBufferSource buffers, int frame) {
            // as GeneratorRenderer.extractRenderState: facing = the block's facing turned round; the angle grows by the speed a tick
            float facing = FACING.getOpposite().toYRot();
            double rotation = frame * (double) CompactGeneratorTile.FAN_SPEED[MODE];
            VertexConsumer vc = new UnitUv(buffers.getBuffer(GeneratorRenderer.MODEL_TYPE), sprite);
            GeneratorRenderer.fan(new PoseStack().last(), vc, LIGHT, facing, rotation, icon);
        }
    }

    /** Passes every vertex on, with the sprite's atlas UVs turned into 0..1 on its own texture. */
    private record UnitUv(VertexConsumer to, TextureAtlasSprite sprite) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) { to.addVertex(x, y, z); return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { to.setColor(r, g, b, a); return this; }
        @Override public VertexConsumer setColor(int argb) { to.setColor(argb); return this; }
        @Override public VertexConsumer setUv1(int u, int v) { to.setUv1(u, v); return this; }
        @Override public VertexConsumer setUv2(int u, int v) { to.setUv2(u, v); return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { to.setNormal(x, y, z); return this; }
        @Override public VertexConsumer setLineWidth(float w) { to.setLineWidth(w); return this; }

        @Override
        public VertexConsumer setUv(float u, float v) {
            to.setUv(ShapeWriter.unit(u, sprite.getU0(), sprite.getU1()), ShapeWriter.unit(v, sprite.getV0(), sprite.getV1()));
            return this;
        }
    }
}
