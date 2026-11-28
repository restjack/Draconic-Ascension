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

/** Item layer of the Rift Crystal / Gate: the same portal core as the placed block, in the default violet. */
public record RiftItemRenderer(RiftModel model, int tier) implements SpecialModelRenderer<ExtractedModel> {

    public record Unbaked(int tier) implements SpecialModelRenderer.Unbaked<ExtractedModel> {
        public static final MapCodec<Unbaked> MAP_CODEC = Codec.INT.optionalFieldOf("tier", RiftLogic.WYVERN).xmap(Unbaked::new, Unbaked::tier);

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public SpecialModelRenderer<ExtractedModel> bake(SpecialModelRenderer.BakingContext context) {
            return new RiftItemRenderer(new RiftModel(true), tier);
        }
    }

    @Override
    public ExtractedModel extractArgument(ItemStack stack) {
        ExtractedModel.Capture capture = new ExtractedModel.Capture();
        model.emit(capture, tier, tier == RiftLogic.CREATIVE ? 0xFF6FB0 : RiftLogic.COLOURS[0], true, TimeKeeper.getClientTick(), 0);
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
