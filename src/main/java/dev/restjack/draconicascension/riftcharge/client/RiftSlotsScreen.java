package dev.restjack.draconicascension.riftcharge.client;

import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.NumberFormat;
import com.brandon3055.brandonscore.client.BCGuiTextures;
import com.brandon3055.brandonscore.client.gui.GuiToolkit;
import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.ModularGui;
import com.brandon3055.brandonscore.client.gui.modular.ModularGuiContainer;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiManipulable;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiSlots;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTexture;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerGuiProvider;
import com.brandon3055.brandonscore.client.gui.modular.lib.container.ContainerScreenAccess;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Direction;
import com.brandon3055.brandonscore.client.gui.modulargui.templates.ButtonRow;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ScreenKit;
import dev.restjack.draconicascension.rift.RiftContent;
import dev.restjack.draconicascension.riftcharge.ChargeLogic;
import dev.restjack.draconicascension.riftcharge.RiftSlotsMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static dev.restjack.draconicascension.riftcharge.client.RiftUi.*;

/**
 * Rift Crystal charge / discharge slots (#53), opened from the crystal's Extras page. Conductor style: theme + info top
 * right, a back button to the crystal screen, the two slots with what each is doing, a status box that says what
 * changed (slot clicks included: it notices items going in or out), and the player inventory. 220 x 190.
 */
public class RiftSlotsScreen extends ContainerGuiProvider<RiftSlotsMenu> {
    private static final GuiToolkit TOOLKIT = new GuiToolkit("screen.draconicascension.rift_slots");
    private static final int W = 220, H = 190;

    private BlockPos pos;
    private RiftSlotsMenu menu;
    private JsonObject s = new JsonObject();
    private boolean loaded;
    private int poll;
    private final RiftUi.Flash flash = new RiftUi.Flash();
    private final String[] seen = {null, null};

    @Override
    public GuiElement<?> createRootElement(ModularGui gui) {
        GuiManipulable root = new GuiManipulable(gui).addMoveHandle(3).enableCursors(true);
        GuiTexture bg = new GuiTexture(root.getContentElement(), BCGuiTextures.themedGetter("background_dynamic")).dynamicTexture();
        Constraints.bind(bg, root.getContentElement());
        return root;
    }

