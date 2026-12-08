package dev.restjack.draconicascension.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;

/**
 * What a click on a row of the shared channel list does, in words (#85): "join MyNetwork", "leave MyNetwork", or
 * nothing because the block is already on it ("Joined"). A block is on one channel at a time, so the list has one
 * joined row, marked on its own (badge and tick), apart from the hover highlight. The "No channel" row of the pick page
 * leaves the channel the block is on. Plain Java: unit tested ({@code ChannelPartsTest}).
 */
public final class ChannelJoin {
    private ChannelJoin() {}

    /** The four cases: the row is the block's channel (or "No channel" while it has none), join it, leave, or leave a channel with no name known. */
    public enum Kind {
        JOINED, JOIN, LEAVE, LEAVE_UNNAMED
    }

    /** A row's action: what it is and the channel name it names ("" when none). */
    public record Action(Kind kind, String name) {
        /** Lang key under {@code ui.draconicascension.channel.} for the click hint or button text. */
        public String key() {
            return switch (kind) {
                case JOINED -> "joined";
                case JOIN -> "join";
                case LEAVE -> "leave";
                case LEAVE_UNNAMED -> "leave.unnamed";
            };
        }

        /** True when the row is the one this block is on (no click hint: the "Joined" marker instead). */
        public boolean joined() {
            return kind == Kind.JOINED;
        }
    }

    /**
     * The action for the row {@code rowId} / {@code rowName} ("" id = the "No channel" row) while the block is on
     * {@code currentId} ("" = none) named {@code currentName} ("" when not known).
     */
    public static Action of(String rowId, String rowName, String currentId, String currentName) {
        rowId = rowId == null ? "" : rowId;
        currentId = currentId == null ? "" : currentId;
        if (rowId.equals(currentId)) return new Action(Kind.JOINED, rowId.isEmpty() ? "" : nz(rowName));
        if (rowId.isEmpty()) return nz(currentName).isEmpty() ? new Action(Kind.LEAVE_UNNAMED, "") : new Action(Kind.LEAVE, currentName);
        return new Action(Kind.JOIN, nz(rowName));
    }

    /** The name of channel {@code id} in {@link ChannelRows} rows, "" when it is not among them. */
    public static String nameOf(JsonArray rows, String id) {
        if (rows == null || id == null || id.isEmpty()) return "";
        for (JsonElement e : rows) {
            if (!e.isJsonObject()) continue;
            var o = e.getAsJsonObject();
            JsonElement i = o.get(ChannelRows.ID), n = o.get(ChannelRows.NAME);
            if (i != null && !i.isJsonNull() && id.equals(i.getAsString())) return n == null || n.isJsonNull() ? "" : n.getAsString();
        }
        return "";
    }

    private static String nz(String s) {
        return s == null ? "" : s;
    }
}
