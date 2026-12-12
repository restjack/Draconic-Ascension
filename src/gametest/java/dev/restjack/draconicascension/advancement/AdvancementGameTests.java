package dev.restjack.draconicascension.advancement;

import com.mojang.authlib.GameProfile;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.restjack.draconicascension.Config;
import dev.restjack.draconicascension.DAGameTests;
import dev.restjack.draconicascension.chaoscrop.ChaosCrop;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.advancements.criterion.PlayerTrigger;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.fml.ModList;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Issues #13 and #444: the advancement tree loads (every file parses, with the default switches all on) and DA's own triggers
 * and the vanilla criteria complete the right advancements. NeoForge never awards a FakePlayer, and the mock player
 * of makeMockServerPlayerInLevel joins the player list (Brandon's Core then errors, see VaultGameTests), so the player
 * is a bare ServerPlayer: never added to the world or the list, but with its own PlayerAdvancements on the server.
 */
public final class AdvancementGameTests {
    private AdvancementGameTests() {}

    public static List<DAGameTests.Test> tests() {
        String air = DAGameTests.AIR_5x4x5;
        return List.of(
                new DAGameTests.Test("advancements_all_load", air, 20, AdvancementGameTests::allLoad),
                new DAGameTests.Test("advancements_each_reachable", air, 20, AdvancementGameTests::eachReachable),
                new DAGameTests.Test("advancement_guardian_respawned", air, 20, AdvancementGameTests::guardian),
                new DAGameTests.Test("advancement_chaos_crop_harvested", air, 20, AdvancementGameTests::chaosCrop),
                new DAGameTests.Test("advancement_inventory_milestones", air, 20, AdvancementGameTests::inventory));
    }

    static ServerPlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        return new ServerPlayer(h.getLevel().getServer(), h.getLevel(), new GameProfile(id, "da-adv-" + id.toString().substring(0, 8)),
                ClientInformation.createDefault());
    }

    static AdvancementHolder get(GameTestHelper h, String path) {
        AdvancementHolder a = h.getLevel().getServer().getAdvancements().get(Identifier.fromNamespaceAndPath("draconicascension", path));
        h.assertTrue(a != null, "advancement draconicascension:" + path + " did not load");
        return a;
    }

    static boolean done(ServerPlayer p, AdvancementHolder a) {
        return p.getAdvancements().getOrStartProgress(a).isDone();
    }

    /** Every file in data/draconicascension/advancement, read raw (also the ones whose switch is off). */
    static Map<String, JsonObject> files(GameTestHelper h) {
        Map<String, JsonObject> out = new TreeMap<>();
        var found = h.getLevel().getServer().getResourceManager().listResources("advancement",
                id -> id.getNamespace().equals("draconicascension") && id.getPath().endsWith(".json"));
        for (var e : found.entrySet()) {
            String id = e.getKey().getPath().substring("advancement/".length()).replaceAll("\\.json$", "");
            try (var r = e.getValue().openAsReader()) {
                out.put(id, JsonParser.parseReader(r).getAsJsonObject());
            } catch (java.io.IOException ex) {
                throw new IllegalStateException("cannot read advancement " + id, ex);
            }
        }
        h.assertTrue(out.size() >= 25, "only " + out.size() + " advancement files found");
        return out;
    }

    /** #444: the file's neoforge:conditions as this server sees them (mods, DA switches, neoforge:or). */
    static boolean conditionsMet(JsonElement c) {
        if (c.isJsonArray()) {
            for (JsonElement x : c.getAsJsonArray()) if (!conditionsMet(x)) return false;
            return true;
        }
        JsonObject o = c.getAsJsonObject();
        return switch (o.get("type").getAsString()) {
            case "neoforge:mod_loaded" -> ModList.get().isLoaded(o.get("modid").getAsString());
            case "draconicascension:config" -> new Config.Condition(o.get("key").getAsString()).test(null);
            case "neoforge:or" -> {
                boolean any = false;
                for (JsonElement x : o.getAsJsonArray("values")) any |= conditionsMet(x);
                yield any;
            }
            default -> throw new IllegalStateException("unknown condition " + o);
        };
    }

    static boolean loads(JsonObject a) {
        return !a.has("neoforge:conditions") || conditionsMet(a.getAsJsonArray("neoforge:conditions"));
    }

    /** The ids a criterion lists: inventory_changed items or placed_block blocks (empty for a trigger without options). */
    static List<String> listed(JsonObject criterion) {
        List<String> out = new ArrayList<>();
        if (!criterion.has("conditions")) return out;
        JsonObject c = criterion.getAsJsonObject("conditions");
        if (c.has("items")) for (JsonElement i : c.getAsJsonArray("items").get(0).getAsJsonObject().getAsJsonArray("items")) out.add(i.getAsString());
        if (c.has("location")) for (JsonElement b : c.getAsJsonArray("location").get(0).getAsJsonObject().getAsJsonObject("predicate")
                .getAsJsonObject("block").getAsJsonArray("blocks")) out.add(b.getAsString());
        return out;
    }

    /**
     * Issue #13 / #444: an advancement loads exactly when its switches are on (the defaults here: the off-by-default
     * features' advancements must not load), the loaded tree hangs from the root, and every item, block and trigger a
     * file names is registered (checked for all files, also those whose switch is off).
     */
    static void allLoad(GameTestHelper h) {
        int loaded = 0;
        for (var e : files(h).entrySet()) {
            String id = e.getKey();
            JsonObject json = e.getValue();
            AdvancementHolder a = h.getLevel().getServer().getAdvancements().get(Identifier.fromNamespaceAndPath("draconicascension", id));
            boolean expect = loads(json);
            h.assertTrue(expect == (a != null), id + (expect ? " did not load" : " loaded though its switch is off"));
            if (a != null) {
                loaded++;
                h.assertTrue(a.value().display().isPresent(), id + " has no display");
                h.assertTrue(id.equals("root") == a.value().parent().isEmpty(), id + ": only the root has no parent");
            }
            if (!ModList.get().isLoaded("draconicevolution")) continue;
            String icon = json.getAsJsonObject("display").getAsJsonObject("icon").get("id").getAsString();
            h.assertTrue(BuiltInRegistries.ITEM.containsKey(Identifier.parse(icon)), id + ": icon " + icon + " is not an item");
            for (var c : json.getAsJsonObject("criteria").entrySet()) {
                JsonObject crit = c.getValue().getAsJsonObject();
                String trigger = crit.get("trigger").getAsString();
                h.assertTrue(BuiltInRegistries.TRIGGER_TYPES.containsKey(Identifier.parse(trigger)), id + ": no trigger " + trigger);
                for (String x : listed(crit)) {
                    Identifier xi = Identifier.parse(x);
                    if (!ModList.get().isLoaded(xi.getNamespace())) continue; // the file checks that mod is loaded
                    boolean known = trigger.equals("minecraft:placed_block") ? BuiltInRegistries.BLOCK.containsKey(xi) : BuiltInRegistries.ITEM.containsKey(xi);
                    h.assertTrue(known, id + "/" + c.getKey() + ": " + x + " is not registered");
                }
            }
        }
        h.assertTrue(loaded >= 25, "only " + loaded + " advancements loaded with the default switches");
        h.succeed();
    }

    /**
     * #444: every loaded advancement can be earned: a fresh player per advancement, each criterion fired the way the
     * game does (the first item picked up, the first block placed, or DA's own trigger), and the advancement is done.
     */
    static void eachReachable(GameTestHelper h) {
        net.minecraft.core.BlockPos at = new net.minecraft.core.BlockPos(2, 1, 2);
        int earned = 0;
        for (var e : files(h).entrySet()) {
            AdvancementHolder a = h.getLevel().getServer().getAdvancements().get(Identifier.fromNamespaceAndPath("draconicascension", e.getKey()));
            if (a == null) continue; // switched off here; allLoad checks that is right
            ServerPlayer p = player(h);
            for (var c : e.getValue().getAsJsonObject("criteria").entrySet()) {
                JsonObject crit = c.getValue().getAsJsonObject();
                String trigger = crit.get("trigger").getAsString();
                List<String> ids = listed(crit);
                switch (trigger) {
                    case "minecraft:inventory_changed" -> {
                        Identifier item = Identifier.parse(ids.get(0));
                        CriteriaTriggers.INVENTORY_CHANGED.trigger(p, p.getInventory(), new ItemStack(BuiltInRegistries.ITEM.getValue(item)));
                    }
                    case "minecraft:placed_block" -> {
                        Block b = BuiltInRegistries.BLOCK.getValue(Identifier.parse(ids.get(0)));
                        h.setBlock(at, b);
                        CriteriaTriggers.PLACED_BLOCK.trigger(p, h.absolutePos(at), new ItemStack(b.asItem()));
                        h.setBlock(at, Blocks.AIR);
                    }
                    default -> {
                        var t = BuiltInRegistries.TRIGGER_TYPES.getValue(Identifier.parse(trigger));
                        h.assertTrue(t instanceof PlayerTrigger, e.getKey() + ": no way to fire " + trigger + " here");
                        ((PlayerTrigger) t).trigger(p);
                    }
                }
            }
            h.assertTrue(done(p, a), e.getKey() + ": firing its criteria did not earn it");
            earned++;
        }
        h.assertTrue(earned >= 25, "only " + earned + " advancements earned");
        h.succeed();
    }

    static void guardian(GameTestHelper h) {
        ServerPlayer p = player(h);
        AdvancementHolder a = get(h, "guardian_respawned");
        h.assertFalse(done(p, a), "done before the trigger");
        DATriggers.GUARDIAN_RESPAWNED.get().trigger(p);
        h.assertTrue(done(p, a), "the guardian_respawned trigger did not complete the advancement");
        h.succeed();
    }

    static void chaosCrop(GameTestHelper h) {
        h.assertTrue(ModList.get().isLoaded("mysticalagriculture") && ChaosCrop.active(), "the GameTest server should load Mystical Agriculture");
        // the break hook's test: only a fully grown Chaos crop counts
        Block crop = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("mysticalagriculture", "chaos_crop"));
        h.assertTrue(crop instanceof CropBlock, "no Chaos crop block");
        CropBlock cb = (CropBlock) crop;
        h.assertTrue(ChaosCrop.isRipe(cb.getStateForAge(cb.getMaxAge())), "a grown Chaos crop is not ripe");
        h.assertFalse(ChaosCrop.isRipe(cb.getStateForAge(0)), "a young Chaos crop counts as ripe");
        h.assertFalse(ChaosCrop.isRipe(Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7)), "wheat counts as a Chaos crop");
        // the custom trigger
        ServerPlayer p = player(h);
        AdvancementHolder a = get(h, "chaos_crop_harvested");
        DATriggers.CHAOS_CROP_HARVESTED.get().trigger(p);
        h.assertTrue(done(p, a), "the chaos_crop_harvested trigger did not complete the advancement");
        // planter users: picking up Chaos Essence counts too
        ServerPlayer q = player(h);
        ItemStack essence = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("mysticalagriculture", "chaos_essence")));
        CriteriaTriggers.INVENTORY_CHANGED.trigger(q, q.getInventory(), essence);
        h.assertTrue(done(q, a), "Chaos Essence did not complete chaos_crop_harvested");
        h.succeed();
    }

    static void inventory(GameTestHelper h) {
        ServerPlayer p = player(h);
        give(p, "draconicevolution", "draconium_ingot");
        h.assertTrue(done(p, get(h, "root")), "a Draconium Ingot did not complete the root");
        give(p, "draconicevolution", "wyvern_core");
        h.assertTrue(done(p, get(h, "tier_wyvern")), "a Wyvern Core did not complete tier_wyvern");
        h.assertFalse(done(p, get(h, "tier_draconic")), "a Wyvern Core completed tier_draconic");
        give(p, "draconicascension", "chaotic_rift_crystal");
        h.assertTrue(done(p, get(h, "rift_crystal")), "a Chaotic Rift Crystal did not complete rift_crystal");
        give(p, "draconicascension", "wyvern_rift_tablet");
        h.assertTrue(done(p, get(h, "tablet")), "a Vault Tablet did not complete tablet");
        // placed_block: the location check reads the block now standing there
        net.minecraft.core.BlockPos at = new net.minecraft.core.BlockPos(2, 1, 2);
        Block vault = BuiltInRegistries.BLOCK.getValue(Identifier.fromNamespaceAndPath("draconicascension", "drake_rift_vault"));
        h.setBlock(at, vault);
        CriteriaTriggers.PLACED_BLOCK.trigger(p, h.absolutePos(at), new ItemStack(vault.asItem()));
        h.assertTrue(done(p, get(h, "rift_vault")), "placing a Drake Vault did not complete rift_vault");
        h.succeed();
    }

    private static void give(ServerPlayer p, String ns, String path) {
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(ns, path)));
        CriteriaTriggers.INVENTORY_CHANGED.trigger(p, p.getInventory(), stack);
    }
}
