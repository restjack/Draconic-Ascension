package dev.restjack.draconicascension.companion;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import dev.restjack.draconicascension.NetRate;
import dev.restjack.draconicascension.ui.Feedback;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * #671: the server half of a Crystal Companion's settings screen. Its owner opens it with sneak and right-click
 * ({@link #open}); the server then remembers which companion that player has open. Every message from the screen
 * ({@link #handle}) is checked: the screen must be open on that companion, the player must still own it and be within
 * {@link #REACH} blocks of it in the same world, and every value is kept in range ({@link CompanionSettings#with}, the
 * radii also under the server's). The answer is the companion's state for the screen ({@link #state}).
 */
public final class CompanionScreen {
    private CompanionScreen() {}

    /** The screen closes, and messages are refused, past this many blocks. */
    public static final double REACH = 16;
    /** Most crops the crop list shows (the kinds found in the field, and the ones left out). */
    public static final int CROP_KINDS = 18;
    /** Longest name (a name tag allows 50; the screen's field keeps it short). */
    public static final int NAME_MAX = 32;

    /** Player id to the entity id of the companion whose screen they have open. */
    private static final Map<UUID, Integer> OPEN = new ConcurrentHashMap<>();

    /** Sends a reply to the screen (set by {@link CompanionNet}; GameTests leave it, and nothing is sent to a fake player). */
    static java.util.function.BiConsumer<ServerPlayer, JsonObject> sender = (p, msg) -> {};

    /** The owner sneaked and right-clicked {@code c}: its screen opens for them. */
    public static void open(ServerPlayer player, CrystalCompanion c) {
        if (!c.ownedBy(player)) return;
        OPEN.put(player.getUUID(), c.getId());
        JsonObject s = state(player, c);
        s.addProperty("open", true);
        sender.accept(player, s);
    }

    /** True while {@code player} has the screen of {@code c} open (GameTests). */
    public static boolean isOpen(ServerPlayer player, CrystalCompanion c) {
        Integer id = OPEN.get(player.getUUID());
        return id != null && id == c.getId();
    }

    /** The player left or closed the screen. */
    public static void forget(UUID player) {
        OPEN.remove(player);
    }

    /** Why a message was refused, or null when it may go ahead. */
    public enum Refused { NOT_OPEN, GONE, NOT_OWNER, TOO_FAR }

    /** The checks every message passes before it changes anything. */
    public static @Nullable Refused check(ServerPlayer player, @Nullable Entity e) {
        if (!(e instanceof CrystalCompanion c) || !c.isAlive() || c.isRemoved() || c.level() != player.level()) return Refused.GONE;
        Integer open = OPEN.get(player.getUUID());
        if (open == null || open != c.getId()) return Refused.NOT_OPEN;
        if (!c.ownedBy(player)) return Refused.NOT_OWNER;
        if (player.distanceToSqr(c) > REACH * REACH) return Refused.TOO_FAR;
        return null;
    }

    /**
     * One message from the screen: {@code {e: entity id, a: action, ...}}. Returns the state to send back, or a
     * {@code gone} answer (the screen closes) when the checks fail. Never throws on a bad message's values.
     */
    public static JsonObject handle(ServerPlayer player, JsonObject msg) {
        int id = msg.has("e") ? msg.get("e").getAsInt() : -1;
        String a = msg.has("a") ? msg.get("a").getAsString() : "";
        Entity e = player.level().getEntity(id);
        if (a.equals("close")) {
            if (e instanceof CrystalCompanion c && isOpen(player, c)) forget(player.getUUID());
            return null;
        }
        Refused why = check(player, e);
        if (why != null) {
            if (why == Refused.NOT_OWNER && e instanceof CrystalCompanion c)
                Feedback.bar(player, Feedback.Kind.FAIL, "msg.draconicascension.crystal_companion.not_yours", c.ownerName());
            forget(player.getUUID());
            JsonObject gone = new JsonObject();
            gone.addProperty("e", id);
            gone.addProperty("gone", true);
            return gone;
        }
        CrystalCompanion c = (CrystalCompanion) e;
        if (a.equals("get") && !NetRate.SERVER.allow(player.getUUID(), "companion_get@" + id, player.level().getServer().getTickCount(), NetRate.GET))
            return null;
        String say = act(player, c, a, msg);
        if (c.isRemoved()) { // picked up: the screen closes
            forget(player.getUUID());
            JsonObject gone = new JsonObject();
            gone.addProperty("e", id);
            gone.addProperty("gone", true);
            return gone;
        }
        JsonObject s = state(player, c);
        if (say != null) s.addProperty("say", say);
        return s;
    }

    /** Does one action; returns a lang key for the screen's status line when the server has something to say, else null. */
    static @Nullable String act(ServerPlayer player, CrystalCompanion c, String a, JsonObject msg) {
        String p = "screen.draconicascension.crystal_companion.msg.";
        switch (a) {
            case "sit" -> {
                c.setOrderedToSit(!c.isOrderedToSit());
                c.setInSittingPose(c.isOrderedToSit());
                c.getNavigation().stop();
                c.setTarget(null);
            }
            case "call" -> {
                c.setOrderedToSit(false);
                c.setInSittingPose(false);
                if (!c.callTo(player)) return p + "no_room";
            }
            case "pick" -> c.pickUp(player);
            case "rename" -> {
                String n = cleanName(str(msg, "v"));
                c.setCustomName(n.isEmpty() ? null : Component.literal(n));
            }
            case "role" -> {
                CompanionRules.Role r = CompanionRules.Role.fromId(str(msg, "v"));
                if (!r.id.equals(str(msg, "v"))) return null;
                c.orderRole(player, r);
            }
            case "link" -> {
                if (!c.role().works()) return null;
                c.orderRole(player, c.role());
            }
            case "spot" -> {
                if (!c.guardHere()) return null;
            }
            case "set" -> {
                String k = str(msg, "k"), v = str(msg, "v");
                if (!CompanionSettings.KEYS.contains(k) || k.equals(CompanionSettings.CROPS_OFF) || k.equals(CompanionSettings.FILTER)
                        || k.equals(CompanionSettings.RGB) || k.equals(CompanionSettings.RAINBOW)) return null;
                c.setSettings(withRadiusCap(c, c.settings().with(k, v)));
            }
            case "colour" -> {
                String mode = str(msg, "m");
                CompanionSettings s = c.settings();
                switch (mode) {
                    case "tier" -> {
                        c.setDye(CompanionData.NO_DYE);
                        c.setSettings(s.withColour(CompanionSettings.NO_RGB, false));
                    }
                    case "dye" -> {
                        int dye = CompanionRules.clampDye(num(msg, "v", CompanionData.NO_DYE));
                        if (dye == CompanionData.NO_DYE) return null;
                        c.setDye(dye);
                        c.setSettings(s.withColour(CompanionSettings.NO_RGB, false));
                    }
                    case "rgb" -> {
                        int rgb = num(msg, "v", -1);
                        if (rgb < 0) return null;
                        c.setSettings(s.withColour(rgb & 0xFFFFFF, false));
                    }
                    case "rainbow" -> c.setSettings(s.withColour(s.rgb(), true));
                    default -> {
                        return null;
                    }
                }
            }
            case "crop" -> {
                String id = str(msg, "v");
                if (!CompanionSettings.validId(id)) return null;
                c.setSettings(c.settings().withList(CompanionSettings.CROPS_OFF, CompanionSettings.toggled(c.settings().cropsOff(), id)));
            }
            case "fadd" -> {
                ItemStack held = player.getMainHandItem();
                if (held.isEmpty()) return p + "hold_item";
                String id = BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
                List<String> list = new ArrayList<>(c.settings().filter());
                if (list.contains(id)) return p + "in_filter";
                if (list.size() >= CompanionSettings.FILTER_MAX) return p + "filter_full";
                list.add(id);
                c.setSettings(c.settings().withList(CompanionSettings.FILTER, list));
            }
            case "fdel" -> {
                List<String> list = new ArrayList<>(c.settings().filter());
                if (!list.remove(str(msg, "v"))) return null;
                c.setSettings(c.settings().withList(CompanionSettings.FILTER, list));
            }
            case "fclear" -> c.setSettings(c.settings().withList(CompanionSettings.FILTER, List.of()));
            case "take" -> {
                List<ItemStack> items = c.takePouch();
                if (items.isEmpty()) return p + "pouch_empty";
                for (ItemStack st : items)
                    if (!player.getInventory().add(st)) player.drop(st, false);
            }
            case "reset" -> c.setSettings(CompanionSettings.DEFAULT.withColour(c.settings().rgb(), c.settings().rainbow()));
            case "paste" -> {
                if (!msg.has("v") || !msg.get("v").isJsonObject()) return null;
                Map<String, String> values = new java.util.HashMap<>();
                for (Map.Entry<String, JsonElement> en : msg.getAsJsonObject("v").entrySet())
                    if (en.getValue().isJsonPrimitive() && CompanionSettings.KEYS.contains(en.getKey())) values.put(en.getKey(), en.getValue().getAsString());
                c.setSettings(withRadiusCap(c, CompanionSettings.load(values)));
            }
            default -> { }
        }
        return null;
    }

    /** #671: a radius picked on the screen never above the server's (with the tier's bonus for work). */
    static CompanionSettings withRadiusCap(CrystalCompanion c, CompanionSettings s) {
        int g = s.guardRadius(), w = s.workRadius();
        int gm = CompanionConfig.guardRadius(), wm = c.maxWorkRadius();
        if (g > gm) s = s.with(CompanionSettings.GUARD_RADIUS, Integer.toString(gm));
        if (w > wm) s = s.with(CompanionSettings.WORK_RADIUS, Integer.toString(wm));
        return s;
    }

    /** A name as typed, without control characters, trimmed and at most {@link #NAME_MAX} long. */
    public static String cleanName(String n) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n.length() && b.length() < NAME_MAX; i++) {
            char ch = n.charAt(i);
            if (ch >= ' ' && ch != 127 && ch != '§') b.append(ch);
        }
        return b.toString().trim();
    }

    private static String str(JsonObject m, String k) {
        return m.has(k) && m.get(k).isJsonPrimitive() ? m.get(k).getAsString() : "";
    }

    private static int num(JsonObject m, String k, int fallback) {
        try {
            return m.has(k) ? m.get(k).getAsInt() : fallback;
        } catch (RuntimeException e) {
            return fallback;
        }
    }

    // ---- the state the screen shows ----

    /** The companion's state for its owner's screen. */
    public static JsonObject state(ServerPlayer viewer, CrystalCompanion c) {
        JsonObject o = new JsonObject();
        ServerLevel level = (ServerLevel) c.level();
        o.addProperty("e", c.getId());
        Component name = c.getCustomName();
        o.addProperty("name", name == null ? "" : name.getString());
        o.addProperty("tier", c.tier());
        o.addProperty("hp", Math.round(c.getHealth() * 10) / 10.0);
        o.addProperty("maxhp", Math.round(c.getMaxHealth() * 10) / 10.0);
        o.addProperty("sit", c.isOrderedToSit());
        o.addProperty("role", c.role().id);
        String[] doing = doing(level, c);
        o.addProperty("st", doing[0]);
        o.addProperty("sk", doing[1]);
        o.addProperty("sa", doing[2]);
        JsonObject set = new JsonObject();
        for (Map.Entry<String, String> en : c.settings().values().entrySet()) set.addProperty(en.getKey(), en.getValue());
        o.add("set", set);
        o.addProperty("gmax", CompanionConfig.guardRadius());
        o.addProperty("wmax", c.maxWorkRadius());
        o.addProperty("gr", c.guardRadius());
        o.addProperty("wr", c.workRadius());
        var chest = c.chest();
        o.addProperty("chest", chest == null ? -1 : !chest.dimension().equals(level.dimension()) ? -2
                : (int) Math.round(Math.sqrt(chest.pos().distToCenterSqr(c.position()))));
        JsonArray crops = new JsonArray();
        List<String> kinds = new ArrayList<>(c.work.cropKinds(level, CROP_KINDS));
        for (String off : c.settings().cropsOff()) if (!kinds.contains(off) && kinds.size() < CROP_KINDS) kinds.add(off);
        kinds.forEach(crops::add);
        o.add("crops", crops);
        o.addProperty("pused", c.pouchUsed());
        o.addProperty("pslots", CompanionRules.pouchSlots(c.tier()));
        int n = 0;
        for (ItemStack st : c.pouch()) n += st.getCount();
        o.addProperty("pitems", n);
        boolean hasStand = CompanionRules.stats(c.tier()).lastStand();
        o.addProperty("ls", !hasStand ? -1 : c.lastStandLeft());
        o.addProperty("xp", c.storedXp());
        o.addProperty("next", CompanionRules.upgradeTo(c.tier()));
        o.addProperty("bite", Math.round(CompanionRules.damage(CompanionConfig.damage(), c.tier()) * 10) / 10.0);
        o.addProperty("pvp", level.isPvpAllowed());
        o.addProperty("dye", c.dye());
        o.addProperty("farming", CompanionConfig.farming());
        o.addProperty("stale", c.stale());
        return o;
    }

    /** What it is doing now: {state (working / waiting / stopped), lang key, one argument}. */
    static String[] doing(ServerLevel level, CrystalCompanion c) {
        String k = "screen.draconicascension.crystal_companion.doing.";
        if (c.stale()) return new String[]{"stopped", k + "stale", ""};
        if (c.isOrderedToSit()) return new String[]{"waiting", "jade.draconicascension.crystal_companion.work.sitting", ""};
        if (c.retreating()) return new String[]{"waiting", k + "retreat", ""};
        CompanionRules.Role r = c.role();
        if (r.fights() && c.getTarget() != null) return new String[]{"working", k + "fighting", c.getTarget().getName().getString()};
        return switch (r) {
            case FOLLOW -> new String[]{"working", k + "follow", ""};
            case FIGHTER -> new String[]{"working", k + "fighter", ""};
            case GUARD -> new String[]{"working", k + "guard", Integer.toString(c.guardRadius())};
            case FARMER, COLLECTOR -> {
                CompanionRules.WorkStatus st = c.work.status(level);
                if (st == CompanionRules.WorkStatus.WORKING)
                    yield new String[]{"working", k + r.id, Integer.toString(r == CompanionRules.Role.FARMER ? c.work.cropsKnown() : c.workRadius())};
                boolean stop = st == CompanionRules.WorkStatus.NO_CHEST || st == CompanionRules.WorkStatus.CHEST_MISSING
                        || st == CompanionRules.WorkStatus.FARMING_OFF || st == CompanionRules.WorkStatus.CHEST_PROTECTED;
                yield new String[]{stop ? "stopped" : "waiting", "jade.draconicascension.crystal_companion.work." + st.id, ""};
            }
        };
    }
}
