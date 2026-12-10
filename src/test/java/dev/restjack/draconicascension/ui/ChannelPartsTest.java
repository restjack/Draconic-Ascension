package dev.restjack.draconicascension.ui;

import com.google.gson.JsonArray;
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

    /** #210: Owner, Manager, Member and Blocked each have their own colour on the member list (not one cyan). */
    @Test
    void eachRoleHasItsOwnColour() {
        java.util.Set<Integer> seen = new java.util.HashSet<>();
        for (int r : new int[]{ChannelRoles.OWNER, ChannelRoles.MANAGER, ChannelRoles.MEMBER, ChannelRoles.BLOCKED})
            assertTrue(seen.add(ChannelRoles.colour(r)), "two roles share a colour: " + ChannelRoles.key(r));
        assertEquals(ListColours.VALUE, ChannelRoles.colour(ChannelRoles.MANAGER), "managers keep the list's value colour");
        assertEquals(0, ChannelRoles.colour(ChannelRoles.MEMBER), "members use the plain list text");
        assertEquals(ChannelRoles.BLOCKED_COLOUR, ChannelRoles.colour(9), "out of range reads as Blocked");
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

    @Test
    void joinWordsNameTheChannel() {
        // #85: one joined row; every other row says what a click does, with the name
        ChannelJoin.Action joined = ChannelJoin.of("a", "Base", "a", "Base");
        assertTrue(joined.joined());
        assertEquals("joined", joined.key());
        ChannelJoin.Action join = ChannelJoin.of("b", "MyNetwork", "a", "Base");
        assertEquals(ChannelJoin.Kind.JOIN, join.kind());
        assertEquals("join", join.key());
        assertEquals("MyNetwork", join.name(), "Join MyNetwork, not the channel it is on");
        assertEquals(ChannelJoin.Kind.JOIN, ChannelJoin.of("b", "MyNetwork", "", "").kind(), "no channel yet: still join");
    }

    @Test
    void noChannelRowLeavesTheCurrentOne() {
        ChannelJoin.Action leave = ChannelJoin.of("", null, "a", "Base");
        assertEquals(ChannelJoin.Kind.LEAVE, leave.kind());
        assertEquals("leave", leave.key());
        assertEquals("Base", leave.name(), "Leave Base");
        assertEquals("leave.unnamed", ChannelJoin.of("", null, "a", "").key(), "a channel not in the list: no name to show");
        ChannelJoin.Action none = ChannelJoin.of("", null, "", "");
        assertTrue(none.joined(), "no channel and the No channel row: that row is the marked one");
        assertEquals("", none.name());
        assertTrue(ChannelJoin.of(null, null, null, null).joined(), "nulls read as no channel");
    }

    @Test
    void currentNameComesFromTheRows() {
        JsonArray rows = new JsonArray();
        rows.add("junk");
        JsonObject a = new JsonObject();
        a.addProperty(ChannelRows.ID, "a");
        a.addProperty(ChannelRows.NAME, "Base");
        rows.add(a);
        JsonObject b = new JsonObject();
        b.addProperty(ChannelRows.ID, "b");
        rows.add(b);
        assertEquals("Base", ChannelJoin.nameOf(rows, "a"));
        assertEquals("", ChannelJoin.nameOf(rows, "b"), "a row without a name");
        assertEquals("", ChannelJoin.nameOf(rows, "c"), "not in the list");
        assertEquals("", ChannelJoin.nameOf(rows, ""));
        assertEquals("", ChannelJoin.nameOf(null, "a"));
    }
}
