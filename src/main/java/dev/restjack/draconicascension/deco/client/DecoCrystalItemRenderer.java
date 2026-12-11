package dev.restjack.draconicascension.deco.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import dev.restjack.draconicascension.deco.DecoCrystalBlock;
import dev.restjack.draconicascension.deco.DecoCrystalLook;
import dev.restjack.draconicascension.deco.DecoCrystalNet;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Vector3f;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/**
 * #361: the Decorative Crystal item's crystal (the base is the item model's other layer): the style the item will place,
 * in its tier, drawn by the same look code as the placed crystal ({@link DecoLooks}) in its Still look (an icon never
 * runs the crystal shader). Standing up, straight, as the icon always showed it.
 */
public record DecoCrystalItemRenderer(DecoLooks looks) implements SpecialModelRenderer<DecoLooks.Frame> {

    public record Unbaked() implements SpecialModelRenderer.Unbaked<DecoLooks.Frame> {
        public static final MapCodec<Unbaked> MAP_CODEC = MapCodec.unit(new Unbaked());

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public SpecialModelRenderer<DecoLooks.Frame> bake(SpecialModelRenderer.BakingContext context) {
            return new DecoCrystalItemRenderer(new DecoLooks(true));
        }
    }

    @Override
    public DecoLooks.Frame extractArgument(ItemStack stack) {
        BlockState state = DecoCrystalNet.stateOf(stack);
        DecoLooks.Frame f = new DecoLooks.Frame();
        looks.extract(f, state.getValue(DecoCrystalBlock.STYLE).ordinal(), state.getValue(DecoCrystalBlock.TIER).ordinal(),
                DecoCrystalLook.stillTime(0.25F), 1F, false, 0xF000F0);
        return f;
    }

    @Override
    public void submit(DecoLooks.Frame frame, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean hasFoil, int outlineColor) {
        if (frame == null || frame.style < 0) return;
        frame.light = light;
        pose.pushPose();
        DecoLooks.place(pose, Direction.UP, false, frame.style);
        looks.submit(frame, pose, collector);
        pose.popPose();
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        for (float x : new float[]{0F, 1F})
            for (float z : new float[]{0F, 1F})
                for (float y : new float[]{0F, 1F})
                    output.accept(new Vector3f(x, y, z));
    }
}
