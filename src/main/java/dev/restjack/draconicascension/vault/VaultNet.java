package dev.restjack.draconicascension.vault;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * The re-key confirm step (job 19): the server asks ("join channel X (N items)?"), the client shows a yes/no screen and
 * answers with the same number. The server checks everything again on "yes" ({@link VaultNetwork#answer}).
 */
public final class VaultNet {
    private VaultNet() {}

    public record Ask(int nonce, Component title, Component body) implements CustomPacketPayload {
        public static final Type<Ask> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "rift_vault_ask"));
        static final StreamCodec<RegistryFriendlyByteBuf, Ask> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Ask::nonce,
                ComponentSerialization.TRUSTED_STREAM_CODEC, Ask::title, ComponentSerialization.TRUSTED_STREAM_CODEC, Ask::body, Ask::new);
        @Override public Type<Ask> type() { return TYPE; }
    }

    public record Answer(int nonce, boolean yes) implements CustomPacketPayload {
        public static final Type<Answer> TYPE = new Type<>(Identifier.fromNamespaceAndPath(MODID, "rift_vault_answer"));
        static final StreamCodec<RegistryFriendlyByteBuf, Answer> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Answer::nonce,
                ByteBufCodecs.BOOL, Answer::yes, Answer::new);
        @Override public Type<Answer> type() { return TYPE; }
    }

    static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar("1").optional();
        registrar.playToClient(Ask.TYPE, Ask.CODEC); // client handler: VaultClient
        registrar.playToServer(Answer.TYPE, Answer.CODEC, (payload, context) -> {
            if (context.player() instanceof ServerPlayer p) VaultNetwork.answer(p, payload.nonce(), payload.yes());
        });
    }

    static void ask(ServerPlayer p, int nonce, Component title, Component body) {
        if (p.connection.hasChannel(Ask.TYPE)) PacketDistributor.sendToPlayer(p, new Ask(nonce, title, body));
        else VaultNetwork.tell(p, "no_client");
    }
}
