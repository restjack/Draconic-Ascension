package dev.restjack.draconicascension.vault.client;

import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.vault.VaultLayout;
import dev.restjack.draconicascension.vault.VaultLogic;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.resources.Identifier;

/**
 * The Rift Vault screen's skin: the vanilla look (Eli, 2026-12-05: "the same as the normal game"). Drawn from
 * Minecraft's own textures at run time (the chest background's frame, the slot, button and text field sprites), so
 * nothing of Mojang's is copied into DA and a resource pack that restyles the vanilla chest restyles the vault too.
 * The tier shows in the title line and the fill bar. Small parts (icons, pin stripes, pop-ups, the side drawing) are
 * still ours, from tools/make_vault_gui.py.
 */
public final class VaultSkin {
    private VaultSkin() {}

    /** Tier colours: the accent (edges, brackets, the fill) and a lighter one (text, glow). */
    private static final int[] ACCENT = {0xFFE8892B, 0xFF9B59FF, 0xFFF2B632, 0xFFE0303A};
    private static final int[] ACCENT2 = {0xFFFFB35C, 0xFFC9A2FF, 0xFFFFE08A, 0xFFFF7A5C};
    /** Side mode colours: Off grey, In blue, Out orange, Both green (the arrows and the side list). */
    public static final int[] MODE = {0xFF8A8A8A, 0xFF3F8FE6, 0xFFE6952F, 0xFF46B35A};
    public static final int GREEN = 0xFF46B35A, RED = 0xFFD03030;

    /** Each button's own icon colour, Sophisticated Storage style: bright so the buttons read at a glance. */
    public static int iconColour(String icon) {
        return switch (icon) {
            case "settings" -> 0xFFB0C4DE;
            case "sort" -> 0xFF4FA8FF;
            case "fill" -> 0xFF55D86A;
            case "deposit" -> 0xFF3CD6C0;
            case "restock" -> 0xFFFFA43C;
            case "pin" -> 0xFFFF5A5A;
            case "search" -> 0xFFFFD84A;
            default -> 0xFFFFFFFF;
        };
    }

    public static int accent(int tier) {
        return ACCENT[VaultLogic.tier(tier)];
    }

    /** The lighter accent, darkened in the light theme so it still reads on a light background. */
    public static int accent2(int tier) {
        int c = ACCENT2[VaultLogic.tier(tier)];
        return light() ? darker(accent(tier), 0.7F) : c;
    }

    /** Always light: the vanilla panel is light grey whatever Brandon's Core's theme says. */
    public static boolean light() {
        return true;
    }

    public static int text() {
        return light() ? 0xFF404040 : 0xFFE9E9EE;
    }

    public static int dim() {
        return light() ? 0xFF606060 : 0xFF9AA0B0;
    }

    /** Settings page colours: light cards with a grey edge, and list rows that alternate. */
    public static final int CARD = 0xFFE6E6E6, CARD_EDGE = 0xFF8E8E8E, ROW = 0xFFF5F5F5, ROW_ALT = 0xFFECECEC;

    /** A settings card: light fill, grey edge, a white highlight along the top. */
    public static void card(GuiRender r, double x, double y, double w, double h) {
        r.borderRect(x, y, w, h, 1, CARD, CARD_EDGE);
        r.rect(x + 1, y + 1, w - 2, 1, 0xFFFFFFFF);
    }

    /** A vanilla button in its greyed-out state. */
    public static void buttonOff(GuiRender r, double x, double y, double w, double h) {
        sprite(r, BUTTON_OFF, x, y, w, h);
    }

    /** A selected segment (scope, allow / block): the tier colour, a darker edge. */
    public static void segmentOn(GuiRender r, double x, double y, double w, double h, int tier) {
        r.borderRect(x, y, w, h, 1, accent(tier), darker(accent(tier), 0.55F));
        r.rect(x + 1, y + 1, w - 2, 1, 0x40FFFFFF);
    }

