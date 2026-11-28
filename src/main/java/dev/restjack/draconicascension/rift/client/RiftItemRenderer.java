package dev.restjack.draconicascension.rift.client;

import com.brandon3055.brandonscore.api.TimeKeeper;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import dev.restjack.draconicascension.rift.RiftLogic;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/** Item layer of a Rift Crystal: the same core and portal ring as the placed block, in its tier's Draconic colour. */
public record RiftItemRenderer(RiftModel model, int tier, boolean voidSink) implements SpecialModelRenderer<ExtractedModel> {
    /** DE's own crystal colours per tier (CrystalFXBeam: basic cyan, wyvern violet, draconic orange, chaotic red), creative pink. */
    static final int[] TIER_COLOUR = {0x00CCFF, 0xCC1AFF, 0xFFB333, 0xFF1F1F, 0xFF6FB0};

    public record Unbaked(int tier, boolean voidSink) implements SpecialModelRenderer.Unbaked<ExtractedModel> {
        public static final MapCodec<Unbaked> MAP_CODEC = com.mojang.serialization.codecs.RecordCodecBuilder.mapCodec(b -> b.group(
                Codec.INT.optionalFieldOf("tier", RiftLogic.WYVERN).forGetter(Unbaked::tier),
                Codec.BOOL.optionalFieldOf("void", false).forGetter(Unbaked::voidSink)).apply(b, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public SpecialModelRenderer<ExtractedModel> bake(SpecialModelRenderer.BakingContext context) {
            return new RiftItemRenderer(new RiftModel(true), tier, voidSink);
        }
    }

    @Override
    public ExtractedModel extractArgument(ItemStack stack) {
        ExtractedModel.Capture capture = new ExtractedModel.Capture();
        model.emit(capture, tier, voidSink ? 0x5A2A9A : TIER_COLOUR[Math.min(tier, TIER_COLOUR.length - 1)], true, TimeKeeper.getClientTick(), 0, 4);
        return capture.finish();
    }

    @Override
    public void submit(ExtractedModel geometry, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean hasFoil, int outlineColor) {
        if (geometry != null) geometry.submit(pose, collector);
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        RiftModel.extents(output);
    }
}
