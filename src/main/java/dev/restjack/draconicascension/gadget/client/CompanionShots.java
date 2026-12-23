package dev.restjack.draconicascension.gadget.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.companion.CompanionRules;
import dev.restjack.draconicascension.companion.CompanionSettings;
import dev.restjack.draconicascension.monitor.client.ScreenExport;
import dev.restjack.draconicascension.ui.SidePanel;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;
import java.util.Map;

/**
 * #671: screen export shots (dev only, see {@link ScreenExport}) for the Crystal Companion's screen, prefix
 * {@code crystal_companion}. The export has no world, so there is no companion: the 3D view shows its ring and
 * crystals only, and the state is made up in the format {@code CompanionScreen.state} sends.
 */
public final class CompanionShots {
    private CompanionShots() {}

    private static final int ID = 4242;

    public static List<ScreenExport.Shot> shots() {
        return List.of(
                new ScreenExport.Shot("crystal_companion_role", () -> screen(CompanionView.ROLE), s -> feed(s, state("fighter", 2))),
                new ScreenExport.Shot("crystal_companion_farmer", () -> screen(CompanionView.ROLE), s -> feed(s, state("farmer", 1))),
                new ScreenExport.Shot("crystal_companion_crops", () -> sub(CompanionView.SUB_CROPS), s -> feed(s, state("farmer", 1))),
                new ScreenExport.Shot("crystal_companion_filter", () -> sub(CompanionView.SUB_FILTER), s -> feed(s, state("collector", 3))),
                new ScreenExport.Shot("crystal_companion_behaviour", () -> screen(CompanionView.BEHAVIOUR), s -> feed(s, state("follow", 0))),
                new ScreenExport.Shot("crystal_companion_look", () -> screen(CompanionView.LOOK), s -> feed(s, state("guard", 2))),
                new ScreenExport.Shot("crystal_companion_info", () -> screen(CompanionView.INFO), s -> feed(s, state("collector", 3))),
                new ScreenExport.Shot("crystal_companion_settings", SidePanel.exportOpen("settings", () -> screen(CompanionView.ROLE)),
                        s -> feed(s, state("fighter", 2))),
                new ScreenExport.Shot("crystal_companion_info_window", SidePanel.exportOpen("info", () -> screen(CompanionView.ROLE)),
                        s -> feed(s, state("fighter", 2))));
    }

    private static Screen screen(int tab) {
        CompanionView v = new CompanionView(ID);
        v.tab = tab;
        GadgetScreen s = new GadgetScreen(v);
        s.getModularGui().setGuiTitle(Component.translatable("screen.draconicascension.crystal_companion.title"));
        return s;
    }

    private static Screen sub(int sub) {
        GadgetScreen s = (GadgetScreen) screen(CompanionView.ROLE);
        ((CompanionView) s.view()).sub = sub;
        return s;
    }

    private static void feed(Screen s, JsonObject state) {
        ((GadgetScreen) s).receive(state);
    }

    /** A companion of {@code tier} in {@code role}, with a few settings changed from the start. */
    static JsonObject state(String role, int tier) {
        CompanionRules.TierStats st = CompanionRules.stats(tier);
        JsonObject o = new JsonObject();
        o.addProperty("e", ID);
        o.addProperty("name", "Shard");
        o.addProperty("tier", tier);
        o.addProperty("hp", Math.round(st.health() * 0.7F));
        o.addProperty("maxhp", st.health());
        o.addProperty("sit", false);
        o.addProperty("role", role);
        String k = "screen.draconicascension.crystal_companion.doing.";
        switch (role) {
            case "fighter" -> {
                o.addProperty("st", "working");
                o.addProperty("sk", k + "fighting");
                o.addProperty("sa", "Zombie");
            }
            case "farmer" -> {
                o.addProperty("st", "working");
                o.addProperty("sk", k + "farmer");
                o.addProperty("sa", "3");
            }
            case "collector" -> {
                o.addProperty("st", "working");
                o.addProperty("sk", k + "collector");
                o.addProperty("sa", "12");
            }
            case "guard" -> {
                o.addProperty("st", "working");
                o.addProperty("sk", k + "guard");
                o.addProperty("sa", "8");
            }
            default -> {
                o.addProperty("st", "working");
                o.addProperty("sk", k + "follow");
                o.addProperty("sa", "");
            }
        }
        CompanionSettings set = CompanionSettings.DEFAULT
                .with(CompanionSettings.HOSTILES, "true")
                .with(CompanionSettings.AREA, "true")
                .withList(CompanionSettings.CROPS_OFF, List.of("minecraft:beetroots"))
                .withList(CompanionSettings.FILTER, List.of("minecraft:iron_ingot", "minecraft:gold_ingot", "minecraft:diamond", "minecraft:redstone"))
                .with(CompanionSettings.FILTER_MODE, Integer.toString(CompanionSettings.FILTER_ALLOW));
        if (role.equals("guard")) set = set.withColour(0x3FC8E6, false);
        JsonObject s = new JsonObject();
        for (Map.Entry<String, String> en : set.values().entrySet()) s.addProperty(en.getKey(), en.getValue());
        o.add("set", s);
        o.addProperty("gmax", CompanionRules.GUARD_RADIUS);
        o.addProperty("wmax", CompanionRules.workRadius(CompanionRules.WORK_RADIUS, tier));
        o.addProperty("gr", CompanionRules.GUARD_RADIUS);
        o.addProperty("wr", CompanionRules.workRadius(CompanionRules.WORK_RADIUS, tier));
        o.addProperty("chest", 3);
        JsonArray crops = new JsonArray();
        crops.add("minecraft:wheat");
        crops.add("minecraft:carrots");
        crops.add("minecraft:potatoes");
        crops.add("minecraft:beetroots");
        o.add("crops", crops);
        int slots = CompanionRules.pouchSlots(tier);
        o.addProperty("pused", Math.min(slots, 2));
        o.addProperty("pslots", slots);
        o.addProperty("pitems", slots > 0 ? 70 : 0);
        o.addProperty("ls", st.lastStand() ? 0 : -1);
        o.addProperty("xp", 37);
        o.addProperty("next", CompanionRules.upgradeTo(tier));
        o.addProperty("bite", Math.round(CompanionRules.damage(CompanionRules.BASE_DAMAGE, tier) * 10) / 10.0);
        o.addProperty("pvp", true);
        o.addProperty("dye", -1);
        o.addProperty("farming", true);
        o.addProperty("stale", false);
        return o;
    }
}
