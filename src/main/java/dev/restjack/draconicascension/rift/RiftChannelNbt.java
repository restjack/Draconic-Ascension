package dev.restjack.draconicascension.rift;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

import java.util.UUID;

/** Saving and reading a {@link RiftChannel} (kept out of the channel so the channel itself has no Minecraft types and is unit-tested). */
final class RiftChannelNbt {
    private RiftChannelNbt() {}

    static CompoundTag save(RiftChannel c) {
        CompoundTag t = new CompoundTag();
        t.putString("id", c.id.toString());
        t.putString("name", c.name);
        t.putInt("colour", c.colour);
        t.putInt("icon", c.icon);
        if (c.owner != null) t.putString("owner", c.owner.toString());
        t.putString("ownerName", c.ownerName == null ? "" : c.ownerName);
        if (c.team != null) t.putString("team", c.team.toString());
        t.putString("teamName", c.teamName);
        t.putInt("vis", c.visibility);
        t.putInt("bal", c.balance);
        t.putLong("key", c.keyCode);
        t.putLong("created", c.created);
        ListTag r = new ListTag();
        c.roles.forEach((u, role) -> {
            CompoundTag e = new CompoundTag();
            e.putString("u", u.toString());
            e.putInt("r", role.ordinal());
            e.putString("n", c.names.getOrDefault(u, ""));
            r.add(e);
        });
        t.put("roles", r);
        ListTag kj = new ListTag();
        c.keyJoined.forEach(u -> kj.add(StringTag.valueOf(u.toString())));
        t.put("kj", kj);
        ListTag l = new ListTag();
        c.log.forEach(s -> l.add(StringTag.valueOf(s)));
        t.put("log", l);
        ListTag m = new ListTag();
        c.members.values().forEach(v -> m.add(save(v)));
        t.put("members", m);
        return t;
    }

    static RiftChannel load(CompoundTag t) {
        UUID id = RiftChannel.uuid(t.getStringOr("id", ""));
        if (id == null) return null;
        RiftChannel c = new RiftChannel(id);
        c.name = RiftLogic.cleanName(t.getStringOr("name", "Channel"));
        c.colour = t.getIntOr("colour", RiftLogic.COLOURS[0]) & 0xFFFFFF;
        c.icon = RiftLogic.clamp(t.getIntOr("icon", 0), 0, RiftLogic.ICONS - 1);
        c.owner = RiftChannel.uuid(t.getStringOr("owner", ""));
        c.ownerName = t.getStringOr("ownerName", "");
        c.team = RiftChannel.uuid(t.getStringOr("team", ""));
        c.teamName = t.getStringOr("teamName", "");
        c.visibility = RiftLogic.clamp(t.getIntOr("vis", 0), 0, 2);
        c.balance = RiftLogic.clamp(t.getIntOr("bal", 0), 0, 3);
        c.keyCode = t.getLongOr("key", 0);
        c.created = t.getLongOr("created", 0);
        for (Tag e : t.getListOrEmpty("roles")) {
            if (!(e instanceof CompoundTag ct)) continue;
            UUID u = RiftChannel.uuid(ct.getStringOr("u", ""));
            if (u == null) continue;
            c.roles.put(u, RiftLogic.Role.of(ct.getIntOr("r", RiftLogic.Role.MEMBER.ordinal())));
            c.names.put(u, ct.getStringOr("n", ""));
        }
        for (Tag e : t.getListOrEmpty("kj")) e.asString().map(RiftChannel::uuid).ifPresent(c.keyJoined::add);
        c.keyJoined.remove(null);
        for (Tag e : t.getListOrEmpty("log")) e.asString().ifPresent(c.log::addLast);
        for (Tag e : t.getListOrEmpty("members")) {
            if (!(e instanceof CompoundTag ct)) continue;
            RiftChannel.Member m = loadMember(ct);
            c.members.put(RiftChannel.key(m.dim, m.pos), m);
        }
        return c;
    }

    static CompoundTag save(RiftChannel.Member m) {
        CompoundTag t = new CompoundTag();
        t.putString("d", m.dim);
        t.putLong("p", m.pos);
        t.putInt("k", m.kind);
        t.putInt("t", m.tier);
        t.putInt("m", m.mode);
        t.putString("o", m.ownerName);
        if (m.ownerId != null) t.putString("oi", m.ownerId.toString());
        t.putBoolean("e", m.enabled);
        t.putLong("s", m.lastSeen);
        return t;
    }

    static RiftChannel.Member loadMember(CompoundTag t) {
        RiftChannel.Member m = new RiftChannel.Member();
        m.dim = t.getStringOr("d", "minecraft:overworld");
        m.pos = t.getLongOr("p", 0);
        m.kind = t.getIntOr("k", 0);
        m.tier = t.getIntOr("t", 0);
        m.mode = t.getIntOr("m", 0);
        m.ownerName = t.getStringOr("o", "");
        m.ownerId = RiftChannel.uuid(t.getStringOr("oi", ""));
        m.enabled = t.getBooleanOr("e", true);
        m.lastSeen = t.getLongOr("s", 0);
        return m;
    }
}
