package dev.restjack.draconicascension.drakegear.client;

import com.brandon3055.brandonscore.client.model.DummyHumanoidModel;
import dev.restjack.draconicascension.drakegear.DrakeGear;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/**
 * Client side of the Drake gear: the worn chestpiece.
 * <p>
 * The items use plain flat (2D) item models, like Draconic's own tools by default. The worn chestpiece is drawn by
 * Draconic's model, which loads {@code draconicevolution:textures/item/equipment/draconium_chestpeice.png} and
 * {@code shader_fallback_draconium.png} (DA ships both, drawn for DA); the dummy render properties stop the vanilla
 * armour layer from drawing under it, as Draconic does for its own chestpieces.
 */
public final class DrakeGearClient {
    private DrakeGearClient() {}

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterClientExtensionsEvent e) -> e.registerItem(DummyHumanoidModel.DUMMY_ITEM_RENDER_PROPS, DrakeGear.CHESTPIECE.get()));
    }
}
