package dev.restjack.draconicascension.gadget.client;

import com.brandon3055.brandonscore.client.gui.modular.elements.GuiButton;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiText;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiTextField;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Align;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.companion.CompanionNet;
import dev.restjack.draconicascension.companion.CompanionRules;
import dev.restjack.draconicascension.companion.CompanionScreen;
import dev.restjack.draconicascension.companion.CompanionSettings;
import dev.restjack.draconicascension.companion.CompanionUpgrade;
import dev.restjack.draconicascension.companion.CrystalCompanion;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.ui.ColourStrip;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.LiveItemIcon;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.ui.SidePanel;
import dev.restjack.draconicascension.ui.SideButtons;
import dev.restjack.draconicascension.ui.StatRows;
import dev.restjack.draconicascension.ui.StatusBox;
import dev.restjack.draconicascension.ui.StatusState;
import dev.restjack.draconicascension.ui.TierColours;
import dev.restjack.draconicascension.ui.UiFont;
import dev.restjack.draconicascension.ui.UiIcons;
import dev.restjack.draconicascension.ui.UiSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

/**
 * #671: a Crystal Companion's own screen, opened by its owner with sneak and right-click (the approved mockup's
 * layout): on the left the animated health bar, its name (with Rename) and tier, a live 3D view of the companion itself
 * ({@link CompanionPreview}) and a small card of health, last stand and pouch; on the right four tabs: Role (five role
 * tiles with the chosen role's settings), Behaviour (teleport, who may hurt it), Look (crystal colour: the tier's own,
 * 16 dyes, any colour or rainbow; glow, sounds, collar, name tag) and Info (its numbers and the next tier); the status
 * box under them says what it is doing. The side column, in the usual order: Sit / Stand, Call to me, Pick up,
 * Settings (copy, paste and reset its settings, the theme) and Info (what it does, the Guide). The flat look (style
 * guide 1b); 298 x 236, so with the side column it fits 320 x 240.
 * <p>
 * State is a JSON copy from {@code CompanionScreen.state}; a click changes the local copy at once and the server's
 * reply replaces it. Every message goes through {@code CompanionNet} and is checked on the server.
 */
final class CompanionView extends GadgetView {
    static final int W = 298, H = 236;
    /** The left column (name, 3D view, card) and the right one (tabs and pages). */
    static final int LX = 21, LW = 104, RX = 129, RW = 164;
    static final int TAB_Y = 16, PAGE_Y = 34, PAGE_H = 170, STATUS_Y = 208;
    static final int VIEW_Y = 40, VIEW_H = 112, CARD_Y = 156;
    static final int ROLE = 0, BEHAVIOUR = 1, LOOK = 2, INFO = 3;
    static final String[] TABS = {"role", "behaviour", "look", "info"};
    /** The role tiles, in {@link CompanionRules.Role} order, with the icons the issue lists. */
    static final String[] ROLE_ICONS = {"gadget/pets", "ward_crystal/sword", UiIcons.TAB_RULES.sprite(), "ward_crystal/pre_peace", "gadget/items"};
    /** The Role tab's small lists: none, the crop list, the item filter. */
    static final int SUB_NONE = 0, SUB_CROPS = 1, SUB_FILTER = 2;
    /** Rows in a settings card: 16 px apart, the first under the card's heading. */
    static final int ROW_H = 16, ROW_TOP = 13;
    /** Copied settings (Settings window, Copy), for Paste on another companion. Client only, this session. */
    static JsonObject copied;

    final int entityId;
    int tab = ROLE;
    int sub = SUB_NONE;
    private boolean renaming;
    private String nameText = "";
    private GuiTextField nameField;
    CompanionPreview preview;

    CompanionView(int entityId) {
        super(BlockPos.ZERO, "crystal_companion");
        this.entityId = entityId;
    }

    // ------------------------------------------------------------------ GadgetView hooks

    @Override
    boolean flat() {
        return true;
    }

    @Override int width() { return W; }
    @Override int height() { return H; }

    @Override
    JsonObject placeholder() {
        JsonObject o = new JsonObject();
        o.addProperty("e", entityId);
        o.addProperty("name", "");
        o.addProperty("tier", 0);
        o.addProperty("hp", CompanionRules.BASE_HEALTH);
        o.addProperty("maxhp", CompanionRules.BASE_HEALTH);
        o.addProperty("role", CompanionRules.Role.FOLLOW.id);
        o.addProperty("gmax", CompanionRules.GUARD_RADIUS);
        o.addProperty("wmax", CompanionRules.WORK_RADIUS);
        o.addProperty("gr", CompanionRules.GUARD_RADIUS);
        o.addProperty("wr", CompanionRules.WORK_RADIUS);
        o.addProperty("chest", -1);
        o.addProperty("ls", -1);
        o.addProperty("next", 1);
        o.addProperty("dye", -1);
        o.addProperty("pvp", true);
        o.add("crops", new JsonArray());
        JsonObject set = new JsonObject();
        for (Map.Entry<String, String> en : CompanionSettings.DEFAULT.values().entrySet()) set.addProperty(en.getKey(), en.getValue());
        o.add("set", set);
        return o;
    }

    @Override
    boolean stillThere(BlockEntity be) {
        return true;
    }

    /** Open while the companion is there, alive and within reach (the server checks the same on every message). */
    @Override
    boolean stillValid(Minecraft mc) {
        if (ScreenExport.running()) return true;
        CrystalCompanion c = companion();
        return c != null && c.isAlive() && mc.player != null && mc.player.distanceToSqr(c) <= CompanionScreen.REACH * CompanionScreen.REACH;
    }

    /** The companion in the client world, or null (out of sight, or the screen export). */
    CrystalCompanion companion() {
        var level = Minecraft.getInstance().level;
        return level != null && level.getEntity(entityId) instanceof CrystalCompanion c ? c : null;
    }

    @Override
    void transmit(JsonObject msg) {
        var connection = Minecraft.getInstance().getConnection();
        if (connection == null || !connection.hasChannel(CompanionNet.Up.TYPE)) return; // the screen export, or an old server
        msg.addProperty("e", entityId);
        ClientPacketDistributor.sendToServer(new CompanionNet.Up(msg.toString()));
    }

    @Override
    boolean accepts(JsonObject msg) {
        return msg.has("e") && msg.get("e").getAsInt() == entityId;
    }

    @Override
    void receive(JsonObject msg) {
        if (!accepts(msg)) return;
        if (msg.has("gone") && msg.get("gone").getAsBoolean()) {
            Minecraft.getInstance().setScreen(null);
            return;
        }
        super.receive(msg);
        if (msg.has("say")) say(Component.translatable(msg.get("say").getAsString()));
    }

    @Override
    void closed() {
        send("close");
    }

    @Override
    Component title() {
        return tk.translate("title");
    }

    @Override
    boolean typing() {
        return nameField != null && nameField.isFocused();
    }

