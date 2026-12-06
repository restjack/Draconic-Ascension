package dev.restjack.draconicascension.vault.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import dev.restjack.draconicascension.riftcharge.ChargeService;
import dev.restjack.draconicascension.vault.RiftRemote;
import dev.restjack.draconicascension.vault.RiftTabletItem;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import org.lwjgl.glfw.GLFW;

import java.util.UUID;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Client half of the Rift Tablet and Rift Terminal (job 19, part 2): the hotkey (Alt+V; press opens the list of the
 * tablet held or worn, press again closes the list or the remote vault screen) and the list packets.
 */
public final class RiftRemoteClient {
    private RiftRemoteClient() {}

    static final KeyMapping.Category CATEGORY = new KeyMapping.Category(Identifier.fromNamespaceAndPath(MODID, "rift_tablet"));
    public static final KeyMapping KEY = new KeyMapping("key.draconicascension.rift_tablet", KeyConflictContext.IN_GAME, KeyModifier.ALT,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, CATEGORY);

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.registerCategory(CATEGORY);
            e.register(KEY);
        });
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(RiftRemote.Down.TYPE, (payload, context) ->
                RiftListScreen.Screen.receive(JsonParser.parseString(payload.json()).getAsJsonObject())));
        RiftTabletItem.openList = RiftRemoteClient::askList;
        RiftTabletItem.clientKey = KEY::getTranslatedKeyMessage;
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
    }

    static void askList(UUID tablet) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(RiftRemote.Up.TYPE)) return;
        JsonObject o = new JsonObject();
        o.addProperty("a", "list");
        o.addProperty("t", tablet.toString());
        ClientPacketDistributor.sendToServer(new RiftRemote.Up(o.toString()));
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        while (KEY.consumeClick()) {
            UUID id = RiftTabletItem.id(findWorn(mc.player));
            // no tablet held or worn: the press is dropped silently (Alt+V may be bound to other things too)
            if (id != null) askList(id);
        }
    }

    /** In a screen the in-game key doesn't fire: the list and a remote vault screen close on it here. */
    static boolean closes(KeyEvent event) {
        return KEY.matches(event) && KEY.getKeyModifier().isActive(KeyConflictContext.GUI);
    }

    /** The first Rift Tablet held (main hand, off hand) or worn in a charm slot, or EMPTY. */
    static ItemStack findWorn(Player p) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack s = p.getItemInHand(hand);
            if (s.getItem() instanceof RiftTabletItem) return s;
        }
        IItemHandlerModifiable h = ChargeService.curios(p);
        if (h != null) for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).getItem() instanceof RiftTabletItem) return h.getStackInSlot(i);
        return ItemStack.EMPTY;
    }
}
