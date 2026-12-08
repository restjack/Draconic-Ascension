package dev.restjack.draconicascension.ui;

/**
 * Slot role label and icon (#112, #124): one shared word and one shared empty-slot icon for a slot that takes a
 * capacitor (or any energy item), by what the block does with it. STYLE-GUIDE section 3, "Slots".
 * <ul>
 * <li>{@link #UPGRADE}: the item multiplies something and is not used up (Solar Crystal buffer #112, Fusion Conductor #114).</li>
 * <li>{@link #BATTERY}: the item is drained as a power source (Portal Pedestal, #124).</li>
 * </ul>
 * The slot's tooltip starts with {@link #lineKey()}, the role and the effect on this block: "Upgrade: bigger buffer". Then the
 * block's own numbers, then {@link #infoKey()} in grey. "Capacitor" stays the item's name, never the slot's label.
 * <p>
 * Plain Java (no Minecraft classes): it holds only the lang keys and the sprite names. Screens build the text and get
 * the sprite from the GUI atlas ({@code FieldCrystalClient.TEX.get(role.icon())}).
 */
public enum SlotRole {
    /** Drained as a power source. */
    BATTERY("battery"),
    /** Multiplies something; not used up. */
    UPGRADE("upgrade");

    private static final String K = "ui.draconicascension.slot.";

    /** Short id: lang keys and sprite names use it. */
    public final String id;

    SlotRole(String id) {
        this.id = id;
    }

    /** The role word: "Battery" / "Upgrade". */
    public String labelKey() {
        return K + id;
    }

    /** The tooltip's first line, the role word and the effect on this block: "Upgrade: %s" ("Upgrade: bigger buffer"). */
    public String lineKey() {
        return K + id + ".line";
    }

    /** What the role means, one grey line: "Drained to power this block." / "Multiplies; it is not used up." */
    public String infoKey() {
        return K + id + ".info";
    }

    /** The empty-slot icon in the GUI atlas ({@code textures/gui/ui/slot_<id>.png}). */
    public String icon() {
        return (this == BATTERY ? UiIcons.SLOT_BATTERY : UiIcons.SLOT_UPGRADE).sprite();
    }
}