    @Override
    boolean escape() {
        if (renaming) {
            renaming = false;
            if (nameField != null) nameField.setFocus(false);
            say("rename.cancelled");
            return true;
        }
        if (sub != SUB_NONE) {
            sub = SUB_NONE;
            return true;
        }
        return false;
    }

    // ------------------------------------------------------------------ state

    String set(String k) {
        JsonObject o = s.has("set") && s.get("set").isJsonObject() ? s.getAsJsonObject("set") : new JsonObject();
        return o.has(k) ? o.get(k).getAsString() : CompanionSettings.DEFAULT.values().getOrDefault(k, "");
    }

    int setI(String k) {
        try {
            return Integer.parseInt(set(k));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    boolean setB(String k) {
        return set(k).equals("true");
    }

    List<String> setList(String k) {
        List<String> out = new ArrayList<>();
        for (String id : set(k).split(",")) if (!id.isEmpty()) out.add(id);
        return out;
    }

    private void putLocal(String k, String v) {
        if (!s.has("set") || !s.get("set").isJsonObject()) s.add("set", new JsonObject());
        s.getAsJsonObject("set").addProperty(k, v);
    }

    /** The settings as the screen shows them now (for Copy). */
    CompanionSettings settingsNow() {
        Map<String, String> m = new java.util.HashMap<>();
        if (s.has("set") && s.get("set").isJsonObject())
            for (Map.Entry<String, JsonElement> en : s.getAsJsonObject("set").entrySet()) m.put(en.getKey(), en.getValue().getAsString());
        return CompanionSettings.load(m);
    }

    CompanionRules.Role role() {
        return CompanionRules.Role.fromId(str("role"));
    }

    int tier() {
        return CompanionRules.clampTier(i("tier"));
    }

    float hp() {
        return s.has("hp") ? s.get("hp").getAsFloat() : 0F;
    }

    float maxHp() {
        return s.has("maxhp") ? Math.max(1F, s.get("maxhp").getAsFloat()) : 1F;
    }

    Component tierName() {
        return Component.translatable("tooltip.draconicascension.crystal_companion.tier." + CompanionRules.tierName(tier()));
    }

    Component roleName(CompanionRules.Role r) {
        return tk.translate("role." + r.id);
    }

    /** A setting changed here: the local copy at once, then the server. */
    void setValue(String k, String v) {
        if (!ready()) return;
        putLocal(k, v);
        JsonObject m = new JsonObject();
        m.addProperty("k", k);
        m.addProperty("v", v);
        send("set", m);
    }

    void flip(String k) {
        boolean on = !setB(k);
        setValue(k, Boolean.toString(on));
        say(tk.translate("msg.switched", tk.translate("set." + k), onOff(on)));
    }

    void action(String a, String v) {
        if (!ready()) return;
        JsonObject m = new JsonObject();
        if (v != null) m.addProperty("v", v);
        send(a, m);
    }

    /** The crystal colour's mode: 0 the tier's own, 1 a colour (a dye or any colour), 2 rainbow. */
    int colourMode() {
        if (setB(CompanionSettings.RAINBOW)) return 2;
        return setI(CompanionSettings.RGB) >= 0 || i("dye") >= 0 ? 1 : 0;
    }

    /** The crystals' colour now (RGB), for the accents: the picked one, the rainbow, the dye's or the tier's. */
    int accent() {
        if (setB(CompanionSettings.RAINBOW)) return CompanionSettings.rainbowAt(dev.restjack.draconicascension.ui.ScreenClock.millis() / 50F);
        int rgb = setI(CompanionSettings.RGB);
        if (rgb >= 0) return rgb;
        int dye = i("dye");
        if (dye >= 0 && dye < 16) return DyeColor.byId(dye).getTextureDiffuseColor() & 0xFFFFFF;
        return TIER_CRYSTAL[tier()];
    }

    /** The middle shade of each tier's crystals (the creature's texture). */
    static final int[] TIER_CRYSTAL = {0x7E74EC, 0xCE4EDE, 0xF0A01E, 0xD02428};

    // ------------------------------------------------------------------ build

    @Override
    void build(GuiElement<?> root) {
        // left: the health bar, the name and tier, the 3D view and the little card
        place(new HealthBar(root), root, 5, TAB_Y, 12, STATUS_Y - 4 - TAB_Y);
        GuiText name = label(root, this::nameLine, Align.LEFT);
        place(name, root, LX, TAB_Y + 2, LW - 16, 9);
        name.setEnabled(() -> !renaming).setTooltip(() -> List.of(tk.translate("name"), tk.translate("name.info").withStyle(ChatFormatting.GRAY)));
        var tf = FlatButton.field(tk, root, () -> tk.translate("name.hint"));
        place(tf.container(), root, LX, TAB_Y, LW - 16, 13);
        tf.container().setEnabled(() -> renaming);
        tf.container().setTooltip(() -> List.of(tk.translate("name"), tk.translate("name.type").withStyle(ChatFormatting.GRAY)));
        nameField = tf.field().setMaxLength(CompanionScreen.NAME_MAX).setEnterPressed(this::rename);
        nameField.setTextState(TextState.create(() -> nameText, v -> nameText = v));
        place(iconButton(root, UiIcons.RENAME.sprite(), this::startRename, () -> List.of(tk.translate("rename"),
                tk.translate("rename.info").withStyle(ChatFormatting.GRAY))), root, LX + LW - 14, TAB_Y, 14, 13);
        place(new GuiText(root, () -> tierName().copy().withColor(TierColours.text(tier(), com.brandon3055.brandonscore.BCConfig.darkMode) & 0xFFFFFF))
                .setShadow(false).setAlignment(Align.LEFT).setTrim(true)
                .setTooltip(() -> List.of(tk.translate("tier"), tk.translate("tier.info").withStyle(ChatFormatting.GRAY))), root, LX, TAB_Y + 14, LW, 9);
        preview = place(new CompanionPreview(root, this), root, LX, VIEW_Y, LW, VIEW_H);
        GuiElement<?> card = new Card(root, () -> "");
        place(card, root, LX, CARD_Y, LW, STATUS_Y - 4 - CARD_Y);
        place(StatRows.create(card, this::sideRows), card, 4, 4, LW - 8, StatRows.height(3));

        // right: the tabs and their pages
        int x = RX;
        for (int k = 0; k < TABS.length; k++) {
            int t = k;
            int w = UiFont.current().width(tk.translate("tab." + TABS[k])) + 10;
            GuiButton b = FlatButton.tab(root, () -> tk.translate("tab." + TABS[t]), () -> 0xFF000000 | accent()).onPress(() -> pickTab(t))
                    .setToggleMode(() -> tab == t)
                    .setTooltip(() -> List.of(tk.translate("tab." + TABS[t]), tk.translate("tab." + TABS[t] + ".info").withStyle(ChatFormatting.GRAY)));
            place(b, root, x, TAB_Y, w, 15);
            x += w + 2;
        }
        rolePage(page(root, ROLE));
        behaviourPage(page(root, BEHAVIOUR));
        lookPage(page(root, LOOK));
        infoPage(page(root, INFO));
        statusBox(root, 5, STATUS_Y, W - 10, this::summary, this::secondLine);
    }

    private GuiElement<?> page(GuiElement<?> root, int t) {
        GuiElement<?> page = new GuiElement<>(root);
        place(page, root, RX, PAGE_Y, RW, PAGE_H);
        page.setEnabled(() -> tab == t);
        return page;
    }

    private void pickTab(int t) {
        tab = t;
        sub = SUB_NONE;
    }

    private Component nameLine() {
        String n = str("name");
        return n.isEmpty() ? tk.translate("no_name") : Component.literal(n);
    }

    private void startRename() {
        if (!ready()) return;
        renaming = true;
        nameText = str("name");
        nameField.setFocus(true);
        say("rename.typing");
    }

    private void rename() {
        renaming = false;
        nameField.setFocus(false);
        String n = CompanionScreen.cleanName(nameText);
        s.addProperty("name", n);
        action("rename", n);
        say(n.isEmpty() ? tk.translate("msg.rename.cleared") : tk.translate("msg.rename.done", n));
    }

    private List<StatRows.Row> sideRows() {
        long ls = l("ls");
        Component stand = ls < 0 ? tk.translate("ls.none") : ls == 0 ? tk.translate("ls.ready").withStyle(good(true))
                : tk.translate("ls.wait", dev.restjack.draconicascension.ui.NumberFormat.durationTicks(ls));
        Component pouch = i("pslots") <= 0 ? tk.translate("pouch.none") : tk.translate("pouch.used", i("pused"), i("pslots"));
        return List.of(StatRows.row(tk.translate("row.health"), tk.translate("health.value", fmt(hp()), fmt(maxHp()))),
                StatRows.row(tk.translate("row.last_stand"), stand),
                StatRows.row(tk.translate("row.pouch"), pouch));
    }

    static String fmt(float v) {
        return v == Math.floor(v) ? Integer.toString((int) v) : String.format(java.util.Locale.ROOT, "%.1f", v);
    }

    // ------------------------------------------------------------------ Role tab

    private void rolePage(GuiElement<?> page) {
        CompanionRules.Role[] roles = CompanionRules.Role.values();
        int tw = (RW - 2 * (roles.length - 1)) / roles.length;
        for (int k = 0; k < roles.length; k++) {
            CompanionRules.Role r = roles[k];
            String icon = ROLE_ICONS[k];
            GuiButton b = FlatButton.icon(page, icon(() -> icon)).setToggleMode(() -> role() == r).onPress(() -> pickRole(r))
                    .setTooltip(() -> List.of(roleName(r), tk.translate("role." + r.id + ".info").withStyle(ChatFormatting.GRAY),
                            tk.translate("role.item." + r.id).withStyle(ChatFormatting.DARK_GRAY)));
            place(b, page, k * (tw + 2), 0, tw, 22);
        }
        int cy = 26, ch = PAGE_H - cy;
        // Follow
        GuiElement<?> follow = roleCard(page, cy, ch, CompanionRules.Role.FOLLOW);
        stepRow(follow, ROW_TOP, CompanionSettings.STAY, () -> setI(CompanionSettings.STAY), CompanionSettings.STAY_MIN, CompanionSettings.STAY_MAX,
                v -> tk.translate("blocks", v));
        // Fighter
        GuiElement<?> fighter = roleCard(page, cy, ch, CompanionRules.Role.FIGHTER);
        switchRow(fighter, ROW_TOP, CompanionSettings.DEFEND);
        switchRow(fighter, ROW_TOP + ROW_H, CompanionSettings.ASSIST);
        switchRow(fighter, ROW_TOP + 2 * ROW_H, CompanionSettings.HOSTILES);
        switchRow(fighter, ROW_TOP + 3 * ROW_H, CompanionSettings.RETREAT);
        // Guard
        GuiElement<?> guard = roleCard(page, cy, ch, CompanionRules.Role.GUARD);
        radiusRow(guard, ROW_TOP, CompanionSettings.GUARD_RADIUS, "gr", "gmax");
        buttonRow(guard, ROW_TOP + ROW_H, "spot", () -> tk.translate("spot.value"), () -> tk.translate("spot.button"), () -> {
            action("spot", null);
            say("spot.done");
        });
        switchRow(guard, ROW_TOP + 2 * ROW_H, CompanionSettings.AREA);
        // Farmer
        GuiElement<?> farmer = roleCard(page, cy, ch, CompanionRules.Role.FARMER);
        radiusRow(farmer, ROW_TOP, CompanionSettings.WORK_RADIUS, "wr", "wmax");
        buttonRow(farmer, ROW_TOP + ROW_H, "crops", this::cropsValue, () -> tk.translate("choose"), () -> {
            sub = SUB_CROPS;
            say("crops.open");
        });
        switchRow(farmer, ROW_TOP + 2 * ROW_H, CompanionSettings.REPLANT);
        switchRow(farmer, ROW_TOP + 3 * ROW_H, CompanionSettings.BONEMEAL);
        chestRow(farmer, ROW_TOP + 4 * ROW_H);
        switchRow(farmer, ROW_TOP + 5 * ROW_H, CompanionSettings.AREA);
        // Collector
        GuiElement<?> collector = roleCard(page, cy, ch, CompanionRules.Role.COLLECTOR);
        radiusRow(collector, ROW_TOP, CompanionSettings.WORK_RADIUS, "wr", "wmax");
        switchRow(collector, ROW_TOP + ROW_H, CompanionSettings.XP);
        rowLabel(collector, ROW_TOP + 2 * ROW_H, CompanionSettings.FILTER_MODE);
        List<Supplier<Component>> modes = List.of(() -> tk.translate("filter.0"), () -> tk.translate("filter.1"), () -> tk.translate("filter.2"));
        SegmentStrip strip = new SegmentStrip(collector, modes, () -> setI(CompanionSettings.FILTER_MODE), m -> {
            setValue(CompanionSettings.FILTER_MODE, Integer.toString(m));
            say(tk.translate("msg.filter", tk.translate("filter." + m)));
        }, k -> List.of(tk.translate("filter." + k), tk.translate("filter." + k + ".info").withStyle(ChatFormatting.GRAY)));
        int sw = SegmentStrip.width(UiFont.current(), modes);
        place(strip, collector, RW - 6 - sw, ROW_TOP + 2 * ROW_H + 2, sw, 12);
        buttonRow(collector, ROW_TOP + 3 * ROW_H, "items", this::filterValue, () -> tk.translate("choose"), () -> {
            sub = SUB_FILTER;
            say("items.open");
        });
        chestRow(collector, ROW_TOP + 4 * ROW_H);
        switchRow(collector, ROW_TOP + 5 * ROW_H, CompanionSettings.AREA);

        // the crop list and the item filter, in place of the card
        GuiElement<?> crops = new Card(page, () -> tk.translate("crops.title").getString());
        place(crops, page, 0, cy, RW, ch);
        crops.setEnabled(() -> sub == SUB_CROPS && role() == CompanionRules.Role.FARMER);
        place(iconButton(crops, UiIcons.BACK.sprite(), () -> sub = SUB_NONE, () -> List.of(tk.translate("back"), tk.translate("back.info").withStyle(ChatFormatting.GRAY))),
                crops, RW - 18, 2, 14, 12);
        place(new ItemGrid(crops, true), crops, 6, ROW_TOP + 2, ItemGrid.W, ItemGrid.H);
        place(label(crops, () -> tk.translate(arr("crops").isEmpty() ? "crops.none" : "crops.hint"), Align.LEFT).setTrim(false).setWrap(true)
                .setTextColour(ListColours::dim), crops, 6, ROW_TOP + ItemGrid.H + 6, RW - 12, 40);

        GuiElement<?> filter = new Card(page, () -> tk.translate("items.title").getString());
        place(filter, page, 0, cy, RW, ch);
        filter.setEnabled(() -> sub == SUB_FILTER && role() == CompanionRules.Role.COLLECTOR);
        place(iconButton(filter, UiIcons.BACK.sprite(), () -> sub = SUB_NONE, () -> List.of(tk.translate("back"), tk.translate("back.info").withStyle(ChatFormatting.GRAY))),
                filter, RW - 18, 2, 14, 12);
        place(new ItemGrid(filter, false), filter, 6, ROW_TOP + 2, ItemGrid.W, ItemGrid.H);
        int by = ROW_TOP + ItemGrid.H + 6;
        place(iconButton(filter, UiIcons.ADD.sprite(), () -> {
            action("fadd", null);
            say("items.added");
        }, () -> List.of(tk.translate("items.add"), tk.translate("items.add.info").withStyle(ChatFormatting.GRAY))), filter, 6, by, 16, 16);
        place(iconButton(filter, UiIcons.CLEAR.sprite(), () -> {
            if (!ready()) return;
            putLocal(CompanionSettings.FILTER, "");
            action("fclear", null);
            say("items.cleared");
        }, () -> List.of(tk.translate("items.clear"), tk.translate("items.clear.info").withStyle(ChatFormatting.GRAY))), filter, 24, by, 16, 16);
        place(label(filter, () -> tk.translate("items.count", setList(CompanionSettings.FILTER).size(), CompanionSettings.FILTER_MAX), Align.LEFT)
                .setTextColour(ListColours::dim), filter, 44, by + 4, RW - 50, 9);
    }

    /** A role's settings card, shown while that role is picked and no small list is open. */
    private GuiElement<?> roleCard(GuiElement<?> page, int y, int h, CompanionRules.Role r) {
        GuiElement<?> card = new Card(page, () -> roleName(r).getString());
        place(card, page, 0, y, RW, h);
        card.setEnabled(() -> role() == r && sub == SUB_NONE);
        return card;
    }

    private void pickRole(CompanionRules.Role r) {
        if (!ready()) return;
        if (role() == r) {
            say(tk.translate("msg.role.same", roleName(r)));
            return;
        }
        if (!r.works()) s.addProperty("role", r.id); // a worker waits for the server: it needs a chest near
        sub = SUB_NONE;
        action("role", r.id);
        say(tk.translate(r.works() ? "msg.role.asked" : "msg.role.set", roleName(r)));
    }

    private Component cropsValue() {
        List<String> off = setList(CompanionSettings.CROPS_OFF);
        if (off.isEmpty()) return tk.translate("crops.all");
        return tk.translate("crops.some", off.size());
    }

    private Component filterValue() {
        int n = setList(CompanionSettings.FILTER).size();
        return n == 0 ? tk.translate("items.empty") : tk.translate("items.n", n);
    }

    // ------------------------------------------------------------------ Behaviour tab

    private void behaviourPage(GuiElement<?> page) {
        GuiElement<?> tp = new Card(page, () -> tk.translate("card.teleport").getString());
        place(tp, page, 0, 0, RW, ROW_TOP + 2 * ROW_H + 4);
        switchRow(tp, ROW_TOP, CompanionSettings.TELEPORT);
        GuiElement<?> from = stepRow(tp, ROW_TOP + ROW_H, CompanionSettings.TELEPORT_FROM, () -> setI(CompanionSettings.TELEPORT_FROM),
                CompanionSettings.TELEPORT_MIN, CompanionSettings.TELEPORT_MAX, v -> tk.translate("blocks", v));
        from.setEnabled(() -> setB(CompanionSettings.TELEPORT));

        int y = ROW_TOP + 2 * ROW_H + 8;
        GuiElement<?> hurt = new Card(page, () -> tk.translate("card.hurt").getString());
        place(hurt, page, 0, y, RW, 70);
        CompanionSettings.HurtBy[] who = CompanionSettings.HurtBy.values();
        List<Supplier<Component>> words = new ArrayList<>();
        for (CompanionSettings.HurtBy h : who) words.add(() -> tk.translate("hurt." + h.id));
        SegmentStrip strip = new SegmentStrip(hurt, words, () -> hurtIndex(), k -> {
            putLocal(CompanionSettings.HURT, who[k].id);
            setValue(CompanionSettings.HURT, who[k].id);
            say(tk.translate("msg.hurt", tk.translate("hurt." + who[k].id)));
        }, k -> List.of(tk.translate("hurt." + who[k].id), tk.translate("hurt." + who[k].id + ".info").withStyle(ChatFormatting.GRAY)));
        int sw = SegmentStrip.width(UiFont.current(), words);
        place(strip, hurt, 6, ROW_TOP + 2, Math.min(RW - 12, sw), 12);
        place(label(hurt, () -> tk.translate("hurt.mobs"), Align.LEFT).setTextColour(ListColours::dim), hurt, 6, ROW_TOP + 18, RW - 12, 9);
        place(label(hurt, () -> b("pvp") ? Component.empty() : tk.translate("hurt.no_pvp"), Align.LEFT).setTrim(false).setWrap(true)
                .setTextColour(ListColours::dim), hurt, 6, ROW_TOP + 30, RW - 12, 20);
    }

    private int hurtIndex() {
        CompanionSettings.HurtBy h = CompanionSettings.HurtBy.fromId(set(CompanionSettings.HURT));
        return (h == null ? CompanionSettings.HurtBy.ANYONE : h).ordinal();
    }

    // ------------------------------------------------------------------ Look tab

    private void lookPage(GuiElement<?> page) {
        GuiElement<?> colour = new Card(page, () -> tk.translate("card.crystals").getString());
        int ch = ROW_TOP + 14 + ColourStrip.HEIGHT + 4 + 26;
        place(colour, page, 0, 0, RW, ch);
        List<Supplier<Component>> modes = List.of(() -> tk.translate("colour.tier"), () -> tk.translate("colour.colour"), () -> tk.translate("colour.rainbow"));
        SegmentStrip strip = new SegmentStrip(colour, modes, this::colourMode, this::pickMode,
                k -> List.of(modes.get(k).get(), tk.translate("colour." + new String[]{"tier", "colour", "rainbow"}[k] + ".info").withStyle(ChatFormatting.GRAY)));
        int sw = SegmentStrip.width(UiFont.current(), modes);
        place(strip, colour, 6, ROW_TOP, Math.min(RW - 12, sw), 12);
        int[] order = new int[16];
        for (int k = 0; k < 16; k++) order[k] = k;
        ColourStrip dyes = new ColourStrip(colour, order, id -> DyeColor.byId(id).getTextureDiffuseColor() & 0xFFFFFF,
                () -> colourMode() == 1 && setI(CompanionSettings.RGB) < 0 ? i("dye") : -1, id -> false, id -> false, this::pickDye,
                id -> List.of(Component.translatable("color.minecraft." + DyeColor.byId(id).getSerializedName()),
                        tk.translate("colour.dye.info").withStyle(ChatFormatting.GRAY)));
        place(dyes, colour, 6, ROW_TOP + 16, ColourStrip.WIDTH, ColourStrip.HEIGHT);
        int py = ROW_TOP + 16 + ColourStrip.HEIGHT + 4;
        place(label(colour, () -> tk.translate("colour.any"), Align.LEFT), colour, 6, py + 2, 50, 9);
        HuePicker hue = new HuePicker(colour, this::pickRgb);
        place(hue, colour, 58, py, RW - 64 - 14, 20);
        place(new Swatch(colour, () -> colourMode() == 1 && setI(CompanionSettings.RGB) >= 0 ? setI(CompanionSettings.RGB) : accent()),
                colour, RW - 18, py + 4, 12, 12);

        GuiElement<?> look = new Card(page, () -> tk.translate("card.look").getString());
        place(look, page, 0, ch + 4, RW, PAGE_H - ch - 4);
        pillRow(look, ROW_TOP, CompanionSettings.GLOW, new String[]{"off", "50", "100"});
        pillRow(look, ROW_TOP + ROW_H, CompanionSettings.SOUND, new String[]{"off", "20", "50", "100"});
        switchRow(look, ROW_TOP + 2 * ROW_H, CompanionSettings.COLLAR);
        switchRow(look, ROW_TOP + 3 * ROW_H, CompanionSettings.NAME_TAG);
    }

    private void pickMode(int m) {
        if (!ready()) return;
        JsonObject msg = new JsonObject();
        switch (m) {
            case 0 -> {
                msg.addProperty("m", "tier");
                s.addProperty("dye", -1);
                putLocal(CompanionSettings.RGB, "-1");
                putLocal(CompanionSettings.RAINBOW, "false");
            }
            case 1 -> {
                int rgb = setI(CompanionSettings.RGB);
                if (rgb < 0 && i("dye") < 0) rgb = DyeColor.PURPLE.getTextureDiffuseColor() & 0xFFFFFF;
                if (rgb >= 0) {
                    msg.addProperty("m", "rgb");
                    msg.addProperty("v", rgb);
                    putLocal(CompanionSettings.RGB, Integer.toString(rgb));
                } else {
                    msg.addProperty("m", "dye");
                    msg.addProperty("v", i("dye"));
                }
                putLocal(CompanionSettings.RAINBOW, "false");
            }
            default -> {
                msg.addProperty("m", "rainbow");
                putLocal(CompanionSettings.RAINBOW, "true");
            }
        }
        send("colour", msg);
        say(tk.translate("msg.colour." + new String[]{"tier", "colour", "rainbow"}[Math.max(0, Math.min(2, m))]));
    }

    private void pickDye(int id) {
        if (!ready()) return;
        UiSounds.Client.click();
        s.addProperty("dye", id);
        putLocal(CompanionSettings.RGB, "-1");
        putLocal(CompanionSettings.RAINBOW, "false");
        JsonObject msg = new JsonObject();
        msg.addProperty("m", "dye");
        msg.addProperty("v", id);
        send("colour", msg);
        say(tk.translate("msg.colour.dye", Component.translatable("color.minecraft." + DyeColor.byId(id).getSerializedName())));
    }

    /** Any colour, from the hue picker: sent when the mouse lets go (the local copy follows the drag). */
    private void pickRgb(int rgb, boolean done) {
        if (!loaded) return;
        putLocal(CompanionSettings.RGB, Integer.toString(rgb));
        putLocal(CompanionSettings.RAINBOW, "false");
        if (!done) return;
        JsonObject msg = new JsonObject();
        msg.addProperty("m", "rgb");
        msg.addProperty("v", rgb);
        send("colour", msg);
        say(tk.translate("msg.colour.rgb", String.format(java.util.Locale.ROOT, "#%06X", rgb)));
    }

    // ------------------------------------------------------------------ Info tab

    private void infoPage(GuiElement<?> page) {
        GuiElement<?> nums = new Card(page, () -> tk.translate("card.numbers").getString());
        int h = ROW_TOP + StatRows.height(5) + 22;
        place(nums, page, 0, 0, RW, h);
        place(StatRows.create(nums, this::infoRows), nums, 6, ROW_TOP, RW - 12, StatRows.height(5));
        GuiButton take = FlatButton.create(nums, () -> tk.translate("pouch.take")).onPress(() -> {
            action("take", null);
            say("pouch.taken");
        }).setTooltip(() -> List.of(tk.translate("pouch.take"), tk.translate("pouch.take.info").withStyle(ChatFormatting.GRAY)));
        int tw = UiFont.current().width(tk.translate("pouch.take")) + 12;
        place(take, nums, RW - 6 - tw, ROW_TOP + StatRows.height(5) + 4, tw, 14);
        take.setEnabled(() -> i("pitems") > 0);

        GuiElement<?> next = new Card(page, () -> tk.translate("card.next").getString());
        place(next, page, 0, h + 4, RW, PAGE_H - h - 4);
        place(StatRows.create(next, this::nextRows), next, 6, ROW_TOP, RW - 12, StatRows.height(3));
    }

    private List<StatRows.Row> infoRows() {
        CompanionRules.Role r = role();
        return List.of(StatRows.row(tk.translate("row.bite"), r.fights() ? tk.translate("bite.value", s.has("bite") ? s.get("bite").getAsString() : "?",
                        tk.translate("bite." + CompanionRules.stats(tier()).bite().name().toLowerCase(java.util.Locale.ROOT))) : tk.translate("bite.none")),
                StatRows.row(tk.translate("row.work"), tk.translate("blocks", i("wr"))),
                StatRows.row(tk.translate("row.guard"), tk.translate("blocks", i("gr"))),
                StatRows.row(tk.translate("row.xp"), Component.literal(Integer.toString(i("xp")))),
                StatRows.row(tk.translate("row.pouch"), i("pslots") <= 0 ? tk.translate("pouch.none")
                        : tk.translate("pouch.items", i("pitems"), i("pused"), i("pslots"))));
    }

    private List<StatRows.Row> nextRows() {
        int next = i("next");
        if (next < 0) return List.of(StatRows.row(tk.translate("row.next"), tk.translate("next.top")));
        CompanionRules.TierStats st = CompanionRules.stats(next);
        Component name = Component.translatable("tooltip.draconicascension.crystal_companion.tier." + CompanionRules.tierName(next))
                .withColor(TierColours.text(next, com.brandon3055.brandonscore.BCConfig.darkMode) & 0xFFFFFF);
        return List.of(StatRows.row(tk.translate("row.next"), name),
                StatRows.row(tk.translate("row.needs"), CompanionUpgrade.materialName(next)),
                StatRows.row(tk.translate("row.gives"), tk.translate("next.gives", fmt(st.health()),
                        fmt((float) (Math.round(CompanionRules.damage(CompanionRules.BASE_DAMAGE, next) * 10) / 10.0)))));
    }

    // ------------------------------------------------------------------ rows

    private GuiText rowLabel(GuiElement<?> card, int y, String key) {
        GuiText t = label(card, () -> tk.translate("set." + key), Align.LEFT);
        t.setTooltip(() -> List.of(tk.translate("set." + key), tk.translate("set." + key + ".info").withStyle(ChatFormatting.GRAY)));
        place(t, card, 6, y + 4, RW - 70, 9);
        return t;
    }

    /** An on / off setting: its name and a switch. */
    private void switchRow(GuiElement<?> card, int y, String key) {
        rowLabel(card, y, key);
        GuiButton b = FlatButton.switchButton(card).setToggleMode(() -> setB(key)).onPress(() -> flip(key))
                .setTooltip(toggleTip(key));
        place(b, card, RW - 6 - FlatButton.SWITCH_W, y + 3, FlatButton.SWITCH_W, FlatButton.SWITCH_H);
    }

    Supplier<List<Component>> toggleTip(String key) {
        return () -> List.of(tk.translate("set." + key), onOff(setB(key)), tk.translate("set." + key + ".info").withStyle(ChatFormatting.GRAY));
    }

    /** A number: its name, then minus, the value and plus (Shift: 4 at a time). Returns the row, so it can be hidden. */
    private GuiElement<?> stepRow(GuiElement<?> card, int y, String key, IntSupplier value, int min, int max, java.util.function.IntFunction<Component> shown) {
        GuiElement<?> row = new GuiElement<>(card);
        place(row, card, 0, y, RW, ROW_H);
        rowLabel(row, 0, key);
        IntConsumer step = d -> {
            int v = Math.max(min, Math.min(max, value.getAsInt() + d * (shift() ? 4 : 1)));
            if (v == value.getAsInt()) {
                say(tk.translate(d < 0 ? "msg.at_min" : "msg.at_max", shown.apply(v)));
                return;
            }
            setValue(key, Integer.toString(v));
            say(tk.translate("msg.value", tk.translate("set." + key), shown.apply(v)));
        };
        stepper(row, key, value, step, shown);
        return row;
    }

    private void stepper(GuiElement<?> row, String key, IntSupplier value, IntConsumer step, java.util.function.IntFunction<Component> shown) {
        Supplier<List<Component>> tip = () -> withHints(List.of(tk.translate("set." + key), shown.apply(value.getAsInt()).copy().withStyle(value()),
                tk.translate("set." + key + ".info").withStyle(ChatFormatting.GRAY)),
                dev.restjack.draconicascension.ui.KeyHints.of().click(dev.restjack.draconicascension.ui.KeyHints.STEPS, 1)
                        .shiftClick(dev.restjack.draconicascension.ui.KeyHints.STEPS, 4));
        int vw = 46;
        place(iconButton(row, UiIcons.MINUS.sprite(), () -> step.accept(-1), tip), row, RW - 6 - 12 - vw - 12, 2, 12, 12);
        place(new GuiText(row, () -> shown.apply(value.getAsInt())).setTextColour(() -> FlatButton.text(true)).setShadow(false)
                .setAlignment(Align.CENTER).setTrim(true).setTooltip(tip), row, RW - 6 - 12 - vw, 4, vw, 9);
        place(iconButton(row, UiIcons.PLUS.sprite(), () -> step.accept(1), tip), row, RW - 6 - 12, 2, 12, 12);
    }

    /** A radius: the server's own until changed; never above the server's ({@code maxKey} in the state). */
    private void radiusRow(GuiElement<?> card, int y, String key, String inUse, String maxKey) {
        GuiElement<?> row = new GuiElement<>(card);
        place(row, card, 0, y, RW, ROW_H);
        rowLabel(row, 0, key);
        IntSupplier value = () -> i(inUse);
        IntConsumer step = d -> {
            int max = Math.max(CompanionSettings.RADIUS_MIN, i(maxKey));
            int v = Math.max(CompanionSettings.RADIUS_MIN, Math.min(max, value.getAsInt() + d * (shift() ? 4 : 1)));
            if (v == value.getAsInt()) {
                say(tk.translate(d < 0 ? "msg.at_min" : "msg.radius_max", tk.translate("blocks", v)));
                return;
            }
            s.addProperty(inUse, v);
            setValue(key, Integer.toString(v));
            say(tk.translate("msg.value", tk.translate("set." + key), tk.translate("blocks", v)));
        };
        stepper(row, key, value, step, v -> tk.translate("blocks", v));
    }

    /** A setting picked from a few words (a pill), named on the left. */
    private void pillRow(GuiElement<?> card, int y, String key, String[] words) {
        rowLabel(card, y, key);
        List<Supplier<Component>> w = new ArrayList<>();
        for (String word : words) w.add(() -> tk.translate("pct." + word));
        SegmentStrip strip = new SegmentStrip(card, w, () -> setI(key), k -> {
            setValue(key, Integer.toString(k));
            say(tk.translate("msg.value", tk.translate("set." + key), tk.translate("pct." + words[k])));
        }, k -> List.of(tk.translate("set." + key), tk.translate("pct." + words[k]), tk.translate("set." + key + ".info").withStyle(ChatFormatting.GRAY)));
        int sw = SegmentStrip.width(UiFont.current(), w);
        place(strip, card, RW - 6 - sw, y + 2, sw, 12);
    }

    /** A value with a button on the right (Guard spot: Set here; Crops: Choose). */
    private void buttonRow(GuiElement<?> card, int y, String key, Supplier<Component> value, Supplier<Component> button, Runnable click) {
        GuiText t = label(card, () -> tk.translate("set." + key + ".row", value.get()), Align.LEFT);
        t.setTooltip(() -> List.of(tk.translate("set." + key), tk.translate("set." + key + ".info").withStyle(ChatFormatting.GRAY)));
        int bw = UiFont.current().width(button.get()) + 12;
        place(t, card, 6, y + 4, RW - 16 - bw, 9);
        GuiButton b = FlatButton.create(card, button).onPress(click)
                .setTooltip(() -> List.of(button.get(), tk.translate("set." + key + ".button").withStyle(ChatFormatting.GRAY)));
        place(b, card, RW - 6 - bw, y + 1, bw, 14);
    }

    /** A worker's chest: how far it is, and Link (the nearest chest within 4 blocks of the companion). */
    private void chestRow(GuiElement<?> card, int y) {
        buttonRow(card, y, "chest", () -> {
            int d = i("chest");
            return d == -1 ? tk.translate("chest.none") : d == -2 ? tk.translate("chest.other") : tk.translate("chest.away", d);
        }, () -> tk.translate("chest.link"), () -> {
            action("link", null);
            say("chest.linking");
        });
    }

    // ------------------------------------------------------------------ side column, Settings, Info

    @Override
    void sideButtons(SideButtons side) {
        side.toggle(UiIcons.Client.getter(UiIcons.PAUSE), () -> b("sit"), () -> List.of(tk.translate(b("sit") ? "sit.stand" : "sit.sit"),
                tk.translate("sit.info").withStyle(ChatFormatting.GRAY)), () -> {
            if (!ready()) return;
            boolean sit = !b("sit");
            s.addProperty("sit", sit);
            action("sit", null);
            say(sit ? "sit.sitting" : "sit.standing");
        });
        side.button(UiIcons.Client.getter(UiIcons.PULL), () -> List.of(tk.translate("call"), tk.translate("call.info").withStyle(ChatFormatting.GRAY)), () -> {
            if (!ready()) return;
            s.addProperty("sit", false);
            action("call", null);
            say("call.done");
        }, null);
        side.button(icon(() -> "hand"), () -> List.of(tk.translate("pick"), tk.translate("pick.info").withStyle(ChatFormatting.GRAY)), () -> {
            if (!ready()) return;
            action("pick", null);
            say("pick.done");
        }, null);
    }

    @Override
    int settingsHeight() {
        return 12 + SidePanel.ROW + 14 + 20;
    }

    @Override
    void settings(GuiElement<?> body) {
        super.settings(body);
        SidePanel.flatHeading(body, 0, 13 + SidePanel.ROW + 2, SETTINGS_W - 10, tk.translate("settings.head"));
        int y = 13 + SidePanel.ROW + 16;
        place(iconButton(body, UiIcons.COPY.sprite(), () -> {
            copied = new JsonObject();
            for (Map.Entry<String, String> en : settingsNow().values().entrySet()) copied.addProperty(en.getKey(), en.getValue());
            say("settings.copied");
        }, () -> List.of(tk.translate("settings.copy"), tk.translate("settings.copy.info").withStyle(ChatFormatting.GRAY))), body, 0, y, 16, 16);
        place(iconButton(body, UiIcons.PASTE.sprite(), () -> {
            if (copied == null) {
                say("settings.nothing");
                return;
            }
            if (!ready()) return;
            JsonObject m = new JsonObject();
            m.add("v", copied.deepCopy());
            send("paste", m);
            say("settings.pasted");
        }, () -> List.of(tk.translate("settings.paste"), tk.translate("settings.paste.info").withStyle(ChatFormatting.GRAY))), body, 18, y, 16, 16);
        place(iconButton(body, UiIcons.RESET.sprite(), () -> {
            if (!ready()) return;
            action("reset", null);
            say("settings.reset_done");
        }, () -> List.of(tk.translate("settings.reset"), tk.translate("settings.reset.info").withStyle(ChatFormatting.GRAY))), body, 36, y, 16, 16);
    }

    @Override
    List<Component> infoTip() {
        return List.of(title(), tk.translate("info.what"), tk.translate("info.open"), tk.translate("info.roles"), tk.translate("info.colour"),
                tk.translate("info.saved"));
    }

    @Override
    boolean hasInfoStats() {
        return true;
    }

    @Override
    List<StatRows.Row> infoStats() {
        return List.of(StatRows.row(tk.translate("row.tier"), tierName()),
                StatRows.row(tk.translate("row.reach"), tk.translate("blocks", (int) CompanionScreen.REACH)));
    }

    // ------------------------------------------------------------------ status

    private Component summary() {
        StatusState st = StatusState.of(str("st"), StatusState.WORKING);
        String key = str("sk");
        if (key.isEmpty()) return StatusBox.paint(tk.translate("doing.unknown"), StatusState.WAITING);
        String arg = str("sa");
        return StatusBox.paint(arg.isEmpty() ? Component.translatable(key) : Component.translatable(key, arg), st);
    }

    private Component secondLine() {
        if (b("sit")) return StatusBox.detail(tk.translate("second.sitting"));
        return StatusBox.detail(tk.translate("second", roleName(role()), tierName()));
    }

    // ------------------------------------------------------------------ parts

    /** A flat card with its heading. */
    private static final class Card extends GuiElement<Card> implements BackgroundRender {
        private final Supplier<String> title;

        Card(@NotNull GuiParent<?> parent, Supplier<String> title) {
            super(parent);
            this.title = title;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            FlatButton.card(r, xMin(), yMin(), xSize(), ySize(), title.get());
        }
    }

    /** A colour square. */
    private static final class Swatch extends GuiElement<Swatch> implements BackgroundRender {
        private final IntSupplier rgb;

        Swatch(@NotNull GuiParent<?> parent, IntSupplier rgb) {
            super(parent);
            this.rgb = rgb;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            FlatButton.swatchBox(r, xMin(), yMin(), xSize(), rgb.getAsInt());
        }
    }

    /**
     * The health bar on the left (the "animated bar" other DA screens have for energy): a sunken track filled from the
     * bottom in red, with slow bands running up it, a white line at the top of the fill. Still when the client's
     * Distortion Effects are off.
     */
    private final class HealthBar extends GuiElement<HealthBar> implements BackgroundRender {
        HealthBar(@NotNull GuiParent<?> parent) {
            super(parent);
            setTooltip(() -> List.of(tk.translate("row.health"), tk.translate("health.value", fmt(hp()), fmt(maxHp())).withStyle(value()),
                    tk.translate("health.info").withStyle(ChatFormatting.GRAY)));
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize(), h = ySize();
            FlatButton.track(r, x, y, w, h);
            double inner = h - 4;
            double fill = Math.max(0, Math.min(1, hp() / maxHp())) * inner;
            double top = y + 2 + inner - fill;
            float t = CompanionPreview.calm() ? 0 : dev.restjack.draconicascension.ui.ScreenClock.millis() / 60F;
            for (int row = 0; row < (int) fill; row++) {
                double py = y + 2 + inner - 1 - row;
                double wave = Math.sin((row - t) * 0.21) + Math.sin((row - t * 1.4) * 0.37 + 1.3);
                int c = wave > 1.1 ? 0xFFFF5A44 : wave > 0.2 ? 0xFFD8281C : 0xFF9A140E;
                r.rect(x + 2, py, w - 4, 1, c);
            }
            if (fill > 0) r.rect(x + 2, top, w - 4, 1, 0xFFFFFFFF);
        }
    }

    /**
     * The crop list (a Farmer: the kinds in its field, ticked while it works them; a click leaves one out or takes it
     * back) or the item filter (a Collector: the listed items; a click takes one off). 6 by 3 cells.
     */
    private final class ItemGrid extends GuiElement<ItemGrid> implements BackgroundRender {
        static final int COLS = 6, ROWS = 3, CELL = 20, W = COLS * CELL, H = ROWS * CELL;
        private final boolean crops;
        private double mx = -1, my = -1;

        ItemGrid(@NotNull GuiParent<?> parent, boolean crops) {
            super(parent);
            this.crops = crops;
            setTooltip(this::tip);
        }

        private List<String> ids() {
            if (!crops) return setList(CompanionSettings.FILTER);
            List<String> out = new ArrayList<>();
            for (JsonElement e : arr("crops")) out.add(e.getAsString());
            return out;
        }

        private int at(double x, double y) {
            if (!isMouseOver()) return -1;
            int c = (int) Math.floor((x - xMin()) / CELL), r = (int) Math.floor((y - yMin()) / CELL);
            int k = r * COLS + c;
            return c >= 0 && c < COLS && r >= 0 && r < ROWS && k < ids().size() ? k : -1;
        }

        private ItemStack stack(String id) {
            Identifier rl = Identifier.tryParse(id);
            if (rl == null) return ItemStack.EMPTY;
            if (crops) {
                var block = BuiltInRegistries.BLOCK.getOptional(rl);
                return block.map(b -> new ItemStack(b.asItem())).orElse(ItemStack.EMPTY);
            }
            return BuiltInRegistries.ITEM.getOptional(rl).map(ItemStack::new).orElse(ItemStack.EMPTY);
        }

        private Component name(String id) {
            ItemStack st = stack(id);
            if (!st.isEmpty()) return st.getHoverName();
            Identifier rl = Identifier.tryParse(id);
            if (crops && rl != null && BuiltInRegistries.BLOCK.getOptional(rl).isPresent()) return BuiltInRegistries.BLOCK.getValue(rl).getName();
            return Component.literal(id);
        }

        private List<Component> tip() {
            int k = at(mx, my);
            if (k < 0) return List.of();
            String id = ids().get(k);
            if (!crops) return List.of(name(id), tk.translate("items.cell.info").withStyle(ChatFormatting.GRAY));
            boolean on = !setList(CompanionSettings.CROPS_OFF).contains(id);
            return List.of(name(id), onOff(on), tk.translate("crops.cell.info").withStyle(ChatFormatting.GRAY));
        }

        @Override
        public void mouseMoved(double x, double y) {
            mx = x;
            my = y;
            super.mouseMoved(x, y);
        }

        @Override
        public boolean mouseClicked(double x, double y, int button) {
            int k = at(x, y);
            if (k < 0 || button != 0) return super.mouseClicked(x, y, button);
            if (!ready()) return true;
            UiSounds.Client.click();
            String id = ids().get(k);
            if (crops) {
                List<String> off = CompanionSettings.toggled(setList(CompanionSettings.CROPS_OFF), id);
                putLocal(CompanionSettings.CROPS_OFF, String.join(",", off));
                action("crop", id);
                say(tk.translate(off.contains(id) ? "msg.crop.off" : "msg.crop.on", name(id)));
            } else {
                List<String> list = setList(CompanionSettings.FILTER);
                list.remove(id);
                putLocal(CompanionSettings.FILTER, String.join(",", list));
                action("fdel", id);
                say(tk.translate("msg.item.removed", name(id)));
            }
            return true;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            List<String> ids = ids();
            List<String> off = setList(CompanionSettings.CROPS_OFF);
            int hover = at(mouseX, mouseY);
            for (int k = 0; k < COLS * ROWS; k++) {
                double x = xMin() + (k % COLS) * CELL, y = yMin() + (k / COLS) * CELL;
                FlatButton.slot(r, x, y);
                if (k >= ids.size()) continue;
                boolean on = !crops || !off.contains(ids.get(k));
                if (crops) UiIcons.Client.paint(r, x, y, 18, 18, on, true);
                LiveItemIcon.draw(r, stack(ids.get(k)), x + 1, y + 1);
                if (crops) UiIcons.Client.paint(r, x, y, 18, 18, on, false);
                if (k == hover) r.rect(x + 1, y + 1, 16, 16, 0x40FFFFFF);
            }
        }
    }

    /**
     * Any colour: a hue strip on top and a shade strip under it (from dark through the hue to pale); a click or a drag
     * picks. The picked colour goes to the server when the mouse lets go.
     */
    private final class HuePicker extends GuiElement<HuePicker> implements BackgroundRender {
        private final PickRgb pick;
        private float hue = 0.75F, shade = 0.5F;
        private boolean dragging, onShade;

        HuePicker(@NotNull GuiParent<?> parent, PickRgb pick) {
            super(parent);
            this.pick = pick;
            setTooltip(() -> List.of(tk.translate("colour.any"), tk.translate("colour.any.info").withStyle(ChatFormatting.GRAY)));
        }

        static int colour(float hue, float shade) {
            // shade 0 dark, 0.5 the full hue, 1 pale
            return shade <= 0.5F ? CompanionSettings.hsv(hue, 1F, 0.15F + 1.7F * shade) : CompanionSettings.hsv(hue, 1F - 1.6F * (shade - 0.5F), 1F);
        }

        private void at(double x, double y, boolean done) {
            float f = (float) Math.max(0, Math.min(1, (x - xMin()) / Math.max(1, xSize() - 1)));
            if (onShade) shade = f;
            else hue = f;
            pick.pick(colour(hue, shade), done);
        }

        @Override
        public boolean mouseClicked(double x, double y, int button) {
            if (!isMouseOver() || button != 0) return super.mouseClicked(x, y, button);
            dragging = true;
            onShade = y >= yMin() + ySize() / 2;
            at(x, y, false);
            return true;
        }

        @Override
        public void mouseMoved(double x, double y) {
            if (dragging) at(x, y, false);
            super.mouseMoved(x, y);
        }

        @Override
        public boolean mouseReleased(double x, double y, int button) {
            if (dragging) {
                dragging = false;
                UiSounds.Client.click();
                at(x, y, true);
                return true;
            }
            return super.mouseReleased(x, y, button);
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), w = xSize(), h = ySize() / 2 - 1;
            r.rect(x - 1, y - 1, w + 2, ySize() + 2, ListColours.edge());
            for (int i = 0; i < (int) w; i++) {
                float f = (float) i / Math.max(1, (int) w - 1);
                r.rect(x + i, y, 1, h, 0xFF000000 | CompanionSettings.hsv(f, 1F, 1F));
                r.rect(x + i, y + h + 2, 1, h, 0xFF000000 | colour(hue, f));
            }
            r.rect(x + hue * (w - 1) - 0.5, y, 1, h, 0xFFFFFFFF);
            r.rect(x + shade * (w - 1) - 0.5, y + h + 2, 1, h, 0xFFFFFFFF);
        }
    }

    interface PickRgb {
        void pick(int rgb, boolean done);
    }

    JsonArray arr(String k) {
        return s.has(k) && s.get(k).isJsonArray() ? s.getAsJsonArray(k) : new JsonArray();
    }
}
