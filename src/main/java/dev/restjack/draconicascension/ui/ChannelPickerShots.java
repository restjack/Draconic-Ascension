package dev.restjack.draconicascension.ui;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.UUID;

/**
 * Screen export shots (#391; dev only, see {@link ScreenExport}) for the shared channel pick page ({@link ChannelPicker},
 * #93), as the Rift Charger opens it ("Rift channel"). The rows have the keys the server sends ({@link ChannelRows#row}):
 * id, name, colour, visibility and member count. Made-up channel names only.
 */
public final class ChannelPickerShots {
    private ChannelPickerShots() {}

    private static final Component TITLE = Component.translatable("screen.draconicascension.rift_charger.channel");

    public static List<Shot> shots() {
        return List.of(
                new Shot("channel_picker", () -> ChannelPicker.forExport(TITLE, sample(), id("Reactor Line")), s -> {}),
                new Shot("channel_picker_empty", () -> ChannelPicker.forExport(TITLE, new JsonArray(), ""), s -> {}));
    }

    /** Six channels, Personal, Team and Public; the block is on "Reactor Line" (the joined marker). */
    private static JsonArray sample() {
        JsonArray rows = new JsonArray();
        rows.add(row("Main Grid", 0xC890FF, 2, 14));
        rows.add(row("Reactor Line", 0x40F0E0, 1, 6));
        rows.add(row("Nether Outpost", 0xFF6040, 1, 3));
        rows.add(row("Storage Hall", 0xF0D040, 0, 2));
        rows.add(row("Farm Ring", 0x60E060, 2, 128));
        rows.add(row("Spare Power", 0x6090FF, 0, 1));
        return rows;
    }

    private static JsonObject row(String name, int colour, int vis, int members) {
        JsonObject o = new JsonObject();
        o.addProperty(ChannelRows.ID, id(name));
        o.addProperty(ChannelRows.NAME, name);
        o.addProperty(ChannelRows.COLOUR, colour);
        o.addProperty(ChannelRows.VIS, vis);
        o.addProperty(ChannelRows.MEMBERS, members);
        return o;
    }

    private static String id(String name) {
        return UUID.nameUUIDFromBytes(name.getBytes()).toString();
    }
}
