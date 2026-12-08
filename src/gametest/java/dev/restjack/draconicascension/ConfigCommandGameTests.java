package dev.restjack.draconicascension;

import com.electronwill.nightconfig.core.Config;
import com.electronwill.nightconfig.toml.TomlFormat;
import dev.restjack.draconicascension.pedestal.PedestalConfig;
import dev.restjack.draconicascension.respawn.GuardianRespawn;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static dev.restjack.draconicascension.CommandGameTests.run;

/**
 * #75: {@code /da config set} saves the value to the file and the game uses it at once (the common file's tuning that
 * {@link TuningSync} sends, a server option); a restart option says it waits for the restart; a non-op, a value out of
 * range or of the wrong type, an unknown file or option and a section are refused and change nothing.
 */
public final class ConfigCommandGameTests {
    private ConfigCommandGameTests() {}

    private static final String K = "command.draconicascension.config.";
    private static final String OPENING = "portalPedestal.costs.openingCost";

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("config_command_sets_file_and_live", DAGameTests.AIR_5x4x5, 20, ConfigCommandGameTests::setsFileAndLive),
                new DAGameTests.Test("config_command_refuses", DAGameTests.AIR_5x4x5, 20, ConfigCommandGameTests::refuses));
    }

    @SuppressWarnings("unchecked")
    private static <T> ModConfigSpec.ConfigValue<T> value(ModConfigSpec spec, String path) {
        return (ModConfigSpec.ConfigValue<T>) spec.getValues().get(ConfigEdit.split(path));
    }

    /** The value as the file on disk holds it now. */
    private static Object inFile(ModConfigSpec spec, String path) {
        Path file = null;
        for (ModConfig mc : ModConfigs.getModConfigs(DraconicAscension.MODID)) if (mc.getSpec() == spec) file = mc.getFullPath();
        if (file == null) throw new IllegalStateException("no file for the spec");
        try {
            Config c = TomlFormat.instance().createParser().parse(Files.readString(file));
            return c.get(path);
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static void setsFileAndLive(GameTestHelper helper) {
        ModConfigSpec.ConfigValue<Long> opening = value(ConfigFiles.COMMON, OPENING);
        ModConfigSpec.ConfigValue<Integer> cap = value(ConfigFiles.SERVER, "guardianRespawn.scaleCapPercent");
        ModConfigSpec.ConfigValue<Long> store = value(ConfigFiles.SERVER, "riftVault.pushPull.store");
        long openingBefore = opening.get();
        int capBefore = cap.get();
        long storeBefore = store.getRaw();
        try {
            long next = openingBefore + 12_345;
            CommandGameTests.Recorder r = run(helper, true, "da config set common " + OPENING + " " + next);
            helper.assertValueEqual(r.keys(), List.of(K + "set"), "set reply");
            helper.assertValueEqual(((Number) inFile(ConfigFiles.COMMON, OPENING)).longValue(), next, "openingCost in the file");
            helper.assertValueEqual(PedestalConfig.ownTuning().openingCost(), next, "live pedestal tuning (reloaded)");
            helper.assertValueEqual(TuningSync.build().getAsJsonObject("pedestal").get("openingCost").getAsLong(), next, "tuning sent to players");

            CommandGameTests.Recorder same = run(helper, true, "da config set common " + OPENING + " " + next);
            helper.assertValueEqual(same.keys(), List.of(K + "same"), "the same value again");

            int capNext = capBefore == 150 ? 160 : 150;
            CommandGameTests.Recorder s = run(helper, true, "da config set server guardianRespawn.scaleCapPercent " + capNext);
            helper.assertValueEqual(s.keys(), List.of(K + "set"), "server set reply");
            helper.assertValueEqual(GuardianRespawn.SCALE_CAP.get(), capNext, "live server value");
            helper.assertValueEqual(((Number) inFile(ConfigFiles.SERVER, "guardianRespawn.scaleCapPercent")).intValue(), capNext, "server file");

            long storeNext = storeBefore == 5000L ? 6000L : 5000L;
            CommandGameTests.Recorder w = run(helper, true, "da config set server riftVault.pushPull.store " + storeNext);
            helper.assertValueEqual(w.keys(), List.of(K + "set_world"), "a restart option says it waits for the restart");
            helper.assertValueEqual(store.getRaw(), storeNext, "restart option saved");

            CommandGameTests.Recorder g = run(helper, true, "da config get server riftVault.pushPull.store");
            helper.assertTrue(g.keys().contains(K + "get.restart_world"), "get shows the restart note: " + g.keys());
            CommandGameTests.Recorder l = run(helper, true, "da config list common portalPedestal.costs");
            helper.assertValueEqual(l.keys().get(0), K + "list.section", "list title");
            helper.assertTrue(l.keys().contains(K + "list.value"), "list rows: " + l.keys());
        } finally {
            opening.set(openingBefore);
            ConfigFiles.COMMON.save();
            cap.set(capBefore);
            store.set(storeBefore);
            ConfigFiles.SERVER.save();
        }
        helper.succeed();
    }

    static void refuses(GameTestHelper helper) {
        ModConfigSpec.ConfigValue<Long> opening = value(ConfigFiles.COMMON, OPENING);
        ModConfigSpec.ConfigValue<Integer> width = value(ConfigFiles.COMMON, "portalPedestal.portals.drake.width");
        long openingBefore = opening.getRaw();
        int widthBefore = width.getRaw();

        CommandGameTests.Recorder player = run(helper, false, "da config set common " + OPENING + " 5");
        helper.assertFalse(player.lines.isEmpty(), "a non-op gets an error");
        helper.assertTrue(player.keys().stream().noneMatch(k -> k != null && k.startsWith(K)), "a non-op never reaches the command: " + player.keys());
        helper.assertValueEqual(opening.getRaw(), openingBefore, "a non-op changed nothing");

        for (String[] c : new String[][]{
                {"da config set common portalPedestal.portals.drake.width 9", "bad_value"},
                {"da config set common portalPedestal.portals.drake.width 0", "bad_value"},
                {"da config set common portalPedestal.portals.drake.width wide", "bad_value"},
                {"da config set common portalPedestal.portals.drake.nothing 3", "unknown_path"},
                {"da config set common portalPedestal.portals 3", "section"},
                {"da config set client screens.smoothText true", "unknown_file"},
                {"da config get common nothing.here", "unknown_path"}}) {
            CommandGameTests.Recorder r = run(helper, true, c[0]);
            helper.assertValueEqual(r.keys(), List.of(K + c[1]), "/" + c[0]);
        }
        helper.assertValueEqual(width.getRaw(), widthBefore, "refused values changed nothing");
        helper.succeed();
    }
}
