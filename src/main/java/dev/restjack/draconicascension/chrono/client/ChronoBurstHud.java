package dev.restjack.draconicascension.chrono.client;

import dev.restjack.draconicascension.chrono.ChronoBurst;
import dev.restjack.draconicascension.chrono.ChronoBurstData;
import dev.restjack.draconicascension.chrono.Chronos;
import dev.restjack.draconicascension.shield.ShieldService;
import dev.restjack.draconicascension.ui.NumberFormat;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * #513: the Chrono burst's time on the HUD, right of the hotbar: "Chrono 7 s" (aqua) while a burst runs, "Chrono in 23 s"
 * (grey) while the next one waits, nothing when it is ready or no worn gauntlet has the module. Read from the worn
 * gauntlet's synced {@code chrono_burst} component, so it needs no packet.
 */
public final class ChronoBurstHud {
    private ChronoBurstHud() {}

    static final String KEY = "hud.draconicascension.chrono_burst.";

    public static void register(IEventBus modBus) {
        modBus.addListener((RegisterGuiLayersEvent e) ->
                e.registerAbove(VanillaGuiLayers.HOTBAR, Identifier.fromNamespaceAndPath(MODID, "chrono_burst"), ChronoBurstHud::render));
    }

    static void render(GuiGraphicsExtractor g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.player.isSpectator()) return;
        ShieldService.Worn w = ChronoBurst.module(mc.player);
        if (w == null) return;
        ChronoBurstData d = w.stack().get(Chronos.BURST.get());
        if (d == null) return;
        long now = dev.restjack.draconicascension.ui.ScreenClock.ticks(mc.level.getGameTime());
        Component line;
        int ink;
        if (d.burstLeft(now) > 0) {
            line = Component.translatable(KEY + "running", NumberFormat.seconds(roundUp(d.burstLeft(now))));
            ink = 0xFF55FFFF;
        } else if (d.waitLeft(now) > 0) {
            line = Component.translatable(KEY + "wait", NumberFormat.seconds(roundUp(d.waitLeft(now))));
            ink = 0xFFAAAAAA;
        } else return;
        g.text(mc.font, line, g.guiWidth() / 2 + 98 + 24, g.guiHeight() - 14, ink, true);
    }

    /** Whole seconds, rounded up, so the count reads 10, 9 ... 1 and never 0 while it waits. */
    static long roundUp(long ticks) {
        return (ticks + 19) / 20 * 20;
    }
}
