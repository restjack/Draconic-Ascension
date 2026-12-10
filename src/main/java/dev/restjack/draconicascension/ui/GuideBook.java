package dev.restjack.draconicascension.ui;

import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;

/**
 * Opens a page of Draconic's guide (GuideME, guide {@code draconicevolution:guide}) for a player: the Info window's Guide
 * button (#256) and the Rift screens' Guide button (#22; #272: also through {@link GuideNet}, the Rift "help" message is
 * gone). GuideME is optional, so it is reached
 * by reflection; without it the player is told in chat that the guide is not installed (#82: the guide ships for GuideME
 * only). Server side.
 */
public final class GuideBook {
    private GuideBook() {}

    static final String MOD = "guideme";
    static final String GUIDE = "draconicevolution:guide";

    /** Opens {@code page} (a path such as "machines/rift_tank.md"); false, with a chat line, when the guide can't open. */
    public static boolean open(ServerPlayer p, String page) {
        if (ModList.get().isLoaded(MOD) && openGuide(p, page)) return true;
        Feedback.chat(p, Feedback.from("guide"), Feedback.Kind.NOTICE, "msg.draconicascension.guide_missing");
        return false;
    }

    private static boolean openGuide(ServerPlayer p, String page) {
        Identifier guide = Identifier.parse(GUIDE);
        Identifier pageId = Identifier.fromNamespaceAndPath("draconicevolution", page);
        try {
            Class<?> common = Class.forName("guideme.GuidesCommon");
            Class<?> anchorType = Class.forName("guideme.PageAnchor");
            Object anchor = anchorType.getMethod("page", Identifier.class).invoke(null, pageId);
            for (Method m : common.getMethods()) {
                Class<?>[] t = m.getParameterTypes();
                if (m.getName().equals("openGuide") && t.length == 3 && t[0].isAssignableFrom(Player.class)
                        && t[1] == Identifier.class && t[2] == anchorType) {
                    m.invoke(null, p, guide, anchor);
                    return true;
                }
            }
            common.getMethod("openGuide", Player.class, Identifier.class).invoke(null, p, guide);
            return true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            return false;
        }
    }
}
