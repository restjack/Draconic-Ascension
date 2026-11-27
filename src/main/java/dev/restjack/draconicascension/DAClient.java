package dev.restjack.draconicascension;

import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import dev.restjack.draconicascension.fusion.FusionConductorGui;
import dev.restjack.draconicascension.fusion.RenderItemFusionConductor;
import dev.restjack.draconicascension.fusion.RenderTileFusionConductor;
import dev.restjack.draconicascension.monitor.CoreMonitorGui;
import dev.restjack.draconicascension.monitor.RenderTileCoreMonitor;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;
import org.joml.Vector3fc;

import java.util.function.Consumer;

/** Client registration for the Fusion Conductor and Core Monitor: renderers, screens, item model. */
public final class DAClient {
    private DAClient() {}

    static void register(IEventBus modBus) {
        modBus.addListener((EntityRenderersEvent.RegisterRenderers e) -> {
            e.registerBlockEntityRenderer(DAContent.TILE_FUSION_CONDUCTOR.get(), RenderTileFusionConductor::new);
            e.registerBlockEntityRenderer(DAContent.TILE_CORE_MONITOR.get(), RenderTileCoreMonitor::new);
        });
        modBus.addListener((RegisterMenuScreensEvent e) -> {
            e.register(DAContent.MENU_FUSION_CONDUCTOR.get(), FusionConductorGui.Screen::new);
            e.register(DAContent.MENU_CORE_MONITOR.get(), CoreMonitorGui.Screen::new);
        });
        modBus.addListener((RegisterSpecialModelRendererEvent e) ->
                e.register(Identifier.fromNamespaceAndPath(DraconicAscension.MODID, "fusion_conductor"), ConductorItem.MAP_CODEC));
    }

    /** Copy of the fork's DESpecialItemRenderers.FusionConductorUnbaked: MC26 special model, stack state frozen at extraction. */
    public record ConductorItem() implements SpecialModelRenderer.Unbaked<ExtractedModel> {
        public static final MapCodec<ConductorItem> MAP_CODEC = MapCodec.unit(new ConductorItem());

        @Override
        public MapCodec<ConductorItem> type() { return MAP_CODEC; }

        @Override
        public SpecialModelRenderer<ExtractedModel> bake(SpecialModelRenderer.BakingContext context) {
            RenderItemFusionConductor renderer = new RenderItemFusionConductor();
            return new SpecialModelRenderer<>() {
                @Override
                public ExtractedModel extractArgument(ItemStack stack) {
                    ExtractedModel.Capture capture = new ExtractedModel.Capture();
                    renderer.renderItem(stack.copy(), ItemDisplayContext.NONE, new PoseStack(), capture, 0, 0);
                    return capture.finish();
                }

                @Override
                public void submit(ExtractedModel geometry, PoseStack pose, SubmitNodeCollector collector, int light, int overlay, boolean hasFoil, int outlineColor) {
                    if (geometry == null) return;
                    new ExtractedModel(geometry.batches().stream().map(batch -> new ExtractedModel.Batch(batch.type(),
                            batch.vertices().stream().map(v -> new ExtractedModel.Vertex(v.x(), v.y(), v.z(), v.color(),
                                    v.u(), v.v(), overlay, light, v.nx(), v.ny(), v.nz())).toList())).toList()).submit(pose, collector);
                }

                @Override
                public void getExtents(Consumer<Vector3fc> output) { renderer.getExtents(output); }
            };
        }
    }
}
