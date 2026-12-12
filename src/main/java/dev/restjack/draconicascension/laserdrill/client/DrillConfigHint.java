package dev.restjack.draconicascension.laserdrill.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGuiContainer;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.draconicevolution.inventory.ConfigurableItemMenu;
import dev.restjack.draconicascension.laserdrill.LaserDrillItem;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.dynamic;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.HEIGHT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.LEFT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.TOP;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.WIDTH;

/**
 * #395: Draconic's item config screen (plain C) shows only the drill's module settings (AOE), and nothing at all without
 * modules; every other drill setting is on the V wheel. While a Laser Drill is the item being configured, this adds one
 * line to that screen: "More drill settings: hold V" (the wheel's real key). DA side only: it listens for the screen's
 * {@link ScreenEvent.Init.Post} and adds its own text element; nothing in Draconic changes. The line sits just above the
 * screen's inventory part (Draconic's box is {@link #BOX_W} wide, its inventory part {@link #INVENTORY_H} high), so it is
 * inside the box in the simple view and just above it in the advanced or minimised view.
 */
public final class DrillConfigHint {
    /** Draconic's config box width and the height of its inventory part (ConfigurableItemGui, 26.1 port). */
    static final int BOX_W = 218, INVENTORY_H = 97, LINE = 11;
    static final String KEY = "screen.draconicascension.laser_drill.config_hint";

    private DrillConfigHint() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(DrillConfigHint::onInit);
    }

    private static void onInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof ModularGuiContainer<?> screen) || !(screen.getMenu() instanceof ConfigurableItemMenu menu)) return;
        GuiElement<?> root = screen.getModularGui().getRoot();
        GuiElement<?> box = null;
        for (GuiElement<?> e : root.getChildren()) if (e instanceof Hint) return; // added on an earlier init (a resize)
        for (GuiElement<?> e : root.getChildren()) {
            if (e instanceof GuiTexture && Math.round(e.xSize()) == BOX_W) {
                box = e;
                break;
            }
        }
        if (box == null) return; // Draconic's layout changed: show nothing rather than guess
        GuiElement<?> main = box;
        GuiText hint = new Hint(root).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.CENTER).setTrim(true);
        hint.setEnabled(() -> menu.getLastStack().getItem() instanceof LaserDrillItem);
        hint.constrain(LEFT, dynamic(main::xMin))
                .constrain(WIDTH, literal(BOX_W))
                .constrain(TOP, dynamic(() -> main.yMax() - Math.min(INVENTORY_H, main.ySize()) - LINE))
                .constrain(HEIGHT, literal(9));
    }

    /** The hint line; its own class so a second init finds it. */
    private static final class Hint extends GuiText {
        Hint(GuiElement<?> parent) {
            super(parent, () -> Component.translatable(KEY, LaserDrillClient.WHEEL.getTranslatedKeyMessage()));
        }
    }
}
