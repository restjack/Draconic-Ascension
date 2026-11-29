package dev.restjack.draconicascension.solar.client;

import com.brandon3055.brandonscore.api.TimeKeeper;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.restjack.draconicascension.solar.SolarLogic;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/** Item layer: the gimbal and crystal at full sun, rings turning, every corner gem of the tier lit. */
public record SolarItemRenderer(SolarModel model, int tier) implements SpecialModelRenderer<ExtractedModel> {

    public record Unbaked(int tier) implements SpecialModelRenderer.Unbaked<ExtractedModel> {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(b ->
                b.group(Codec.INT.optionalFieldOf("tier", 2).forGetter(Unbaked::tier)).apply(b, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public SpecialModelRenderer<ExtractedModel> bake(SpecialModelRenderer.BakingContext context) {
            return new SolarItemRenderer(new SolarModel(true), Math.max(0, Math.min(3, tier)));
        }
    }

    @Override
    public ExtractedModel extractArgument(ItemStack stack) {
        ExtractedModel.Capture capture = new ExtractedModel.Capture();
        float time = TimeKeeper.getClientTick();
        int links = SolarLogic.links(tier);
        model.emit(capture, tier, 1, 25, time * SolarRenderer.RING_SPEED, links, links, time, 0);
        return capture.finish();
    }

    @Override
    public void submit(ExtractedModel geometry, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean hasFoil, int outlineColor) {
        if (geometry != null) geometry.submit(pose, collector);
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        SolarModel.extents(output);
    }
}
