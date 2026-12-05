package dev.restjack.draconicascension.vault.client;

import com.brandon3055.brandonscore.BCConfig;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.sprite.Material;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import dev.restjack.draconicascension.vault.VaultLayout;
import dev.restjack.draconicascension.vault.VaultLogic;

/**
 * The Rift Vault screen's "Forged" skin (run 2f): our own nine-slice textures from tools/make_vault_gui.py in
 * textures/gui/rift_vault/, tinted with the tier colour where they are drawn grey. Light theme: Brandon's Core's global
 * theme (Eli, 2026-12-05), which swaps the frame, plates and slots for light ones and darkens the text.
 */
public final class VaultSkin {
    private VaultSkin() {}

    /** Tier colours: the accent (edges, brackets, the fill) and a lighter one (text, glow). */
    private static final int[] ACCENT = {0xFFE8892B, 0xFF9B59FF, 0xFFF2B632, 0xFFE0303A};
    private static final int[] ACCENT2 = {0xFFFFB35C, 0xFFC9A2FF, 0xFFFFE08A, 0xFFFF7A5C};
    /** Side mode colours: Off grey, In blue, Out orange, Both green (the arrows and the side list). */
    public static final int[] MODE = {0xFF8A8A8A, 0xFF3F8FE6, 0xFFE6952F, 0xFF46B35A};
    public static final int GREEN = 0xFF46B35A, RED = 0xFFD03030;

    public static int accent(int tier) {
        return ACCENT[VaultLogic.tier(tier)];
    }

    /** The lighter accent, darkened in the light theme so it still reads on a light background. */
    public static int accent2(int tier) {
        int c = ACCENT2[VaultLogic.tier(tier)];
        return light() ? darker(accent(tier), 0.7F) : c;
    }

    public static boolean light() {
        return !BCConfig.darkMode;
    }

    public static int text() {
        return light() ? 0xFF2B2B2B : 0xFFE9E9EE;
    }

    public static int dim() {
        return light() ? 0xFF555555 : 0xFF9AA0B0;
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

    private static Material themed(String name) {
        return tex(light() ? name + "_light" : name);
    }

    /**
     * The window. The body is a top-to-bottom gradient with faint plate seams every 16 px, drawn by code: dynamicTex
     * tiles a nine-slice middle, so a texture can't carry a gradient or lines there. Then the forged frame (border 8,
     * clear middle), the tier-colour edge in its groove, and four corner caps sitting 3 px outside the corners.
     */
    public static void window(GuiRender r, double x, double y, double w, double h, int tier) {
        boolean chaotic = VaultLogic.tier(tier) == VaultLogic.CHAOTIC;
        int top = light() ? (chaotic ? 0xFFD8CCCC : 0xFFD4D4DA) : (chaotic ? 0xFF24100F : 0xFF262934);
        int bottom = light() ? (chaotic ? 0xFFB9B0B0 : 0xFFB9B9C0) : (chaotic ? 0xFF16080A : 0xFF1D1F26);
        r.gradientFillV(x + 1, y + 1, x + w - 1, y + h - 1, top, bottom);
        for (double sy = y + 8; sy + 16 <= y + h - 8; sy += 16) {
            r.rect(x + 8, sy, w - 16, 1, light() ? 0x28FFFFFF : 0x0DFFFFFF);
            r.rect(x + 8, sy + 15, w - 16, 1, light() ? 0x14000000 : 0x30000000);
        }
        r.dynamicTex(themed("frame"), (int) x, (int) y, (int) w, (int) h, 8, 8, 8, 8);
        r.dynamicTex(tex("frame_edge"), (int) x, (int) y, (int) w, (int) h, 8, 8, 8, 8, alpha(accent(tier), chaotic ? 255 : 220));
        int c = accent(tier);
        r.texRect(tex("corner"), 0, x - 3, y - 3, 14, 14, c);
        r.texRect(tex("corner"), 1, x + w - 11, y - 3, 14, 14, c);
        r.texRect(tex("corner"), 2, x + w - 11, y + h - 11, 14, 14, c);
        r.texRect(tex("corner"), 3, x - 3, y + h - 11, 14, 14, c);
    }

    /** A riveted inset plate (border 6) behind the grid, the inventory, the model and the settings cards. */
    public static void plate(GuiRender r, double x, double y, double w, double h) {
        r.dynamicTex(themed("plate"), (int) x, (int) y, (int) w, (int) h, 6, 6, 6, 6);
    }

    public static void plate(GuiRender r, VaultLayout.Rect rect, int grow) {
        plate(r, rect.x() - grow, rect.y() - grow, rect.w() + 2 * grow, rect.h() + 2 * grow);
    }

    /** A recessed slot socket (18x18) at the slot's top-left corner minus one, as vanilla slots are drawn. */
    public static Material slot() {
        return themed("slot");
    }

    /** A raised metal button; {@code lit} tints its face with the tier colour (only the Pin mode button lights). */
    public static void button(GuiRender r, double x, double y, double w, double h, boolean hover, boolean lit, int tier) {
        if (lit) r.dynamicTex(tex("button_on"), (int) x, (int) y, (int) w, (int) h, 3, 3, 3, 3, accent(tier));
        else r.dynamicTex(tex(hover ? "button_hover" : "button"), (int) x, (int) y, (int) w, (int) h, 3, 3, 3, 3);
        if (hover && lit) r.borderRect(x, y, w, h, 1, 0, accent2(tier));
    }

    /** A house-style switch (STYLE-CHECK: green on, grey with a red corner off), 20x10. */
    public static void toggle(GuiRender r, double x, double y, boolean on) {
        r.texRect(tex(on ? "switch_on" : "switch_off"), x, y, 20, 10);
    }
}
