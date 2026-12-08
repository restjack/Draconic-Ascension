package dev.restjack.draconicascension;

import net.minecraft.gametest.framework.GameTestHelper;

import java.util.List;

/** /da feature changes the live switch the recipe condition reads (packs with the config watcher off need this). */
public final class FeatureCommandGameTests {
    private FeatureCommandGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("feature_command_sets_live_switch", DAGameTests.AIR_5x4x5, 20, FeatureCommandGameTests::setsLiveSwitch));
    }

    static void setsLiveSwitch(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var src = server.createCommandSourceStack().withSuppressedOutput();
        boolean before = Config.featureValue("riftVault").getAsBoolean();
        try {
            server.getCommands().performPrefixedCommand(src, "da feature riftVault off");
            helper.assertFalse(new Config.Condition("riftVault").test(null), "riftVault still on after /da feature riftVault off");
            server.getCommands().performPrefixedCommand(src, "da feature riftVault on");
            helper.assertTrue(new Config.Condition("riftVault").test(null), "riftVault still off after /da feature riftVault on");
        } finally {
            Config.featureValue("riftVault").set(before);
        }
        helper.succeed();
    }
}
