package dev.restjack.draconicascension.solar.client;

import dev.restjack.draconicascension.ui.CreativeLook;
import dev.restjack.draconicascension.ui.CreativeTier;
import dev.restjack.draconicascension.ui.ScreenClock;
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

/**
 * Item layer: the gimbal and crystal tilted as at morning sun, rings turning. Colours and lights are the placed crystal's
 * idle look (#97): the tier colour, corner gems dim (none bound yet), no status glow.
 */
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
            return new SolarItemRenderer(new SolarModel(true), Math.max(0, Math.min(CreativeLook.LOOK, tier))); // 4: Creative look (#503)
        }
    }

    @Override
    public ExtractedModel extractArgument(ItemStack stack) {
        ExtractedModel.Capture capture = new ExtractedModel.Capture();
        float time = ScreenClock.ticks(TimeKeeper.getClientTick());
        int links = SolarLogic.links(Math.min(CreativeTier.TIER, tier)); // Creative: Chaotic links
        model.emit(capture, tier, 25, time * SolarRenderer.RING_SPEED, links, 0, time, 0); // #97: gems dim and no glow, as a fresh placed crystal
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
