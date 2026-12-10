package dev.restjack.draconicascension.ui;

import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.ScreenKit;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * XP panel (#125): the XP tank of every block that has one (Mob Grinder, Rift Magnet, any later XP block), the same
 * look, steps and words everywhere. A box with the levels the tank is worth ("Lv 30") and its points ("1.4k / 50k"),
 * a tank bar (how full), and Take / Store buttons: Click 1 level, Shift-click 10, Ctrl-click all of it. Its tooltip
 * gives the full numbers, the liquid XP line ({@code c:experience}, 20 mB a point) and the block's comparator line.
 * <p>
 * Layout: {@code w} x {@link #H} from (x, y); needs about 100 px wide. The screen keeps its data and its network: it
 * gives a {@link Host}. Maths: {@link XpMath}; the server side: {@link XpTanks}. Client only, Brandon's Core screens.
 */
public final class XpPanel {
    private static final String P = "ui.draconicascension.xp.";
    /** Panel height. */
    public static final int H = 32;
    /** Vanilla's XP bar green, on a black track. */
    private static final int BAR = 0xFF80FF20, TRACK = 0xFF000000;
    /** Take / Store key hints: Click 1 level, Shift-click 10 levels, Ctrl-click all of it (#104 form). */
    public static final KeyHints HINTS = KeyHints.of().click(P + "level", XpMath.CLICK_LEVELS)
            .shiftClick(P + "levels", XpMath.SHIFT_LEVELS).ctrlClick(P + "all");

    /** What a screen gives the XP panel. */
    public interface Host {
        /** Points in the tank (the last the screen got from the server). */
        long xp();

        /** Tank size in points. */
        long tank();

        /** Loaded and this player may use the tank; when not, say why and return false. */
        default boolean editable() {
            return true;
        }

        void say(Component message);

        /** Sends Take ({@link XpMath#TAKE}) or Store ({@link XpMath#STORE}) with a level count (0 = all). */
        void send(int op, int levels);

        /**
         * The block's comparator line for the tooltip, made with {@link #comparatorTank()} or
         * {@link #comparatorOther}; null when it has no comparator output.
         */
        @Nullable Component comparator();
    }

    private final Host host;

    private XpPanel(Host host) {
        this.host = host;
    }

    /** Builds the panel at (x, y), {@code w} wide, inside {@code root}. */
    public static GuiElement<?> build(GuiToolkit tk, GuiElement<?> root, int x, int y, int w, Host host) {
        return build(tk, root, x, y, w, host, false);
    }

    /** As {@link #build(GuiToolkit, GuiElement, int, int, int, Host)}; {@code flat}: flat buttons on a soft card (#210, #196). */
    public static GuiElement<?> build(GuiToolkit tk, GuiElement<?> root, int x, int y, int w, Host host, boolean flat) {
        XpPanel p = new XpPanel(host);
        Box box = new Box(root, host);
        box.flat = flat;
        box.setTooltip(p::tankTip);
        place(box, root, x, y, w, H);
        int bw = (w - 9) / 2;
        place((flat ? FlatButton.create(box, () -> tr("take")) : tk.createFlat3DButton(box, () -> tr("take"))).setTooltip(() -> p.buttonTip(true))
                .onPress(() -> p.click(XpMath.TAKE)), box, 3, 18, bw, 12);
        place((flat ? FlatButton.create(box, () -> tr("store")) : tk.createFlat3DButton(box, () -> tr("store"))).setTooltip(() -> p.buttonTip(false))
                .onPress(() -> p.click(XpMath.STORE)), box, 6 + bw, 18, w - 9 - bw, 12);
        return box;
    }

    private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    private static MutableComponent tr(String key, Object... args) {
        return Component.translatable(P + key, args);
    }

    // ------------------------------------------------------------------ shared words

    /** "Comparator: XP tank fill, 0-15", for a block whose comparator reads its XP tank. */
    public static MutableComponent comparatorTank() {
        return tr("comparator.tank");
    }

    /** "Comparator: <what it reads> (not the XP tank)", for a block whose comparator reads something else. */
    public static MutableComponent comparatorOther(Component what) {
        return tr("comparator.other", what);
    }

    /** "Liquid XP: 28,000 mB; pumps and pipes can drain it (20 mB a point)", or the line for no liquid XP mod. */
    public static MutableComponent liquidLine(long xp) {
        return XpTanks.liquid() ? tr("liquid.yes", NumberFormat.full(XpMath.mb(xp)), XpMath.MB_PER_POINT)
                : tr("liquid.no");
    }

    /** "1 level", "10 levels", "all of it": a step as the messages say it. */
    public static MutableComponent amount(int levels) {
        return levels <= 0 ? tr("all") : tr(levels == 1 ? "level" : "levels", levels);
    }

    // ------------------------------------------------------------------ tooltips and clicks

    private List<Component> tankTip() {
        long xp = host.xp(), tank = host.tank();
        List<Component> tip = new ArrayList<>();
        tip.add(tr("tank"));
        tip.add(tr("tank.points", NumberFormat.full(xp), NumberFormat.full(tank)).withStyle(ChatFormatting.AQUA));
        tip.add(tr("tank.levels", NumberFormat.full(XpMath.wholeLevels(xp))).withStyle(ChatFormatting.GRAY));
        tip.add(liquidLine(xp).withStyle(ChatFormatting.GRAY));
        Component c = host.comparator();
        if (c != null) tip.add(c.copy().withStyle(ChatFormatting.GRAY));
        return tip;
    }

    private List<Component> buttonTip(boolean take) {
        List<Component> tip = new ArrayList<>();
        tip.add(tr(take ? "take" : "store"));
        tip.add(tr(take ? "take.info" : "store.info").withStyle(ChatFormatting.GRAY));
        tip.addAll(ScreenKit.hints(HINTS));
        return tip;
    }

    private void click(int op) {
        if (!host.editable()) return;
        int levels = XpMath.levelsFor(NumberBox.shift(), NumberBox.ctrl());
        long xp = host.xp();
        if (op == XpMath.TAKE && xp <= 0) {
            host.say(tr("msg.empty"));
            return;
        }
        if (op == XpMath.STORE) {
            if (xp >= host.tank()) {
                host.say(tr("msg.full"));
                return;
            }
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null && player.experienceLevel <= 0 && player.experienceProgress <= 0) {
                host.say(tr("msg.no_xp"));
                return;
            }
        }
        host.send(op, levels);
        host.say(tr(op == XpMath.TAKE ? "msg.took" : "msg.stored", amount(levels)));
    }

    // ------------------------------------------------------------------ drawing

    /** The box: "Lv 30" left, points right, the tank bar under them. The two buttons are its children. */
    private static final class Box extends GuiElement<Box> implements BackgroundRender {
        private final Host host;
        private boolean flat;

        Box(@NotNull GuiParent<?> parent, Host host) {
            super(parent);
            this.host = host;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize();
            if (flat) FlatButton.rounded(r, x, y, w, ySize(), FlatButton.cardFill(), FlatButton.divider());
            else r.borderRect(x, y, w, ySize(), 1, Palette.SubItem.fill(), Palette.SubItem.accentDark());
            Font font = r.font();
            long xp = host.xp(), tank = host.tank();
            String left = tr("lv", NumberFormat.shortNum(XpMath.wholeLevels(xp))).getString();
            int room = (int) w - 12 - font.width(left);
            String right = Texts.trim(font, NumberFormat.shortNum(xp) + " / " + NumberFormat.shortNum(tank), room);
            int text = flat ? FlatButton.text(true) : Palette.SubItem.text();
            r.drawString(left, x + 3, y + 3, text, false);
            r.drawString(right, x + w - 3 - font.width(right), y + 3, text, false);
            if (flat) FlatButton.track(r, x + 3, y + 12, w - 6, 4);
            else r.rect(x + 3, y + 12, w - 6, 4, TRACK);
            r.rect(x + 4, y + 13, (w - 8) * XpMath.fill(xp, tank), 2, BAR);
        }
    }
}
