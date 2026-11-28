package dev.restjack.draconicascension.rift;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Renaming a channel keeps every member (owner, 1.4.0: "current machines must stay connected"). */
class RiftChannelTest {
    @Test
    void renameKeepsMembers() {
        UUID id = UUID.randomUUID();
        RiftChannel ch = new RiftChannel(id);
        ch.name = "MyNetwork";
        for (int i = 0; i < 3; i++) {
            RiftChannel.Member m = new RiftChannel.Member();
            m.dim = "minecraft:overworld";
            m.pos = i;
            m.tier = i;
            ch.members.put(RiftChannel.key(m.dim, m.pos), m);
        }
        UUID friend = UUID.randomUUID();
        ch.roles.put(friend, RiftLogic.Role.SEND);
        long code = ch.keyCode = 42;

        assertEquals("Base Grid", ch.rename("  Base Grid "));
        assertEquals("Base Grid", ch.name);
        assertEquals(id, ch.id, "the channel is kept by id; the name is only a label");
        assertEquals(3, ch.members.size(), "every crystal stays on the channel");
        assertTrue(ch.members.containsKey(RiftChannel.key("minecraft:overworld", 2)));
        assertEquals(RiftLogic.Role.SEND, ch.roles.get(friend));
        assertEquals(code, ch.keyCode, "keys keep working");
        assertEquals("Channel", ch.rename("   "), "a blank name falls back");
        assertEquals(3, ch.members.size());
    }
}