    @Override
    public void buildGui(ModularGui gui, ContainerScreenAccess<RiftSlotsMenu> screenAccess) {
        gui.initStandardGui(W, H);
        menu = screenAccess.getMenu();
        pos = menu.tile.getBlockPos();
        GuiElement<?> root = gui.getRoot();
        TOOLKIT.createHeading(root, gui.getGuiTitle(), true);
        ButtonRow buttons = ButtonRow.topRightInside(root, Direction.DOWN, 3, 3).setSpacing(1);
        buttons.addButton(e -> ScreenKit.themeButton(TOOLKIT, e, flash::show));
        buttons.addButton(e -> TOOLKIT.createIconButton(e, 12, BCGuiTextures.getter("info_panel")).setTooltip(this::infoTip)
                .onPress(() -> flash.show(Component.translatable("screen.draconicascension.info.tooltip"))));

        var playInv = GuiSlots.player(root, screenAccess, menu.main, menu.hotBar);
        playInv.stream().forEach(e -> e.setSlotTexture(slot -> BCGuiTextures.getThemed("slot")));
        Constraints.placeInside(playInv.container(), root, Constraints.LayoutPos.BOTTOM_CENTER, 0, -7);
        TOOLKIT.playerInvTitle(playInv.container());

        place(button(TOOLKIT, root, () -> "prev", this::back, this::back,
                () -> List.of(TOOLKIT.translate("back"), TOOLKIT.translate("back.info").withStyle(ChatFormatting.GRAY))), root, 4, 18, 16, 16);

        GuiSlots chg = GuiSlots.singleSlot(root, screenAccess, menu.charge, 0)
                .setSlotTexture(slot -> BCGuiTextures.getThemed("slot")).setEmptyIcon(icon("slot_charge"))
                .setTooltip(() -> List.of(TOOLKIT.translate("charge"), TOOLKIT.translate("charge.info").withStyle(ChatFormatting.GRAY),
                        TOOLKIT.translate("pipes.charge").withStyle(ChatFormatting.DARK_GRAY)));
        place(chg, root, 24, 18, 18, 18);
        place(new GuiText(root, () -> line(0)).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                .setTooltip(() -> slotTip(0)), root, 46, 19, W - 51, 9);
        place(new GuiText(root, () -> flow(0)).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                .setTooltip(() -> slotTip(0)), root, 46, 28, W - 51, 9);

        GuiSlots dis = GuiSlots.singleSlot(root, screenAccess, menu.discharge, 0)
                .setSlotTexture(slot -> BCGuiTextures.getThemed("slot")).setEmptyIcon(icon("slot_discharge"))
                .setTooltip(() -> List.of(TOOLKIT.translate("discharge"), TOOLKIT.translate("discharge.info").withStyle(ChatFormatting.GRAY),
                        TOOLKIT.translate("pipes.discharge").withStyle(ChatFormatting.DARK_GRAY)));
        place(dis, root, 24, 40, 18, 18);
        place(new GuiText(root, () -> line(1)).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                .setTooltip(() -> slotTip(1)), root, 46, 41, W - 51, 9);
        place(new GuiText(root, () -> flow(1)).setTextColour(Palette.BG::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                .setTooltip(() -> slotTip(1)), root, 46, 50, W - 51, 9);

        GuiRectangle status = new GuiRectangle(root).shadedRect(Palette.SubItem::accentLight, Palette.SubItem::accentDark, Palette.SubItem::fill)
                .setTooltip(() -> List.of(TOOLKIT.translate("status"), statusLine().copy(), summaryLine().copy(),
                        TOOLKIT.translate("status.info").withStyle(ChatFormatting.GRAY)));
        place(status, root, 5, 63, W - 10, 24);
        place(new GuiText(status, this::statusLine).setTextColour(Palette.SubItem::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true),
                status, 3, 3, W - 16, 9);
        place(new GuiText(status, this::summaryLine).setTextColour(Palette.SubItem::text).setShadow(false).setAlignment(Align.LEFT).setTrim(true),
                status, 3, 13, W - 16, 9);

        gui.onTick(() -> {
            watchSlots();
            if (++poll >= 10) {
                poll = 0;
                send("get");
            }
        });
        send("get");
    }

    private void send(String a) {
        JsonObject m = new JsonObject();
        m.addProperty("s", "rslots");
        m.addProperty("a", a);
        m.addProperty("x", pos.getX());
        m.addProperty("y", pos.getY());
        m.addProperty("z", pos.getZ());
        ChargeClient.send(m);
    }

    void receive(JsonObject msg) {
        if (msg.get("x").getAsInt() != pos.getX() || msg.get("y").getAsInt() != pos.getY() || msg.get("z").getAsInt() != pos.getZ()) return;
        s = msg;
        loaded = true;
    }

    /**
     * Every tick, from the menu's own slots: a hand click shows at once (the client moves the item before the server
     * answers), a pipe's change as soon as the slot syncs. Quiet until the first server data, so opening is not reported.
     */
    private void watchSlots() {
        for (int i = 0; i < 2; i++) {
            ItemStack st = (i == 0 ? menu.charge : menu.discharge).getSlot(0).getItem();
            String now = st.isEmpty() ? null : st.getHoverName().getString();
            if (loaded && !Objects.equals(now, seen[i]))
                flash.show(now == null ? TOOLKIT.translate("msg.removed", seen[i])
                        : TOOLKIT.translate(i == 0 ? "msg.charging" : "msg.discharging", now).withStyle(good(true)));
            seen[i] = now;
        }
    }

    /** Slot text lines: the slot's name, both lines in full (item names can be trimmed), the stored energy. */
    private List<Component> slotTip(int i) {
        List<Component> t = new ArrayList<>();
        t.add(TOOLKIT.translate(i == 0 ? "charge" : "discharge"));
        t.add(line(i));
        JsonObject it = item(i);
        if (it.has("id")) t.add(Component.literal(NumberFormat.shortNum(it.get("e").getAsLong()) + " / "
                + NumberFormat.shortNum(it.get("m").getAsLong()) + " OP").withStyle(ChatFormatting.GOLD));
        if (!flow(i).getString().isEmpty()) t.add(flow(i));
        t.add(TOOLKIT.translate(i == 0 ? "charge.info" : "discharge.info").withStyle(ChatFormatting.GRAY));
        return t;
    }

    private JsonObject item(int i) {
        return s.has("items") ? s.getAsJsonArray("items").get(i).getAsJsonObject() : new JsonObject();
    }

    private Component line(int i) {
        JsonObject it = item(i);
        if (!it.has("id")) return TOOLKIT.translate(i == 0 ? "charge.empty" : "discharge.empty").withStyle(ChatFormatting.GRAY);
        long e = it.get("e").getAsLong(), m = it.get("m").getAsLong();
        return Component.literal(it.get("n").getAsString() + "  " + (m > 0 ? (int) (100.0 * e / m) + "%" : "")).withStyle(value());
    }

    private Component flow(int i) {
        if (!loaded) return Component.empty();
        long v = s.get(i == 0 ? "out" : "in").getAsLong();
        String why = idle(i);
        if (why != null) return TOOLKIT.translate("idle." + why).withStyle(ChatFormatting.GRAY);
        return TOOLKIT.translate(i == 0 ? "flow.charge" : "flow.discharge", NumberFormat.shortNum(v / 20)).withStyle(v > 0 ? good(true) : ChatFormatting.GRAY);
    }

    /** Why a slot moves nothing, or null. */
    private String idle(int i) {
        if (!item(i).has("id")) return null;
        if (!s.get("ch").getAsBoolean()) return "no_channel";
        if (!s.get("on").getAsBoolean()) return "offline";
        int mode = s.get("mode").getAsInt();
        if (i == 0 && mode == 0) return "input_only";
        if (i == 1 && mode == 1) return "output_only";
        JsonObject it = item(i);
        long e = it.get("e").getAsLong(), m = it.get("m").getAsLong();
        if (i == 0 && e >= m) return "full";
        if (i == 1 && e <= 0) return "empty";
        return null;
    }

    private Component statusLine() {
        if (flash.get() != null) return flash.get();
        if (!loaded) return TOOLKIT.translate("loading");
        // #101: same states as the Rift Crystal (no channel = waiting)
        if (!s.get("ch").getAsBoolean()) return StatusBox.paint(TOOLKIT.translate("sum.no_channel"), StatusState.WAITING);
        if (!s.get("on").getAsBoolean()) return StatusBox.paint(TOOLKIT.translate("sum.offline"), StatusState.STOPPED);
        long in = s.get("in").getAsLong(), out = s.get("out").getAsLong();
        if (in > 0 || out > 0) return StatusBox.paint(TOOLKIT.translate("sum.moving", NumberFormat.shortNum(out / 20), NumberFormat.shortNum(in / 20)), StatusState.WORKING);
        return StatusBox.paint(TOOLKIT.translate("sum.idle"), StatusState.WAITING);
    }

    private Component summaryLine() {
        if (!loaded) return Component.empty();
        return TOOLKIT.translate("summary", TOOLKIT.translate("mode." + Math.floorMod(s.get("mode").getAsInt(), 3)).withStyle(value()),
                NumberFormat.shortNum(s.get("rate").getAsLong()));
    }

    private List<Component> infoTip() {
        return List.of(TOOLKIT.translate("info.title"), TOOLKIT.translate("info.what").withStyle(ChatFormatting.GRAY),
                TOOLKIT.translate("info.mode").withStyle(ChatFormatting.GRAY), TOOLKIT.translate("info.pipes").withStyle(ChatFormatting.GRAY));
    }

    private void back() {
        flash.show(TOOLKIT.translate("msg.back"));
        var mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.closeContainer();
        RiftContent.openScreen.accept(pos);
    }

    public static class Screen extends ModularGuiContainer<RiftSlotsMenu> {
        private final RiftSlotsScreen provider;

        public Screen(RiftSlotsMenu menu, Inventory inv, Component title) {
            this(menu, inv, title, new RiftSlotsScreen());
        }

        private Screen(RiftSlotsMenu menu, Inventory inv, Component title, RiftSlotsScreen provider) {
            super(menu, inv, provider);
            this.provider = provider;
            getModularGui().setGuiTitle(title);
        }

        void receive(JsonObject msg) {
            provider.receive(msg);
        }
    }
}
