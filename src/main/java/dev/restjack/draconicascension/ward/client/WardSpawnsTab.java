package dev.restjack.draconicascension.ward.client;

import com.brandon3055.brandonscore.client.gui.GuiToolkit.Palette;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiElement;
import com.brandon3055.brandonscore.client.gui.modular.elements.GuiList;
import com.brandon3055.brandonscore.client.gui.modular.lib.BackgroundRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.Constraints;
import com.brandon3055.brandonscore.client.gui.modular.lib.GuiRender;
import com.brandon3055.brandonscore.client.gui.modular.lib.TextState;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Axis;
import com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GuiParent;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.ui.FlatButton;
import dev.restjack.draconicascension.ui.ListColours;
import dev.restjack.draconicascension.ui.NumberFormat;
import dev.restjack.draconicascension.ui.SegmentStrip;
import dev.restjack.draconicascension.ward.WardLogic;
import dev.restjack.draconicascension.ward.client.WardView.Wrap;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import org.jetbrains.annotations.NotNull;
import static dev.restjack.draconicascension.gadget.client.GadgetView.good;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.Constraint.*;
import static com.brandon3055.brandonscore.client.gui.modular.lib.geometry.GeoParam.*;

/**
 * The Ward Crystal screen's Spawns page (#667: moved out of {@link WardView}): the mob list with its search, the mob rows
 * and the spawn-egg slot.
 */
final class WardSpawnsTab {
    private final WardView view;

    WardSpawnsTab(WardView view) {
        this.view = view;
    }

    /** #206: mob list rows; the list box is a whole number of them tall. */
    private static final int MOB_ROW = 12, MOB_ROWS = 9;
    /** #280: room the numbers column leaves at the row's right for the scroll bar inside the frame. */
    private static final int MOB_BAR_ROOM = 4;

    void buildSpawns(GuiElement<?> root) {
        GuiElement<?> page = view.page(root, () -> WardView.tab == 1);
        // #211: the filters as worded switches (were four unlabelled icons), the list mode as a strip
        Font font = dev.restjack.draconicascension.ui.UiFont.current();
        String[] keys = {"hostile", "passive", "spawners"};
        int[] flags = {WardLogic.HOSTILE, WardLogic.PASSIVE, WardLogic.SPAWNERS};
        double x = 24;
        for (int i = 0; i < 3; i++) {
            int f = flags[i];
            String k = keys[i], sur = f == WardLogic.PASSIVE ? "+" + view.tu.passivePct() + "%" : null;
            int w = FlatButton.SWITCH_W + 4 + font.width(WardView.tr("spawn." + k));
            view.switchRow(page, x, 36, w, () -> view.has(f), () -> view.toggleOpt(f, k, sur), () -> WardView.tr("spawn." + k), () -> view.optTip(f, k, sur));
            x += w + 6;
        }
        List<Supplier<Component>> modes = List.of(() -> WardView.tr("list.word.0"), () -> WardView.tr("list.word.1"), () -> WardView.tr("list.word.2"));
        int sw = SegmentStrip.width(font, modes);
        SegmentStrip list = new SegmentStrip(page, modes, view::listMode, m -> {
            int d = m - view.listMode();
            if (d != 0) cycleList(d);
        }, m -> List.of(WardView.tr("list"), WardView.tr(ChatFormatting.YELLOW, "list." + m + ".long"), spawnSummary().copy().withStyle(ChatFormatting.GRAY)));
        WardView.place(list, page, 24, 56, sw, 15);

        // the search field heads the name column
        var field = FlatButton.field(WardView.TOOLKIT, page, () -> WardView.tr("search")); // #211: the flat field, its hint readable
        WardView.place(field.container(), page, 24, 74, 120, 14);
        view.search = field.field().setMaxLength(40);
        view.search.setTextState(TextState.create(() -> view.searchText, v -> view.searchText = v));
        field.container().setTooltip(() -> List.of(WardView.tr("search.tip"), WardView.tr(ChatFormatting.GRAY, "search.info1"), WardView.tr(ChatFormatting.GRAY, "search.info2")));

        // #211: the egg slot is a clear flat slot with a "+" and a label that says what to do
        Supplier<List<Component>> eggTip = () -> List.of(WardView.tr("egg"), WardView.tr(ChatFormatting.GRAY, "egg.info1", WardView.str(view.listMode() == WardLogic.LIST_ALLOW ? "allow" : "deny")),
                WardView.tr(ChatFormatting.GRAY, "egg.info2"), WardView.tr(ChatFormatting.GRAY, "egg.info3"));
        double ex = 24 + sw + 8;
        EggSlot slot = WardView.place(new EggSlot(page), page, ex, 54, 18, 18);
        slot.setTooltip(eggTip);
        view.twoLine(page, ex + 22, 54, 293 - ex - 22, () -> WardView.tr("egg.label"), () -> Palette.BG.text()).setTooltip(eggTip);

        view.plain(page, 150, 78, 50, "col.type");
        view.label(page, 210, 78, 72 - MOB_BAR_ROOM, () -> WardView.tr("col.blocked"), () -> Palette.BG.text(), 2);

        GuiElement<?> frame = FlatButton.box(page);
        WardView.place(frame, page, 24, 90, 259, 2 + MOB_ROW * MOB_ROWS); // #206: whole rows, no half row at the bottom
        view.mobList = new GuiList<String>(frame).setDisplayBuilder((parent, id) -> new MobRow(parent, id)).setItemSpacing(0);
        Constraints.bind(view.mobList, frame, 1);
        WardView.place(new Wrap(frame, () -> List.of(WardView.tr("no_match", view.searchText)), ListColours::dim, 9), frame, 4, 6, 250, 18).setEnabled(() -> view.mobList.getList().isEmpty());
        // #280: the flat bar inside the list frame at its right edge (as the Rift Tank's list, #259); it sat 7 px right
        // of the frame, by the side buttons
        var scroll = FlatButton.scrollBar(page, Axis.Y);
        WardView.place(scroll.container(), page, 24 + 259 - 5, 90, 4, 2 + MOB_ROW * MOB_ROWS);
        scroll.slider().setSliderState(view.mobList.scrollState()).setScrollableElement(view.mobList);
    }

