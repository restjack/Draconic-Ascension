package dev.restjack.draconicascension.celestial.client;

import dev.restjack.draconicascension.ui.CreativeLook;
import dev.restjack.draconicascension.ui.ScreenClock;
import com.brandon3055.brandonscore.api.TimeKeeper;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.restjack.draconicascension.LookConfig;
import dev.restjack.draconicascension.celestial.CelestialLook;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.item.properties.conditional.ConditionalItemModelProperty;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/**
 * Celestial Manipulator item (#72): the same pendant as the placed block, turning at the idle speed over the slab. The
 * item model picks it or the classic model with {@link ClassicLook}, so the item follows the client config too.
 */
public record CelestialItemRenderer(int tier) implements SpecialModelRenderer<Float> {

    public record Unbaked(int tier) implements SpecialModelRenderer.Unbaked<Float> {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(b ->
                b.group(Codec.INT.optionalFieldOf("tier", 1).forGetter(Unbaked::tier)).apply(b, Unbaked::new));

        @Override
        public MapCodec<Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public SpecialModelRenderer<Float> bake(SpecialModelRenderer.BakingContext context) {
            return new CelestialItemRenderer(Math.max(1, Math.min(CreativeLook.LOOK, tier))); // 4: Creative look (#503)
        }
    }

    @Override
    public Float extractArgument(ItemStack stack) {
        return (ScreenClock.ticks(TimeKeeper.getClientTick()) * CelestialLook.IDLE) % 360F;
    }

    @Override
    public void submit(@Nullable Float angle, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean hasFoil, int outlineColor) {
        PendantModel.submit(pose, collector, tier, angle == null ? 0 : angle, light);
    }

    @Override
    public void getExtents(Consumer<Vector3fc> output) {
        PendantModel.extents(output);
    }

    /** Item model condition {@code draconicascension:celestial_classic_look}: true when the client config picks CLASSIC. */
    public record ClassicLook() implements ConditionalItemModelProperty {
        public static final MapCodec<ClassicLook> MAP_CODEC = MapCodec.unit(new ClassicLook());

        @Override
        public boolean get(ItemStack stack, @Nullable ClientLevel level, @Nullable LivingEntity entity, int seed, ItemDisplayContext context) {
            return LookConfig.celestial() == CelestialLook.Look.CLASSIC;
        }

        @Override
        public MapCodec<ClassicLook> type() {
            return MAP_CODEC;
        }
    }
}
