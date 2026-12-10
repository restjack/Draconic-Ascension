package dev.restjack.draconicascension.vault.client;

import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.vault.VaultLayout;
import dev.restjack.draconicascension.vault.VaultLogic;
import com.brandon3055.brandonscore.BCConfig;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.TierColours;

/**
 * The Rift Vault screens' skin (#196: the flat look, STYLE-GUIDE section 1b): every part is drawn with the shared flat
 * parts in {@code ui/} ({@link FlatButton}, {@link ListColours}, {@link SideButtons}), in the player's light or dark theme.
 * The tier shows in the accent colour (card headings, the fill bar, the Pin button). Small parts (icons, pin stripes, the
 * side drawing) are still ours, from tools/make_vault_gui.py.
 */
public final class VaultSkin {
    private VaultSkin() {}

    /** Side mode colours: Off grey, In blue, Out orange, Both green (the arrows and the side list). */
    public static final int[] MODE = {0xFF8A8A8A, 0xFF3F8FE6, 0xFFE6952F, 0xFF46B35A};
    public static final int GREEN = 0xFF46B35A, RED = 0xFFD03030;

    /** Each button's own icon colour, Sophisticated Storage style: bright so the buttons read at a glance. */
    public static int iconColour(String icon) {
        return switch (icon) {
            case "settings" -> SideButtons.SETTINGS_TINT;
            case "sort" -> 0xFF4FA8FF;
            case "fill" -> 0xFF55D86A;
            case "deposit" -> 0xFF3CD6C0;
            case "restock" -> 0xFFFFA43C;
            case "pin" -> 0xFFFF5A5A;
            case "search" -> 0xFFFFD84A;
            default -> 0xFFFFFFFF;
        };
    }

    /** The tier's accent (edges, brackets, the fill): the shared tier palette (#251, {@link TierColours}). */
    public static int accent(int tier) {
        return TierColours.argb(VaultLogic.tier(tier));
    }

    /** The accent as text or a line on a panel: lightened on dark, darkened on light, until it reads (#209, #251). */
    public static int accent2(int tier) {
        return TierColours.text(VaultLogic.tier(tier), BCConfig.darkMode);
    }

    /** {@code argb} as text on a panel of this theme (#209: red, green, the tier colours). */
    public static int on(int argb) {
        return ListColours.on(argb);
    }

    public static int text() {
        return FlatButton.text(true);
    }

    public static int dim() {
        return ListColours.dim();
    }

    /** Settings page colours: cards a little lighter than the window, list rows that alternate. */
    public static int cardFill() {
        return FlatButton.cardFill();
    }

    public static int cardEdge() {
        return FlatButton.divider();
    }

    public static int row() {
        return BCConfig.darkMode ? 0xFF30323D : 0xFFF8F9FC;
    }

    public static int rowAlt() {
        return BCConfig.darkMode ? 0xFF383B47 : 0xFFEBEDF4;
    }

    /** A settings card: the soft card fill, rounded, a faint edge. */
    public static void card(GuiRender r, double x, double y, double w, double h) {
        FlatButton.rounded(r, x, y, w, h, cardFill(), cardEdge());
    }

    /** A flat button that can't be used now (greyed). */
    public static void buttonOff(GuiRender r, double x, double y, double w, double h) {
        FlatButton.face(r, x, y, w, h, false, false, false);
    }

    /** A sunken track (the fill bar). */
    public static void track(GuiRender r, double x, double y, double w, double h) {
        FlatButton.track(r, x, y, w, h);
    }

    public static int darker(int argb, float f) {
        int r = Math.round((argb >> 16 & 255) * f), g = Math.round((argb >> 8 & 255) * f), b = Math.round((argb & 255) * f);
        return argb & 0xFF000000 | r << 16 | g << 8 | b;
    }

    public static int alpha(int argb, int a) {
        return (a & 255) << 24 | argb & 0xFFFFFF;
    }

    public static Material tex(String name) {
        return FieldCrystalClient.TEX.get("rift_vault/" + name);
    }

    /** The window: a flat panel (rounded, 1 px edge, soft shadow). */
    public static void window(GuiRender r, double x, double y, double w, double h, int tier) {
        FlatButton.panel(r, x, y, w, h);
    }

    /**
     * Joins a narrower panel under a wider one, both flat: covers the wider panel's bottom edge over the narrow one and
     * turns the edge round the two inner corners. {@code left}/{@code right} are the narrow panel's outer edges,
     * {@code top} the wide panel's bottom.
     */
    public static void seam(GuiRender r, double left, double top, double right) {
        int fill = FlatButton.panelFill(), edge = FlatButton.edge();
        r.rect(left + 1, top - 3, right - left - 2, 5, fill);
        r.rect(left, top - 1, 1, 3, edge);
        r.rect(right - 1, top - 1, 1, 3, edge);
    }

    /** A sunken list box (the crafting panel, lists): the list colours, rounded. */
    public static void plate(GuiRender r, double x, double y, double w, double h) {
        FlatButton.rounded(r, x, y, w, h, ListColours.bg(), ListColours.edge());
    }

    public static void plate(GuiRender r, VaultLayout.Rect rect, int grow) {
        plate(r, rect.x() - grow, rect.y() - grow, rect.w() + 2 * grow, rect.h() + 2 * grow);
    }

    /** An item slot (18 x 18, top left at x, y): the flat slot. */
    public static void slot(GuiRender r, double x, double y) {
        FlatButton.slot(r, x, y);
    }

    /** No texture under the {@code GuiSlots}: the window draws {@link #slot} there (#196). */
    public static Material slot() {
        return null;
    }

    /** A flat button; returns its text colour. {@code lit}: the picked blue. */
    public static int button(GuiRender r, double x, double y, double w, double h, boolean hover, boolean lit, int tier) {
        return FlatButton.face(r, x, y, w, h, hover, lit, true);
    }

    /** A flat text field's box. */
    public static void field(GuiRender r, double x, double y, double w, double h, boolean focus) {
        FlatButton.fieldBox(r, x, y, w, h, focus, false);
    }

    /** An on / off switch, 20 x 10. */
    public static void toggle(GuiRender r, double x, double y, boolean on, boolean hover) {
        FlatButton.switchBox(r, x, y, on, hover);
    }

    /** A popup (sort menu, search history, toasts): the flat window. */
    public static void popup(GuiRender r, double x, double y, double w, double h) {
        FlatButton.panel(r, x, y, w, h);
    }
}
