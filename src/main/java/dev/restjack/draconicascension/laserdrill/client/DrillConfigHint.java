package dev.restjack.draconicascension.laserdrill.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGuiContainer;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.draconicevolution.inventory.ConfigurableItemMenu;
import dev.restjack.draconicascension.laserdrill.LaserDrillItem;
import dev.restjack.draconicascension.ui.FirstDraw;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

import java.util.List;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.dynamic;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.literal;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.HEIGHT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.LEFT;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.TOP;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.WIDTH;

/**
 * #395: Draconic's item config screen (plain C) shows only the drill's module settings (AOE), and nothing at all without
 * modules; every other drill setting is on the settings strip (hold V, #473; the V wheel before). While a Laser Drill is
 * the item being configured, this adds one line to that screen: "More drill settings: hold V" (the strip's real key). DA side only: it listens for the screen's
 * {@link ScreenEvent.Init.Post} and adds its own text element; nothing in Draconic changes. Where the line sits:
 * {@link ConfigHintLayout}.
 * <p>
 * #408: Brandon's Core queues a screen's elements until its first draw, so at the init event Draconic's box can't be
 * found yet (the line showed only after a resize). The init event adds a {@link FirstDraw} hook instead, which finds the
 * box and adds the line on the window's first draw (the line shows from the next frame). After a resize the old line
 * and hook are taken out and it is built again at the new size, so there is never more than one line.
 */
public final class DrillConfigHint {
    static final String KEY = "screen.draconicascension.laser_drill.config_hint";

    private DrillConfigHint() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(DrillConfigHint::onInit);
    }

    private static void onInit(ScreenEvent.Init.Post event) {
        attach(event.getScreen());
    }

    /**
     * Adds the hook that adds the line to {@code s} if it is Draconic's item config screen (again after a resize). The
     * line shows only while the item being configured is a Laser Drill. The screen export calls this too (it draws
     * screens without the init event). False when {@code s} is not that screen.
     */
    public static boolean attach(Screen s) {
        if (!(s instanceof ModularGuiContainer<?> screen) || !(screen.getMenu() instanceof ConfigurableItemMenu menu)) return false;
        GuiElement<?> root = screen.getModularGui().getRoot();
        removeOld(root);
        new FirstDraw(root, DrillConfigHint.class, () -> build(root, menu));
        return true;
    }

    /** Adds the line under Draconic's box, once the window's parts are in place; nothing when the box isn't found. */
    private static void build(GuiElement<?> root, ConfigurableItemMenu menu) {
        removeOld(root);
        GuiElement<?> box = null;
        for (GuiElement<?> e : root.getChildren()) {
            if (e instanceof GuiTexture && ConfigHintLayout.isBox(e.xSize())) {
                box = e;
                break;
            }
        }
        if (box == null) return; // Draconic's layout changed: show nothing rather than guess
        GuiElement<?> main = box;
        GuiText hint = new Hint(root).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.CENTER).setTrim(true);
        hint.setEnabled(() -> menu.getLastStack().getItem() instanceof LaserDrillItem);
        hint.constrain(LEFT, dynamic(main::xMin))
                .constrain(WIDTH, literal(ConfigHintLayout.BOX_W))
                .constrain(TOP, dynamic(() -> ConfigHintLayout.top(main.yMax(), main.ySize())))
                .constrain(HEIGHT, literal(ConfigHintLayout.TEXT_H));
    }

    /** Takes out a line and a hook added before (an earlier init: a resize). */
    private static void removeOld(GuiElement<?> root) {
        FirstDraw.removeAll(root, DrillConfigHint.class);
        for (GuiElement<?> c : List.copyOf(root.getChildren())) if (c instanceof Hint) root.removeChild(c);
    }

    /** The hint line; its own class so a second init finds it. */
    private static final class Hint extends GuiText {
        Hint(GuiElement<?> parent) {
            super(parent, () -> Component.translatable(KEY, LaserDrillClient.WHEEL.getTranslatedKeyMessage()));
        }
    }
}
