package dev.restjack.draconicascension.drakegear.client;

import com.brandon3055.brandonscore.BrandonsCore;
import com.brandon3055.brandonscore.api.TechLevel;
import com.brandon3055.brandonscore.client.render.ExtractedModel;
import com.brandon3055.draconicevolution.client.model.ModularChestpieceModel;
import com.google.common.reflect.TypeToken;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.restjack.draconicascension.LookConfig;
import dev.restjack.draconicascension.drakegear.DrakeGear;
import dev.restjack.draconicascension.drakegear.DrakeLook;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.util.context.ContextKey;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent;
import org.jspecify.annotations.Nullable;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Draws DA's own worn Drake chestpiece (#180) on players, armour stands and other humanoid mobs, while the client option
 * "Drake gear look" is {@link DrakeLook#OWN}. Built like Brandon's Core's equipped item layer: the geometry is taken
 * while the entity can still be read ({@link #extract}) and handed to the frame through the render state.
 * <p>
 * In that look the chestpiece tells Brandon's Core's layer not to draw Draconic Evolution's model
 * ({@code DrakeGear.Chestpiece.shouldRenderInSlot}). The one part of that model DA keeps is Draconic's shield bubble
 * (shown while a shield module is up): Draconic's model is run with every draw except the shield's thrown away. That
 * is Draconic's effect for its own shield module, not art.
 */
public final class DrakeWornLayer<S extends HumanoidRenderState, M extends HumanoidModel<S>> extends RenderLayer<S, M> {
    private static final ContextKey<ExtractedModel> GEOMETRY = new ContextKey<>(Identifier.fromNamespaceAndPath(MODID, "drake_chestpiece"));
    private static DrakeChestpieceModel own, ownOverArmor;
    private static ModularChestpieceModel<LivingEntity> shield, shieldOverArmor;

    private DrakeWornLayer(RenderLayerParent<S, M> renderer) {
        super(renderer);
    }

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterRenderStateModifiersEvent e) -> modifiers(e));
        modBus.addListener((EntityRenderersEvent.AddLayers e) -> layers(e));
    }

    @Override
    public void submit(PoseStack pose, SubmitNodeCollector collector, int light, S state, float yRot, float xRot) {
        ExtractedModel geometry = state.getRenderData(GEOMETRY);
        if (geometry != null) geometry.submit(pose, collector);
    }

    private static void modifiers(RegisterRenderStateModifiersEvent event) {
        event.registerEntityModifier(new TypeToken<LivingEntityRenderer<LivingEntity, LivingEntityRenderState, ?>>() {}, (entity, state) -> {
            if (!(state instanceof HumanoidRenderState humanoid)) return;
            humanoid.setRenderData(GEOMETRY, null);
            if (LookConfig.drakeLook() != DrakeLook.OWN) return;
            if (Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(entity) instanceof LivingEntityRenderer<?, ?, ?> living
                    && living.getModel() instanceof HumanoidModel<?> model) {
                humanoid.setRenderData(GEOMETRY, extract(entity, humanoid, model));
            }
        });
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static void layers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) {
            LivingEntityRenderer renderer = event.getPlayerRenderer(skin);
            if (renderer != null) renderer.addLayer(new DrakeWornLayer(renderer));
        }
        for (var type : event.getEntityTypes()) {
            EntityRenderer r = event.getRenderer(type);
            if (r instanceof LivingEntityRenderer<?, ?, ?> renderer && renderer.getModel() instanceof HumanoidModel)
                ((LivingEntityRenderer) renderer).addLayer(new DrakeWornLayer((LivingEntityRenderer) renderer));
        }
    }

    /** The chestpiece's geometry for this frame, or null when the entity wears none that shows. */
    @SuppressWarnings({"rawtypes", "unchecked"})
    private static @Nullable ExtractedModel extract(LivingEntity entity, HumanoidRenderState state, HumanoidModel parent) {
        ItemStack chest = entity.getItemBySlot(EquipmentSlot.CHEST);
        EquipmentSlot slot = EquipmentSlot.CHEST;
        ItemStack stack = chest;
        if (!(stack.getItem() instanceof DrakeGear.Chestpiece)) {
            slot = null; // a Curios slot
            stack = BrandonsCore.equipmentManager == null ? ItemStack.EMPTY
                    : BrandonsCore.equipmentManager.findMatchingItem(s -> s.getItem() instanceof DrakeGear.Chestpiece, entity);
        }
        if (!(stack.getItem() instanceof DrakeGear.Chestpiece item) || !item.wornVisible(entity, stack, slot)) return null;
        boolean overArmor = slot == null && !chest.isEmpty() && chest.has(DataComponents.EQUIPPABLE);

        parent.setupAnim(state);
        ExtractedModel.Capture capture = new ExtractedModel.Capture();
        PoseStack pose = new PoseStack();
        if (own == null) {
            own = new DrakeChestpieceModel(false);
            ownOverArmor = new DrakeChestpieceModel(true);
        }
        (overArmor ? ownOverArmor : own).render(parent, entity.isBaby(), pose, capture, state.lightCoords, OverlayTexture.NO_OVERLAY);

        if (shield == null) {
            shield = new ModularChestpieceModel<>(TechLevel.DRACONIUM, false);
            shieldOverArmor = new ModularChestpieceModel<>(TechLevel.DRACONIUM, true);
        }
        ModularChestpieceModel<LivingEntity> de = overArmor ? shieldOverArmor : shield;
        net.neoforged.neoforge.client.ClientHooks.copyModelProperties(parent, de);
        float partial = state.ageInTicks - entity.tickCount;
        de.render(entity, pose, shieldOnly(capture), stack.copy(), state.lightCoords, OverlayTexture.NO_OVERLAY, partial);
        return capture.finish();
    }

    /** Passes on only the draws of Draconic's shield bubble; everything else Draconic's model draws goes nowhere. */
    private static MultiBufferSource shieldOnly(MultiBufferSource out) {
        RenderPipeline shieldPipeline = com.brandon3055.draconicevolution.client.DEShaders.CHESTPIECE_SHIELD_SHADER.pipeline(VertexFormat.Mode.TRIANGLES);
        return type -> type.pipeline() == shieldPipeline ? out.getBuffer(type) : NOWHERE;
    }

    private static final VertexConsumer NOWHERE = new VertexConsumer() {
        @Override public VertexConsumer addVertex(float x, float y, float z) { return this; }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) { return this; }
        @Override public VertexConsumer setColor(int color) { return this; }
        @Override public VertexConsumer setUv(float u, float v) { return this; }
        @Override public VertexConsumer setUv1(int u, int v) { return this; }
        @Override public VertexConsumer setUv2(int u, int v) { return this; }
        @Override public VertexConsumer setNormal(float x, float y, float z) { return this; }
        @Override public VertexConsumer setLineWidth(float width) { return this; }
    };
}
