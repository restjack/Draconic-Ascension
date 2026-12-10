package dev.restjack.draconicascension.drakegear.client;

import com.brandon3055.brandonscore.client.model.DummyHumanoidModel;
import com.brandon3055.draconicevolution.client.render.item.ModularToolItemModel;
import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.restjack.draconicascension.drakegear.DrakeGear;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterConditionalItemModelPropertyEvent;
import net.neoforged.neoforge.client.event.RegisterItemModelsEvent;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import org.joml.Matrix4fc;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Client side of the Drake gear: the 3D item models and the worn chestpiece.
 * <p>
 * Two looks (#180), picked by the client option "Drake gear look" ({@code LookConfig.drakeLook()}): DA's own models
 * (default) or Draconic's. The {@code items/drake_*.json} files choose with the condition
 * {@code draconicascension:drake_own_look} ({@link DrakeOwnLook}): DA's own JSON meshes
 * ({@code models/item/drake_mesh/}, from {@code tools/make_drake_meshes.py}), or the Draconic model below. Worn, DA's
 * chestpiece is drawn by {@link DrakeWornLayer}. In the inventory both looks show DA's flat icons.
 * <p>
 * The Draconic look:
 * Draconic's own model type ({@code draconicevolution:modular_tool}) only accepts tiers 1-3, so the Drake items use
 * {@code draconicascension:drake_tool}, which bakes Draconic's model at tier 0 (Draconium). Its renderers then load the
 * textures {@code draconicevolution:textures/item/equipment/draconium_<tool>.png} and {@code shader_fallback_draconium.png},
 * which DA ships (our own, from {@code tools/make_drake_gear_art.py}). The worn chestpiece is drawn by Draconic's
 * model with the same skin; the dummy render properties stop the vanilla armour layer from drawing under it, as
 * Draconic does for its own chestpieces.
 */
public final class DrakeGearClient {
    private DrakeGearClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterItemModelsEvent e) -> e.register(Identifier.fromNamespaceAndPath(MODID, "drake_tool"), DrakeToolModel.MAP_CODEC));
        modBus.addListener((RegisterClientExtensionsEvent e) -> e.registerItem(DummyHumanoidModel.DUMMY_ITEM_RENDER_PROPS, DrakeGear.CHESTPIECE.get()));
        modBus.addListener((RegisterConditionalItemModelPropertyEvent e) -> e.register(Identifier.fromNamespaceAndPath(MODID, "drake_own_look"), DrakeOwnLook.MAP_CODEC));
        DrakeWornLayer.register(modBus);
    }

    /** {@code {"type": "draconicascension:drake_tool", "base": <base model>, "family": "pickaxe" | "sword" | "bow" | "chestpiece"}} */
    public record DrakeToolModel(Identifier base, String family) implements ItemModel.Unbaked {
        public static final MapCodec<DrakeToolModel> MAP_CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                Identifier.CODEC.fieldOf("base").forGetter(DrakeToolModel::base),
                Codec.STRING.fieldOf("family").forGetter(DrakeToolModel::family)
        ).apply(i, DrakeToolModel::new));

        private ModularToolItemModel.Unbaked draconic() {
            return new ModularToolItemModel.Unbaked(base, family, 0);
        }

        @Override
        public MapCodec<DrakeToolModel> type() {
            return MAP_CODEC;
        }

        @Override
        public void resolveDependencies(ResolvableModel.Resolver resolver) {
            draconic().resolveDependencies(resolver);
        }

        @Override
        public ItemModel bake(ItemModel.BakingContext context, Matrix4fc transformation) {
            return draconic().bake(context, transformation);
        }
    }
}
