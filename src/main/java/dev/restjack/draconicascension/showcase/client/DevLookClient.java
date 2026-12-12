package dev.restjack.draconicascension.showcase.client;

import com.brandon3055.brandonscore.BCConfig;
import dev.restjack.draconicascension.LookConfig;
import dev.restjack.draconicascension.showcase.LookSpec;
import net.minecraft.client.Minecraft;

/**
 * #409: the client side of {@code /da devlook} ({@link dev.restjack.draconicascension.showcase.DevLook}, dev runs
 * only). Sets Brandon's Core's theme, DA's smooth text ({@link LookConfig#exportSmooth}) and the GUI scale on the
 * render thread, for this run only: the theme and font are not written to their config files. The first call keeps
 * the run's own values, which {@code reset} (a null look) puts back.
 */
public final class DevLookClient {
    private DevLookClient() {}

    private static boolean saved;
    private static boolean dark0;
    private static Boolean smooth0;
    private static int scale0;

    public static void apply(LookSpec look) {
        Minecraft mc = Minecraft.getInstance();
        mc.execute(() -> {
            if (!saved) {
                saved = true;
                dark0 = BCConfig.darkMode;
                smooth0 = LookConfig.exportSmooth;
                scale0 = mc.options.guiScale().get();
            }
            if (look == null) {
                BCConfig.darkMode = dark0;
                LookConfig.exportSmooth = smooth0;
                mc.options.guiScale().set(scale0);
                saved = false;
            } else {
                BCConfig.darkMode = look.dark();
                LookConfig.exportSmooth = look.smooth();
                mc.options.guiScale().set(look.scale());
            }
            mc.resizeGui();
        });
    }
}
