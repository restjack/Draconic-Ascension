package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.ui.GuideBook;
import net.minecraft.server.level.ServerPlayer;

/**
 * The Guide button on every Rift screen (#22): opens our page in Draconic's guide (GuideME, guide
 * draconicevolution:guide, folder energy_network). #256: the opening itself is shared with every Info window
 * ({@link GuideBook}); without GuideME the player is told in chat that the guide is not installed.
 */
public final class RiftHelp {
    private RiftHelp() {}

    public static boolean open(ServerPlayer p, String page) {
        return GuideBook.open(p, RiftLogic.helpPagePath(page));
    }
}
