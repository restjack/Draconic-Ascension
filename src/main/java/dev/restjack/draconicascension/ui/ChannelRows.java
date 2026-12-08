package dev.restjack.draconicascension.ui;

import com.google.gson.JsonObject;
import dev.restjack.draconicascension.rift.api.RiftApi;

/**
 * One Rift channel as a row for the shared channel list (#93), written by the server for every block that picks a
 * channel (Rift Charger, Compact Core storage, ...). The Rift Crystal writes the same keys and a few more. Plain Java:
 * unit tested.
 * <p>
 * Keys: {@code id} (the channel's id), {@code n} name, {@code c} colour (RGB), and when known {@code v} visibility
 * (0 Personal, 1 Team, 2 Public), {@code m} member count, {@code o} owner or team name, {@code r} the viewer's role
 * ({@link ChannelRoles}) and {@code i} sigil. A row without a key just leaves that column out.
 */
public final class ChannelRows {
    private ChannelRows() {}

    public static final String ID = "id", NAME = "n", COLOUR = "c", VIS = "v", MEMBERS = "m", OWNER = "o", ROLE = "r", SIGIL = "i";

    /** The row for a channel the API shows: id, name, colour, visibility and its crystal count. */
    public static JsonObject row(RiftApi.ChannelView v) {
        JsonObject o = new JsonObject();
        o.addProperty(ID, v.id().toString());
        o.addProperty(NAME, v.name());
        o.addProperty(COLOUR, v.color());
        o.addProperty(VIS, v.visibility() == null ? 0 : v.visibility().ordinal());
        o.addProperty(MEMBERS, v.crystals());
        return o;
    }
}
