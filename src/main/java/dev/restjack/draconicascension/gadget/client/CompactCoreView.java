package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ScreenPlaceholders;
import dev.restjack.draconicascension.ui.SideControl;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.SidesIso;
import dev.restjack.draconicascension.ui.SidesPicker;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.RedstoneControl;
import dev.restjack.draconicascension.ui.RedstoneButton;
import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.ChannelList;
import dev.restjack.draconicascension.ui.ChannelPicker;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.StatRows;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import dev.restjack.draconicascension.compactcore.CompactCoreLogic;
import dev.restjack.draconicascension.compactcore.CompactCoreTile;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.entity.BlockEntity;

import dev.restjack.draconicascension.ui.SideButtons;

import java.util.ArrayList;
import java.util.List;

/**
 * Compact Energy Core screen, 298 x 168: energy bar, numbers, the shared sides picker (#87), "every side" buttons,
 * Channel storage (on / off + which Rift channel), status box; Redstone in the side column (#86).
 * <p>
 * #212 (#196): the flat look (style guide 1b). The numbers are a stats card ({@link StatRows}: names left, values right,
 * so they line up in both fonts); the sides picker is the 3D view (#182) in a 108 px square (the flat drawing, with
 * whole side names, when 3D is off; the small drawing's E / W letters ran into the cube, #208); the "every side"
 * buttons are worded; the status box's second line is the sides and the channel storage, once each.
 */
final class CompactCoreView extends GadgetView {
    static final int W = 298, H = 168, SQ = dev.restjack.draconicascension.ui.SidesLayout.INLINE, NET_X = 178, STATUS_Y = 140; // #564: the shared square

    CompactCoreView(BlockPos pos) {
        super(pos, "compact_core");
    }

    @Override
    JsonObject placeholder() {
        return ScreenPlaceholders.compactCore();
    }

    @Override
    boolean stillThere(BlockEntity be) {
        return be instanceof CompactCoreTile;
    }

    @Override int width() { return W; }
    @Override int height() { return H; }

    /** #212: the flat look (style guide 1b). */
    @Override
    boolean flat() {
        return true;
    }

    @Override
    void build(GuiElement<?> root) {
        var bar = tk.createEnergyBar(root, null);
        bar.bar().setEnergy(() -> l("e")).setCapacity(() -> Math.max(1L, l("m")));
        place(bar.container(), root, 5, 16, 14, H - 20);

        // #212: the numbers as a flat stats card, names left and values right (no space-padded "In:  48k")
        place(StatRows.create(root, this::statRows).setTooltip(() -> List.of(tk.translate("stats"),
                tk.translate("stats.info").withStyle(ChatFormatting.GRAY))), root, 24, 16, 146, StatRows.height(6));

        // Channel storage: this core becomes a Rift channel's battery (it replaced the Rift Cell)
        place(toggle(root, () -> UiIcons.POWER.sprite(), this::flipStore, () -> b("store"), this::storeTip), root, 24, 86, 16, 16);
        GuiButton src = FlatButton.create(root, this::chanText).setTooltip(this::chanTip)
                .onPress(this::pickChannel, GuiButton.LEFT_CLICK).onPress(() -> cycleChannel(-1), GuiButton.RIGHT_CLICK);
        place(src, root, 42, 87, 128, 14);

        // "Every side": three worded buttons (#212: were three unlabelled icons by the drawing)
        place(label(root, () -> tk.translate("all.label"), Align.LEFT).setTooltip(() -> List.of(tk.translate("all.label"),
                tk.translate("all.info").withStyle(ChatFormatting.GRAY))), root, 24, 112, 58, 9);
        for (int v = 0; v < 3; v++) {
            int mode = v;
            place(FlatButton.create(root, () -> tk.translate("all.short." + mode)).onPress(() -> setAll(mode))
                    .setTooltip(() -> List.of(tk.translate("all." + mode), tk.translate("all.info").withStyle(ChatFormatting.GRAY))),
                    root, 84 + v * 29, 109, 27, 14);
        }

        // the shared sides picker (#87): the 3D view (#182), or the flat drawing with whole side names; redstone in the side column (#86)
        sides().element(root, NET_X + (W - 5 - NET_X - SQ) / 2.0, 16, SQ, SidesPicker.Layout.DRAWING);

        statusBox(root, 24, STATUS_Y, W - 29, this::summary, this::settingsLine);
    }

