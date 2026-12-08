package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import dev.restjack.draconicascension.rift.api.RiftApi;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** #93: the shared channel pages' plain parts: role click order and the channel row the server sends. */
class ChannelPartsTest {
    @Test
    void memberRowsCycleManagerMemberBlockedRemove() {
        assertEquals(ChannelRoles.MEMBER, ChannelRoles.next(ChannelRoles.MANAGER, false));
        assertEquals(ChannelRoles.BLOCKED, ChannelRoles.next(ChannelRoles.MEMBER, false));
        assertEquals(ChannelRoles.REMOVE, ChannelRoles.next(ChannelRoles.BLOCKED, false), "after Blocked: off the list");
        assertEquals(ChannelRoles.MANAGER, ChannelRoles.next(ChannelRoles.REMOVE, false), "a removed row comes back as Manager");
        assertEquals(ChannelRoles.REMOVE, ChannelRoles.next(ChannelRoles.MANAGER, true), "right-click goes back");
        assertEquals(ChannelRoles.MEMBER, ChannelRoles.next(ChannelRoles.BLOCKED, true));
        // the same order the Rift Crystal used before #93
        int r = ChannelRoles.MANAGER;
        for (int i = 0; i < 4; i++) r = ChannelRoles.next(r, false);
        assertEquals(ChannelRoles.MANAGER, r, "four clicks go round once");
    }

    @Test
    void roleKeys() {
        assertEquals("owner", ChannelRoles.key(ChannelRoles.OWNER));
        assertEquals("none", ChannelRoles.key(ChannelRoles.BLOCKED), "Blocked uses the old 'none' key");
        assertEquals("none", ChannelRoles.key(9), "out of range reads as Blocked");
        assertEquals("owner", ChannelRoles.shown(0, true), "the owner's row");
        assertEquals("remove", ChannelRoles.shown(0, false), "a row a click just removed");
    }

    @Test
    void channelRowHasTheSharedKeys() {
        UUID id = UUID.fromString("00000000-0000-4000-8000-000000000093");
        JsonObject o = ChannelRows.row(new RiftApi.ChannelView(id, "Base", 0x55AAFF, null, RiftApi.Visibility.PUBLIC, 0, 0, 0, 0, 4, 2));
        assertEquals(id.toString(), o.get(ChannelRows.ID).getAsString());
        assertEquals("Base", o.get(ChannelRows.NAME).getAsString());
        assertEquals(0x55AAFF, o.get(ChannelRows.COLOUR).getAsInt());
        assertEquals(2, o.get(ChannelRows.VIS).getAsInt(), "Public = 2, as the crystal sends it");
        assertEquals(4, o.get(ChannelRows.MEMBERS).getAsInt(), "every member, loaded or not");
        assertFalse(o.has(ChannelRows.OWNER), "no owner name in the API view: the column is left out");
    }
}
