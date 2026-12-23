package dev.restjack.draconicascension.fusion;

import codechicken.lib.render.CCModel;
import codechicken.lib.render.model.OBJParser;
import com.brandon3055.brandonscore.api.TimeKeeper;
import com.brandon3055.draconicevolution.client.render.item.DEItemRenderer;
import com.mojang.blaze3d.vertex.PoseStack;
import dev.restjack.draconicascension.ui.ScreenClock;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/** Fusion Conductor item: the same ice crystal (DA's crystal shader, #174) and rune ring the placed block draws. */
public class RenderItemFusionConductor implements DEItemRenderer {
    private final CCModel crystal = CCModel.combine(new OBJParser(Identifier.fromNamespaceAndPath(MODID, "models/block/crystal.obj")).quads().ignoreMtl().parse().values()).backfacedCopy();

    @Override
    public void renderItem(ItemStack stack, ItemDisplayContext context, PoseStack mStack, MultiBufferSource getter, int packedLight, int packedOverlay) {
        float t = ScreenClock.ticks(TimeKeeper.getClientTick());
        RenderTileFusionConductor.body(crystal, getter, t, 0.5F, t * 2F, 0);
    }

    @Override
    public void getExtents(Consumer<org.joml.Vector3fc> output) {
        for (float x : new float[]{0.18F, 0.82F})
            for (float z : new float[]{0.18F, 0.82F})
                for (float y : new float[]{0.25F, 0.75F})
                    output.accept(new org.joml.Vector3f(x, y, z));
    }
}
