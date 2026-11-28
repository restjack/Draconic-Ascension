package dev.restjack.draconicascension;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;
import org.lwjgl.glfw.GLFW;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Test-instance helper: if {@code config/draconicascension-autojoin.txt} names a world folder, the first title screen
 * opens that world straight away. Hold Shift while the game finishes loading to stay on the title screen. Without the
 * file (every normal install) this does nothing.
 */
final class AutoJoin {
    private AutoJoin() {}

    private static boolean done;

    static void register() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Opening e) -> {
            if (done || !(e.getNewScreen() instanceof TitleScreen)) return;
            done = true;
            String world = worldName();
            if (world.isEmpty()) return;
            Minecraft mc = Minecraft.getInstance();
            if (InputConstants.isKeyDown(mc.getWindow(), GLFW.GLFW_KEY_LEFT_SHIFT) || InputConstants.isKeyDown(mc.getWindow(), GLFW.GLFW_KEY_RIGHT_SHIFT)) return;
            if (!Files.isDirectory(FMLPaths.GAMEDIR.get().resolve("saves").resolve(world))) {
                DraconicAscension.LOG.warn("Auto-join: no world folder '{}' in saves/", world);
                return;
            }
            DraconicAscension.LOG.info("Auto-join: opening world '{}' (hold Shift on start to skip)", world);
            mc.execute(() -> mc.createWorldOpenFlows().openWorld(world, () -> mc.setScreen(new TitleScreen())));
        });
    }

    private static String worldName() {
        Path f = FMLPaths.CONFIGDIR.get().resolve("draconicascension-autojoin.txt");
        try {
            return Files.isRegularFile(f) ? Files.readString(f, StandardCharsets.UTF_8).strip() : "";
        } catch (Exception ex) {
            return "";
        }
    }
}
