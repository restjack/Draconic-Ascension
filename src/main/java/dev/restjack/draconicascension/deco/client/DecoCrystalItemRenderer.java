package dev.restjack.draconicascension.deco.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.restjack.draconicascension.deco.DecoCrystalBlock;
import dev.restjack.draconicascension.deco.DecoCrystalLook;
import dev.restjack.draconicascension.deco.DecoCrystalNet;
import dev.restjack.draconicascension.deco.DecoStaticGeo;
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
 * <p>
 * #367: with {@code fit} (the item model's GUI case: inventory slots and the picker's buttons) the crystal alone, with
 * no base, is scaled to fill the icon's block ({@link DecoStaticGeo#fit}, from the look's box in the static mesh
 * capture, {@link DecoStaticMeshes#box}), so the icon shows the real look at a size that reads. In hand, on the ground
 * and in frames it is the placed crystal's size on its base. #368: the GUI icon draws the Monitor's crystal alone and lifts
 * the nearly black Chaos prism ({@link DecoLooks#submitIcon}).
 */
public record DecoCrystalItemRenderer(DecoLooks looks, boolean fit) implements SpecialModelRenderer<DecoLooks.Frame> {

    public record Unbaked(boolean fit) implements SpecialModelRenderer.Unbaked<DecoLooks.Frame> {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Codec.BOOL.optionalFieldOf("fit", false).forGetter(Unbaked::fit)).apply(i, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public SpecialModelRenderer<DecoLooks.Frame> bake(SpecialModelRenderer.BakingContext context) {
            return new DecoCrystalItemRenderer(new DecoLooks(true), fit);
        }
    }

    @Override
    public DecoLooks.Frame extractArgument(ItemStack stack) {
        BlockState state = DecoCrystalNet.stateOf(stack);
        DecoLooks.Frame f = new DecoLooks.Frame();
        int style = state.getValue(DecoCrystalBlock.STYLE).ordinal(), tier = state.getValue(DecoCrystalBlock.TIER).ordinal();
        if (fit) looks.extractIcon(f, style, tier, DecoCrystalLook.stillTime(0.25F), 0xF000F0); // #368: the GUI icon's colours
        else looks.extract(f, style, tier, DecoCrystalLook.stillTime(0.25F), 1F, false, 0xF000F0);
        return f;
    }

    @Override
    public void submit(DecoLooks.Frame frame, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean hasFoil, int outlineColor) {
        if (frame == null || frame.style < 0) return;
        frame.light = light;
        pose.pushPose();
        float[] f = fit ? DecoStaticGeo.fit(DecoStaticMeshes.box(frame.style, frame.tier)) : null;
        if (f != null) {
            pose.translate(f[1], f[2], f[3]);
            pose.scale(f[0], f[0], f[0]);
        } else DecoLooks.place(pose, Direction.UP, false, frame.style);
        if (f != null) looks.submitIcon(frame, pose, collector); // #368: the GUI icon's own drawing (Monitor, Chaos)
        else looks.submit(frame, pose, collector);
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
