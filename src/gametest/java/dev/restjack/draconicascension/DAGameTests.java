package dev.restjack.draconicascension;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import static dev.restjack.draconicascension.DraconicAscension.MODID;

/**
 * Registers every DA GameTest (job 22). Lives in src/gametest only, never in the release jar.
 * <p>
 * A test is a function in the built-in registry {@code TEST_FUNCTION} plus a {@code FunctionGameTestInstance} in the
 * datapack registry {@code TEST_INSTANCE}, both under {@code draconicascension:<name>}. Each test class adds its tests
 * in {@link #ALL}; the run picks them with {@code --tests draconicascension:*}.
 * <p>
 * Structures are the empty air boxes from tools/make_gametest_structures.py, e.g. {@link #AIR_5x4x5}.
 * Naming rule: every GameTest class name ends in {@code GameTests} (the jar check looks for it).
 */
@EventBusSubscriber(modid = MODID)
public final class DAGameTests {
    private DAGameTests() {}

    public static final String AIR_5x4x5 = "gametest/air_5x4x5";
    public static final String AIR_9x5x9 = "gametest/air_9x5x9";
    public static final String AIR_20x4x5 = "gametest/air_20x4x5";
    /** A tall shaft (#358, Elevator Crystals). */
    public static final String AIR_5x24x5 = "gametest/air_5x24x5";
    /** 32 x 32 always holds one whole chunk column, so a test can own a chunk (wards, claims) no other test shares. */
    public static final String AIR_32x4x32 = "gametest/air_32x4x32";
    /** 32 x 32 and six high (#366: the powered showcase's deco join square, pillars four high on a floor). */
    public static final String AIR_32x6x32 = "gametest/air_32x6x32";
    /** 40 x 30 and twelve high (#409: the DE screen capture's blocks, da:de_screens, built whole). */
    public static final String AIR_40x12x30 = "gametest/air_40x12x30";

    /** One test: its name, the air structure it stands in, its tick limit and its code. */
    public record Test(String name, String structure, int maxTicks, Consumer<GameTestHelper> code) {}

    private static List<Test> all;

