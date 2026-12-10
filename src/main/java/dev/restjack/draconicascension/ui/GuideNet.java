package dev.restjack.draconicascension.ui;

import dev.restjack.draconicascension.NetRate;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The Info window's Guide button (#256): the client asks the server to open a guide page ({@link GuidePages}); the server
 * opens it with {@link GuideBook} (GuideME opens the guide from the server side). Only listed pages, one ask every few
 * ticks per player.
 */
public final class GuideNet {
    private GuideNet() {}

    public record Open(String page) implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "guide_open"));
        static final StreamCodec<RegistryFriendlyByteBuf, Open> CODEC = StreamCodec.composite(
                ByteBufCodecs.stringUtf8(128), Open::page, Open::new);

        @Override
        public Type<Open> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").optional().playToServer(Open.TYPE, Open.CODEC, (open, context) -> {
            if (!(context.player() instanceof ServerPlayer p) || !GuidePages.known(open.page())) return;
            if (!NetRate.SERVER.allow(p.getUUID(), "guide_open", p.level().getServer().getTickCount(), NetRate.GET)) return;
            GuideBook.open(p, open.page());
        });
    }
}