    /** A sunken track (the fill bar): vanilla's slot bevel. */
    public static void track(GuiRender r, double x, double y, double w, double h) {
        r.rect(x, y, w, h, 0xFF8B8B8B);
        r.rect(x, y, w, 1, 0xFF373737);
        r.rect(x, y, 1, h, 0xFF373737);
        r.rect(x + 1, y + h - 1, w - 1, 1, 0xFFFFFFFF);
        r.rect(x + w - 1, y + 1, 1, h - 1, 0xFFFFFFFF);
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

    private static final Identifier CHEST = Identifier.withDefaultNamespace("textures/gui/container/generic_54.png");
    private static final Identifier BUTTON = Identifier.withDefaultNamespace("widget/button"),
            BUTTON_HOVER = Identifier.withDefaultNamespace("widget/button_highlighted"),
            BUTTON_OFF = Identifier.withDefaultNamespace("widget/button_disabled"),
        FIELD = Identifier.withDefaultNamespace("widget/text_field"), FIELD_FOCUS = Identifier.withDefaultNamespace("widget/text_field_highlighted");
    /** From the GUI sprite atlas by its texture path: AtlasManager looks atlases up by texture, not by the "minecraft:gui" id. */
    private static final Material SLOT = Material.fromAtlas(Sheets.GUI_SHEET, "minecraft:container/slot");

    /** A region of the chest background (256x256 in vanilla; a bigger pack texture scales with it), stretched. */
    private static void chest(GuiRender r, double x, double y, double w, double h, int u, int v, int uw, int vh) {
        if (w <= 0 || h <= 0) return;
        r.withExtraction(() -> r.guiGraphicsWrapper().blit(RenderPipelines.GUI_TEXTURED, CHEST, (int) x, (int) y, u, v, (int) w, (int) h, uw, vh, 256, 256));
    }

    /** A vanilla GUI sprite; vanilla applies the sprite's own nine-slice rule (and a pack's). */
    public static void sprite(GuiRender r, Identifier sprite, double x, double y, double w, double h) {
        r.withExtraction(() -> r.guiGraphicsWrapper().blitSprite(RenderPipelines.GUI_TEXTURED, sprite, (int) x, (int) y, (int) w, (int) h));
    }

    /**
     * The window: the vanilla chest background's 4 px rounded frame (corners as they are, edges and middle stretched
     * from one pixel row or column), like every vanilla container.
     */
    public static void window(GuiRender r, double x, double y, double w, double h, int tier) {
        int b = 4;
        chest(r, x, y, b, b, 0, 0, b, b);
        chest(r, x + w - b, y, b, b, 172, 0, b, b);
        chest(r, x, y + h - b, b, b, 0, 218, b, b);
        chest(r, x + w - b, y + h - b, b, b, 172, 218, b, b);
        chest(r, x + b, y, w - 2 * b, b, 8, 0, 1, b);
        chest(r, x + b, y + h - b, w - 2 * b, b, 8, 218, 1, b);
        chest(r, x, y + b, b, h - 2 * b, 0, 8, b, 1);
        chest(r, x + w - b, y + b, b, h - 2 * b, 172, 8, b, 1);
        chest(r, x + b, y + b, w - 2 * b, h - 2 * b, 8, 8, 1, 1);
    }

    /**
     * Joins a narrower panel under a wider one: opens the wider panel's bottom border over the narrow one and draws the
     * two inner (concave) corners in vanilla's frame colours (1 px black, 2 px light on the left, 2 px shadow on the
     * right). {@code left}/{@code right} are the narrow panel's outer edges, {@code top} the wide panel's bottom.
     */
    public static void seam(GuiRender r, double left, double top, double right) {
        int light = 0xFFFFFFFF, shadow = 0xFF555555, black = 0xFF000000, mid = 0xFFC6C6C6;
        chest(r, left + 3, top - 3, right - left - 6, 3, 8, 8, 1, 1);
        // left: the wide panel's shadow stops short, its black line turns down into the narrow panel's left edge
        r.rect(left + 1, top - 3, 2, 2, mid);
        r.rect(left + 1, top - 1, 2, 1, light);
        // right: the shadow rows turn down into the narrow panel's right shadow, the black line into its edge
        r.rect(right - 3, top - 1, 2, 1, shadow);
        r.rect(right - 1, top - 1, 1, 1, black);
    }

    /** An inset panel (settings cards, the crafting panel): vanilla's slot bevel, dark top-left and light bottom-right. */
    public static void plate(GuiRender r, double x, double y, double w, double h) {
        r.rect(x, y, w, h, 0x18000000);
        r.rect(x, y, w, 1, 0xFF373737);
        r.rect(x, y, 1, h, 0xFF373737);
        r.rect(x + 1, y + h - 1, w - 1, 1, 0xFFFFFFFF);
        r.rect(x + w - 1, y + 1, 1, h - 1, 0xFFFFFFFF);
    }

    public static void plate(GuiRender r, VaultLayout.Rect rect, int grow) {
        plate(r, rect.x() - grow, rect.y() - grow, rect.w() + 2 * grow, rect.h() + 2 * grow);
    }

    /** Vanilla's slot sprite (18x18). */
    public static Material slot() {
        return SLOT;
    }

    /** A vanilla button; {@code lit} (only the Pin mode button) adds a tier-colour edge. */
    public static void button(GuiRender r, double x, double y, double w, double h, boolean hover, boolean lit, int tier) {
        sprite(r, hover || lit ? BUTTON_HOVER : BUTTON, x, y, w, h);
        if (lit) r.borderRect(x, y, w, h, 1, 0, accent(tier));
    }

    /** Vanilla's text field (the search box). */
    public static void field(GuiRender r, double x, double y, double w, double h, boolean focus) {
        sprite(r, focus ? FIELD_FOCUS : FIELD, x, y, w, h);
    }

    /** A house-style switch (STYLE-CHECK: green on, grey with a red corner off), 20x10. */
    public static void toggle(GuiRender r, double x, double y, boolean on) {
        r.texRect(tex(on ? "switch_on" : "switch_off"), x, y, 20, 10);
    }
}