    /** Every test class's list, in one place. Add new test classes here. */
    static List<Test> all() {
        if (all == null) {
            var list = new ArrayList<Test>();
            list.addAll(SmokeGameTests.tests());
            list.addAll(dev.restjack.draconicascension.vault.VaultGameTests.tests());
            list.addAll(dev.restjack.draconicascension.ui.FilterGameTests.tests()); // issue #120
            list.addAll(dev.restjack.draconicascension.vault.RiftRemoteGameTests.tests()); // job 19 part 2
            list.addAll(dev.restjack.draconicascension.grinder.GrinderGameTests.tests());
            list.addAll(dev.restjack.draconicascension.deco.DecoGameTests.tests()); // issue #67
            list.addAll(dev.restjack.draconicascension.deco.DecoJoinGameTests.tests()); // issue #71
            list.addAll(dev.restjack.draconicascension.deco.DecoDoorGameTests.tests()); // issue #298
            list.addAll(dev.restjack.draconicascension.deco.DecoTrapdoorGameTests.tests()); // issue #349
            list.addAll(dev.restjack.draconicascension.deco.DecoWallGameTests.tests()); // issue #354
            list.addAll(dev.restjack.draconicascension.deco.DecoPillarGameTests.tests()); // issue #355
            list.addAll(dev.restjack.draconicascension.deco.DecoGlyphGameTests.tests()); // issue #356
            list.addAll(dev.restjack.draconicascension.deco.DecoGlassGameTests.tests()); // issue #371
            list.addAll(dev.restjack.draconicascension.deco.DecoStatueGameTests.tests()); // issue #372
            list.addAll(dev.restjack.draconicascension.deco.DecoPipeGameTests.tests()); // issue #373
            list.addAll(dev.restjack.draconicascension.launchpad.LaunchPadGameTests.tests()); // issue #357
            list.addAll(dev.restjack.draconicascension.elevator.ElevatorGameTests.tests()); // issue #358
            list.addAll(dev.restjack.draconicascension.lance.LanceGameTests.tests()); // issue #374
            list.addAll(dev.restjack.draconicascension.laserdrill.LaserDrillGameTests.tests()); // issue #375
            list.addAll(dev.restjack.draconicascension.shield.ShieldGameTests.tests()); // issue #500
            list.addAll(dev.restjack.draconicascension.companion.CompanionGameTests.tests()); // issue #613
            list.addAll(dev.restjack.draconicascension.companion.CompanionRoleGameTests.tests()); // issue #613 part 2
            list.addAll(dev.restjack.draconicascension.companion.CompanionLoopGameTests.tests()); // issue #613 part 3
            list.addAll(dev.restjack.draconicascension.companion.CompanionWorkGameTests.tests()); // issue #613 part 4
            list.addAll(dev.restjack.draconicascension.companion.CompanionTierGameTests.tests()); // issue #613 part 5
            list.addAll(dev.restjack.draconicascension.companion.CompanionFinishGameTests.tests()); // issue #613 part 6
            list.addAll(dev.restjack.draconicascension.companion.CompanionAuditGameTests.tests()); // issues #615, #616, #623, #629
            list.addAll(dev.restjack.draconicascension.companion.CompanionAccessGameTests.tests()); // issues #619, #620, #621, #622
            list.addAll(dev.restjack.draconicascension.companion.CompanionScreenGameTests.tests()); // issue #671: the companion's screen
            list.addAll(dev.restjack.draconicascension.deco.DecoCrystalGameTests.tests()); // issue #224
            list.addAll(dev.restjack.draconicascension.advancement.AdvancementGameTests.tests()); // issue #13
            list.addAll(dev.restjack.draconicascension.soulbound.SoulboundGameTests.tests()); // issue #7
            list.addAll(dev.restjack.draconicascension.injector.InjectorKitGameTests.tests()); // issue #6
            list.addAll(dev.restjack.draconicascension.scythe.LootingGameTests.tests()); // issue 8
            list.addAll(dev.restjack.draconicascension.sensor.SensorGameTests.tests()); // issue #9
            list.addAll(dev.restjack.draconicascension.weave.WeaveGameTests.tests()); // issue #80
            list.addAll(dev.restjack.draconicascension.weave.WeaveFlowGameTests.tests()); // issue #69
            list.addAll(dev.restjack.draconicascension.weave.WeaveTapGameTests.tests()); // issue #185
            list.addAll(dev.restjack.draconicascension.weave.WeaveThreadGameTests.tests()); // issue #189
            list.addAll(dev.restjack.draconicascension.weave.WeaveSidesGameTests.tests()); // issue #187
            list.addAll(dev.restjack.draconicascension.weave.WeaveDesignGameTests.tests()); // issue #81 designs
            list.addAll(dev.restjack.draconicascension.weave.WeaveEnergyGameTests.tests()); // issue #81 energy
            list.addAll(dev.restjack.draconicascension.weave.WeaveShareGameTests.tests()); // issue #305
            list.addAll(dev.restjack.draconicascension.weave.WeaveKitGameTests.tests()); // issue #320
            list.addAll(dev.restjack.draconicascension.weave.WeaveDesignCardGameTests.tests()); // issue #318
            list.addAll(dev.restjack.draconicascension.weave.WeaveLogicGameTests.tests()); // issue #670
            list.addAll(dev.restjack.draconicascension.weave.WeaveJewelGameTests.tests()); // issue #565
            list.addAll(dev.restjack.draconicascension.weave.WeaveLinkGameTests.tests()); // issues #658, #661, #664
            list.addAll(dev.restjack.draconicascension.weave.WeaveSinkGameTests.tests()); // issue #668
            list.addAll(dev.restjack.draconicascension.weave.WeaveBuiltInGameTests.tests()); // issue #669: built-in crystals on the Weave
            list.addAll(dev.restjack.draconicascension.quarry.QuarryWeaveGameTests.tests()); // issue #669: the quarry crystal on the Weave
            list.addAll(dev.restjack.draconicascension.weave.WeaveBuiltInBlockGameTests.tests()); // issue #669 part 2: Solar, Field Crystal, Companion Charger
            list.addAll(dev.restjack.draconicascension.tank.TankGameTests.tests()); // issue #11
            list.addAll(dev.restjack.draconicascension.tank.TankAccessGameTests.tests());
            list.addAll(dev.restjack.draconicascension.tank.BucketCardGameTests.tests());
            list.addAll(dev.restjack.draconicascension.tank.TankChannelGameTests.tests()); // issues #676 #677 #678
            list.addAll(dev.restjack.draconicascension.nexus.NexusGameTests.tests()); // issue #12
            list.addAll(FeatureCommandGameTests.tests()); // /da feature
            list.addAll(dev.restjack.draconicascension.team.TeamGameTests.tests()); // issue #14
            list.addAll(MigrationGameTests.tests()); // issue #145
            list.addAll(SaveSizeGameTests.tests()); // issue #449
            list.addAll(ComponentHashGameTests.tests()); // issue #501
            list.addAll(dev.restjack.draconicascension.monitor.MonitorMergeGameTests.tests()); // issue #107
            list.addAll(dev.restjack.draconicascension.monitor.ReactorMonitorGameTests.tests()); // issue #15
            list.addAll(dev.restjack.draconicascension.monitor.MonitorMissingGameTests.tests()); // issue #175
            list.addAll(dev.restjack.draconicascension.monitor.MonitorAuditGameTests.tests()); // issues #652 #655
            list.addAll(dev.restjack.draconicascension.ui.BreakTimesGameTests.tests()); // issue #142
            list.addAll(dev.restjack.draconicascension.ui.SavedSettingsGameTests.tests()); // issue #106
            list.addAll(dev.restjack.draconicascension.ui.RedstoneControlGameTests.tests()); // issue #98
            list.addAll(dev.restjack.draconicascension.ui.ControlGameTests.tests()); // issue #482
            list.addAll(dev.restjack.draconicascension.ui.ControlMoreGameTests.tests()); // issue #487
            list.addAll(dev.restjack.draconicascension.rift.RiftCrystalGameTests.tests()); // issue #90
            list.addAll(dev.restjack.draconicascension.ui.NumberInputGameTests.tests()); // issue #88
            list.addAll(dev.restjack.draconicascension.ui.XpPanelGameTests.tests()); // issue #125
            list.addAll(dev.restjack.draconicascension.fieldcrystal.FieldCrystalGameTests.tests()); // issue #110
            list.addAll(dev.restjack.draconicascension.rift.RiftChannelLogGameTests.tests()); // issue #93
            list.addAll(dev.restjack.draconicascension.generator.CompactGeneratorGameTests.tests()); // issue #117
            list.addAll(dev.restjack.draconicascension.riftcharge.ChargerGameTests.tests()); // issue #108
            list.addAll(dev.restjack.draconicascension.fusion.FusionConductorGameTests.tests()); // issue #114
            list.addAll(dev.restjack.draconicascension.solar.SolarCrystalGameTests.tests()); // issue #680
            list.addAll(dev.restjack.draconicascension.compactcore.CompactCoreGameTests.tests()); // issue #116
            list.addAll(dev.restjack.draconicascension.riftmagnet.MagnetGameTests.tests()); // issue #121
            list.addAll(dev.restjack.draconicascension.riftmagnet.MagnetPullGameTests.tests());
            list.addAll(ConfigMoveGameTests.tests()); // issue #134
            list.addAll(ConfigRestartGameTests.tests()); // issue #77
            list.addAll(ConfigFollowUpGameTests.tests()); // issue #165
            list.addAll(FeatureMigrationGameTests.tests()); // 14 features on once in old config files
            list.addAll(dev.restjack.draconicascension.ui.UiSoundsGameTests.tests()); // issue #140
            list.addAll(dev.restjack.draconicascension.ui.LiveItemIconGameTests.tests()); // issue #382 (job 382d)
            list.addAll(CommandGameTests.tests()); // issue #132
            list.addAll(ConfigCommandGameTests.tests()); // issue #75
            list.addAll(ReportCommandGameTests.tests()); // issue #453
            list.addAll(dev.restjack.draconicascension.vault.VaultExportGameTests.tests()); // issue #451
            list.addAll(ConfigEditGameTests.tests()); // issue #75
            list.addAll(dev.restjack.draconicascension.catalyst.NetworkMapGameTests.tests()); // issue #10
            list.addAll(dev.restjack.draconicascension.client.AuroraShaderGameTests.tests()); // issue #174
            list.addAll(dev.restjack.draconicascension.ui.SidesNetGameTests.tests()); // issue #182
            list.addAll(dev.restjack.draconicascension.spawner.SpawnerGameTests.tests()); // issue #16
            list.addAll(dev.restjack.draconicascension.ui.CreativeTierGameTests.tests()); // issue #181
            list.addAll(dev.restjack.draconicascension.vault.CreativeVaultGameTests.tests()); // issue #181
            list.addAll(dev.restjack.draconicascension.vault.VaultWeaveGameTests.tests()); // Weave I/O as the vault owner's hand
            list.addAll(dev.restjack.draconicascension.vault.VaultReadGameTests.tests()); // issue #677
            list.addAll(dev.restjack.draconicascension.monitor.ExportComponentsGameTests.tests()); // issue #226
            list.addAll(dev.restjack.draconicascension.perf.PerfGameTests.tests()); // issue #223
            list.addAll(dev.restjack.draconicascension.perf.PerfInventoryGameTests.tests()); // issue #382
            list.addAll(dev.restjack.draconicascension.perf.NetTrafficGameTests.tests()); // issue #448
            list.addAll(dev.restjack.draconicascension.perf.DeBenchGameTests.tests()); // issue #518: Draconic Evolution's blocks in the perf bench
            list.addAll(dev.restjack.draconicascension.chaoscrop.ChaosLightGameTests.tests()); // issue #266
            list.addAll(dev.restjack.draconicascension.chaoscrop.ChaosFertilizerGameTests.tests()); // issue #385
            list.addAll(dev.restjack.draconicascension.client.RenderScratchGameTests.tests()); // issue #294
            list.addAll(dev.restjack.draconicascension.rift.VoidShareGameTests.tests()); // issue #302
            list.addAll(ShowcaseGameTests.tests()); // issue #360
            list.addAll(CreativeTabGameTests.tests()); // issue #379
            list.addAll(dev.restjack.draconicascension.enchanter.EnchanterGameTests.tests()); // issue #422
            list.addAll(dev.restjack.draconicascension.repair.RepairGameTests.tests()); // issue #421
            list.addAll(dev.restjack.draconicascension.disenchanter.DisenchanterGameTests.tests()); // issue #499
            list.addAll(SafetyGapGameTests.tests()); // issue #541: small server-safety gaps
            list.addAll(dev.restjack.draconicascension.quarry.QuarryGameTests.tests()); // issue #511
            list.addAll(dev.restjack.draconicascension.quarry.QuarryModuleGameTests.tests()); // issue #511 part 4a
            list.addAll(dev.restjack.draconicascension.quarry.QuarryOwnModuleGameTests.tests()); // issue #511 part 4b
            list.addAll(dev.restjack.draconicascension.quarry.QuarryPartUseGameTests.tests()); // issue #511 fix: parts open the controller
            list.addAll(dev.restjack.draconicascension.quarry.QuarryInfoGameTests.tests()); // issue #511 part 5
            list.addAll(dev.restjack.draconicascension.quarry.QuarryRestoreGameTests.tests()); // issue #511 follow-up: the restore pass
            list.addAll(dev.restjack.draconicascension.quarry.QuarryRestoreTabGameTests.tests()); // issue #517: the Restore tab and the storage sides
            list.addAll(dev.restjack.draconicascension.quarry.QuarryLookGameTests.tests()); // issue #514: the formed look
            list.addAll(dev.restjack.draconicascension.quarry.QuarryRedstoneGameTests.tests()); // issue #515: redstone control and comparator
            list.addAll(dev.restjack.draconicascension.quarry.QuarryLiquidGameTests.tests()); // issue #516: liquids made solid before mining
            list.addAll(dev.restjack.draconicascension.quarry.QuarryFixGameTests.tests()); // issue #519: fixes from the in-game test, Restore only
            list.addAll(dev.restjack.draconicascension.quarry.QuarryFillGameTests.tests()); // issue #527: Restore on the Job page
            list.addAll(dev.restjack.draconicascension.quarry.QuarryResumeGameTests.tests()); // issue #528 / #525: a reloaded job's chunk, the frame's layer
            list.addAll(dev.restjack.draconicascension.quarry.QuarryJobsGameTests.tests()); // issue #534: the Jobs tab
            list.addAll(dev.restjack.draconicascension.quarry.QuarrySetupGameTests.tests()); // issues #532-#538: the Setup page
            list.addAll(dev.restjack.draconicascension.quarry.QuarryTickGameTests.tests()); // the cheaper server tick: storage caches, synced tags
            list.addAll(dev.restjack.draconicascension.quarry.QuarryReviewGameTests.tests()); // issue #540: fixes from the code review
            list.addAll(dev.restjack.draconicascension.quarry.QuarryWrenchGameTests.tests()); // issue #579: wrench pick-up keeps the modules
            list.addAll(dev.restjack.draconicascension.quarry.QuarryAccessGameTests.tests()); // issue #584: access levels
            list.addAll(dev.restjack.draconicascension.quarry.QuarryReportGameTests.tests()); // issue #582: ore report per job
            list.addAll(dev.restjack.draconicascension.quarry.QuarryHeadsGameTests.tests()); // issue #554: the Heads setting
            list.addAll(dev.restjack.draconicascension.quarry.QuarryPowerGameTests.tests()); // issue #562: an I/O crystal fills the quarry
            list.addAll(dev.restjack.draconicascension.quarry.QuarrySweepGameTests.tests()); // issues #570, #571: the sweep, fossils
            list.addAll(dev.restjack.draconicascension.quarry.QuarryRestoreSourceGameTests.tests()); // issue #573: where Restore takes blocks
            list.addAll(dev.restjack.draconicascension.quarry.QuarryRestorePitGameTests.tests()); // issue #594: Restore only on a pit it did not dig
            list.addAll(dev.restjack.draconicascension.quarry.QuarryRestoreHeadsGameTests.tests()); // issue #593: every head fills its own piece
            list.addAll(dev.restjack.draconicascension.quarry.QuarryStripFillGameTests.tests()); // issue #595: every head fills its strip
            list.addAll(dev.restjack.draconicascension.quarry.QuarryTrashGameTests.tests()); // issue #580: the Filter's Trash switch
            list.addAll(dev.restjack.draconicascension.quarry.QuarryXpGameTests.tests()); // issue #581: the XP Collector and XP tank
            list.addAll(dev.restjack.draconicascension.quarry.QuarryThrottleGameTests.tests()); // issue #520 options 5 and 6: Auto-throttle, Power cap
            list.addAll(dev.restjack.draconicascension.quarry.QuarryComparatorGameTests.tests()); // issue #520 option 8: comparator mode
            list.addAll(dev.restjack.draconicascension.quarry.QuarryGhostGameTests.tests()); // issue #578: the build helper's spots
            list.addAll(dev.restjack.draconicascension.quarry.QuarryFlattenGameTests.tests()); // issue #586: the Flatten shape
            list.addAll(dev.restjack.draconicascension.quarry.QuarryTierGameTests.tests()); // issue #603: every part knows the tier (Jade)
            list.addAll(dev.restjack.draconicascension.quarry.QuarryAuditGameTests.tests()); // issues #630-#638: fixes from the 2026-12-22 code audit
            list.addAll(dev.restjack.draconicascension.chrono.ChronoGameTests.tests()); // issue #512
            list.addAll(dev.restjack.draconicascension.celestial.client.PendantPartsGameTests.tests()); // issue #426
            list.addAll(dev.restjack.draconicascension.lance.LanceCreativeGameTests.tests()); // issue #428
            list.addAll(RecipeScriptGameTests.tests()); // issue #459
            list.addAll(QuarryRecipeGameTests.tests()); // issue #567: the Drake Quarry Controller fallback without drakeGear
            list.addAll(dev.restjack.draconicascension.compat.ComputerGameTests.tests()); // issue #460
            list.addAll(SteadyInHandGameTests.tests()); // issue #508
            list.addAll(AdminCommandGameTests.tests()); // issues #544-#546: /da chunks, /da quarry, /da owner
            list.addAll(WardCommandGameTests.tests()); // issue #547: /da ward
            list.addAll(dev.restjack.draconicascension.ward.WardGuardGameTests.tests()); // issues #660, #663
            list.addAll(dev.restjack.draconicascension.ward.WardFoodGameTests.tests()); // issues #662, #665
            list.addAll(CelestialCommandGameTests.tests()); // issue #548: /da celestial
            list.addAll(RetrogenCommandGameTests.tests()); // issue #549: /da retrogen
            list.addAll(FreshCatalystGameTests.tests()); // issue #607: fresh fusion catalysts carry no data (AE2)
            list.addAll(dev.restjack.draconicascension.reset.ModularResetGameTests.tests()); // issue #612: the reset recipe
            all = List.copyOf(list);
        }
        return all;
    }