    /** #212: the stats card's rows: stored, fill, in, out, when full or empty, the most it moves. */
    private List<StatRows.Row> statRows() {
        List<StatRows.Row> rows = new ArrayList<>();
        rows.add(StatRows.row(tk.translate("row.stored"), tk.translate("stored", NumberFormat.shortNum(l("e")), NumberFormat.shortNum(l("m")))));
        rows.add(StatRows.row(tk.translate("row.fill"), Component.literal(NumberFormat.percent(100.0 * l("e") / Math.max(1, l("m"))))));
        rows.add(StatRows.row(tk.translate("row.in"), Component.literal(NumberFormat.opt(l("in")))));
        rows.add(StatRows.row(tk.translate("row.out"), Component.literal(NumberFormat.opt(l("out")))));
        long net = l("in") - l("out");
        long t = CompactCoreLogic.ticksTo(l("e"), l("m"), net);
        if (t < 0) rows.add(StatRows.row(tk.translate("time.steady"), Component.empty()));
        else rows.add(StatRows.row(tk.translate(net > 0 ? "row.full" : "row.empty"), Component.literal(NumberFormat.durationTicks(t))));
        rows.add(StatRows.row(tk.translate("row.rate"), Component.literal(NumberFormat.opt(l("rate")))));
        return rows;
    }

    @Override
    void sideButtons(SideButtons side) {
        control(side, RedstoneControl.STANDARD, this::red, this::cycleRed).info(() -> List.of(tk.translate("toggle.red.info"))); // #482: the shared Control tab
    }

    // ------------------------------------------------------------------ text

    private int side(int face) {
        return Math.floorMod(s.getAsJsonArray("sides").get(face).getAsInt(), 3);
    }

    private int red() {
        return RedstoneControl.STANDARD.load(i("red"));
    }

    private RedstoneControl.Mode redMode() {
        return RedstoneControl.STANDARD.mode(red());
    }

    private Component near(int face) {
        String k = s.getAsJsonArray("near").get(face).getAsString();
        return k.isEmpty() ? tk.translate("near.none") : Component.translatable(k);
    }

    private SidesPicker sidesPicker;

    /** The faces by world side: In (default) / Out / Off, saved 0 / 1 / 2; the server steps them ("side", d = +-1). */
    private SidesPicker sides() {
        if (sidesPicker != null) return sidesPicker;
        sidesPicker = SidesPicker.world(SideControl.CORE, new SidesPicker.Host() {
            @Override
            public int code(int side) {
                return side(side);
            }

            @Override
            public boolean change(int side, int code, boolean back) {
                if (!editable()) return false;
                s.getAsJsonArray("sides").set(side, new JsonPrimitive(code));
                JsonObject m = new JsonObject();
                m.addProperty("i", side);
                m.addProperty("d", back ? -1 : 1);
                send("side", m);
                return true;
            }

            @Override
            public void say(Component message) {
                CompactCoreView.this.say(message);
            }

            @Override
            public Component info(SideControl.Mode mode) {
                return tk.translate("side." + SideControl.CORE.code(mode));
            }

            @Override
            public Component detail(int side) {
                return tk.translate("next_to", near(side));
            }

            @Override
            public List<Component> notes() {
                return List.of(tk.translate("side.info"));
            }
        }).iso(SidesIso.MEDIUM).sceneSize(SQ).look(SidesPicker.Look.theme(0xFF8A3030))
                .at(() -> pos, dev.restjack.draconicascension.ui.SidesNet.Flow.ENERGY); // 3D view and warnings (#182); #212: 108 px, room for 3D
        return sidesPicker;
    }


