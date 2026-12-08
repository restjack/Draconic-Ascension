package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.ui.Feedback;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.fml.ModList;

import java.lang.reflect.Method;

/**
 * The "?" button on every Rift screen (#22): opens our page in Draconic's guide (GuideME, guide
 * draconicevolution:guide, folder energy_network). GuideME is optional, so it is reached by reflection; without it the
 * player is told in chat that the guide is not installed (#82: the guide ships for GuideME only).
 */
public final class RiftHelp {
    private RiftHelp() {}

    static final String MOD = "guideme";
    static final String GUIDE = "draconicevolution:guide";

    public static boolean open(ServerPlayer p, String page) {
        if (ModList.get().isLoaded(MOD) && openGuide(p, page)) return true;
        Feedback.chat(p, Feedback.from("guide"), Feedback.Kind.NOTICE, "msg.draconicascension.guide_missing");
        return false;
    }

    private static boolean openGuide(ServerPlayer p, String page) {
        Identifier guide = Identifier.parse(GUIDE);
        Identifier pageId = Identifier.fromNamespaceAndPath("draconicevolution", RiftLogic.helpPagePath(page));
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
