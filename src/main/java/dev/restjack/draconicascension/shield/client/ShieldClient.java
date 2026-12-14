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
 * J would clash with common map mods). Step 3: Shield plant (Alt+P) plants the dome where you stand, or picks it up;
 * ripples come with their own packet. A key press is only sent while a gauntlet is worn (a Curios hands slot or the off
 * hand), so the keys cost nothing for everyone else; the server checks everything and answers on the action bar.
 * <p>
 * #506: the options key opens the gauntlet's settings screen ({@link ShieldScreen}) for the worn gauntlet, or for one
 * held in the main hand; it no longer cycles who passes (the screen has it, with reflect). A right-click with the
 * gauntlet in the main hand opens it too.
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
    /** #513: the Chrono burst on the block you look at (Alt+R: R is free in vanilla; Alt+G is the settings screen). */
    public static final KeyMapping CHRONO = new KeyMapping("key.draconicascension.chrono_burst", KeyConflictContext.IN_GAME, KeyModifier.ALT,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, DAKeys.CATEGORY);

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> {
            e.register(ShieldNet.Dome.TYPE, (dome, context) -> context.enqueueWork(() -> ShieldDomes.receive(dome)));
            e.register(ShieldNet.Ripple.TYPE, (ripple, context) -> context.enqueueWork(() -> ShieldDomes.ripple(ripple)));
        });
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.register(PULSE);
            e.register(OPTIONS);
            e.register(PLANT);
            e.register(CHRONO);
        });
        ShieldGauntletItem.pulseKey = PULSE::getTranslatedKeyMessage;
        ShieldGauntletItem.optionsKey = OPTIONS::getTranslatedKeyMessage;
        ShieldGauntletItem.plantKey = PLANT::getTranslatedKeyMessage;
        dev.restjack.draconicascension.chrono.ChronoBurstModuleItem.burstKey = CHRONO::getTranslatedKeyMessage;
        ShieldGauntletItem.openHeld = () -> ShieldScreen.open(ShieldService.TARGET_MAIN_HAND);
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> keys());
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent.AfterTranslucentParticles e) -> ShieldDomes.render(e));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> ShieldDomes.clear());
    }

    private static void keys() {
        Minecraft mc = Minecraft.getInstance();
        boolean online = mc.player != null && mc.screen == null && mc.getConnection() != null && mc.getConnection().hasChannel(ShieldNet.Key.TYPE);
        boolean ready = online && !ShieldService.worn(mc.player, null).isEmpty();
        while (PULSE.consumeClick()) if (ready) send(ShieldNet.Key.PULSE);
        // #506: the settings screen, for the worn gauntlet or else one in the main hand
        while (OPTIONS.consumeClick()) {
            if (ready) ShieldScreen.open(ShieldService.TARGET_WORN);
            else if (online && mc.player.getMainHandItem().getItem() instanceof ShieldGauntletItem) ShieldScreen.open(ShieldService.TARGET_MAIN_HAND);
        }
        while (PLANT.consumeClick()) if (ready) send(ShieldNet.Key.PLANT);
        while (CHRONO.consumeClick()) if (ready && dev.restjack.draconicascension.chrono.ChronoBurst.module(mc.player) != null) send(ShieldNet.Key.CHRONO);
    }

    private static void send(int action) {
        ClientPacketDistributor.sendToServer(new ShieldNet.Key(action));
    }
}
