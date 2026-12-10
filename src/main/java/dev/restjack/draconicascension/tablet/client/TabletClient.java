package dev.restjack.draconicascension.tablet.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.blaze3d.platform.InputConstants;
import dev.restjack.draconicascension.gadget.client.TabletScreens;
import dev.restjack.draconicascension.riftcharge.ChargeService;
import dev.restjack.draconicascension.tablet.TabletItem;
import dev.restjack.draconicascension.tablet.TabletNet;
import dev.restjack.draconicascension.tablet.Tablets;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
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

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;


/**
 * Client half of the Portal Tablet (job 07): the four hotkeys (all rebindable in Controls), the packets from the
 * server, and finding the tablet the player holds or wears. While a tablet is held (either hand) or worn in a Curios
 * charm slot and no screen is open: hold ` for the quick wheel, Alt+T opens the screen, Alt+B opens a portal Back,
 * Alt+H Recall home. The server checks again on every action.
 */
public final class TabletClient {
    private TabletClient() {}

    /** The one DA group in Controls (#130). */
    static final KeyMapping.Category CATEGORY = dev.restjack.draconicascension.ui.DAKeys.CATEGORY;
    /** Hold for the quick wheel; let go to open what is under the mouse. Bound by key position (the key left of 1). */
    public static final KeyMapping WHEEL = new KeyMapping("key.draconicascension.tablet_wheel", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_GRAVE_ACCENT, CATEGORY);
    public static final KeyMapping OPEN = new KeyMapping("key.draconicascension.tablet_open", KeyConflictContext.IN_GAME, KeyModifier.ALT,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_T, CATEGORY);
    public static final KeyMapping BACK = new KeyMapping("key.draconicascension.tablet_back", KeyConflictContext.IN_GAME, KeyModifier.ALT,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, CATEGORY);
    public static final KeyMapping HOME = new KeyMapping("key.draconicascension.tablet_home", KeyConflictContext.IN_GAME, KeyModifier.ALT,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, CATEGORY);

    /**
     * A key's name as the player bound it (#255; #214 audit). The grave key's own name is a lone "`", so it says where
     * the key is too.
     */
    public static Component keyName(KeyMapping key) {
        if (key.saveString().equals("key.keyboard.grave.accent")) return Component.translatable("screen.draconicascension.dislocator_tablet.key.grave");
        return key.getTranslatedKeyMessage();
    }

    /** The last state seen per tablet: the wheel draws it at once, the tooltip shows the point count. */
    private static final Map<String, JsonObject> LAST = new HashMap<>();

    /** Audit L29: another server's tablets; forgotten on logout. */
    public static void clear() {
        LAST.clear();
    }

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(WHEEL);
            e.register(OPEN);
            e.register(BACK);
            e.register(HOME);
        });
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(TabletNet.Down.TYPE, (payload, context) -> {
            JsonObject msg = JsonParser.parseString(payload.json()).getAsJsonObject();
            if (msg.has("tid") && !msg.has("gone")) remember(msg.get("tid").getAsString(), msg);
            TabletScreens.deliver(msg);
        }));
        Tablets.openScreen = stack -> {
            UUID id = TabletItem.id(stack);
            TabletScreens.openScreen(id == null ? "" : id.toString());
        };
        TabletItem.clientPointCount = id -> {
            JsonObject s = LAST.get(id.toString());
            return s != null && s.has("np") ? s.get("np").getAsInt() : -1;
        };
        TabletItem.clientKeys = () -> new Component[]{WHEEL.getTranslatedKeyMessage(), OPEN.getTranslatedKeyMessage(),
                BACK.getTranslatedKeyMessage(), HOME.getTranslatedKeyMessage()};
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> tick());
    }

    private static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        ItemStack t = findWorn(mc.player);
        if (t.isEmpty()) {
            // No tablet held or worn: drop the presses silently (the keys ` and Alt+T/B/H are used for other things too).
            while (OPEN.consumeClick()) {}
            while (BACK.consumeClick()) {}
            while (HOME.consumeClick()) {}
            while (WHEEL.consumeClick()) {}
            return;
        }
        UUID id = TabletItem.id(t);
        String tid = id == null ? "" : id.toString();
        if (WHEEL.isDown()) {
            while (WHEEL.consumeClick()) {}
            TabletScreens.openWheel(tid);
            return;
        }
        while (OPEN.consumeClick()) {
            TabletScreens.openScreen(tid);
            return;
        }
        while (BACK.consumeClick()) hotkey(tid, "back");
        while (HOME.consumeClick()) hotkey(tid, "home");
    }

    /** A hotkey action: the server answers in the action bar (there is no screen). */
    private static void hotkey(String tid, String action) {
        JsonObject m = new JsonObject();
        m.addProperty("tid", tid.isEmpty() ? "worn" : tid);
        m.addProperty("a", action);
        m.addProperty("hk", true);
        send(m);
    }

    public static void send(JsonObject msg) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(TabletNet.Up.TYPE)) return;
        ClientPacketDistributor.sendToServer(new TabletNet.Up(msg.toString()));
    }

    public static JsonObject lastState(String tid) {
        JsonObject s = tid == null || tid.isEmpty() ? null : LAST.get(tid);
        return s == null ? null : s.deepCopy();
    }

    public static void remember(String tid, JsonObject state) {
        if (tid == null || tid.isEmpty()) return;
        JsonObject before = LAST.get(tid);
        // only the wheel and Portal page get the wheel list: keep the last one so the wheel draws at once next time
        if (before != null && before.has("wheel") && !state.has("wheel")) state.add("wheel", before.get("wheel"));
        LAST.put(tid, state);
    }

    // ------------------------------------------------------------------ finding the tablet (client copy; the server checks again)

    /** The first tablet held (main hand, off hand) or worn in a charm slot, or EMPTY. */
    public static ItemStack findWorn(Player p) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack s = p.getItemInHand(hand);
            if (s.getItem() instanceof TabletItem) return s;
        }
        IItemHandlerModifiable h = ChargeService.curios(p);
        if (h != null) for (int i = 0; i < h.getSlots(); i++) if (h.getStackInSlot(i).getItem() instanceof TabletItem) return h.getStackInSlot(i);
        return ItemStack.EMPTY;
    }

    /** The tablet with this UUID held or worn ("" = any tablet held or worn), or EMPTY. */
    public static ItemStack find(Player p, String tid) {
        if (tid == null || tid.isEmpty()) return findWorn(p);
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack s = p.getItemInHand(hand);
            if (matches(s, tid)) return s;
        }
        IItemHandlerModifiable h = ChargeService.curios(p);
        if (h != null) for (int i = 0; i < h.getSlots(); i++) if (matches(h.getStackInSlot(i), tid)) return h.getStackInSlot(i);
        return ItemStack.EMPTY;
    }

    private static boolean matches(ItemStack s, String tid) {
        UUID id = TabletItem.id(s);
        return id != null && id.toString().equals(tid);
    }

    /** Where the tablet is: "worn", "held", or "" (client view, for the Settings page). */
    public static String where(Player p, String tid) {
        for (InteractionHand hand : InteractionHand.values()) if (matches(p.getItemInHand(hand), tid)) return "held";
        IItemHandlerModifiable h = ChargeService.curios(p);
        if (h != null) for (int i = 0; i < h.getSlots(); i++) if (matches(h.getStackInSlot(i), tid)) return "worn";
        return "";
    }
}
