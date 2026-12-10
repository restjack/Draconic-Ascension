package dev.restjack.draconicascension.ward.client;

import dev.restjack.draconicascension.ui.ScreenClock;
import com.brandon3055.brandonscore.api.TimeKeeper;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.item.ItemStack;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/**
 * Item layer: the same rose crystal and rings as the placed block (dome left out, it hides the crystal at icon size).
 * It shows the placed crystal's idle look: Rose, no status glow (#97).
 */
public record WardItemRenderer(WardModel model) implements SpecialModelRenderer<ExtractedModel> {

    public record Unbaked() implements SpecialModelRenderer.Unbaked<ExtractedModel> {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(new Unbaked());

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public SpecialModelRenderer<ExtractedModel> bake(SpecialModelRenderer.BakingContext context) {
            return new WardItemRenderer(new WardModel(true));
        }
    }

    @Override
    public ExtractedModel extractArgument(ItemStack stack) {
        ExtractedModel.Capture capture = new ExtractedModel.Capture();
        model.emit(capture, ScreenClock.ticks(TimeKeeper.getClientTick()), 0);
        return capture.finish();
    }

    @Override
    public void submit(ExtractedModel geometry, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean hasFoil, int outlineColor) {
        if (geometry != null) geometry.submit(pose, collector);
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        WardModel.extents(output);
    }
}