    /** #256: the Info window sizes to its parts (the shared 124 px left a large empty area under the short text). */
    @Override
    int infoHeight() {
        return 0;
    }

    @Override
    boolean hasInfoStats() {
        return true;
    }

    /** #256: the Info window's numbers: what this tier holds and the most it moves in and out. */
    @Override
    List<StatRows.Row> infoStats() {
        return List.of(StatRows.row(tk.translate("info.holds"), Component.literal(NumberFormat.op(l("m")))),
                StatRows.row(tk.translate("row.rate"), Component.literal(NumberFormat.opt(l("rate")))));
    }

    @Override
    List<Component> infoTip() {
        List<Component> tip = new ArrayList<>(List.of(title(),
                Component.translatable("tooltip.draconicascension.compact_core.what").withStyle(ChatFormatting.GRAY),
                tk.translate("info.faces").withStyle(ChatFormatting.GRAY),
                tk.translate("info.break").withStyle(ChatFormatting.GRAY)));
        if (CompactCoreLogic.canUpgrade(i("t"))) tip.add(Component.translatable("tooltip.draconicascension.compact_core.upgrade").withStyle(ChatFormatting.DARK_GRAY));
        return tip;
    }

    private Component summary() {
        if (!b("edit")) return StatusBox.paint(tk.translate("locked", str("sowner")), StatusState.STOPPED);
        boolean outsBlocked = !CompactCoreLogic.outputAllowed(red(), b("sig"));
        int outs = count(CompactCoreLogic.SIDE_OUT);
        Component idle = outs > 0 ? controlIdle() : null; // #487: the Control's state first, as the tab and the panel
        if (idle != null) return idle;
        if (outs > 0 && outsBlocked) return StatusBox.text(dev.restjack.draconicascension.ui.RedstoneControl.STANDARD.stopLine(red())); // #487: as the Control panel says it
        long net = l("in") - l("out");
        if (l("e") >= l("m") && l("m") > 0) return StatusBox.paint(tk.translate("sum.full"), StatusState.WORKING);
        if (net > 0) return StatusBox.paint(tk.translate("sum.charging", NumberFormat.shortNum(net)), StatusState.WORKING);
        if (net < 0) return StatusBox.paint(tk.translate("sum.draining", NumberFormat.shortNum(-net)), StatusState.WORKING);
        if (count(CompactCoreLogic.SIDE_IN) == 0 && outs == 0) return StatusBox.paint(tk.translate("sum.all_off"), StatusState.STOPPED);
        return StatusBox.paint(tk.translate("sum.idle"), StatusState.WAITING);
    }

    private int count(int mode) {
        int n = 0;
        for (int f = 0; f < 6; f++) if (side(f) == mode) n++;
        return n;
    }

    /**
     * Line 2 of the status box: the sides. #212: plain counts, once each (redstone has its side button). #257: no channel
     * part: the channel button already names it and its storage state, and the line was cut in the pixel font.
     */
    private Component settingsLine() {
        return tk.translate("summary.faces", count(0), count(1), count(2));
    }

    // ------------------------------------------------------------------ channel storage

    private List<JsonObject> channels() {
        List<JsonObject> out = new ArrayList<>();
        if (s.has("chans")) for (var e : s.getAsJsonArray("chans")) out.add(e.getAsJsonObject());
        return out;
    }

    private String chanName() {
        String id = str("chan");
        if (id.isEmpty()) return "";
        if (s.has("chn")) return s.get("chn").getAsString();
        for (JsonObject c : channels()) if (c.get("id").getAsString().equals(id)) return c.get("n").getAsString();
        return "?";
    }

    private Component chanText() {
        return str("chan").isEmpty() ? tk.translate("store.none") : tk.translate("store.channel", chanName());
    }

