package dev.restjack.draconicascension.laserdrill.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.restjack.draconicascension.laserdrill.LaserDrillItem;
import dev.restjack.draconicascension.laserdrill.LaserDrillMath;
import dev.restjack.draconicascension.laserdrill.LaserDrillNet;
import dev.restjack.draconicascension.ui.DAKeys;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.common.NeoForge;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;

/**
 * Crystal Laser Drill client wiring (#375): the client tick goes to {@link DrillBeams} (part 1) and, part 2, the wheel
 * key: hold V (rebindable, in the Draconic Ascension group of Controls) with a drill in a hand for the settings strip
 * above the hotbar ({@link LaserDrillStrip}, #473; the settings wheel before). Part 3b: the Ore Ping's outlines ({@link OrePingMarks}). Part 4: the filter screen
 * ({@link LaserFilterScreen}). Part 5: the head's item renderer ({@link LaserDrillItemRenderer}), the outline and the
 * Chaotic arcs ({@link DrillMarks}), the hum ({@link DrillHum}, from {@link DrillBeams}). #402: the first-person push ({@link DrillHand}). Lambdas only, so Draconic's beam effect classes are not loaded during mod loading (see
 * {@code LanceClient}).
 */
public final class LaserDrillClient {
    private LaserDrillClient() {}

    /** Hold for the settings strip (#473; the settings wheel before, so the id keeps "wheel"); let go to close it. */
    public static final KeyMapping WHEEL = new KeyMapping("key.draconicascension.laser_drill_wheel", KeyConflictContext.IN_GAME,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_V, DAKeys.CATEGORY);

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> e.register(WHEEL));
        LaserDrillItem.wheelKey = WHEEL::getTranslatedKeyMessage;
        LaserDrillItem.tooltipPlayer = () -> Minecraft.getInstance().player; // #608: the Rift Link reach line
        NeoForge.EVENT_BUS.addListener((ClientTickEvent.Post e) -> {
            DrillBeams.tick();
            wheelKey();
        });
        // part 3b: the Ore Ping's outlines
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(LaserDrillNet.Ping.TYPE,
                (payload, context) -> context.enqueueWork(() -> OrePingMarks.receive(payload))));
        // #406: the sneak lock (the locked beam for everyone, the bright outline for the player)
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(LaserDrillNet.Lock.TYPE,
                (payload, context) -> context.enqueueWork(() -> DrillBeams.receive(payload))));
        // #420: a drill sound from the server, turned down or off by the client option "Laser Drill sounds"
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(LaserDrillNet.Sound.TYPE,
                (payload, context) -> context.enqueueWork(() -> playSound(payload))));
        // #418: how many digs the strip's Undo tile can put back
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(LaserDrillNet.UndoInfo.TYPE,
                (payload, context) -> context.enqueueWork(() -> LaserDrillStrip.undoInfo(payload))));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> LaserDrillStrip.undoInfo(new LaserDrillNet.UndoInfo(0, 0)));
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent.AfterTranslucentParticles e) -> OrePingMarks.render(e));
        // #437 (437b): the Restore module's hole highlight
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(LaserDrillNet.Holes.TYPE,
                (payload, context) -> context.enqueueWork(() -> RestoreHoleMarks.receive(payload))));
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent.AfterTranslucentParticles e) -> RestoreHoleMarks.render(e));
        // #478: Restore's preview for the strip (what the next fill puts down, and the blocks you have)
        modBus.addListener((RegisterClientPayloadHandlersEvent e) -> e.register(LaserDrillNet.Plan.TYPE,
                (payload, context) -> context.enqueueWork(() -> RestorePlanView.receive(payload))));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> RestorePlanView.clear());
        // #469: the Restore area's box (first corner to the aim, or the running job)
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent.AfterTranslucentParticles e) -> RestoreAreaMarks.render(e));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> RestoreHoleMarks.clear());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> OrePingMarks.clear());
        // part 5: the head's renderer (crystal and rings), the area outline and Chaotic arcs
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterSpecialModelRendererEvent e) -> e.register(
                net.minecraft.resources.Identifier.fromNamespaceAndPath(dev.restjack.draconicascension.DraconicAscension.MODID, "laser_drill"),
                LaserDrillItemRenderer.Unbaked.MAP_CODEC));
        NeoForge.EVENT_BUS.addListener((RenderLevelStageEvent.AfterTranslucentParticles e) -> DrillMarks.render(e));
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut e) -> DrillBeams.clear());
        // #402: the first-person push while firing, and the hand's field of view for the beam's start
        modBus.addListener((net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent e) -> {
            for (var drill : dev.restjack.draconicascension.laserdrill.LaserDrills.all()) e.registerItem(DrillHand.INSTANCE, drill); // #401: the Creative one too
        });
        NeoForge.EVENT_BUS.addListener(net.neoforged.bus.api.EventPriority.LOWEST, (net.neoforged.neoforge.client.event.ViewportEvent.ComputeFov e) -> DrillHand.fov(e));
        // #395: a hint line on Draconic's item config screen (C) pointing to the wheel
        DrillConfigHint.register();
        // #405: the module guide beside Draconic's module screen (Shift + C)
        DrillModuleGuide.register();
        // part 4: the filter screen
        modBus.addListener((net.neoforged.neoforge.client.event.RegisterMenuScreensEvent e) ->
                e.register(dev.restjack.draconicascension.laserdrill.LaserDrills.FILTER_MENU.get(), LaserFilterScreen.Screen::new));
    }

    /**
     * #420: plays a drill sound as vanilla's sound packet would, at this computer's "Laser Drill sounds" percent
     * ({@code LookConfig.drillSoundPercent}); nothing when OFF.
     */
    static void playSound(LaserDrillNet.Sound s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return;
        float v = LaserDrillMath.heardVolume(s.volume(), dev.restjack.draconicascension.LookConfig.drillSoundPercent());
        if (v <= 0) return;
        mc.level.playSeededSound(mc.player, s.x(), s.y(), s.z(), s.sound(), s.source(), v, s.pitch(), s.seed());
    }

    private static void wheelKey() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.screen != null) return;
        InteractionHand hand = drillHand(mc.player);
        if (hand == null || !WHEEL.isDown()) {
            // no drill in hand: drop the presses silently (V may be used for other things too)
            while (WHEEL.consumeClick()) {}
            return;
        }
        while (WHEEL.consumeClick()) {}
        LaserDrillStrip.open(hand);
    }

    /** The hand holding a drill (main hand first), or null. */
    static @Nullable InteractionHand drillHand(Player p) {
        for (InteractionHand hand : InteractionHand.values()) if (p.getItemInHand(hand).getItem() instanceof LaserDrillItem) return hand;
        return null;
    }
}
