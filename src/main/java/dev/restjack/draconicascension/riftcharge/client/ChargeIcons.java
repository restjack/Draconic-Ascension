package dev.restjack.draconicascension.riftcharge.client;

import java.util.Set;

/**
 * #569: the Rift Charger's own icons redrawn in the flat HD style ({@code tools/make_hd_sprites.py}): 24 px coloured art
 * in {@code textures/gui/rift_charge/hd/}, drawn at 12 on a 16 px button; the empty-slot hints {@code *_big} are 32 px,
 * drawn at 16. The old 16 px pixel art in {@code rift_charge/} stays in the jar (keep-art rule) but is no longer drawn
 * for these names. Plain Java.
 */
public final class ChargeIcons {
    private ChargeIcons() {}

    /** Every short name with an HD redraw. */
    public static final Set<String> HD = Set.of("g_armor", "g_curios", "g_offhand", "g_hotbar", "g_main", "battery", "below",
            "revoke", "page", "slot_charge", "slot_discharge", "order_armor", "order_curios", "order_held", "order_main");

    /** The empty-slot hint of the Charge / Discharge slot (32 px art, drawn at 16 in the slot). */
    public static String slotHint(boolean discharging) {
        return discharging ? "hd/slot_discharge_big" : "hd/slot_charge_big";
    }

    /** The texture path under textures/gui/ for a short name ("rift_charge/hd/x" when redrawn) or a full path. */
    public static String path(String name) {
        if (name.contains("/")) return name.startsWith("hd/") ? "rift_charge/" + name : name;
        return HD.contains(name) ? "rift_charge/hd/" + name : "rift_charge/" + name;
    }
}