    private Component spawnSummary() {
        if (view.listMode() == WardLogic.LIST_ALLOW) {
            int n = view.s.getAsJsonArray("mobs").size();
            return WardView.tr(dev.restjack.draconicascension.ui.Plural.key("sum.allow", n), n);
        }
        String h = WardView.str(view.has(WardLogic.HOSTILE) ? "sum.h_blocked" : "sum.h_allowed"), p = WardView.str(view.has(WardLogic.PASSIVE) ? "sum.p_blocked" : "sum.p_allowed");
        String l = view.listMode() == WardLogic.LIST_DENY ? WardView.str("sum.denied", view.s.getAsJsonArray("mobs").size()) : WardView.str("sum.list_off");
        return Component.literal(h + ", " + p + ", " + l);
    }

    private List<String> allMobs() {
        if (view.allMobs == null) {
            view.allMobs = new ArrayList<>();
            for (EntityType<?> t : BuiltInRegistries.ENTITY_TYPE) {
                if (t.getCategory() == MobCategory.MISC) continue;
                view.allMobs.add(BuiltInRegistries.ENTITY_TYPE.getKey(t).toString());
            }
        }
        return view.allMobs;
    }

    private static int groupOrder(String id) {
        EntityType<?> t = type(id);
        if (t == null) return 9;
        return switch (t.getCategory()) {
            case MONSTER -> 0;
            case AMBIENT -> 1;
            case WATER_CREATURE, WATER_AMBIENT, UNDERGROUND_WATER_CREATURE, AXOLOTLS -> 2;
            default -> 3;
        };
    }

    private static EntityType<?> type(String id) {
        Identifier rl = Identifier.tryParse(id);
        return rl == null ? null : BuiltInRegistries.ENTITY_TYPE.getValue(rl);
    }

    static String typeName(String id) {
        EntityType<?> t = type(id);
        return t == null ? id : t.getDescription().getString();
    }

    private static String groupName(String id) {
        return WardView.str("group." + groupOrder(id));
    }

    private boolean inList(String id) {
        for (JsonElement e : view.s.getAsJsonArray("mobs")) if (e.getAsString().equals(id)) return true;
        return false;
    }

    private double mobRate(String id) {
        for (JsonElement e : view.s.getAsJsonArray("mr")) {
            JsonArray a = e.getAsJsonArray();
            if (a.get(0).getAsString().equals(id)) return a.get(1).getAsInt();
        }
        return 0;
    }

    private boolean blockedHere(String id) {
        EntityType<?> t = type(id);
        if (t == null) return false;
        int g = t.getCategory() == MobCategory.MONSTER ? WardLogic.GROUP_HOSTILE : WardLogic.GROUP_PASSIVE;
        return WardLogic.blocksSpawn(view.opts(), view.listMode(), inList(id), g, WardLogic.REASON_NATURAL, false);
    }

    /** Order: blocked most first, then hostile / ambient / water / passive, then name. Filtered by the search box. */
    void refreshMobList() {
        if (view.mobList == null) return;
        String q = view.searchText.trim().toLowerCase(Locale.ROOT);
        List<String> ids = new ArrayList<>();
        for (String id : allMobs()) if (q.isEmpty() || typeName(id).toLowerCase(Locale.ROOT).contains(q) || id.contains(q)) ids.add(id);
        ids.sort(Comparator.comparingDouble((String id) -> -mobRate(id)).thenComparingInt(WardSpawnsTab::groupOrder).thenComparing(WardSpawnsTab::typeName));
        if (!ids.equals(view.mobList.getList())) {
            view.mobList.getList().clear();
            view.mobList.getList().addAll(ids);
            view.mobList.markDirty();
        }
    }

