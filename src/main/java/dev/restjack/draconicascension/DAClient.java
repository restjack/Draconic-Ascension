package dev.restjack.draconicascension;

import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.brandon3055.brandonscore.client.shader.ShaderDraw;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.serialization.MapCodec;
import dev.restjack.draconicascension.fusion.FusionConductorGui;
import dev.restjack.draconicascension.fusion.RenderItemFusionConductor;
import dev.restjack.draconicascension.fusion.RenderTileFusionConductor;
import dev.restjack.draconicascension.monitor.CoreMonitorGui;
import dev.restjack.draconicascension.monitor.RenderTileCoreMonitor;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.special.SpecialModelRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent;
import org.joml.Vector3fc;

import java.util.List;
import java.util.function.Consumer;

/** Client registration for the Fusion Conductor and Core Monitor: renderers, screens, item model. */
public final class DAClient {
    private DAClient() {}

    /**
     * Mods list: Config button opens NeoForge's screen built from every DA config file. Names come from
     * draconicascension.configuration.* in en_us.json, tooltips from the option comments. Server files are editable
     * only in single player (NeoForge's rule).
     */
    static void configScreen(net.neoforged.fml.ModContainer container) {
        container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
                net.neoforged.neoforge.client.gui.ConfigurationScreen::new);
    }

    static void register(IEventBus modBus) {
        AutoJoin.register(); // test instances: open a set world from the title screen
        dev.restjack.draconicascension.client.EnergyLanguage.register(); // RF or OP in DA's text (#301)
        dev.restjack.draconicascension.ui.DAKeys.register(modBus); // one "Draconic Ascension" group in Controls (#130)
        dev.restjack.draconicascension.ui.ShiftTooltip.shiftDown = () -> net.minecraft.client.Minecraft.getInstance().hasShiftDown(); // short tooltips, details with Shift (#447)
        dev.restjack.draconicascension.client.AuroraShader.register(modBus); // DA's crystal shader (#174)
        dev.restjack.draconicascension.client.AuroraBatch.register(); // many crystals in one draw (#260)
        dev.restjack.draconicascension.client.SteelDraw.register(modBus); // still crystal parts from GPU buffers (#359)
        // job 17: the server's pedestal, tablet and chaos crop numbers, kept while playing on it
        modBus.addListener(dev.restjack.draconicascension.ui.SidesSceneRender::register); // 3D sides view (#182)
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(dev.restjack.draconicascension.ui.SidesNet.Answer.TYPE,
                (payload, context) -> dev.restjack.draconicascension.ui.SidesScene.receive(payload)));
        // #453: /da report puts its text on the clipboard
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(ReportCommand.Copy.TYPE, (payload, context) -> {
            net.minecraft.client.Minecraft mc = net.minecraft.client.Minecraft.getInstance();
            mc.keyboardHandler.setClipboard(payload.text());
            mc.gui.getChat().addClientSystemMessage(net.minecraft.network.chat.Component.translatable("command.draconicascension.report.copied")
                    .withStyle(dev.restjack.draconicascension.ui.Feedback.Kind.DONE.colour));
        }));
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(TuningSync.Payload.TYPE, (payload, context) -> TuningSync.receive(payload.json())));
        // audit L29: one logout listener for the client caches that hold another world's positions or tiles. Run 3's
        // model caches (CrystalCache, CachedGeo) hold geometry per tier and state, nothing per world, so they stay.
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> {
            TuningSync.clear();
            dev.restjack.draconicascension.catalyst.client.CatalystRenderer.clearCache();
            dev.restjack.draconicascension.catalyst.client.CatalystClient.clear();
            dev.restjack.draconicascension.ui.LocateMarks.clear();
            dev.restjack.draconicascension.rift.client.RiftBeamFX.clear();
            dev.restjack.draconicascension.tablet.client.TabletClient.clear();
        });
        NeoForge.EVENT_BUS.addListener(dev.restjack.draconicascension.ui.LocateMarks::render); // #91: every screen's Locate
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
                    // Same as ExtractedModel.submit, but writes the item's light/overlay straight into the buffer instead
                    // of copying every vertex into a new model first.
                    for (ExtractedModel.Batch batch : geometry.batches()) {
                        boolean shader = ShaderDraw.hasParameters(batch.type());
                        RenderType type = shader ? ShaderDraw.withPose(batch.type(), pose.last().pose()) : batch.type();
                        List<ExtractedModel.Vertex> vertices = batch.vertices();
                        collector.submitCustomGeometry(pose, type, (transform, buffer) -> {
                            for (ExtractedModel.Vertex v : vertices) {
                                if (shader) buffer.addVertex(v.x(), v.y(), v.z());
                                else buffer.addVertex(transform, v.x(), v.y(), v.z());
                                buffer.setColor(v.color()).setUv(v.u(), v.v()).setOverlay(overlay).setLight(light);
                                if (shader) buffer.setNormal(v.nx(), v.ny(), v.nz());
                                else buffer.setNormal(transform, v.nx(), v.ny(), v.nz());
                            }
                        });
                    }
                }

                @Override
                public void getExtents(Consumer<Vector3fc> output) { renderer.getExtents(output); }
            };
        }
    }
}
