package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.RedstoneOutputPicker;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.ui.SidePanel;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.pedestal.PedestalLogic;
import dev.restjack.draconicascension.pedestal.PedestalTile;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * Settings page (#124), two groups. <b>Settings</b>: One portal, Hold open, Pets and leashed mobs, "Show pictures" (job 08,
 * this player's own choice, kept on their computer), the light / dark theme (#167: the side Settings button opens this
 * page, so there is one Settings) and the pedestal's name (Enter saves). <b>Permissions</b>: Who can use it, Listed for
 * my team, the owner line.
 * <p>
 * #214 (#196): flat switches with their names (no "On" / "Off" words), "Who can use it" as a pill (Personal / Team /
 * Public), flat headings. The old "Redstone and computers" group had nothing to set: the redstone output is the side
 * column's Redstone button now, and the computer functions are in Info.
 */
final class PedestalSettingsPage {
    private static final int COL_B = 147, ROW = 18;
    private final PedestalView v;
    private String nameEdit = "";
    private boolean nameTouched;
    private GuiTextField nameField;

    PedestalSettingsPage(PedestalView v) {
        this.v = v;
    }

    void build(GuiElement<?> page) {
        SidePanel.flatHeading(page, 0, 0, 288, v.tr("group.settings"));
        int y = 13;
        SidePanel.flatToggleRow(page, 0, y, () -> v.b("one"), () -> edit("one"), v.tr("toggle.one"), v.toggleTip("one", () -> v.b("one")));
        SidePanel.flatToggleRow(page, COL_B, y, () -> v.b("hold"), () -> edit("hold"), v.tr("toggle.hold"), this::holdTip);
        y += ROW;
        SidePanel.flatToggleRow(page, 0, y, () -> v.b("pets"), () -> edit("pets"), v.tr("toggle.pets"), this::petsTip);
        SidePanel.flatToggleRow(page, COL_B, y, this::picturesOn, this::pictures, v.tr("toggle.pictures"), v.toggleTip("pictures", this::picturesOn));
        y += ROW;
        // #167: the light / dark row, the same one every Settings window has
        SidePanel.flatThemeRow(page, 0, y, v::say);
        y += 20;
        GadgetView.place(v.label(page, () -> v.tr("pname"), Align.LEFT).setTooltip(v.tip("pname")), page, 0, y + 3, 80, 9);
        nameField = v.field(page, 84, y, 204, PedestalTile.NAME_MAX, () -> nameEdit, t -> {
            nameEdit = t;
            nameTouched = true;
        }, "pname.hint", v.tip("pname"));
        nameField.setEnterPressed(this::saveName);

        y = 86;
        SidePanel.flatHeading(page, 0, y, 288, v.tr("group.permissions"));
        y += 13;
        // #214 audit: a pick-one of three is a pill, not a cycling icon
        GadgetView.place(v.label(page, () -> v.tr("toggle.access"), Align.LEFT).setTooltip(this::accessTip), page, 0, y + 4, 92, 9);
        List<Supplier<Component>> words = new ArrayList<>();
        for (String k : PedestalLogic.ACCESS_KEYS) words.add(() -> v.tr("access." + k));
        GadgetView.place(new SegmentStrip(page, words, () -> Math.floorMod(v.i("access"), 3), this::setAccess, k -> accessTip()), page, 96, y + 2, 168, 13);
        y += ROW;
        SidePanel.flatToggleRow(page, 0, y, () -> v.b("listed"), () -> edit("listed"), v.tr("toggle.listed"), v.toggleTip("listed", () -> v.b("listed")));
        y += ROW;
        GadgetView.place(v.label(page, this::ownerLine, Align.LEFT).setTooltip(this::ownerTip), page, 0, y + 2, 288, 9);
        GadgetView.place(v.label(page, () -> PointText.dim(v.tr("settings.hint")), Align.LEFT).setTooltip(this::ownerTip), page, 0, y + 16, 288, 9);
    }

    /** #214: the side column's Redstone button: what the pedestal gives out (#148: the shared words; nothing to set). */
    List<Component> redTip() {
        return RedstoneOutputPicker.fixed(PedestalLogic.OUTPUT_NOW, v.tr("redstone.cmp"));
    }

    /** Fill the name field from the server until the player types in it. */
    void received() {
        if (!nameTouched && (nameField == null || !nameField.isFocused())) nameEdit = v.str("name");
    }

    private void edit(String action) {
        if (!v.editable()) return;
        v.send(action);
        v.say(action + (v.b(action) ? ".off" : ".on")); // the local copy still has the old value
    }

    /** Job 08: "Show pictures" is this player's own choice, kept on their computer (anyone may switch it). */
    private boolean picturesOn() {
        return PointPicture.shown(v.str("pid"));
    }

    private void pictures() {
        if (!PointPicture.available()) {
            v.say(PictureBox.tr("msg.off.config").withStyle(GadgetView.good(false)));
            return;
        }
        boolean on = !picturesOn();
        PointPicture.setShown(v.str("pid"), on);
        v.say(on ? "pictures.on" : "pictures.off");
    }

    private String accessKey() {
        return PedestalLogic.ACCESS_KEYS[Math.floorMod(v.i("access"), 3)];
    }

    /** A click on the pill. The server takes one step ("d" below 0: back), so send the one step to the picked word. */
    private void setAccess(int to) {
        if (!v.editable()) return;
        int d = Math.floorMod(to - Math.floorMod(v.i("access"), 3), 3);
        if (d == 0) return;
        JsonObject m = new JsonObject();
        m.addProperty("d", d == 1 ? 1 : -1);
        v.send("access", m);
        v.say("access", v.tr("access." + PedestalLogic.ACCESS_KEYS[to]));
    }

    private void saveName() {
        if (!v.editable()) return;
        String name = nameEdit.strip();
        JsonObject m = new JsonObject();
        m.addProperty("v", name);
        v.send("name", m);
        nameField.setFocus(false);
        nameTouched = false;
        v.say(name.isEmpty() ? "pname.cleared" : "pname.saved", name);
    }

    private List<Component> holdTip() {
        return List.of(v.tr("toggle.hold"), GadgetView.onOff(v.b("hold")),
                v.tr("toggle.hold.info", NumberFormat.full(v.l("holdcost")), NumberFormat.duration(v.i("secs"))).withStyle(ChatFormatting.GRAY));
    }

    private List<Component> accessTip() {
        return List.of(v.tr("toggle.access"), PointText.on(v.tr("access." + accessKey()), ChatFormatting.GOLD),
                PointText.dim(v.tr("toggle.access.info")));
    }

    private List<Component> petsTip() {
        List<Component> tip = new ArrayList<>(List.of(v.tr("toggle.pets"), GadgetView.onOff(v.b("pets")),
                v.tr("toggle.pets.info").withStyle(ChatFormatting.GRAY)));
        if (!v.b("petsok")) tip.add(v.tr("toggle.pets.server").withStyle(GadgetView.good(false)));
        return tip;
    }

    private Component ownerLine() {
        String owner = v.str("owner");
        Component who = owner.isEmpty() ? v.tr("owner.none") : Component.literal(owner).withStyle(GadgetView.value());
        return v.tr("owner", who).append(" · ").append(v.tr(v.b("edit") ? "owner.can" : "owner.cant").withStyle(GadgetView.good(v.b("edit"))));
    }

    private List<Component> ownerTip() {
        return List.of(v.tr("owner.tip"), v.tr("owner.info").withStyle(ChatFormatting.GRAY));
    }
}
