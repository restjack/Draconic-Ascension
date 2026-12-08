package dev.restjack.draconicascension.fusion;

import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.NumberBox;
import dev.restjack.draconicascension.ui.NumberInput;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.LocateButton;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SlotRole;
import dev.restjack.draconicascension.ui.Texts;
import dev.restjack.draconicascension.fieldcrystal.client.FieldCrystalClient;
import com.brandon3055.draconicevolution.client.gui.*; // was in this fork package before the split

import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.ModularGuiContainer;
import com.brandon3055.brandonscore.client.gui.modular.elements.*;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.draconicevolution.DEConfig;
import com.brandon3055.draconicevolution.api.crafting.IFusionRecipe;
import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingCore;
import com.brandon3055.draconicevolution.blocks.tileentity.TileFusionCraftingInjector;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Fusion Conductor screen: energy bar + Upgrade slot (left), input 6x3, output 3x3, recipe lock with its label and the
 * batch row under them; live view of the injectors top right (its key in its tooltip); player inventory bottom left;
 * right of it the labelled machine switches (auto-craft, push output, power injectors, what the injectors hold) and the
 * status box, sized to its text. Side column (#86): Redstone, Locate, Settings (theme), Info (stats).
 * Layout v4 (#114): 320x196, fits a 320x240 screen; every click prints a status line.
 */
public class FusionConductorGui extends ContainerGuiProvider<FusionConductorMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.fusion_conductor");
    private static final String LANG = "screen.draconicascension.fusion_conductor.";
    public static final int GUI_WIDTH = 298;
    public static final int GUI_HEIGHT = 196;

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        GuiManipulable root = new GuiManipulable(gui).addMoveHandle(3).enableCursors(true);
        GuiTexture bg = new GuiTexture(root.getContentElement(), BCGuiTextures.themedGetter("background_dynamic")).dynamicTexture();
        Constraints.bind(bg, root.getContentElement());
        return root;
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<FusionConductorMenu> screenAccess) {
        gui.initStandardGui(GUI_WIDTH, GUI_HEIGHT);
        FusionConductorMenu menu = screenAccess.getMenu();
        TileFusionConductor tile = menu.tile;
        GuiElement<?> root = gui.getRoot();
        GuiText heading = TOOLKIT.createHeading(root, gui.getGuiTitle(), true);

        Flash flash = new Flash();
        // #86 / #100: title only in the header; Redstone, Locate, Settings and Info in the side column
        SidePanel settings = SidePanel.create("settings"), info = SidePanel.create("info");
        SidePanel.pair(settings, info);
        SideButtons side = SideButtons.of(TOOLKIT, root, GUI_WIDTH, 16);
        side.button(() -> FieldCrystalClient.TEX.get(tile.rsMode().sprite()), () -> RedstoneButton.tooltip(tile.rsMode()),
                () -> cycleRs(tile, flash, 1), () -> cycleRs(tile, flash, -1));
        Supplier<Boolean> located = () -> tile.getCore() != null && LocateButton.isOn(tile.getCore().getBlockPos());
        side.toggle(() -> FieldCrystalClient.TEX.get(LocateButton.ICON), located,
                () -> LocateButton.tooltip(located.get(), TOOLKIT.translate("locate.what").withStyle(ChatFormatting.GOLD)), () -> locate(tile, flash));
        side.settings(settings::isOpen, settings::toggle);
        side.info(info::isOpen, info::toggle);

        // Player inventory
        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(e -> e.setSlotTexture(slot -> BCGuiTextures.getThemed("slot")));
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_LEFT, 5, -7);
        TOOLKIT.playerInvTitle(playInv.container());

        // Input 6x3, arrow, output 3x3
        GuiSlots input = new GuiSlots(root, screenAccess, menu.input, 6)
                .setSlotTexture(slot -> BCGuiTextures.getThemed("slot"))
                .constrain(LEFT, relative(root.get(LEFT), 28))
                .constrain(TOP, relative(heading.get(BOTTOM), 4));
        GuiSlots output = new GuiSlots(root, screenAccess, menu.output, 3)
                .setSlotTexture(slot -> BCGuiTextures.getThemed("slot"))
                .constrain(LEFT, relative(input.get(RIGHT), 18))
                .constrain(TOP, match(input.get(TOP)));
        new GuiText(root, Component.literal("→")).setTextColour(Palette.BG::text).setShadow(false)
                .constrain(LEFT, relative(input.get(RIGHT), 2)).constrain(RIGHT, relative(output.get(LEFT), -2))
                .constrain(TOP, relative(input.get(TOP), 22)).constrain(HEIGHT, literal(10));


        // Row: recipe lock ghost slot + its label ("Recipe: any" / "Locked: <item>", #114), batch - N + under the output.
        GuiButton lock = TOOLKIT.createFlat3DButton(root, null)
                .setTooltip(() -> lockTooltip(tile))
                .onPress(() -> setLock(tile, menu.getCarried(), flash), GuiButton.LEFT_CLICK)
                .onPress(() -> {
                    tile.sendPacketToServer(out -> out.writeString(""), 1);
                    flash.show(TOOLKIT.translate("lock.cleared"));
                }, GuiButton.RIGHT_CLICK)
                .constrain(LEFT, match(input.get(LEFT)))
                .constrain(TOP, relative(input.get(BOTTOM), 3))
                .constrain(WIDTH, literal(18)).constrain(HEIGHT, literal(18));
        GuiItemStack lockIcon = new GuiItemStack(lock, ItemStack.EMPTY).enableStackToolTip(false);
        Constraints.bind(lockIcon, lock, 1);
        gui.onTick(() -> lockIcon.setStack(lockedItem(tile)));
        new GuiText(root, () -> TOOLKIT.translate(tile.recipeLock.get() == null ? "lock.label.any" : "lock.label.locked"))
                .setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT)
                .setTooltip(() -> lockTooltip(tile))
                .constrain(LEFT, relative(lock.get(RIGHT), 3)).constrain(TOP, match(lock.get(TOP)))
                .constrain(WIDTH, literal(LOCK_LABEL_W)).constrain(HEIGHT, literal(9));
        new GuiText(root, () -> Texts.trim(Minecraft.getInstance().font, lockValue(tile), LOCK_LABEL_W))
                .setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT)
                .setTooltip(() -> lockTooltip(tile))
                .constrain(LEFT, relative(lock.get(RIGHT), 3)).constrain(TOP, relative(lock.get(TOP), 9))
                .constrain(WIDTH, literal(LOCK_LABEL_W)).constrain(HEIGHT, literal(9));

        GuiButton minus = TOOLKIT.createFlat3DButton(root, () -> Component.literal("-"))
                .setTooltip(() -> batchTip("batch.minus", -1))
                .onPress(() -> batch(tile, -1, flash))
                .constrain(LEFT, relative(lock.get(RIGHT), 3 + LOCK_LABEL_W + 3)).constrain(TOP, relative(lock.get(TOP), 3))
                .constrain(WIDTH, literal(12)).constrain(HEIGHT, literal(12));
        // #150: the batch size is a typing box between - and +; "2 left" / "off" beside +
        var batchBox = NumberBox.create(TOOLKIT, root, () -> BATCH, () -> tile.batch.get(), Long::toString, t -> batchTyped(tile, t, flash));
        batchBox.container().setTooltip(() -> batchInfo(tile))
                .constrain(LEFT, relative(minus.get(RIGHT), 1)).constrain(TOP, relative(minus.get(TOP), -0.5))
                .constrain(WIDTH, literal(BATCH_BOX_W)).constrain(HEIGHT, literal(13));
        GuiButton plus = TOOLKIT.createFlat3DButton(root, () -> Component.literal("+"))
                .setTooltip(() -> batchTip("batch.plus", 1))
                .onPress(() -> batch(tile, 1, flash))
                .constrain(LEFT, relative(batchBox.container().get(RIGHT), 1)).constrain(TOP, match(minus.get(TOP)))
                .constrain(WIDTH, literal(12)).constrain(HEIGHT, literal(12));
        new GuiText(root, () -> batchLabel(tile))
                .setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT)
                .setTooltip(() -> batchInfo(tile))
                .constrain(LEFT, relative(plus.get(RIGHT), 3)).constrain(TOP, relative(minus.get(TOP), 2))
                .constrain(WIDTH, literal(BATCH_LEFT_W)).constrain(HEIGHT, literal(9));

        // Live view: top right, square, from the top of the slots down to the lock row.
        LiveView live = new LiveView(root, tile);
        live.constrain(RIGHT, relative(root.get(RIGHT), -5))
                .constrain(TOP, match(input.get(TOP)))
                .constrain(BOTTOM, match(lock.get(BOTTOM)))
                .constrain(WIDTH, dynamic(() -> live.ySize()));

        // Machine switches (#114): a labelled list right of the player inventory, icon + short word, so each one reads
        // without hovering. Two columns.
        Switch[][] grid = {
                {toggle(root, "ui/auto", tile.autoCraft::get, () -> flash.set(tile, TileFusionConductor.SET_AUTO, !tile.autoCraft.get(), "auto_craft"), "auto_craft"),
                        toggle(root, "gadget/push", tile.pushOutput::get, () -> flash.set(tile, TileFusionConductor.SET_PUSH, !tile.pushOutput.get(), "push_output"), "push_output")},
                {toggle(root, "ui/power", tile.powerInjectors::get, () -> flash.set(tile, TileFusionConductor.SET_POWER, !tile.powerInjectors.get(), "power_injectors"), "power_injectors"),
                        injectorButton(root, tile, flash)},
        }; // #86: Redstone and Locate moved to the side column
        for (int r = 0; r < grid.length; r++) {
            for (int c = 0; c < 2; c++) {
                Switch sw = grid[r][c];
                int wordW = (c == 0 ? SWITCH_COL1_W : SWITCH_COL2_W) - 16 - 3;
                sw.button().constrain(LEFT, relative(playInv.container().get(RIGHT), 5 + (c == 0 ? 0 : SWITCH_COL1_W)))
                        .constrain(TOP, relative(live.get(BOTTOM), 4 + r * 18));
                new GuiText(root, () -> Texts.trim(Minecraft.getInstance().font, sw.word().get(), wordW))
                        .setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT)
                        .setTooltip(sw.tip())
                        .constrain(LEFT, relative(sw.button().get(RIGHT), 3)).constrain(TOP, relative(sw.button().get(TOP), 4))
                        .constrain(WIDTH, literal(wordW)).constrain(HEIGHT, literal(9));
            }
        }

        // Status box (#101, #114): the state only, sized to its text (up to 3 lines), at the bottom right; a click's
        // message shows for 2 s instead. The craft's progress bar sits under the text while a craft runs.
        StatusArea status = new StatusArea(root, tile, flash);
        status.constrain(LEFT, relative(playInv.container().get(RIGHT), 5))
                .constrain(RIGHT, relative(root.get(RIGHT), -5))
                .constrain(BOTTOM, match(playInv.container().get(BOTTOM)))
                .constrain(HEIGHT, dynamic(status::boxHeight));

        // Energy bar down the left side, the Upgrade slot under it (level with the lock row). The slot's label is the
        // shared role (#112, #114): Upgrade, as the capacitor multiplies the speed and is not used up.
        GuiSlots cap = GuiSlots.singleSlot(root, screenAccess, menu.capacitor, 0)
                .setSlotTexture(slot -> BCGuiTextures.getThemed("slot"))
                .setEmptyIcon(FieldCrystalClient.TEX.get(SlotRole.UPGRADE.icon()))
                .setTooltip(() -> slotTip(tile))
                .constrain(LEFT, relative(root.get(LEFT), 5))
                .constrain(BOTTOM, match(lock.get(BOTTOM)));
        var energyBar = TOOLKIT.createEnergyBar(root, tile.opStorage);
        energyBar.container()
                .constrain(TOP, relative(heading.get(BOTTOM), 4))
                .constrain(LEFT, relative(root.get(LEFT), 5))
                .constrain(BOTTOM, relative(cap.get(TOP), -2))
                .constrain(WIDTH, literal(18));

        // last: the Settings and Info windows lie over everything
        GuiElement<?> sb = settings.attach(TOOLKIT, root, 150, SidePanel.TITLE + 12 + SidePanel.ROW + 4, flash::show);
        SidePanel.heading(sb, 0, 0, 140, Component.translatable("ui.draconicascension.side.look"));
        SidePanel.themeRow(TOOLKIT, sb, 0, 12, flash::show);
        GuiElement<?> ib = info.attach(TOOLKIT, root, 200, SidePanel.TITLE + 48, flash::show);
        SidePanel.text(ib, 0, 0, 192, 44, () -> List.of(
                stat("stats.crafts", String.valueOf(tile.crafts.get())),
                stat("stats.energy", NumberFormat.shortNum(tile.energyUsed.get()) + " OP"),
                stat("stats.average", tile.crafts.get() == 0 ? "-" : NumberFormat.shortNum(tile.energyUsed.get() / tile.crafts.get()) + " OP"),
                stat("stats.owner", tile.ownerName.get().isEmpty() ? "-" : tile.ownerName.get())), Palette.BG::text);
    }

    /** "Label: value", gold and grey, for the Info window. */
    private static Component stat(String label, String value) {
        return TOOLKIT.translate(label).withStyle(ChatFormatting.GOLD).append(": ").append(Component.literal(value).withStyle(ChatFormatting.GRAY));
    }

    /** Layout (#114): lock label and batch text widths; the two switch columns right of the player inventory (121 px). */
    static final int LOCK_LABEL_W = 50, BATCH_BOX_W = 34, BATCH_LEFT_W = 50, SWITCH_COL1_W = 74, SWITCH_COL2_W = 47;

    private static void set(TileFusionConductor tile, int which, boolean on) {
        set(tile, which, on ? 1 : 0);
    }

    private static void set(TileFusionConductor tile, int which, int value) {
        tile.sendPacketToServer(out -> out.writeByte(which).writeByte(value), 4);
    }

    private static boolean allSingle(TileFusionConductor tile) {
        TileFusionCraftingCore core = tile.getCore();
        return core != null && FusionCraftingCoreGui.allSingle(core);
    }

    /** The batch is an item count (#88): steps of 1 / 16 / 64, Ctrl+Shift to the max or off. */
    static final NumberInput BATCH = NumberInput.items(0, TileFusionConductor.BATCH_MAX);

    /** Batch - / + tooltip: name, what a change does, then the steps (#104). */
    private static List<Component> batchTip(String name, int dir) {
        List<Component> t = new ArrayList<>(List.of(TOOLKIT.translate(name), TOOLKIT.translate("batch.change").withStyle(ChatFormatting.GRAY)));
        t.addAll(ScreenKit.hints(BATCH.hints(dir)));
        return t;
    }

    /** Beside the batch box: "off", or "2 left". */
    private static Component batchLabel(TileFusionConductor tile) {
        int n = tile.batch.get();
        return n == 0 ? TOOLKIT.translate("batch.short_off") : TOOLKIT.translate("batch.short_left", Math.max(0, tile.batchLeft.get()));
    }

    /** A typed batch size (#150): BAD says so; otherwise the server gets the change, as with - / +. */
    private static void batchTyped(TileFusionConductor tile, NumberInput.Typed t, Flash flash) {
        if (!t.ok()) {
            flash.show(NumberBox.message(t, Long::toString));
            return;
        }
        int now = tile.batch.get(), next = (int) t.value();
        if (next != now) tile.sendPacketToServer(out -> out.writeInt(next - now), 2);
        Component m = NumberBox.message(t, Long::toString);
        flash.show(m != null ? m : next == 0 ? TOOLKIT.translate("batch.off") : TOOLKIT.translate("batch.n", next));
    }

    private static List<Component> batchInfo(TileFusionConductor tile) {
        List<Component> t = new ArrayList<>(List.of(TOOLKIT.translate("batch")));
        int n = tile.batch.get();
        t.add((n == 0 ? TOOLKIT.translate("batch.off") : TOOLKIT.translate("batch.left", Math.max(0, tile.batchLeft.get()), n)).withStyle(ChatFormatting.GOLD));
        t.add(TOOLKIT.translate("batch.info").withStyle(ChatFormatting.GRAY));
        return t;
    }

    private static void batch(TileFusionConductor tile, int sign, Flash flash) {
        int now = tile.batch.get();
        int next = BATCH.next(now, sign, NumberBox.shift(), NumberBox.ctrl()); // the server clamps the same way (setBatch)
        if (next != now) tile.sendPacketToServer(out -> out.writeInt(next - now), 2);
        flash.show(next == 0 ? TOOLKIT.translate("batch.off") : TOOLKIT.translate("batch.n", next));
    }

    /** Click the ghost slot holding the item you want to make (or a recipe output from JEI's "+"). */
    private static void setLock(TileFusionConductor tile, ItemStack carried, Flash flash) {
        if (carried.isEmpty()) {
            flash.show(TOOLKIT.translate("lock.hold"));
            return;
        }
        RecipeHolder<IFusionRecipe> r = TileFusionConductor.recipeFor(tile.getLevel(), carried);
        if (r != null) tile.sendPacketToServer(out -> out.writeString(r.id().identifier().toString()), 1);
        flash.show(TOOLKIT.translate(r != null ? "lock.locked" : "lock.no_recipe", carried.getHoverName()));
    }

    private static ItemStack lockedItem(TileFusionConductor tile) {
        RecipeHolder<IFusionRecipe> r = tile.lockedRecipe();
        return r == null ? ItemStack.EMPTY : r.value().getResultItem(tile.getLevel().registryAccess());
    }

    /** The lock label's second line: "any", or the locked recipe's result (its name, or "Locked" before the recipes sync). */
    private static Component lockValue(TileFusionConductor tile) {
        if (tile.recipeLock.get() == null) return TOOLKIT.translate("lock.none");
        ItemStack out = lockedItem(tile);
        return out.isEmpty() ? TOOLKIT.translate("lock.set") : out.getHoverName().copy().withStyle(ChatFormatting.LIGHT_PURPLE);
    }

    private static List<Component> lockTooltip(TileFusionConductor tile) {
        List<Component> list = new ArrayList<>();
        list.add(TOOLKIT.translate("lock"));
        ItemStack out = lockedItem(tile);
        list.add(tile.recipeLock.get() == null ? TOOLKIT.translate("lock.none.line").withStyle(ChatFormatting.GOLD)
                : TOOLKIT.translate("lock.locked", out.isEmpty() ? TOOLKIT.translate("lock.set") : out.getHoverName()).withStyle(ChatFormatting.LIGHT_PURPLE));
        list.add(TOOLKIT.translate("lock.info").withStyle(ChatFormatting.GRAY));
        list.addAll(ScreenKit.hints(KeyHints.of().click(LANG + "lock.hint.click").rightClick(LANG + "lock.hint.clear")));
        return list;
    }

    private static Component speedLine(TileFusionConductor tile) {
        int tier = tile.tier();
        return TOOLKIT.translate("speed", TileFusionConductor.speed(tier), TileFusionConductor.trim(TileFusionConductor.energyFactor(tier)));
    }

    /** "Upgrade: faster crafts", the speed and energy now, the capacitor table, what Upgrade means (#112, #114). */
    private static List<Component> slotTip(TileFusionConductor tile) {
        return List.of(Component.translatable(SlotRole.UPGRADE.lineKey(), TOOLKIT.translate("capacitor.effect")),
                speedLine(tile).copy().withStyle(ChatFormatting.DARK_PURPLE),
                TOOLKIT.translate("capacitor.info").withStyle(ChatFormatting.GRAY),
                Component.translatable(SlotRole.UPGRADE.infoKey()).withStyle(ChatFormatting.GRAY));
    }

    /**
     * The machine status in the shared state colour (#101); a part with its own colour (the speed line) keeps it. The
     * server picks the state (#156); the text's key is only the fallback before the first sync.
     */
    private static Component statusLine(TileFusionConductor tile) {
        Component c = tile.status.get();
        String key = c.getContents() instanceof TranslatableContents t ? t.getKey() : "";
        return StatusBox.paint(c, StatusState.of(tile.statusState.get(), FusionStatus.state(key, tile.progress.get() >= 0)));
    }

    /** "On" / "Off" in the status colours (#101): working green when on, stopped red when off, for the theme. */
    private static Component onOff(boolean on) {
        return StatusBox.word(TOOLKIT.translate(on ? "on" : "off"), StatusState.on(on)); // the word says it (#102)
    }

    /** Short "Auto-craft: Off" line in the status box after a click, so the change shows at once. */
    private static class Flash {
        private Component text;
        private long until;

        void show(Component c) {
            text = c;
            until = System.currentTimeMillis() + StatusBox.FLASH_MS;
        }

        Component get() {
            return System.currentTimeMillis() < until ? text : null;
        }

        void set(TileFusionConductor tile, int which, boolean on, String key) {
            FusionConductorGui.set(tile, which, on);
            show(TOOLKIT.translate(key).append(": ").append(onOff(on)));
        }
    }

    /** One labelled switch (#114): the 16 px button, its tooltip (the word shows it too) and its short word. */
    private record Switch(GuiButton button, Supplier<List<Component>> tip, Supplier<Component> word) {}

    /**
     * An on / off switch: the DE fork's toggle look (green when on, dimmed with a red corner when off, STYLE-CHECK) with
     * an icon from DA's GUI atlas; tooltip = name, On / Off, "&lt;key&gt;.info", click hint.
     */
    private static Switch toggle(GuiElement<?> parent, String icon, Supplier<Boolean> state, Runnable press, String key) {
        Supplier<List<Component>> tip = () -> {
            List<Component> t = new ArrayList<>(List.of(TOOLKIT.translate(key), onOff(state.get()), TOOLKIT.translate(key + ".info").withStyle(ChatFormatting.GRAY)));
            t.addAll(ScreenKit.hints(KeyHints.of().click(LANG + (state.get() ? "hint.turn_off" : "hint.turn_on"))));
            return t;
        };
        GuiButton b = TOOLKIT.createFlat3DButton(parent, null).setTooltip(tip).onPress(press).setToggleMode(state);
        Constraints.size(b, 16, 16);
        Constraints.bind(new GuiRectangle(b).fill(0xB040C040).setEnabled(state), b, 1);
        Constraints.bind(new GuiTexture(b, () -> FieldCrystalClient.TEX.get(icon)), b);
        Constraints.bind(new GuiRectangle(b).fill(0x90202020).setEnabled(() -> !state.get()), b, 1);
        new GuiRectangle(b).fill(0xFFD03030).setEnabled(() -> !state.get())
                .constrain(RIGHT, relative(b.get(RIGHT), -1)).constrain(BOTTOM, relative(b.get(BOTTOM), -1))
                .constrain(WIDTH, literal(4)).constrain(HEIGHT, literal(4));
        return new Switch(b, tip, () -> TOOLKIT.translate("word." + key));
    }

    private static void cycleRs(TileFusionConductor tile, Flash flash, int step) {
        int next = RedstoneControl.CONDUCTOR.step(tile.redstoneMode.get(), step);
        set(tile, TileFusionConductor.SET_RS, next);
        flash.show(RedstoneButton.said(RedstoneControl.CONDUCTOR.mode(next)));
    }

    /**
     * What the injectors hold (#114): one item or a whole stack. A fixed icon ({@code ui/stack}), the mode as the word
     * beside it, so nothing moves on the button between states (it showed "64" / "1" before).
     */
    private static Switch injectorButton(GuiElement<?> parent, TileFusionConductor tile, Flash flash) {
        Supplier<List<Component>> tip = () -> {
            List<Component> t = new ArrayList<>(List.of(TOOLKIT.translate("inj"),
                    TOOLKIT.translate("inj.line", TOOLKIT.translate(allSingle(tile) ? "inj.single" : "inj.stack")).withStyle(ChatFormatting.GOLD),
                    TOOLKIT.translate("inj.info").withStyle(ChatFormatting.GRAY)));
            t.addAll(ScreenKit.hints(KeyHints.of().click(LANG + "inj.hint")));
            return t;
        };
        GuiButton b = TOOLKIT.createFlat3DButton(parent, null).setTooltip(tip)
                .onPress(() -> {
                    if (tile.getCore() == null) {
                        flash.show(TOOLKIT.translate("status.no_core"));
                        return;
                    }
                    boolean single = !allSingle(tile);
                    tile.sendPacketToServer(out -> out.writeBoolean(single), 3);
                    flash.show(TOOLKIT.translate("inj.line", TOOLKIT.translate(single ? "inj.single" : "inj.stack")));
                });
        Constraints.size(b, 16, 16);
        Constraints.bind(new GuiTexture(b, () -> FieldCrystalClient.TEX.get("ui/stack")), b);
        return new Switch(b, tip, () -> TOOLKIT.translate(allSingle(tile) ? "word.inj.single" : "word.inj.stack"));
    }

    /**
     * Locate (#91): the shared eye. Shows the core and every injector of it for 30 s (the core also goes in chat as a
     * waypoint); click again to stop.
     */
    private static void locate(TileFusionConductor tile, Flash flash) {
        TileFusionCraftingCore core = tile.getCore();
        if (core == null) {
            flash.show(TOOLKIT.translate("status.no_core"));
            return;
        }
        Component said = LocateButton.click(tile.getBlockPos(), core.getBlockPos(), core.getBlockState().getBlock().getName());
        boolean on = LocateButton.isOn(core.getBlockPos());
        for (BlockPos p : core.getInjectorPositions()) LocateButton.also(tile.getBlockPos(), p, on);
        flash.show(said);
    }

    /**
     * The status box (#101, #114): the state only, in its colour, or a click's message for 2 s. As high as its text (up
     * to {@value #STATUS_LINES} lines; a longer text ends in "..." and shows in full on hover), plus the craft's
     * progress bar under it while a craft runs.
     */
    static final int STATUS_LINES = 3;

    private static class StatusArea extends GuiElement<StatusArea> implements com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender {
        private final TileFusionConductor tile;
        private final Flash flash;

        StatusArea(@NotNull GuiParent<?> parent, TileFusionConductor tile, Flash flash) {
            super(parent);
            this.tile = tile;
            this.flash = flash;
            setTooltip(() -> {
                Component t = text();
                return t != null && lines(t).size() > STATUS_LINES ? List.of(t) : List.of();
            });
        }

        private Component text() {
            Component f = flash.get();
            return f != null ? f : tile.status.get() == null ? null : statusLine(tile);
        }

        private List<net.minecraft.util.FormattedCharSequence> lines(Component t) {
            return Minecraft.getInstance().font.split(t, (int) Math.max(1, xSize() - 6));
        }

        private boolean bar() {
            return tile.progress.get() >= 0;
        }

        double boxHeight() {
            Component t = text();
            int n = t == null ? 1 : Math.max(1, Math.min(STATUS_LINES, lines(t).size()));
            return 5 + n * 9 + (bar() ? 5 : 0);
        }

        @Override
        public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
            render.shadedRect(xMin(), yMin(), xSize(), ySize(), 1, Palette.SubItem.accentLight(), Palette.SubItem.accentDark(), Palette.SubItem.fill());
            Component t = text();
            if (t != null) {
                List<net.minecraft.util.FormattedCharSequence> ls = lines(t);
                int col = t.getStyle().getColor() == null ? Palette.SubItem.text() : 0xFF000000 | t.getStyle().getColor().getValue();
                for (int i = 0; i < Math.min(STATUS_LINES, ls.size()); i++) {
                    double y = yMin() + 3 + i * 9;
                    if (i == STATUS_LINES - 1 && ls.size() > STATUS_LINES) {
                        StringBuilder last = new StringBuilder();
                        ls.get(i).accept((idx, style, cp) -> {
                            last.appendCodePoint(cp);
                            return true;
                        });
                        while (last.length() > 0 && render.font().width(last + Texts.ELLIPSIS) > xSize() - 6) last.setLength(last.length() - 1);
                        render.drawString(last.toString().stripTrailing() + Texts.ELLIPSIS, xMin() + 3, y, col, false);
                    } else {
                        render.drawString(ls.get(i), xMin() + 3, y, col, false);
                    }
                }
            }
            if (bar()) {
                double w = xSize() - 6, y = yMax() - 6;
                render.rect(xMin() + 3, y, w, 3, 0xFF202020);
                render.rect(xMin() + 3, y, w * Math.max(0, Math.min(1, tile.progress.get())), 3, COL_CHARGE);
            }
        }

    }

    static final int COL_EMPTY = 0xFF808080, COL_LOADED = 0xFF40D040, COL_FOREIGN = 0xFFE04040;
    static final int COL_CORE_IDLE = 0xFF58C8FF, COL_CORE_CRAFTING = 0xFF9B6BFF, COL_CHARGE = 0xFF9B6BFF, COMPASS = 0xFF8A8A8A;

    /**
     * Top-down map of the core (centre) and its injectors, turned so screen-up is the way the player faced when the
     * screen opened (snapped to N/E/S/W); "N" marks north. Zooms to fit the injectors actually used. Injectors stacked in
     * one column (same x/z) share a split marker, highest on top; hover lists them all. Injectors directly above or
     * below the core sit on a small ring around it. Colours: see {@link #legend()}.
     */
    private static class LiveView extends GuiElement<LiveView> implements com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender {
        private final TileFusionConductor tile;
        /** Player's forward (fx, fz) and right (rx, rz) as world x/z steps. */
        private final int fx, fz, rx, rz;
        private double mx, my;

        LiveView(@NotNull GuiParent<?> parent, TileFusionConductor tile) {
            super(parent);
            this.tile = tile;
            var player = Minecraft.getInstance().player;
            net.minecraft.core.Direction d = player == null ? net.minecraft.core.Direction.NORTH : player.getDirection();
            fx = d.getStepX();
            fz = d.getStepZ();
            rx = -fz;
            rz = fx;
            setTooltip(this::hoverText);
        }

        private record Inj(BlockPos pos, TileFusionCraftingInjector inj) {}

        private record Marker(double x, double y, double w, double h, List<Inj> list) {
            boolean hit(double px, double py) {
                return Math.abs(px - x) <= w / 2 + 1 && Math.abs(py - y) <= h / 2 + 1;
            }
        }

        /** World offset from the core (x, z) to screen units (right, down). */
        private double[] screen(int dx, int dz) {
            return new double[]{dx * rx + dz * rz, -(dx * fx + dz * fz)};
        }

        private double cx() { return xMin() + xSize() / 2; }

        private double cy() { return yMin() + ySize() / 2; }

        private List<Marker> markers() {
            List<Marker> out = new ArrayList<>();
            TileFusionCraftingCore core = tile.getCore();
            if (core == null) return out;
            BlockPos c = core.getBlockPos();
            // key: x/z column plus 0 = beside the core, 1 = above, 2 = below (ring)
            java.util.Map<List<Integer>, List<Inj>> cols = new java.util.LinkedHashMap<>();
            for (BlockPos p : core.getInjectorPositions()) {
                if (!(tile.getLevel().getBlockEntity(p) instanceof TileFusionCraftingInjector inj)) continue;
                int dx = p.getX() - c.getX(), dy = p.getY() - c.getY(), dz = p.getZ() - c.getZ();
                int ring = Math.abs(dy) > Math.max(Math.abs(dx), Math.abs(dz)) ? (dy > 0 ? 1 : 2) : 0;
                cols.computeIfAbsent(List.of(dx, dz, ring), k -> new ArrayList<>()).add(new Inj(p, inj));
            }
            double spread = 1;
            for (List<Integer> k : cols.keySet()) {
                if (k.get(2) != 0) continue;
                double[] sp = screen(k.get(0), k.get(1));
                spread = Math.max(spread, Math.max(Math.abs(sp[0]), Math.abs(sp[1])));
            }
            // Zoom to the real spread; capped so a 1-block layout does not fly apart, floor keeps markers inside the box.
            double scale = Math.min(12, (Math.min(xSize(), ySize()) / 2 - 6) / spread);
            for (var e : cols.entrySet()) {
                List<Inj> list = e.getValue();
                list.sort((a, b) -> b.pos().getY() - a.pos().getY());
                double h = Math.min(12, Math.max(5, 3 * list.size()));
                int dx = e.getKey().get(0), dz = e.getKey().get(1), ring = e.getKey().get(2);
                double[] sp = screen(dx, dz);
                double x, y;
                if (ring == 0) {
                    x = cx() + sp[0] * scale;
                    y = cy() + sp[1] * scale;
                } else {
                    double a = Math.atan2(sp[1], sp[0]) + (ring == 1 ? 0 : Math.PI / 4);
                    x = cx() + Math.cos(a) * 9;
                    y = cy() + Math.sin(a) * 9;
                }
                out.add(new Marker(x, y, 5, h, list));
            }
            return out;
        }

        private int colour(Inj i) {
            if (i.inj().getInjectorStack().isEmpty()) return COL_EMPTY;
            return tile.isLoaded(i.pos()) ? COL_LOADED : COL_FOREIGN;
        }

        @Override
        public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
            mx = mouseX;
            my = mouseY;
            render.borderRect(xMin(), yMin(), xSize(), ySize(), 1, 0xFF1A1A1A, 0xFF555555);
            double cx = cx(), cy = cy();
            TileFusionCraftingCore core = tile.getCore();
            if (core == null) { // #114: say what to do instead of an empty map
                List<net.minecraft.util.FormattedCharSequence> ls = render.font().split(TOOLKIT.translate("live.no_core"), (int) xSize() - 8);
                double y = cy - ls.size() * 9 / 2.0 + 1;
                for (var l : ls) {
                    render.drawString(l, cx - render.font().width(l) / 2.0, y, 0xFF8A8A8A, false);
                    y += 9;
                }
                return;
            }
            compass(render, cx, cy);
            render.rect(cx - 3.5, cy - 3.5, 7, 7, core.isCrafting() ? COL_CORE_CRAFTING : COL_CORE_IDLE);
            for (Marker m : markers()) {
                int count = m.list().size();
                double top = m.y() - m.h() / 2, sh = m.h() / count;
                for (int i = 0; i < count; i++) {
                    render.rect(m.x() - m.w() / 2, top + i * sh, m.w(), sh, colour(m.list().get(i)));
                    if (i > 0) render.rect(m.x() - m.w() / 2, top + i * sh - 0.5, m.w(), 1, 0xFF1A1A1A);
                }
                long need = 0, have = 0;
                for (Inj i : m.list()) {
                    need += i.inj().getEnergyRequirement();
                    have += Math.min(i.inj().getInjectorEnergy(), i.inj().getEnergyRequirement());
                }
                if (need > 0) render.rect(m.x() - m.w() / 2, top + m.h() + 1, m.w() * Math.min(1, have / (double) need), 1, COL_CHARGE);
            }
        }

        /**
         * "N" with a small arrow between it and the border, pointing out (#114), so it reads as a compass mark and not
         * a stray letter.
         */
        private void compass(GuiRender render, double cx, double cy) {
            double[] n = screen(0, -1);
            double half = Math.min(xSize(), ySize()) / 2.0;
            double r = half - 10; // letter centre: inside the border, with room for the arrow
            render.drawString("N", cx + n[0] * r - 2.5, cy + n[1] * r - 3.5, COMPASS, false);
            for (int k = 0; k < 3; k++) { // tip (1 px) at the outside, base (5 px) toward the letter
                double d = half - 3 - k, px = Math.floor(cx + n[0] * d), py = Math.floor(cy + n[1] * d);
                if (n[0] == 0) render.rect(px - k, py, 1 + 2 * k, 1, COMPASS);
                else render.rect(px, py - k, 1, 1 + 2 * k, COMPASS);
            }
        }

        private List<Component> hoverText() {
            for (Marker m : markers()) {
                if (!m.hit(mx, my)) continue;
                List<Component> list = new ArrayList<>();
                if (m.list().size() > 1) list.add(TOOLKIT.translate("live.column", m.list().size()).withStyle(ChatFormatting.GOLD));
                for (Inj i : m.list()) {
                    BlockPos p = i.pos();
                    list.add(Component.translatable("tech_level.draconicevolution." + i.inj().getInjectorTier().name().toLowerCase())
                            .append(" " + p.getX() + " " + p.getY() + " " + p.getZ()));
                    ItemStack s = i.inj().getInjectorStack();
                    {
                        net.minecraft.network.chat.MutableComponent line = Component.literal("  ").append(s.isEmpty() ? TOOLKIT.translate("live.empty").withStyle(ChatFormatting.GRAY)
                                : s.getHoverName().copy().withStyle(tile.isLoaded(p) ? ChatFormatting.GREEN : ChatFormatting.RED));
                        if (i.inj().getEnergyRequirement() > 0)
                            line.append(Component.literal("  " + Math.round(100D * Math.min(1, i.inj().getInjectorEnergy() / (double) i.inj().getEnergyRequirement())) + "%").withStyle(ChatFormatting.LIGHT_PURPLE));
                        list.add(line);
                    }
                    if (!s.isEmpty() && !tile.isLoaded(p)) list.add(Component.literal("  ").append(TOOLKIT.translate("live.foreign").withStyle(ChatFormatting.RED)));
                }
                return list;
            }
            TileFusionCraftingCore core = tile.getCore();
            if (core != null && Math.abs(mx - cx()) <= 4.5 && Math.abs(my - cy()) <= 4.5) {
                return List.of(core.getBlockState().getBlock().getName(),
                        TOOLKIT.translate(core.isCrafting() ? "live.core.crafting" : "live.core.idle").withStyle(core.isCrafting() ? ChatFormatting.LIGHT_PURPLE : ChatFormatting.AQUA));
            }
            List<Component> t = new ArrayList<>(List.of(TOOLKIT.translate("live"), TOOLKIT.translate(core == null ? "live.no_core" : "live.info").withStyle(ChatFormatting.GRAY)));
            if (core != null) t.addAll(legend());
            return t;
        }
    }

    /** The view's key, in its tooltip (#114; it was squeezed under the status box): a coloured mark and the word. */
    static List<Component> legend() {
        String[] keys = {"core", "crafting", "empty", "loaded", "foreign", "charge"};
        int[] cols = {COL_CORE_IDLE, COL_CORE_CRAFTING, COL_EMPTY, COL_LOADED, COL_FOREIGN, COL_CHARGE};
        List<Component> out = new ArrayList<>();
        for (int i = 0; i < keys.length; i++)
            out.add(Component.literal(keys[i].equals("charge") ? "\u2014 " : "\u25A0 ").withColor(cols[i] & 0xFFFFFF).append(TOOLKIT.translate("legend." + keys[i]).withStyle(ChatFormatting.GRAY)));
        return out;
    }

    public static class Screen extends ModularGuiContainer<FusionConductorMenu> {
        public Screen(FusionConductorMenu menu, Inventory inv, Component title) {
            super(menu, inv, new FusionConductorGui());
            getModularGui().setGuiTitle(title);
        }
    }
}
