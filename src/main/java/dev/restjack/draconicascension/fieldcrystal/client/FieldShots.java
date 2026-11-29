package dev.restjack.draconicascension.fieldcrystal.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.fieldcrystal.FieldLogic;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.monitor.client.ScreenExport.Shot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.function.Supplier;

/**
 * Dev screen export (see {@link ScreenExport}): the Field Crystal screen on a sample Draconic crystal, one shot per list
 * mode, the emptiest-first sort, a located machine and the Oxygen / Food toggles. State goes in through receive() in the
 * server's FieldCrystalTile.screenState format; the 2 s status line is set by reflection where a shot shows a click.
 */
public final class FieldShots {
    private FieldShots() {}

    private static final BlockPos POS = new BlockPos(212, 70, -88);
    private static final String K = "screen.draconicascension.field_crystal.";
    private static final Class<?> VIEW = view();

    /** Sample machines: description id, registry id, x y z, last second OP, ticked, own max (-1 = default), stored, capacity. */
    private record M(String k, String b, int x, int y, int z, long s, boolean tk, int c, long st, long sm) {}

    private static final List<M> MACHINES = List.of(
            new M("block.draconicevolution.crafting_core", "draconicevolution:crafting_core", 214, 70, -86, 2_560_000, true, -1, 21_400_000, 64_000_000),
            new M("block.draconicevolution.energy_transfuser", "draconicevolution:energy_transfuser", 209, 70, -87, 0, true, -1, 16_000_000, 16_000_000),
            new M("block.draconicevolution.grinder", "draconicevolution:grinder", 215, 71, -90, 160_000, true, 8_000, 310_000, 1_000_000),
            new M("block.draconicevolution.disenchanter", "draconicevolution:disenchanter", 208, 69, -91, 96_000, false, -1, 42_000, 500_000),
            new M("block.draconicevolution.stabilized_spawner", "draconicevolution:stabilized_spawner", 218, 70, -84, 0, false, -1, 0, 250_000),
            new M("block.draconicevolution.celestial_manipulator", "draconicevolution:celestial_manipulator", 206, 72, -82, 0, false, -1, 0, 0));

    public static List<Shot> shots() {
        Supplier<Screen> make = () -> {
            FieldCrystalScreen s = new FieldCrystalScreen(POS);
            s.getModularGui().setGuiTitle(Component.translatable("block.draconicascension.draconic_field_crystal"));
            return s;
        };
        return List.of(
                new Shot("field_crystal_all", make, s -> page(s, FieldLogic.MODE_ALL, 0, false, null)),
                new Shot("field_crystal_allow", make, s -> page(s, FieldLogic.MODE_ALLOW, 0, false, "msg.mode_1")),
                new Shot("field_crystal_deny", make, s -> page(s, FieldLogic.MODE_DENY, 0, false, "msg.mode_2")),
                new Shot("field_crystal_sort_empty", make, s -> page(s, FieldLogic.MODE_ALL, 1, false, "msg.sort_1")),
                new Shot("field_crystal_oxygen_food", make, s -> page(s, FieldLogic.MODE_ALL, 0, true, "msg.food_on")),
                new Shot("field_crystal_locate", make, s -> {
                    page(s, FieldLogic.MODE_ALL, 0, false, null);
                    M m = MACHINES.get(2);
                    BlockPos at = new BlockPos(m.x, m.y, m.z);
                    if (!FieldHighlight.isOn(at)) FieldHighlight.toggle(POS, at); // no world: game time 0, so it stays lit
                    flash(s, Component.translatable(K + "msg.highlight_on", Component.translatable(m.k), m.x + "," + m.y + "," + m.z));
                }));
    }

    private static void page(Screen screen, int mode, int sort, boolean life, String msg) {
        ScreenExport.setField(null, VIEW, "sort", sort);
        ((FieldCrystalScreen) screen).receive(state(mode, life));
        Object view = ScreenExport.getField(screen, FieldCrystalScreen.class, "view");
        ScreenExport.setField(view, VIEW, "flash", msg == null ? null : Component.translatable(K + msg));
        ScreenExport.setField(view, VIEW, "flashUntil", msg == null ? 0L : System.currentTimeMillis() + 60_000);
    }

    private static void flash(Screen screen, Component c) {
        Object view = ScreenExport.getField(screen, FieldCrystalScreen.class, "view");
        ScreenExport.setField(view, VIEW, "flash", c);
        ScreenExport.setField(view, VIEW, "flashUntil", System.currentTimeMillis() + 60_000);
    }

    /** Same keys as FieldCrystalTile.screenState(viewer). */
    private static JsonObject state(int mode, boolean life) {
        int tier = 2;
        JsonObject o = new JsonObject();
        o.addProperty("edit", true);
        o.addProperty("owner", "Player");
        o.addProperty("x", POS.getX());
        o.addProperty("y", POS.getY());
        o.addProperty("z", POS.getZ());
        o.addProperty("t", tier);
        o.addProperty("e", 41_250_000L);
        o.addProperty("m", FieldLogic.capacity(tier));
        o.add("rad", ints(6, 3, 6));
        o.add("off", ints(0, 2, -4));
        o.addProperty("mode", mode);
        o.addProperty("def", 32_000);
        o.addProperty("red", FieldLogic.RS_IGNORE);
        o.addProperty("sig", false);
        o.addProperty("area", true);
        o.addProperty("arcs", true);
        o.addProperty("oxy", life);
        o.addProperty("food", life);
        o.addProperty("oxyok", true);
        o.addProperty("foodok", true);
        o.addProperty("foodp", 1_180);
        o.addProperty("foodmax", FieldLogic.foodCapacity(tier, 640));
        o.addProperty("oxyop", 2_000L);
        o.addProperty("foodop", 20_000L);
        o.addProperty("aired", life ? 1 : 0);
        o.addProperty("fed", life ? 6 : 0);
        o.addProperty("links", 1);
        o.addProperty("found", MACHINES.size());
        JsonArray list = new JsonArray();
        int powered = 0;
        for (M m : MACHINES) {
            // powered = allowed by the list mode and has a buffer to fill (the celestial manipulator reports none)
            boolean on = m.sm > 0 && FieldLogic.allowed(mode, m.tk);
            if (on) powered++;
            JsonObject r = new JsonObject();
            r.addProperty("k", m.k);
            r.addProperty("b", m.b);
            r.add("p", ints(m.x, m.y, m.z));
            r.addProperty("on", on);
            r.addProperty("s", on ? m.s : 0);
            r.addProperty("tk", m.tk);
            r.addProperty("c", m.c);
            r.addProperty("st", m.st);
            r.addProperty("sm", m.sm);
            list.add(r);
        }
        o.addProperty("powered", powered);
        o.add("list", list);
        return o;
    }

    private static JsonArray ints(int... v) {
        JsonArray a = new JsonArray();
        for (int i : v) a.add(i);
        return a;
    }

    private static Class<?> view() {
        try {
            return Class.forName(FieldCrystalScreen.class.getName() + "$View");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException(e);
        }
    }
}
