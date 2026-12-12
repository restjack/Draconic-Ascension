package dev.restjack.draconicascension.showcase.client;

import dev.restjack.draconicascension.DraconicAscension;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.showcase.DevShot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * #409: the client side of {@code /da devshot} ({@link DevShot}, dev runs only). After the next finished frame it
 * writes the open screen, cropped to its window ({@link ScreenExport#cropPixels}), to
 * {@code <game folder>/de-screens/<name>.png}. Only a Brandon's Core screen is written (any other screen, or none, is
 * logged and skipped, so a stray chat screen never stands in for the shot). Idle until asked.
 */
public final class DevShotClient {
    private DevShotClient() {}

    private static volatile String pending;

    public static void register() {
        NeoForge.EVENT_BUS.addListener(DevShotClient::onFrame);
    }

    /** Asks for a picture of the open screen after the next frame (any thread). */
    public static void request(String name) {
        pending = name;
    }

    private static void onFrame(RenderFrameEvent.Post event) {
        String name = pending;
        if (name == null) return;
        pending = null;
        Minecraft mc = Minecraft.getInstance();
        Screen screen = mc.screen;
        if (screen == null || !ScreenExport.croppable(screen)) {
            // nothing written: the capture keeps its own full-window picture instead
            DraconicAscension.LOG.warn("devshot {}: no Brandon's Core screen open ({})", name, screen == null ? "none" : screen.getClass().getName());
            return;
        }
        try {
            Path dir = mc.gameDirectory.toPath().resolve(DevShot.FOLDER);
            Files.createDirectories(dir);
            ScreenExport.writeCropped(dir.resolve(name + ".png"), ScreenExport.cropPixels(screen));
        } catch (IOException | RuntimeException e) {
            DraconicAscension.LOG.error("devshot {} failed", name, e);
        }
    }
}
