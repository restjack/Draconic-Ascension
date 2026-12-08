package dev.restjack.draconicascension.rift;

import dev.restjack.draconicascension.rift.api.RiftEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.common.NeoForge;

/** Joining and leaving a channel: the member list (#19), server-log lines (#93, was the channel log #30), join alerts (#36) and events (#57). */
public final class RiftMembers {
    private RiftMembers() {}

    /** May this player put a block of this mode on the channel? */
    public static boolean mayJoin(ServerPlayer p, RiftChannel ch, int mode) {
        RiftLogic.Role r = RiftEngine.INSTANCE.roleFor(ch, p);
        return switch (mode) {
            case RiftLogic.MODE_IN -> r.send;
            case RiftLogic.MODE_OUT -> r.receive;
            default -> r.send || r.receive;
        };
    }

    public static void join(RiftNode n, ServerLevel level, ServerPlayer actor) {
        RiftEngine eng = RiftEngine.INSTANCE;
        RiftChannel ch = eng.channel(n.riftChannel());
        if (ch == null) return;
        var t = n.riftTile();
        String dim = level.dimension().identifier().toString();
        RiftChannel.Member m = new RiftChannel.Member();
        m.dim = dim;
        m.pos = t.getBlockPos().asLong();
        m.kind = n.riftKind();
        m.tier = n.riftTier();
        m.mode = n.riftMode();
        m.ownerId = n.riftOwner();
        m.ownerName = actor != null ? actor.getGameProfile().name() : ch.names.getOrDefault(n.riftOwner(), "");
        m.lastSeen = level.getGameTime();
        boolean isNew = ch.members.put(RiftChannel.key(dim, m.pos), m) == null;
        eng.index(n, ch.id);
        if (isNew) {
            String who = actor != null ? actor.getGameProfile().name() : "?";
            eng.audit(ch, who, "joined a " + RiftLogic.KIND_NAMES[m.kind] + " at " + level.dimension().identifier() + " " + t.getBlockPos().toShortString());
            if (actor != null && !actor.getUUID().equals(ch.owner))
                eng.alert(ch, RiftLogic.AL_JOIN, Component.translatable("msg.draconicascension.rift.alert.join", who, ch.name));
            NeoForge.EVENT_BUS.post(new RiftEvent.Membership(ch.id, ch.name, actor == null ? n.riftOwner() : actor.getUUID(), level.dimension(), t.getBlockPos(), true));
        }
        eng.data().changed();
    }

    public static void leave(RiftNode n, ServerLevel level, ServerPlayer actor) {
        RiftEngine eng = RiftEngine.INSTANCE;
        eng.unindex(n);
        RiftChannel ch = eng.channel(n.riftChannel());
        if (ch == null) return;
        var t = n.riftTile();
        if (ch.members.remove(RiftChannel.key(level.dimension().identifier().toString(), t.getBlockPos().asLong())) == null) return;
        String who = actor != null ? actor.getGameProfile().name() : "-";
        eng.audit(ch, who, "removed a " + RiftLogic.KIND_NAMES[n.riftKind()] + " at " + level.dimension().identifier() + " " + t.getBlockPos().toShortString());
        NeoForge.EVENT_BUS.post(new RiftEvent.Membership(ch.id, ch.name, actor == null ? n.riftOwner() : actor.getUUID(), level.dimension(), t.getBlockPos(), false));
        eng.data().changed();
    }
}