    private List<Component> chanTip() {
        return withHints(List.of(tk.translate("store.pick"), chanText().copy().withStyle(ChatFormatting.GOLD),
                tk.translate(channels().isEmpty() ? "store.pick.none" : "store.pick.info", channels().size()).withStyle(ChatFormatting.GRAY),
                tk.translate("store.pick.cycle").withStyle(ChatFormatting.GRAY)), KeyHints.of().click(ChannelList.P_OPEN).rightClick(KeyHints.BACK));
    }

    private List<Component> storeTip() {
        List<Component> t = new ArrayList<>(List.of(tk.translate("toggle.store"), onOff(b("store")),
                tk.translate("toggle.store.info").withStyle(ChatFormatting.GRAY), tk.translate("toggle.store.info2").withStyle(ChatFormatting.GRAY)));
        if (b("store")) t.add(2, storeState().copy().withStyle(ChatFormatting.GRAY)); // #257: was on status line 2
        if (!str("sowner").isEmpty()) t.add(tk.translate("store.owner", str("sowner")).withStyle(ChatFormatting.DARK_GRAY));
        return t;
    }

    /** The channel storage's state in words (#212; #257: in the storage switch's tooltip, no longer on status line 2). */
    private Component storeState() {
        if (!b("store")) return tk.translate("store.off");
        if (str("chan").isEmpty()) return tk.translate("store.no_channel");
        return b("son") ? tk.translate("store.on") : tk.translate("store.waiting");
    }

    private void flipStore() {
        if (!editable()) return;
        boolean v = !b("store");
        s.addProperty("store", v);
        say(v ? (str("chan").isEmpty() ? "store_on_pick" : "store_on") : "store_off", chanName());
        send("store", new JsonObject());
    }

    /** No channel, then every channel the player may put power into, in the server's order. */
    private void cycleChannel(int step) {
        if (!editable()) return;
        List<JsonObject> chans = channels();
        if (chans.isEmpty()) {
            say("store_no_channels");
            return;
        }
        int at = -1;
        for (int k = 0; k < chans.size(); k++) if (chans.get(k).get("id").getAsString().equals(str("chan"))) at = k;
        int next = Math.floorMod(at + 1 + step, chans.size() + 1) - 1; // -1 = no channel
        setChannel(next < 0 ? "" : chans.get(next).get("id").getAsString(), next < 0 ? "" : chans.get(next).get("n").getAsString());
    }

    /** Click on the storage channel button: the shared channel list (#93), with "No channel" first. */
    private void pickChannel() {
        if (!editable()) return;
        JsonArray rows = s.has("chans") ? s.getAsJsonArray("chans") : new JsonArray();
        ChannelPicker.open(tk.translate("store.pick"), rows, str("chan"),
                row -> setChannel(row.get("id").getAsString(), row.has("n") ? row.get("n").getAsString() : ""));
    }

    private void setChannel(String id, String name) {
        s.addProperty("chan", id);
        s.remove("chn");
        if (!id.isEmpty()) s.addProperty("chn", name);
        say(id.isEmpty() ? "store_channel_none" : "store_channel", name);
        JsonObject m = new JsonObject();
        m.addProperty("v", id);
        send("chan", m);
    }

    // ------------------------------------------------------------------ actions

    /** Loaded and this player may change the core (owner, owner's team or an op); says so when not. */
    private boolean editable() {
        if (!ready()) return false;
        if (!b("edit")) {
            say(dev.restjack.draconicascension.team.TeamAccess.blocked(str("sowner"))); // issue #14: the shared line
            return false;
        }
        return true;
    }

    private void setAll(int mode) {
        if (!editable()) return;
        JsonArray a = s.getAsJsonArray("sides");
        for (int f = 0; f < 6; f++) a.set(f, new JsonPrimitive(mode));
        say("all_" + mode);
        JsonObject m = new JsonObject();
        m.addProperty("v", mode);
        send("all", m);
    }

    private void cycleRed(int step) {
        if (!editable()) return;
        int v = RedstoneControl.STANDARD.step(red(), step);
        s.addProperty("red", v);
        say(RedstoneButton.said(redMode()));
        JsonObject m = new JsonObject();
        m.addProperty("d", step);
        send("red", m);
    }
}