    private void tickMob(String id) {
        if (!view.editable()) return;
        boolean on = !inList(id);
        JsonArray mobs = view.s.getAsJsonArray("mobs");
        if (on) mobs.add(id);
        else for (int i = 0; i < mobs.size(); i++) if (mobs.get(i).getAsString().equals(id)) mobs.remove(i--);
        if (view.listMode() == WardLogic.LIST_OFF) view.s.addProperty("list", WardLogic.LIST_DENY);
        view.say(on ? "good" : "amber", on ? "msg.mob_added" : "msg.mob_removed", typeName(id), WardView.str(view.listMode() == WardLogic.LIST_ALLOW ? "allow" : "deny"));
        JsonObject m = new JsonObject();
        m.addProperty("id", id);
        m.addProperty("v", on);
        view.send("mob", m);
    }

    private void cycleList(int d) {
        if (!view.editable()) return;
        int v = Math.floorMod(view.listMode() + d, 3);
        view.s.addProperty("list", v);
        view.say("good", "msg.list", WardView.str("list." + v + ".short"));
        JsonObject m = new JsonObject();
        m.addProperty("d", d);
        view.send("list", m);
    }

    private final class MobRow extends GuiElement<MobRow> implements BackgroundRender {
        private final String id;

        MobRow(@NotNull GuiParent<?> parent, String id) {
            super(parent);
            this.id = id;
            constrain(HEIGHT, literal(MOB_ROW));
            setTooltip(() -> List.of(Component.literal(typeName(id)), Component.literal(groupName(id)).withStyle(ChatFormatting.GRAY),
                    blockedHere(id) ? WardView.tr(ChatFormatting.RED, "blocked_here") : WardView.tr(ChatFormatting.GREEN, "allowed_here"),
                    view.listMode() == WardLogic.LIST_OFF ? WardView.tr(ChatFormatting.GRAY, "list_off_tip") : WardView.tr(ChatFormatting.GRAY, inList(id) ? "untick" : "tick")));
            setTooltipDelay(5);
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!isMouseOver() || button != 0) return false;
            WardView.click();
            tickMob(id); // before the first data this only says "loading" (editable())
            return true;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin(), right = xMax();
            if (isMouseOver()) r.rect(x, y, xSize(), ySize(), ListColours.hover());
            boolean ticked = inList(id);
            int mode = view.listMode();
            // #211: the flat tick box (greyed while the list is off); the column head says Allow or Mob
            FlatButton.checkBox(r, x + 3, y + 1.5, 9, ticked, isMouseOver(), mode != WardLogic.LIST_OFF);
            EntityType<?> t = type(id);
            if (t != null) SpawnEggItem.byId(t).ifPresent(h -> r.renderItem(new ItemStack(h.value()), x + 15, y + 2, 8));
            Font font = r.font();
            WardView.drawFit(r, font, typeName(id), x + 26, y + 2, 98, ListColours.text(), 0);
            WardView.drawFit(r, font, groupName(id), x + 126, y + 2, 58, ListColours.dim(), 0);
            double rate = view.running() && blockedHere(id) ? mobRate(id) : 0;
            WardView.drawFit(r, font, rate > 0 ? NumberFormat.decimal(rate) : "—", x + 186, y + 2, right - x - 190 - MOB_BAR_ROOM, rate > 0 ? ListColours.value() : ListColours.dim(), 2);
        }
    }

    private final class EggSlot extends GuiElement<EggSlot> implements BackgroundRender {
        EggSlot(@NotNull GuiParent<?> parent) {
            super(parent);
        }

        @Override
        public boolean mouseClicked(double mx, double my, int button) {
            if (!isMouseOver() || button != 0) return false;
            WardView.click();
            if (!view.editable()) return true;
            var player = Minecraft.getInstance().player;
            EntityType<?> t = player == null ? null : SpawnEggItem.getType(player.getMainHandItem());
            if (t == null) {
                view.say("bad", "msg.no_egg");
                return true;
            }
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(t).toString();
            if (!inList(id)) view.s.getAsJsonArray("mobs").add(id);
            if (view.listMode() == WardLogic.LIST_OFF) view.s.addProperty("list", WardLogic.LIST_DENY);
            view.say("good", "msg.egg", t.getDescription().getString(), WardView.str(view.listMode() == WardLogic.LIST_ALLOW ? "allow" : "deny"));
            view.send("egg");
            return true;
        }

        @Override
        public void renderBackground(GuiRender r, double mouseX, double mouseY, float partialTicks) {
            double x = xMin(), y = yMin();
            FlatButton.slot(r, x, y); // #211: the flat slot
            var player = Minecraft.getInstance().player;
            ItemStack held = player == null ? ItemStack.EMPTY : player.getMainHandItem();
            if (SpawnEggItem.getType(held) != null) r.renderItem(held, x + 1, y + 1, 16);
            else r.drawString("+", x + 9 - r.font().width("+") / 2.0, y + 5, ListColours.dim(), false); // empty: a "+" says it takes something
            if (isMouseOver()) r.rect(x + 1, y + 1, 16, 16, 0x50FFFFFF);
        }
    }
}