    static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    @SubscribeEvent
    static void functions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, helper -> {
            for (Test t : all()) helper.register(id(t.name()), t.code());
        });
    }

    @SubscribeEvent
    static void instances(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> env = event.registerEnvironment(id("default"));
        for (Test t : all()) {
            var function = ResourceKey.create(Registries.TEST_FUNCTION, id(t.name()));
            // #223: each perf_ benchmark gets an environment of its own, so it runs in a batch of its own (no test shares its ticks)
            Holder<TestEnvironmentDefinition<?>> e = t.name().startsWith("perf_") ? event.registerEnvironment(id(t.name())) : env;
            event.registerTest(id(t.name()), new FunctionGameTestInstance(function,
                    new TestData<>(e, id(t.structure()), t.maxTicks(), 0, true)));
        }
    }

    /**
     * The XP an orb holds: its value times how many orbs merged into it. Vanilla merges orbs of the same value into one
     * entity and keeps the number in a private count, so summing {@code getValue()} alone comes up short at random.
     */
    public static int orbXp(net.minecraft.world.entity.ExperienceOrb orb) {
        try {
            java.lang.reflect.Field f = net.minecraft.world.entity.ExperienceOrb.class.getDeclaredField("count");
            f.setAccessible(true);
            return orb.getValue() * Math.max(1, f.getInt(orb));
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("ExperienceOrb.count not found", e);
        }
    }
}
