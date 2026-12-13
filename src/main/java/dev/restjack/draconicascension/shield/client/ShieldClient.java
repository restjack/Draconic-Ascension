package dev.restjack.draconicascension.shield.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.restjack.draconicascension.shield.ShieldGauntletItem;
import dev.restjack.draconicascension.shield.ShieldNet;
import dev.restjack.draconicascension.shield.ShieldService;
import dev.restjack.draconicascension.ui.DAKeys;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

/**
 * Shield Gauntlet client wiring (#500): the dome packet and the dome render go to {@link ShieldDomes}. Step 2 adds two
 * keys in the Draconic Ascension group of Controls: Shield pulse (G) sends the knockback pulse; Shield options (Alt+G;
 * J would clash with common map mods) cycles who passes as a friend, and sneak + Shield options turns reflect on or
 * off. Step 3: Shield plant (Alt+P) plants the dome where you stand, or picks it up; ripples come with their own packet.
 * A key press is only sent while a gauntlet is worn (a Curios hands slot or the off hand), so the keys cost
 * nothing for everyone else; the server checks everything and answers on the action bar.
 */
public final class ShieldClient {
    private ShieldClient() {}

    public static final KeyMapping PULSE = new KeyMapping("key.draconicascension.shield_pulse", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, DAKeys.CATEGORY);
    public static final KeyMapping OPTIONS = new KeyMapping("key.draconicascension.shield_options", KeyConflictContext.IN_GAME, KeyModifier.ALT,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, DAKeys.CATEGORY);
    /** Step 3: plant the dome where you stand, or pick it up (Alt+P: P for plant; G with Ctrl would fire while sprinting). */
    public static final KeyMapping PLANT = new KeyMapping("key.draconicascension.shield_plant", KeyConflictContext.IN_GAME, KeyModifier.ALT,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_P, DAKeys.CATEGORY);

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> {
            e.register(ShieldNet.Dome.TYPE, (dome, context) -> context.enqueueWork(() -> ShieldDomes.receive(dome)));
            e.register(ShieldNet.Ripple.TYPE, (ripple, context) -> context.enqueueWork(() -> ShieldDomes.ripple(ripple)));
        });
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(PULSE);
            e.register(OPTIONS);
            e.register(PLANT);
        });
        ShieldGauntletItem.pulseKey = PULSE::getTranslatedKeyMessage;
        ShieldGauntletItem.optionsKey = OPTIONS::getTranslatedKeyMessage;
        ShieldGauntletItem.plantKey = PLANT::getTranslatedKeyMessage;
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> keys());
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent.AfterTranslucentParticles e) -> ShieldDomes.render(e));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> ShieldDomes.clear());
    }

    private static void keys() {
        Minecraft mc = Minecraft.getInstance();
        boolean ready = mc.player != null && mc.screen == null && mc.getConnection() != null && mc.getConnection().hasChannel(ShieldNet.Key.TYPE)
                && !ShieldService.worn(mc.player, null).isEmpty();
        while (PULSE.consumeClick()) if (ready) send(ShieldNet.Key.PULSE);
        while (OPTIONS.consumeClick()) if (ready) send(mc.player.isShiftKeyDown() ? ShieldNet.Key.REFLECT : ShieldNet.Key.FRIENDS);
        while (PLANT.consumeClick()) if (ready) send(ShieldNet.Key.PLANT);
    }

    private static void send(int action) {
        ClientPacketDistributor.sendToServer(new ShieldNet.Key(action));
    }
}
