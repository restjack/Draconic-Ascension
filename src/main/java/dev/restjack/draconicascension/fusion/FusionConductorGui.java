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
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Direction;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.brandon3055.brandonscore.client.gui.modulargui.templates.ButtonRow;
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
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeHolder;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * Fusion Conductor screen: energy bar + capacitor (left), input 6x3, output 3x3, recipe lock + batch row, one row of
 * machine toggles (auto-craft, push output, power injectors, redstone mode, injector mode, show injectors); live view of
 * the injectors top right; player inventory bottom left with the status box and legend beside it. Theme + info top right.
 * Layout v3 (restjack 2026-11-28): 320x216 so it fits a 320x240 screen; every click prints a status line.
 */
public class FusionConductorGui extends ContainerGuiProvider<FusionConductorMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("gui.draconicevolution.fusion_conductor");
    private static final String LANG = "gui.draconicevolution.fusion_conductor.";
    public static final int GUI_WIDTH = 320;
    public static final int GUI_HEIGHT = 216;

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

        // Right column toggles
        com.brandon3055.brandonscore.client.gui.InfoPanel info = com.brandon3055.brandonscore.client.gui.InfoPanel.create(root);
        info.labeledValue(TOOLKIT.translate("stats.crafts").withStyle(ChatFormatting.GOLD), () -> Component.literal(String.valueOf(tile.crafts.get())).withStyle(ChatFormatting.GRAY));
        info.labeledValue(TOOLKIT.translate("stats.energy").withStyle(ChatFormatting.GOLD), () -> Component.literal(NumberFormat.shortNum(tile.energyUsed.get()) + " OP").withStyle(ChatFormatting.GRAY));
        info.labeledValue(TOOLKIT.translate("stats.average").withStyle(ChatFormatting.GOLD), () -> Component.literal(tile.crafts.get() == 0 ? "-" : NumberFormat.shortNum(tile.energyUsed.get() / tile.crafts.get()) + " OP").withStyle(ChatFormatting.GRAY));
        info.labeledValue(TOOLKIT.translate("stats.owner").withStyle(ChatFormatting.GOLD), () -> Component.literal(tile.ownerName.get().isEmpty() ? "-" : tile.ownerName.get()).withStyle(ChatFormatting.GRAY));

        Flash flash = new Flash();
        ButtonRow buttons = ButtonRow.topRightInside(root, Direction.LEFT, 3, 3).setSpacing(1);
        buttons.addButton(e -> dev.restjack.draconicascension.ScreenKit.themeButton(TOOLKIT, e, flash::show));
        buttons.addButton(e -> dev.restjack.draconicascension.ScreenKit.infoButton(TOOLKIT, e, info, flash::show));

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


        // Row: recipe lock ghost slot + clear, batch - N +, left N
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
        gui.onTick(() -> {
            RecipeHolder<IFusionRecipe> r = tile.lockedRecipe();
            lockIcon.setStack(r == null ? ItemStack.EMPTY : r.value().getResultItem(tile.getLevel().registryAccess()));
        });
        new GuiText(root, () -> tile.recipeLock.get() == null ? TOOLKIT.translate("lock.none") : TOOLKIT.translate("lock.set"))
                .setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT)
                .constrain(LEFT, relative(lock.get(RIGHT), 3)).constrain(TOP, relative(lock.get(TOP), 5))
                .constrain(WIDTH, literal(40)).constrain(HEIGHT, literal(9));

        GuiButton minus = TOOLKIT.createFlat3DButton(root, () -> Component.literal("-"))
                .setTooltip(() -> batchTip("batch.minus", -1))
                .onPress(() -> batch(tile, -1, flash))
                .constrain(LEFT, relative(lock.get(RIGHT), 46)).constrain(TOP, relative(lock.get(TOP), 3))
                .constrain(WIDTH, literal(12)).constrain(HEIGHT, literal(12));
        GuiText batchText = new GuiText(root, () -> tile.batch.get() == 0 ? TOOLKIT.translate("batch.off") : TOOLKIT.translate("batch.n", tile.batch.get()))
                .setTextColour(Palette.BG::text).setShadow(false)
                .setTooltipSingle(TOOLKIT.translate("batch.info"))
                .constrain(LEFT, relative(minus.get(RIGHT), 1)).constrain(TOP, relative(minus.get(TOP), 2))
                .constrain(WIDTH, literal(54)).constrain(HEIGHT, literal(9));
        GuiButton plus = TOOLKIT.createFlat3DButton(root, () -> Component.literal("+"))
                .setTooltip(() -> batchTip("batch.plus", 1))
                .onPress(() -> batch(tile, 1, flash))
                .constrain(LEFT, relative(batchText.get(RIGHT), 1)).constrain(TOP, match(minus.get(TOP)))
                .constrain(WIDTH, literal(12)).constrain(HEIGHT, literal(12));
        new GuiText(root, () -> TOOLKIT.translate("batch.left", tile.batchLeft.get()))
                .setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT)
                .setEnabled(() -> tile.batch.get() > 0)
                .constrain(LEFT, relative(plus.get(RIGHT), 3)).constrain(TOP, relative(plus.get(TOP), 2))
                .constrain(WIDTH, literal(40)).constrain(HEIGHT, literal(9));

        // Machine toggles: one row of 16 px buttons under the lock/batch row, all inside the panel at any GUI scale.
        GuiButton[] row = {
                DEToggles.toggle(root, new ItemStack(Items.REDSTONE_TORCH), () -> flash.set(tile, TileFusionConductor.SET_AUTO, !tile.autoCraft.get(), "auto_craft"), tile.autoCraft::get, "gui.draconicevolution.fusion_conductor.auto_craft"),
                DEToggles.toggle(root, new ItemStack(Items.HOPPER), () -> flash.set(tile, TileFusionConductor.SET_PUSH, !tile.pushOutput.get(), "push_output"), tile.pushOutput::get, "gui.draconicevolution.fusion_conductor.push_output"),
                DEToggles.toggle(root, new ItemStack(Items.LIGHTNING_ROD), () -> flash.set(tile, TileFusionConductor.SET_POWER, !tile.powerInjectors.get(), "power_injectors"), tile.powerInjectors::get, "gui.draconicevolution.fusion_conductor.power_injectors"),
                redstoneButton(root, tile, flash),
                injectorButton(root, tile, flash),
                DEToggles.toggle(root, new ItemStack(Items.ENDER_EYE), () -> {
                    TileFusionCraftingCore c = tile.getCore();
                    if (c == null) {
                        flash.show(Component.translatable("fusion_conductor.draconicevolution.no_core"));
                        return;
                    }
                    FusionCraftingCoreGui.toggleHighlight(c);
                    flash.show(DEToggles.onOff("gui.draconicevolution.fusion_craft.show_injectors", FusionCraftingCoreGui.highlightOn(c)));
                }, () -> tile.getCore() != null && FusionCraftingCoreGui.highlightOn(tile.getCore()), "gui.draconicevolution.fusion_craft.show_injectors"),
        };
        for (int i = 0; i < row.length; i++) {
            row[i].constrain(LEFT, relative(input.get(LEFT), i * 18)).constrain(TOP, relative(lock.get(BOTTOM), 3));
        }

        // Live view: top right, square, from the top of the slots down to the toggle row.
        LiveView live = new LiveView(root, tile);
        live.constrain(RIGHT, relative(root.get(RIGHT), -5))
                .constrain(TOP, match(input.get(TOP)))
                .constrain(BOTTOM, match(row[0].get(BOTTOM)))
                .constrain(WIDTH, dynamic(() -> live.ySize()));

        // Status box + legend: right of the player inventory, under the live view.
        Legend legend = new Legend(root);
        legend.constrain(LEFT, relative(playInv.container().get(RIGHT), 5))
                .constrain(RIGHT, relative(root.get(RIGHT), -5))
                .constrain(BOTTOM, match(playInv.container().get(BOTTOM)))
                .constrain(HEIGHT, literal(19));
        GuiRectangle statusBG = new GuiRectangle(root)
                .shadedRect(Palette.SubItem::accentLight, Palette.SubItem::accentDark, Palette.SubItem::fill)
                .constrain(LEFT, match(legend.get(LEFT)))
                .constrain(RIGHT, match(legend.get(RIGHT)))
                .constrain(TOP, relative(live.get(BOTTOM), 4))
                .constrain(BOTTOM, relative(legend.get(TOP), -2));
        GuiText modes = new GuiText(statusBG, () -> summaryModes(tile))
                .setShadow(false).setTextColour(Palette.SubItem::text).setAlignment(Align.LEFT)
                .constrain(LEFT, relative(statusBG.get(LEFT), 3))
                .constrain(RIGHT, relative(statusBG.get(RIGHT), -3))
                .constrain(BOTTOM, relative(statusBG.get(BOTTOM), -6))
                .constrain(HEIGHT, literal(9));
        new GuiText(statusBG, () -> summaryToggles(tile))
                .setShadow(false).setTextColour(Palette.SubItem::text).setAlignment(Align.LEFT)
                .constrain(LEFT, relative(statusBG.get(LEFT), 3))
                .constrain(RIGHT, relative(statusBG.get(RIGHT), -3))
                .constrain(BOTTOM, match(modes.get(TOP)))
                .constrain(HEIGHT, literal(9));
        // A click shows what it changed for 2 s, then the machine status comes back. Room for 4 wrapped lines.
        new GuiText(statusBG, () -> flash.get() != null ? flash.get() : tile.status.get() == null ? Component.empty() : statusLine(tile))
                .setWrap(true).setShadow(false).setTextColour(Palette.SubItem::text)
                .setAlignment(Align.LEFT)
                .constrain(LEFT, relative(statusBG.get(LEFT), 3))
                .constrain(RIGHT, relative(statusBG.get(RIGHT), -3))
                .constrain(TOP, relative(statusBG.get(TOP), 3))
                .autoHeight();
        GuiRectangle barBG = new GuiRectangle(statusBG).fill(0xFF202020)
                .constrain(LEFT, relative(statusBG.get(LEFT), 3))
                .constrain(RIGHT, relative(statusBG.get(RIGHT), -3))
                .constrain(BOTTOM, relative(statusBG.get(BOTTOM), -2))
                .constrain(HEIGHT, literal(3))
                .setEnabled(() -> tile.progress.get() >= 0);
        new GuiRectangle(barBG).fill(0xFF9B6BFF)
                .constrain(LEFT, match(barBG.get(LEFT)))
                .constrain(TOP, match(barBG.get(TOP)))
                .constrain(BOTTOM, match(barBG.get(BOTTOM)))
                .constrain(WIDTH, dynamic(() -> barBG.xSize() * Math.max(0, Math.min(1, tile.progress.get()))));

        // Energy bar down the left side, capacitor slot under it (level with the toggle row).
        GuiSlots cap = GuiSlots.singleSlot(root, screenAccess, menu.capacitor, 0)
                .setSlotTexture(slot -> BCGuiTextures.getThemed("slot"))
                .setEmptyIcon(BCGuiTextures.get("slots/energy"))
                .setTooltip(() -> List.of(TOOLKIT.translate("capacitor"), speedLine(tile).copy().withStyle(ChatFormatting.DARK_PURPLE), TOOLKIT.translate("capacitor.info").withStyle(ChatFormatting.GRAY)))
                .constrain(LEFT, relative(root.get(LEFT), 5))
                .constrain(BOTTOM, relative(row[0].get(BOTTOM), 1));
        var energyBar = TOOLKIT.createEnergyBar(root, tile.opStorage);
        energyBar.container()
                .constrain(TOP, relative(heading.get(BOTTOM), 4))
                .constrain(LEFT, relative(root.get(LEFT), 5))
                .constrain(BOTTOM, relative(cap.get(TOP), -2))
                .constrain(WIDTH, literal(18));
    }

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

    private static List<Component> lockTooltip(TileFusionConductor tile) {
        List<Component> list = new ArrayList<>();
        list.add(TOOLKIT.translate("lock"));
        RecipeHolder<IFusionRecipe> r = tile.lockedRecipe();
        if (r != null) list.add(r.value().getResultItem(tile.getLevel().registryAccess()).getHoverName().copy().withStyle(ChatFormatting.LIGHT_PURPLE));
        list.add(TOOLKIT.translate("lock.info").withStyle(ChatFormatting.GRAY));
        list.addAll(ScreenKit.hints(KeyHints.of().click(LANG + "lock.hint.click").rightClick(LANG + "lock.hint.clear")));
        return list;
    }

    private static Component speedLine(TileFusionConductor tile) {
        int tier = tile.tier();
        return TOOLKIT.translate("speed", TileFusionConductor.speed(tier), TileFusionConductor.trim(TileFusionConductor.energyFactor(tier)));
    }

    /** The machine status in the shared state colour (#101); a part with its own colour (the speed line) keeps it. */
    private static Component statusLine(TileFusionConductor tile) {
        Component c = tile.status.get();
        String key = c.getContents() instanceof TranslatableContents t ? t.getKey() : "";
        return StatusBox.paint(c, statusState(key, tile.progress.get() >= 0));
    }

    /**
     * The status box state (#101) of the conductor's status text, by its lang key: a craft running (progress shown) =
     * working; waiting for items, a signal or a pulse, output full, batch done = waiting; anything that needs the player
     * (no core, no recipe, a hand-placed item, off) = stopped. A text that is not one of ours, with no craft running, is
     * the core refusing to start: stopped.
     */
    static StatusState statusState(String key, boolean crafting) {
        if (crafting) return StatusState.WORKING;
        String k = key.startsWith(STATUS) ? key.substring(STATUS.length()) : "";
        return switch (k) {
            case "waiting", "rs_wait_high", "rs_wait_pulse", "output_full", "batch_done" -> StatusState.WAITING;
            default -> StatusState.STOPPED;
        };
    }

    private static final String STATUS = "fusion_conductor.draconicevolution.";

    /** "Auto  Push  Power": each word green when on, red when off. */
    private static Component summaryToggles(TileFusionConductor tile) {
        return Component.empty().append(word("auto", tile.autoCraft.get())).append("  ")
                .append(word("push", tile.pushOutput.get())).append("  ").append(word("power", tile.powerInjectors.get()));
    }

    private static Component word(String key, boolean on) {
        return TOOLKIT.translate("summary." + key).withStyle(on ? ChatFormatting.GREEN : ChatFormatting.RED);
    }

    /** "Redstone: Always on  Inj: 64" */
    private static Component summaryModes(TileFusionConductor tile) {
        return RedstoneButton.line(tile.rsMode()).append("  ")
                .append(TOOLKIT.translate("summary.inj", allSingle(tile) ? "1" : "64"));
    }

    /** Short "Auto-craft: Off" line in the status box after a click, so the change shows at once. */
    private static class Flash {
        private Component text;
        private long until;

        void show(Component c) {
            text = c;
            until = System.currentTimeMillis() + 2000;
        }

        Component get() {
            return System.currentTimeMillis() < until ? text : null;
        }

        void set(TileFusionConductor tile, int which, boolean on, String key) {
            FusionConductorGui.set(tile, which, on);
            show(DEToggles.onOff("gui.draconicevolution.fusion_conductor." + key, on));
        }
    }

    /** Redstone control (#98): the shared button, modes and words; Pulse = one craft per pulse. */
    private static GuiButton redstoneButton(GuiElement<?> parent, TileFusionConductor tile, Flash flash) {
        GuiButton b = RedstoneButton.create(TOOLKIT, parent, tile::rsMode, () -> cycleRs(tile, flash, 1), () -> cycleRs(tile, flash, -1),
                () -> RedstoneButton.tooltip(tile.rsMode()));
        Constraints.size(b, 16, 16);
        return b;
    }

    private static void cycleRs(TileFusionConductor tile, Flash flash, int step) {
        int next = RedstoneControl.CONDUCTOR.step(tile.redstoneMode.get(), step);
        set(tile, TileFusionConductor.SET_RS, next);
        flash.show(RedstoneButton.said(RedstoneControl.CONDUCTOR.mode(next)));
    }

    private static GuiButton injectorButton(GuiElement<?> parent, TileFusionConductor tile, Flash flash) {
        GuiButton b = TOOLKIT.createFlat3DButton(parent, () -> Component.literal(allSingle(tile) ? "1" : "64"))
                .setTooltip(() -> List.of(Component.translatable("gui.draconicevolution.fusion_craft.injector_mode"),
                        com.brandon3055.draconicevolution.blocks.machines.CraftingInjector.modeText(allSingle(tile)),
                        Component.translatable("gui.draconicevolution.fusion_craft.injector_mode.info").withStyle(ChatFormatting.GRAY)))
                .onPress(() -> {
                    boolean single = !allSingle(tile);
                    tile.sendPacketToServer(out -> out.writeBoolean(single), 3);
                    flash.show(tile.getCore() == null ? Component.translatable("fusion_conductor.draconicevolution.no_core")
                            : com.brandon3055.draconicevolution.blocks.machines.CraftingInjector.modeText(single));
                });
        Constraints.size(b, 16, 16);
        return b;
    }

    static final int COL_EMPTY = 0xFF808080, COL_LOADED = 0xFF40D040, COL_FOREIGN = 0xFFE04040;
    static final int COL_CORE_IDLE = 0xFF58C8FF, COL_CORE_CRAFTING = 0xFF9B6BFF, COL_CHARGE = 0xFF9B6BFF;

    /**
     * Top-down map of the core (centre) and its injectors, turned so screen-up is the way the player faced when the
     * screen opened (snapped to N/E/S/W); "N" marks north. Zooms to fit the injectors actually used. Injectors stacked in
     * one column (same x/z) share a split marker, highest on top; hover lists them all. Injectors directly above or
     * below the core sit on a small ring around it. Colours: see {@link Legend}.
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
            double[] n = screen(0, -1);
            double r = Math.min(xSize(), ySize()) / 2.0 - 8; // keeps the letter inside the border on every side
            render.drawString("N", cx + n[0] * r - 2.5, cy + n[1] * r - 3.5, 0xFF8A8A8A, false);
            TileFusionCraftingCore core = tile.getCore();
            render.rect(cx - 3.5, cy - 3.5, 7, 7, core == null ? COL_EMPTY : core.isCrafting() ? COL_CORE_CRAFTING : COL_CORE_IDLE);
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
            return List.of(TOOLKIT.translate("live"), TOOLKIT.translate("live.info").withStyle(ChatFormatting.GRAY));
        }
    }

    /** Key for the live view: core, empty, loaded, hand item, charge. Wraps onto the next row when one does not fit. */
    private static class Legend extends GuiElement<Legend> implements com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender {
        Legend(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public void renderBackground(GuiRender render, double mouseX, double mouseY, float partialTicks) {
            String[] keys = {"core", "empty", "loaded", "foreign", "charge"};
            int[] cols = {COL_CORE_IDLE, COL_EMPTY, COL_LOADED, COL_FOREIGN, COL_CHARGE};
            double x = xMin(), y = yMin(), right = xMax();
            int text = Palette.BG.text();
            for (int i = 0; i < keys.length; i++) {
                Component label = TOOLKIT.translate("legend." + keys[i]);
                double w = 7 + render.font().width(label);
                if (x + w > right && x > xMin()) {
                    x = xMin();
                    y += 10;
                }
                if (i == 0) {
                    render.rect(x, y + 1, 3, 6, COL_CORE_IDLE);
                    render.rect(x + 3, y + 1, 3, 6, COL_CORE_CRAFTING);
                } else if (keys[i].equals("charge")) {
                    render.rect(x, y + 5, 5, 1, cols[i]);
                } else {
                    render.rect(x, y + 2, 5, 5, cols[i]);
                }
                render.drawString(label, x + 7, y + 1, text, false);
                x += w + 4;
            }
        }
    }

    public static class Screen extends ModularGuiContainer<FusionConductorMenu> {
        public Screen(FusionConductorMenu menu, Inventory inv, Component title) {
            super(menu, inv, new FusionConductorGui());
            getModularGui().setGuiTitle(title);
        }
    }
}
