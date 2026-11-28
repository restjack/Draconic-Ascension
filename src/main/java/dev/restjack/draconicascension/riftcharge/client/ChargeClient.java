package dev.restjack.draconicascension.riftcharge.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import dev.restjack.draconicascension.riftcharge.ChargeNet;
import dev.restjack.draconicascension.riftcharge.RiftCharge;
import dev.restjack.draconicascension.riftcharge.RiftLink;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/** Client half of Rift charging: the charging page keybind (#46), both screens and their packets. */
public final class ChargeClient {
    private ChargeClient() {}

    static final KeyMapping.Category CATEGORY = new KeyMapping.Category(Identifier.fromNamespaceAndPath(MODID, "rift"));
    public static final KeyMapping PAGE_KEY = new KeyMapping("key.draconicascension.rift_page", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_K, CATEGORY);

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.registerCategory(CATEGORY);
            e.register(PAGE_KEY);
        });
        modBus.addListener((net.neoforged.neoforge.client.event.EntityRenderersEvent.RegisterRenderers e) ->
                e.registerBlockEntityRenderer(RiftCharge.TILE.get(), ChargerRenderer::new));
        modBus.addListener((RegisterMenuScreensEvent e) -> {
            e.register(RiftCharge.MENU.get(), ChargerScreen.Screen::new);
            e.register(RiftCharge.SLOTS_MENU.get(), RiftSlotsScreen.Screen::new);
        });
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(ChargeNet.Down.TYPE, (payload, context) -> {
            JsonObject msg = JsonParser.parseString(payload.json()).getAsJsonObject();
            var screen = Minecraft.getInstance().screen;
            if (msg.get("s").getAsString().equals("rslots")) {
                if (screen instanceof RiftSlotsScreen.Screen r) r.receive(msg);
            } else if (msg.get("s").getAsString().equals("page")) {
                if (screen instanceof ChargePageScreen p) p.receive(msg);
            } else if (screen instanceof ChargerScreen.Screen c) {
                c.receive(msg);
            }
        }));
        RiftCharge.openPage = ChargeClient::openPage;
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.ItemTooltipEvent e) -> {
            if (RiftLink.is(e.getItemStack().getItem()))
                e.getToolTip().add(1, Component.translatable("tooltip.draconicascension.rift_link.retired").withStyle(ChatFormatting.RED));
        });
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            while (PAGE_KEY.consumeClick()) if (Minecraft.getInstance().screen == null) openPage();
        });
    }

    static void openPage() {
        Minecraft.getInstance().setScreen(new ChargePageScreen());
    }

    /** The Rift Crystal screen's Extras page opens the #53 slot screen through this. */
    public static void openRiftSlots(net.minecraft.core.BlockPos pos) {
        JsonObject m = new JsonObject();
        m.addProperty("s", "rslots");
        m.addProperty("a", "open");
        m.addProperty("x", pos.getX());
        m.addProperty("y", pos.getY());
        m.addProperty("z", pos.getZ());
        send(m);
    }

    static boolean connected() {
        var c = Minecraft.getInstance().getConnection();
        return c != null && c.hasChannel(ChargeNet.Up.TYPE);
    }

    static void send(JsonObject msg) {
        if (connected()) ClientPacketDistributor.sendToServer(new ChargeNet.Up(msg.toString()));
    }
}
