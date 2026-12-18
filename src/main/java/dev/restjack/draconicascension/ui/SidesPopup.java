package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Sides picker (#87) behind a button, for a screen with no room for the drawing (the Rift Magnet). The button has the
 * Sides icon ({@code ui/sides}); a click opens the full picker in a window over the screen. A click outside it, or its
 * x, closes it. The tooltip of the button lists the sides that are not Off. #439: the window is centred on the
 * screen's window and kept on the screen ({@link PopupSpot}), and the export picture holds all of it.
 * <p>
 * Call {@link #add} last in the screen's build, so the window lies over everything else. Client only, Brandon's Core
 * screens.
 */
public final class SidesPopup {
    private static final String P = "ui.draconicascension.sides.";
    /** The open-picker icon (STYLE-GUIDE section 2). */
    public static final String ICON = UiIcons.SIDES.sprite();
    /** The list beside the drawing in the window. */
    private static final int LIST_W = 110;
    /** The 3D view's square in the window (#182; #564: the shared rule). */
    private static final int SCENE = SidesLayout.WINDOW;

    private boolean open;
    /** #210: the flat frame and close X (style guide 1b). */
    private boolean flat;

    private SidesPopup() {}

    /** Draws the window in the flat look (#210, #196); set before {@link #attach}. */
    public SidesPopup flat(boolean flat) {
        this.flat = flat;
        return this;
    }

    /**
     * Adds the 16 px button at (x, y) in {@code root} and the window (hidden until the button is clicked).
     * {@code codes}: the saved ints of the six sides, for the button's tooltip; {@code say}: the screen's status message.
     */
    public static GuiButton add(GuiToolkit tk, GuiElement<?> root, double x, double y, SidesPicker picker, Supplier<int[]> codes,
                                Consumer<Component> say) {
        SidesPopup p = create();
        GuiButton b = tk.createFlat3DButton(root, null).setTooltip(() -> p.tip(picker, codes.get())).onPress(p::toggle);
        b.constrain(LEFT, relative(root.get(LEFT), x)).constrain(TOP, relative(root.get(TOP), y))
                .constrain(WIDTH, literal(16)).constrain(HEIGHT, literal(16));
        Constraints.bind(new GuiTexture(b, () -> FieldCrystalClient.TEX.get(ICON)), b);
        p.attach(tk, root, picker, say);
        return b;
    }

    /**
     * A window with no button of its own, for a screen whose Sides button sits in the {@link SideButtons} column:
     * {@link #toggle} and {@link #tip} for the button, then {@link #attach} last in the build.
     */
    public static SidesPopup create() {
        return new SidesPopup();
    }

    /** Dev screen export only (#258): the next window {@link #attach}ed opens at once. */
    private static boolean exportOpen;

    /** Dev screen export only (#258): {@code make}, but the screen it builds opens its Sides window. */
    public static <T> Supplier<T> exportOpen(Supplier<T> make) {
        return () -> {
            exportOpen = true;
            return make.get();
        };
    }

    private Consumer<Component> say = c -> {};

    /** Opens or closes the window. */
    public void toggle() {
        open = !open;
        say.accept(Component.translatable(P + (open ? "opened" : "closed")));
    }

    public boolean isOpen() {
        return open;
    }

    /** The Sides button's tooltip: the sides that are not Off, then what a click does. */
    public List<Component> tip(SidesPicker picker, int[] codes) {
        return buttonTip(picker, codes);
    }

    /** Adds the window to {@code root}; call last, so it lies over everything. */
    public void attach(GuiToolkit tk, GuiElement<?> root, SidesPicker picker, Consumer<Component> say) {
        this.say = say;
        if (exportOpen) {
            exportOpen = false;
            open = true;
        }
        SidesPopup p = this;
        // a dim cover over the whole screen: a click on it closes the window
        Shade shade = new Shade(root, () -> {
            p.open = false;
            say.accept(Component.translatable(P + "closed"));
        });
        shade.setOpaque(true).setEnabled(() -> p.open);
        Constraints.bind(shade, root);

        if (picker.hasScene()) picker.sceneSize(SCENE); // the 3D view (#182) gets a bigger square here
        int pw = picker.square() + 4 + LIST_W + 8, ph = 14 + picker.height(SidesPicker.Layout.FULL) + 4;
        GuiElement<?> win = flat ? new FlatFrame(root) : new GuiRectangle(root)
                .shadedRect(Palette.BG::accentLight, Palette.BG::accentDark, Palette.BG::fill);
        SidePanel.markExportWindow(win);
        win.setOpaque(true);
        win.setEnabled(() -> p.open);
        // #439: centred on the window, kept on the screen (PopupSpot); in the export picture like the Info windows
        win.constrain(LEFT, dynamic(() -> PopupSpot.at(root.xMin(), root.xSize(), pw, root.scaledScreenWidth())))
                .constrain(TOP, dynamic(() -> PopupSpot.at(root.yMin(), root.ySize(), ph, root.scaledScreenHeight())))
                .constrain(WIDTH, literal(pw)).constrain(HEIGHT, literal(ph));
        new GuiText(win, () -> Component.translatable(SideControl.LABEL)).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT)
                .constrain(LEFT, relative(win.get(LEFT), 5)).constrain(TOP, relative(win.get(TOP), 4))
                .constrain(WIDTH, literal(pw - 24)).constrain(HEIGHT, literal(9));
        GuiButton close = (flat ? FlatButton.close(win) : tk.createFlat3DButton(win, () -> UiFont.pixel("x"))).setTooltip(() -> List.of(Component.translatable(P + "close")))
                .onPress(() -> {
                    p.open = false;
                    say.accept(Component.translatable(P + "closed"));
                });
        close.constrain(RIGHT, relative(win.get(RIGHT), -3)).constrain(TOP, relative(win.get(TOP), 3))
                .constrain(WIDTH, literal(10)).constrain(HEIGHT, literal(10));
        picker.element(win, 4, 14, pw - 8, SidesPicker.Layout.FULL);
    }

    /** "Sides", the sides that are not Off ("Out: Up, North"), "Click: open the picker". */
    private List<Component> buttonTip(SidesPicker picker, int[] codes) {
        List<Component> t = new ArrayList<>();
        t.add(Component.translatable(SideControl.LABEL));
        SideControl c = picker.control();
        boolean any = false;
        for (SideControl.Mode m : c.modes()) {
            if (m == SideControl.Mode.OFF) continue;
            List<String> names = new ArrayList<>();
            for (int w : SideFrame.WORLD_LIST) if (codes != null && w < codes.length && c.mode(codes[w]) == m) names.add(SidesPicker.worldName(w).getString());
            if (names.isEmpty()) continue;
            any = true;
            t.add(SidesPicker.word(m).append(": " + String.join(", ", names)).withStyle(ChatFormatting.GOLD));
        }
        if (!any) t.add(Component.translatable(P + "all_off").withStyle(ChatFormatting.GOLD));
        t.add(Component.translatable(P + (open ? "close.info" : "open.info")).withStyle(ChatFormatting.GRAY));
        return t;
    }

    /** The dim cover: eats clicks and hovers under the window, closes it on a click. */
    private static final class Shade extends GuiElement<Shade> implements BackgroundRender {
        private final Runnable onClick;

        Shade(@NotNull GuiParent<?> parent, Runnable onClick) {
            super(parent);
            this.onClick = onClick;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            r.rect(xMin(), yMin(), xSize(), ySize(), 0x90000000);
        }

        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (!isMouseOver()) return false;
            onClick.run();
            return true;
        }
    }

    /** #210: the flat frame (title band 13 px). */
    private static final class FlatFrame extends GuiElement<FlatFrame> implements com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender {
        FlatFrame(@org.jetbrains.annotations.NotNull com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender r, double mouseX, double mouseY, float partialTicks) {
            FlatButton.frame(r, xMin(), yMin(), xSize(), ySize(), 13);
        }
    }
}
