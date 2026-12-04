package dev.restjack.draconicascension.vault.client;

import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.ModularGuiContainer;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiManipulable;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.SliderState;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.vault.RiftVaults;
import dev.restjack.draconicascension.vault.VaultKey;
import dev.restjack.draconicascension.vault.VaultLogic;
import dev.restjack.draconicascension.vault.VaultMenu;
import dev.restjack.draconicascension.vault.VaultNetwork;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.Font;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeColor;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Rift Vault screen, 320 x 240 (job 19, run 2a: the plain screen). The channel's grid, 15 columns and 6 rows with a
 * scroll bar (the mouse wheel scrolls too); a settings tab in its place; the channel's numbers bottom left; the status
 * line; the player's inventory bottom right. Style rule: a tooltip on every control, a status message on every click,
 * toggles green when on and grey with a red corner when off.
 * <p>
 * Rule A: settings change only when the screen was opened at the vault. Opened remotely, the settings tab says so and
 * shows no controls; the server refuses such changes anyway.
 */
public class VaultScreen extends ContainerGuiProvider<VaultMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.rift_vault");
    private static final int W = 320, H = 240, ROWS = 6, GRID_X = 6, GRID_Y = 16;
    private static final int BG = 0xFF1A1A1A, EDGE = 0xFF555555, TEXT = 0xFFD0D0D0, DIM = 0xFF8A8A8A, GOLD = 0xFFFFAA00, AQUA = 0xFF7FE8DE;
    private static final Direction[] SIDE_ORDER = {Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

    private VaultMenu menu;
    private Supplier<Component> flash;
    private long flashUntil;
    private boolean settings;
    private String nameText = "";

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        GuiManipulable root = new GuiManipulable(gui).addMoveHandle(3).enableCursors(true);
        GuiTexture bg = new GuiTexture(root.getContentElement(), BCGuiTextures.themedGetter("background_dynamic")).dynamicTexture();
        Constraints.bind(bg, root.getContentElement());
        return root;
    }

    private void show(Component c) {
        show(() -> c);
    }

    private void show(Supplier<Component> c) {
        flash = c;
        flashUntil = System.currentTimeMillis() + 2500;
    }

    private static MutableComponent tr(String key, Object... args) {
        return TOOLKIT.translate(key, args);
    }

    private VaultMenu.View view() {
        return menu.view;
    }

    private boolean controls() {
        return VaultLogic.showsControl(VaultLogic.Change.NAME, menu.atBlock);
    }

    private static <E extends GuiElement<?>> E place(E e, GuiElement<?> parent, double x, double y, double w, double h) {
        e.constrain(LEFT, relative(parent.get(LEFT), x)).constrain(TOP, relative(parent.get(TOP), y))
                .constrain(WIDTH, literal(w)).constrain(HEIGHT, literal(h));
        return e;
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<VaultMenu> screenAccess) {
        gui.initStandardGui(W, H);
        menu = screenAccess.getMenu();
        menu.visibleRows = ROWS;
        nameText = view().name();
        GuiElement<?> root = gui.getRoot();
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

        // Grid: one row of slots per GuiSlots, moved by the scroll position; rows off screen are hidden and take no clicks.
        int rows = VaultLogic.rows(menu.slotCount);
        for (int r = 0; r < rows; r++) {
            int row = r;
            int first = r * VaultLogic.COLUMNS;
            int count = Math.min(VaultLogic.COLUMNS, menu.slotCount - first);
            GuiSlots slots = new GuiSlots(root, screenAccess, menu.vault, first, count, VaultLogic.COLUMNS)
                    .setSlotTexture(slot -> BCGuiTextures.getThemed("slot"))
                    .setEnabled(() -> !settings && row >= menu.scroll && row < menu.scroll + ROWS);
            slots.constrain(LEFT, relative(root.get(LEFT), GRID_X))
                    .constrain(TOP, relative(root.get(TOP), () -> (double) (GRID_Y + (row - menu.scroll) * 18)));
        }
        new GridWheel(root).constrain(LEFT, relative(root.get(LEFT), GRID_X)).constrain(TOP, relative(root.get(TOP), GRID_Y))
                .constrain(WIDTH, literal(VaultLogic.COLUMNS * 18)).constrain(HEIGHT, literal(ROWS * 18)).setEnabled(() -> !settings);

        int maxScroll = VaultLogic.maxScroll(menu.slotCount, ROWS);
        var bar = TOOLKIT.vanillaScrollBar(root, Axis.Y);
        place(bar.container(), root, GRID_X + VaultLogic.COLUMNS * 18 + 2, GRID_Y, 8, ROWS * 18);
        bar.container().setEnabled(() -> !settings);
        bar.slider().setSliderState(SliderState.forScrollBar(() -> maxScroll == 0 ? 0D : menu.scroll / (double) maxScroll,
                p -> menu.scroll = (int) Math.round(Math.max(0, Math.min(1, p)) * maxScroll), () -> Math.min(1D, ROWS / (double) Math.max(1, rows))));
        bar.container().setTooltip(() -> List.of(tr("scroll"), tr("scroll.info", menu.scroll + 1, Math.min(rows, menu.scroll + ROWS), rows).withStyle(ChatFormatting.GRAY)));

        // Right column: settings tab, theme.
        GuiButton tab = TOOLKIT.createFlat3DButton(root, () -> Component.literal(settings ? "▦" : "⚙"))
                .setTooltip(() -> List.of(tr(settings ? "tab.grid" : "tab.settings"), tr("tab.info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> {
                    settings = !settings;
                    menu.gridHidden = settings;
                    show(tr(settings ? "tab.settings.done" : "tab.grid.done"));
                });
        place(tab, root, W - 24, GRID_Y, 18, 18);
        GuiButton theme = ScreenKit.themeButton(TOOLKIT, root, this::show);
        place(theme, root, W - 21, 3, 12, 12);

        buildSettings(root);

        // Bottom: status line, the channel's numbers, the player's inventory.
        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(e -> e.setSlotTexture(slot -> BCGuiTextures.getThemed("slot")));
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_RIGHT, -5, -7);
        TOOLKIT.playerInvTitle(playInv.container());
        place(new StatusLine(root), root, GRID_X, GRID_Y + ROWS * 18 + 3, W - 2 * GRID_X, 12);
        new InfoBox(root).constrain(LEFT, relative(root.get(LEFT), GRID_X)).constrain(TOP, relative(root.get(TOP), GRID_Y + ROWS * 18 + 18))
                .constrain(RIGHT, relative(playInv.container().get(LEFT), -6)).constrain(BOTTOM, relative(root.get(BOTTOM), -7));
    }

    // ------------------------------------------------------------------ settings tab

    private void buildSettings(GuiElement<?> root) {
        GuiRectangle page = new GuiRectangle(root).rectangle(BG, EDGE);
        place(page, root, GRID_X, GRID_Y, VaultLogic.COLUMNS * 18 + 10, ROWS * 18);
        page.setEnabled(() -> settings);
        page.setOpaque(true);

        new Label(page, () -> tr(controls() ? "settings.title" : "settings.remote"), () -> controls() ? GOLD : 0xFFE05555)
                .constrain(LEFT, relative(page.get(LEFT), 5)).constrain(TOP, relative(page.get(TOP), 4))
                .constrain(RIGHT, relative(page.get(RIGHT), -5)).constrain(HEIGHT, literal(10));
        GuiElement<?> box = new GuiRectangle(page).setEnabled(this::controls);
        Constraints.bind(box, page);

        // Row 1: side I/O, six buttons.
        new Label(box, () -> tr("sides"), () -> TEXT).constrain(LEFT, relative(box.get(LEFT), 5)).constrain(TOP, relative(box.get(TOP), 20))
                .constrain(WIDTH, literal(34)).constrain(HEIGHT, literal(10));
        for (int i = 0; i < 6; i++) {
            Direction d = SIDE_ORDER[i];
            int idx = d.get3DDataValue();
            GuiButton b = TOOLKIT.createFlat3DButton(box, () -> Component.literal(sideLetter(d) + ": ").append(mode(view().sides()[idx], true)))
                    .setTooltip(() -> List.of(tr("side", sideName(d)), mode(view().sides()[idx], false).copy().withStyle(ChatFormatting.GOLD),
                            tr("side.info").withStyle(ChatFormatting.GRAY), tr("cycle").withStyle(ChatFormatting.DARK_GRAY)))
                    .onPress(() -> sendSide(idx, false), GuiButton.LEFT_CLICK)
                    .onPress(() -> sendSide(idx, true), GuiButton.RIGHT_CLICK);
            place(b, box, 40 + i * 41, 18, 40, 14);
        }

        // Row 2: export, scope, take over.
        GuiButton export = toggle(box, () -> view().export(), () -> {
            boolean to = !view().export();
            menu.sendPacketToServer(VaultMenu.PKT_EXPORT, b -> b.writeBoolean(to));
            show(tr(to ? "export.on" : "export.off"));
        }, "export");
        place(export, box, 5, 38, 16, 16);
        new Label(box, () -> tr("export.label"), () -> TEXT).constrain(LEFT, relative(export.get(RIGHT), 3)).constrain(TOP, relative(box.get(TOP), 42))
                .constrain(WIDTH, literal(52)).constrain(HEIGHT, literal(10));
        GuiButton scope = TOOLKIT.createFlat3DButton(box, () -> tr("scope.button", VaultNetwork.scopeName(view().scopeEnum())))
                .setTooltip(() -> scopeTooltip())
                .onPress(() -> sendScope(false), GuiButton.LEFT_CLICK)
                .onPress(() -> sendScope(true), GuiButton.RIGHT_CLICK);
        scope.setDisabled(() -> !view().mayScope());
        place(scope, box, 80, 39, 100, 14);
        GuiButton take = TOOLKIT.createFlat3DButton(box, () -> tr("take_over"))
                .setTooltip(() -> List.of(tr("take_over"), tr("take_over.info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> {
                    menu.sendPacketToServer(VaultMenu.PKT_TAKE_OVER, b -> {});
                    show(tr("take_over.sent"));
                });
        take.setEnabled(() -> view().mayTakeOver());
        place(take, box, 184, 39, 96, 14);

        // Row 3: name.
        new Label(box, () -> tr("name"), () -> TEXT).constrain(LEFT, relative(box.get(LEFT), 5)).constrain(TOP, relative(box.get(TOP), 62))
                .constrain(WIDTH, literal(34)).constrain(HEIGHT, literal(10));
        GuiTextField.TextField field = TOOLKIT.createTextField(box);
        place(field.container(), box, 40, 59, 180, 14);
        field.field().setMaxLength(VaultMenu.NAME_MAX).setSuggestion(tr("name.hint"))
                .setTextState(TextState.create(() -> nameText, v -> nameText = v))
                .setEnterPressed(this::sendName);
        field.container().setTooltip(() -> List.of(tr("name.tip"), tr("name.info").withStyle(ChatFormatting.GRAY)));
        GuiButton set = TOOLKIT.createFlat3DButton(box, () -> tr("name.set"))
                .setTooltip(() -> List.of(tr("name.set"), tr("name.info").withStyle(ChatFormatting.GRAY)))
                .onPress(this::sendName);
        place(set, box, 224, 59, 56, 14);

        // Row 4: the three colours.
        new Label(box, () -> tr("colours"), () -> TEXT).constrain(LEFT, relative(box.get(LEFT), 5)).constrain(TOP, relative(box.get(TOP), 82))
                .constrain(WIDTH, literal(34)).constrain(HEIGHT, literal(10));
        for (int i = 0; i < 3; i++) {
            int inlay = i;
            GuiButton b = TOOLKIT.createFlat3DButton(box, () -> Component.literal("   ").append(VaultNetwork.colourName(colour(inlay))))
                    .setTooltip(() -> List.of(tr("colour", inlay + 1, VaultNetwork.colourName(colour(inlay))), tr("colour.info").withStyle(ChatFormatting.GRAY),
                            tr("cycle").withStyle(ChatFormatting.DARK_GRAY)))
                    .onPress(() -> sendColour(inlay, false), GuiButton.LEFT_CLICK)
                    .onPress(() -> sendColour(inlay, true), GuiButton.RIGHT_CLICK);
            place(b, box, 40 + i * 81, 79, 80, 14);
            new Swatch(b, () -> colour(inlay)).constrain(LEFT, relative(b.get(LEFT), 3)).constrain(TOP, relative(b.get(TOP), 3))
                    .constrain(WIDTH, literal(8)).constrain(HEIGHT, literal(8));
        }
        new Label(box, () -> tr("settings.note"), () -> DIM).constrain(LEFT, relative(box.get(LEFT), 5)).constrain(TOP, relative(box.get(TOP), 97))
                .constrain(RIGHT, relative(box.get(RIGHT), -5)).constrain(HEIGHT, literal(10));
        // Remote: one line saying where to change things.
        new Label(page, () -> tr("settings.remote.info"), () -> DIM).setEnabled(() -> !controls())
                .constrain(LEFT, relative(page.get(LEFT), 5)).constrain(TOP, relative(page.get(TOP), 20))
                .constrain(RIGHT, relative(page.get(RIGHT), -5)).constrain(HEIGHT, literal(10));
    }

    private int colour(int inlay) {
        VaultMenu.View v = view();
        return inlay == 0 ? v.c1() : inlay == 1 ? v.c2() : v.c3();
    }

    private List<Component> scopeTooltip() {
        List<Component> l = new ArrayList<>();
        l.add(tr("scope", VaultNetwork.scopeName(view().scopeEnum())));
        l.add(tr("scope." + view().scopeEnum().id() + ".info").withStyle(ChatFormatting.GRAY));
        l.add(tr(view().mayScope() ? "scope.info" : "scope.owner_only", view().vaultOwnerName()).withStyle(ChatFormatting.DARK_GRAY));
        return l;
    }

    private static String sideLetter(Direction d) {
        return d.getName().substring(0, 1).toUpperCase(java.util.Locale.ROOT);
    }

    private static Component sideName(Direction d) {
        return Component.translatable("vault.draconicascension.side." + d.getName());
    }

    private static Component mode(int m, boolean shortName) {
        return Component.translatable("vault.draconicascension.mode." + VaultLogic.MODE_NAMES[VaultLogic.mode(m)] + (shortName ? ".short" : ""));
    }

    private void sendSide(int idx, boolean back) {
        int to = VaultLogic.nextMode(view().sides()[idx], back);
        menu.sendPacketToServer(VaultMenu.PKT_SIDE, b -> b.writeByte(idx).writeByte(to));
        show(tr("side.set", sideName(Direction.from3DDataValue(idx)), mode(to, false)));
    }

    private void sendScope(boolean back) {
        if (!view().mayScope()) {
            show(tr("scope.owner_only", view().vaultOwnerName()));
            return;
        }
        int to = Math.floorMod(view().scope() + (back ? -1 : 1), VaultKey.Scope.values().length);
        menu.sendPacketToServer(VaultMenu.PKT_SCOPE, b -> b.writeByte(to));
        show(tr("scope.sent", VaultNetwork.scopeName(VaultKey.Scope.of(to))));
    }

    private void sendName() {
        String n = nameText.trim();
        menu.sendPacketToServer(VaultMenu.PKT_NAME, b -> b.writeUtf(n, VaultMenu.NAME_MAX * 4));
        show(tr(n.isEmpty() ? "name.clearing" : "name.sent", n));
    }

    private void sendColour(int inlay, boolean back) {
        int to = Math.floorMod(colour(inlay) + (back ? -1 : 1), VaultKey.COLOURS);
        menu.sendPacketToServer(VaultMenu.PKT_COLOUR, b -> b.writeByte(inlay).writeByte(to));
        show(tr("colour.sent", inlay + 1, VaultNetwork.colourName(to)));
    }

    private GuiButton toggle(GuiElement<?> parent, Supplier<Boolean> state, Runnable press, String key) {
        GuiButton b = TOOLKIT.createFlat3DButton(parent, null)
                .setTooltip(() -> List.of(tr(key).append(": ").append(tr(state.get() ? "on" : "off")), tr(key + ".info").withStyle(ChatFormatting.GRAY)))
                .onPress(press)
                .setToggleMode(state);
        new GuiRectangle(b).fill(0xB040C040).setEnabled(state)
                .constrain(LEFT, relative(b.get(LEFT), 1)).constrain(TOP, relative(b.get(TOP), 1))
                .constrain(RIGHT, relative(b.get(RIGHT), -1)).constrain(BOTTOM, relative(b.get(BOTTOM), -1));
        new GuiRectangle(b).fill(0xFFD03030).setEnabled(() -> !state.get())
                .constrain(RIGHT, relative(b.get(RIGHT), -1)).constrain(BOTTOM, relative(b.get(BOTTOM), -1))
                .constrain(WIDTH, literal(3)).constrain(HEIGHT, literal(3));
        return b;
    }

    // ------------------------------------------------------------------ panels

    private abstract static class Panel extends GuiElement<Panel> implements BackgroundRender {
        Panel(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        static String fit(Font font, String s, int w) {
            if (font.width(s) <= w) return s;
            while (s.length() > 1 && font.width(s + "...") > w) s = s.substring(0, s.length() - 1);
            return s + "...";
        }
    }

    /** One line of text. */
    private static class Label extends Panel {
        private final Supplier<Component> text;
        private final Supplier<Integer> colour;

        Label(@NotNull GuiParent<?> parent, Supplier<Component> text, Supplier<Integer> colour) {
            super(parent);
            this.text = text;
            this.colour = colour;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            r.drawString(fit(r.font(), text.get().getString(), (int) xSize()), xMin(), yMin() + 1, colour.get(), false);
        }
    }

    /** A colour square on a colour button. */
    private static class Swatch extends Panel {
        private final Supplier<Integer> colour;

        Swatch(@NotNull GuiParent<?> parent, Supplier<Integer> colour) {
            super(parent);
            this.colour = colour;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            r.borderRect(xMin(), yMin(), xSize(), ySize(), 1, 0xFF000000 | DyeColor.byId(colour.get()).getTextureDiffuseColor(), 0xFF000000);
        }
    }

    /** Invisible, over the grid: the mouse wheel scrolls the rows. */
    private class GridWheel extends GuiElement<GridWheel> {
        GridWheel(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
            if (!isMouseOver() || scrollY == 0) return false;
            int max = VaultLogic.maxScroll(menu.slotCount, ROWS);
            menu.scroll = Math.max(0, Math.min(max, menu.scroll - (int) Math.signum(scrollY)));
            return true;
        }

        @Override
        public boolean blockMouseOver(GuiElement<?> target, double mouseX, double mouseY) {
            return false;
        }
    }

    /** The channel: name, key, tier, slots and items. */
    private class InfoBox extends Panel {
        InfoBox(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> List.of(tr("info"), tr("info.safe").withStyle(ChatFormatting.GREEN), tr("info.more").withStyle(ChatFormatting.GRAY)));
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize();
            r.borderRect(x, y, w, ySize(), 1, BG, EDGE);
            Font font = r.font();
            int tw = (int) w - 6;
            VaultMenu.View v = view();
            VaultKey.Scope scope = v.scopeEnum();
            String name = v.name().isEmpty() ? tr("unnamed").getString() : v.name();
            r.drawString(fit(font, name, tw), x + 3, y + 3, GOLD, false);
            Component owner = scope == VaultKey.Scope.PUBLIC ? VaultNetwork.scopeName(scope)
                    : VaultNetwork.scopeName(scope).append(v.keyOwner().isEmpty() ? "" : ": " + v.keyOwner());
            r.drawString(fit(font, owner.getString(), tw), x + 3, y + 13, AQUA, false);
            String cols = VaultNetwork.colourName(v.c1()).getString() + " / " + VaultNetwork.colourName(v.c2()).getString() + " / "
                    + VaultNetwork.colourName(v.c3()).getString();
            r.drawString(fit(font, cols, tw), x + 3, y + 23, TEXT, false);
            r.drawString(fit(font, tr("info.tier", RiftVaults.tierName(v.tier()), "x" + menu.multiplier).getString(), tw), x + 3, y + 35, TEXT, false);
            r.drawString(fit(font, tr("info.slots", v.used(), v.slots(), VaultLogic.fillPercent(v.used(), v.slots())).getString(), tw), x + 3, y + 45, TEXT, false);
            r.drawString(fit(font, tr("info.items", VaultLogic.num(v.items())).getString(), tw), x + 3, y + 55, TEXT, false);
            if (v.ownerLeft()) r.drawString(fit(font, tr("info.owner_left").getString(), tw), x + 3, y + 67, 0xFFE05555, false);
            else if (!menu.atBlock) r.drawString(fit(font, tr("info.remote").getString(), tw), x + 3, y + 67, DIM, false);
        }
    }

    /** A click's message for 2.5 s, then the server's last message for 4 s, else a hint. */
    private class StatusLine extends Panel {
        StatusLine(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> List.of(tr("status"), tr("status.info").withStyle(ChatFormatting.GRAY)));
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize(), h = ySize();
            r.borderRect(x, y, w, h, 1, BG, EDGE);
            long now = System.currentTimeMillis();
            Component c;
            boolean live = true;
            if (menu.message != null && now - menu.messageAt < 4000 && (flash == null || menu.messageAt > flashUntil - 2500)) c = menu.message;
            else if (flash != null && now < flashUntil) c = flash.get();
            else {
                c = tr(settings ? "hint.settings" : "hint");
                live = false;
            }
            r.drawString(fit(r.font(), c.getString(), (int) w - 6), x + 3, y + 2, live ? TEXT : DIM, false);
        }
    }

    public static class Screen extends ModularGuiContainer<VaultMenu> {
        public Screen(VaultMenu menu, Inventory inv, Component title) {
            super(menu, inv, new VaultScreen());
            getModularGui().setGuiTitle(title);
        }
    }
}
