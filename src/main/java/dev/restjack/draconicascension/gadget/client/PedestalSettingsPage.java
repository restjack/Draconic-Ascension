package dev.restjack.draconicascension.gadget.client;

import dev.restjack.draconicascension.ui.KeyHints;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.RedstoneOutput;
import dev.restjack.draconicascension.ui.RedstoneOutputPicker;
import dev.restjack.draconicascension.ui.SidePanel;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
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
 * Settings page in three groups (#124), two columns each. <b>Settings</b>: One portal, Hold open, Pets and leashed mobs,
 * "Show pictures" (job 08, this player's own choice, kept on their computer), the light / dark theme (#167: the side
 * Settings button opens this page, so there is one Settings) and the pedestal's name (Enter saves).
 * <b>Permissions</b>: Who can use it, Listed for my team, the owner line. <b>Redstone and computers</b>: info buttons
 * (what the pedestal does, no setting). The Settings and Permissions groups are the split #86 moves behind the side
 * buttons.
 */
final class PedestalSettingsPage {
    private static final int COL_B = 147, CELL_W = 141;
    private final PedestalView v;
    private String nameEdit = "";
    private boolean nameTouched;
    private GuiTextField nameField;

    PedestalSettingsPage(PedestalView v) {
        this.v = v;
    }

    void build(GuiElement<?> page) {
        // #124: three groups with a heading each. Settings and Permissions are the split #86 will move behind the side
        // buttons; until then they stay on this page.
        heading(page, 0, "group.settings");
        cell(page, 0, 11, v.toggle(page, () -> "push", () -> edit("one"), () -> v.b("one"), v.toggleTip("one", () -> v.b("one"))),
                () -> state("toggle.one", v.b("one")), v.toggleTip("one", () -> v.b("one")));
        cell(page, COL_B, 11, v.toggle(page, () -> UiIcons.POWER.sprite(), () -> edit("hold"), () -> v.b("hold"), this::holdTip),
                () -> state("toggle.hold", v.b("hold")), this::holdTip);
        cell(page, 0, 29, v.toggle(page, () -> "pets", () -> edit("pets"), () -> v.b("pets"), this::petsTip),
                () -> state("toggle.pets", v.b("pets")), this::petsTip);
        cell(page, COL_B, 29, v.toggle(page, () -> "capture", this::pictures, this::picturesOn, v.toggleTip("pictures", this::picturesOn)),
                () -> state("toggle.pictures", picturesOn()), v.toggleTip("pictures", this::picturesOn));
        // #167: the light / dark row, the same one every Settings window has
        SidePanel.themeRow(v.tk, page, 0, 47, v::say);
        GadgetView.place(v.label(page, () -> v.tr("pname"), Align.LEFT).setTooltip(v.tip("pname")), page, 0, 68, 80, 9);
        nameField = v.field(page, 84, 65, 204, PedestalTile.NAME_MAX, () -> nameEdit, t -> {
            nameEdit = t;
            nameTouched = true;
        }, "pname.hint", v.tip("pname"));
        nameField.setEnterPressed(this::saveName);

        heading(page, 83, "group.permissions");
        cell(page, 0, 94, v.cycleButton(page, () -> "claims", () -> access(1), () -> access(-1), this::accessTip),
                () -> v.tr("toggle.access").append(": ").append(v.tr("access." + accessKey()).withStyle(ChatFormatting.GOLD)), this::accessTip);
        cell(page, COL_B, 94, v.toggle(page, () -> UiIcons.SCOPE_TEAM.sprite(), () -> edit("listed"), () -> v.b("listed"), v.toggleTip("listed", () -> v.b("listed"))),
                () -> state("toggle.listed", v.b("listed")), v.toggleTip("listed", () -> v.b("listed")));
        GadgetView.place(v.label(page, this::ownerLine, Align.LEFT).setTooltip(this::ownerTip), page, 0, 114, 288, 9);

        heading(page, 128, "group.info");
        // #148: the shared redstone output words; the pedestal has nothing to set
        Supplier<List<Component>> redTip = () -> RedstoneOutputPicker.fixed(PedestalLogic.OUTPUT_NOW, v.tr("redstone.cmp"));
        cell(page, 0, 139, v.iconButton(page, UiIcons.REDSTONE.sprite(), () -> v.say("redstone_click"), redTip),
                () -> Component.translatable(RedstoneOutput.LABEL), redTip);
        cell(page, COL_B, 139, v.iconButton(page, "computer", () -> v.say("computer_click"), v.tip("computer")),
                () -> v.tr("computer"), v.tip("computer"));
        GadgetView.place(v.label(page, () -> v.tr("settings.hint").withStyle(ChatFormatting.GRAY), Align.LEFT).setTooltip(this::ownerTip), page, 0, 158, 288, 9);
    }

    /** A group's heading (#124): its name in gold over a thin line, with what the group holds in the tooltip. */
    private void heading(GuiElement<?> page, int y, String key) {
        GadgetView.place(v.label(page, () -> v.tr(key).withStyle(ChatFormatting.GOLD), Align.LEFT).setTooltip(v.tip(key)), page, 0, y, 288, 9);
        GadgetView.place(new com.brandon3055.brandonscore.client.gui.modular.elements.GuiRectangle(page).fill(0x40FFFFFF), page, 0, y + 9, 288, 1);
    }

    /** One cell: a 16 px button and its label (both with the same tooltip). */
    private void cell(GuiElement<?> page, int x, int y, GuiButton button, Supplier<Component> text, Supplier<List<Component>> tip) {
        GadgetView.place(button, page, x, y, 16, 16);
        GadgetView.place(v.label(page, text, Align.LEFT).setTooltip(tip), page, x + 20, y + 4, CELL_W - 20, 9);
    }

    private Component state(String key, boolean on) {
        return v.tr(key).append(": ").append(GadgetView.onOff(on));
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

    private void access(int d) {
        if (!v.editable()) return;
        JsonObject m = new JsonObject();
        m.addProperty("d", d);
        v.send("access", m);
        v.say("access", v.tr("access." + PedestalLogic.ACCESS_KEYS[Math.floorMod(v.i("access") + d, 3)]));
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
        return GadgetView.withHints(List.of(v.tr("toggle.access"), v.tr("access." + accessKey()).withStyle(ChatFormatting.GOLD),
                v.tr("toggle.access.info").withStyle(ChatFormatting.GRAY)), KeyHints.cycle());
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
