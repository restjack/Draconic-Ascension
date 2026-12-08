package dev.restjack.draconicascension.ui;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.List;

/**
 * Sounds (#140): the repeat gap ({@link UiSounds#due}) lets a sound through once per gap, and the shared set keeps
 * its numbers (click at pitch 1 like Brandon's Core, a bell no louder than full volume, gaps of at least half a second).
 */
public final class UiSoundsGameTests {
    private UiSoundsGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(
                new DAGameTests.Test("ui_sounds_repeat_gap", DAGameTests.AIR_5x4x5, 20, UiSoundsGameTests::gap),
                new DAGameTests.Test("ui_sounds_set", DAGameTests.AIR_5x4x5, 20, UiSoundsGameTests::set),
                new DAGameTests.Test("ui_sounds_travel_gaps", DAGameTests.AIR_5x4x5, 20, UiSoundsGameTests::gaps));
    }

    /** #162: the teleport whoosh guard is per traveller and forgets old keys. */
    static void gaps(GameTestHelper helper) {
        UiSounds.Gaps<String> g = new UiSounds.Gaps<>(UiSounds.TRAVEL_GAP_TICKS);
        helper.assertTrue(g.due("a", 100), "first trip: whoosh");
        helper.assertFalse(g.due("a", 105), "a hop straight back: no second whoosh");
        helper.assertTrue(g.due("b", 105), "another traveller has their own gap");
        helper.assertTrue(g.due("a", 100 + UiSounds.TRAVEL_GAP_TICKS), "a full gap later: whoosh");
        for (int i = 0; i < 200; i++) g.due("p" + i, 1000L + i * UiSounds.TRAVEL_GAP_TICKS);
        helper.assertTrue(g.size() < 100, "old keys are forgotten: " + g.size());
        helper.assertTrue(UiSounds.TRAVEL_VOLUME > 0 && UiSounds.TRAVEL_VOLUME <= 0.5F, "whoosh is soft");
        helper.succeed();
    }

    static void gap(GameTestHelper helper) {
        int g = UiSounds.MACHINE_GAP_TICKS;
        helper.assertTrue(UiSounds.due(0, -1, g), "never played: plays");
        helper.assertTrue(UiSounds.due(500, -1, g), "never played, later: plays");
        helper.assertFalse(UiSounds.due(100, 100, g), "same tick: no");
        helper.assertFalse(UiSounds.due(100 + g - 1, 100, g), "one tick short of the gap: no");
        helper.assertTrue(UiSounds.due(100 + g, 100, g), "a full gap: plays");
        helper.assertTrue(UiSounds.due(50, 100, g), "time went back (a new world clock): plays");
        // a strike every 2 ticks for 2 seconds: 4 sounds, not 20
        long last = -1;
        int played = 0;
        for (long t = 0; t < 40; t += 2) {
            if (UiSounds.due(t, last, g)) {
                last = t;
                played++;
            }
        }
        helper.assertValueEqual(played, 4, "sounds in 2 s of strikes");
        helper.succeed();
    }

    static void set(GameTestHelper helper) {
        helper.assertTrue(UiSounds.CLICK_PITCH == 1F, "click pitch is Brandon's Core's 1");
        helper.assertTrue(UiSounds.ALARM_VOLUME > 0 && UiSounds.ALARM_VOLUME <= 1F, "alarm bell no louder than full volume");
        helper.assertTrue(UiSounds.ALARM_PITCH > 0.5F && UiSounds.ALARM_PITCH < 1F, "alarm bell low");
        helper.assertTrue(UiSounds.ALARM_GAP_TICKS >= 20 && UiSounds.ALARM_GAP_TICKS % 20 == 0, "alarm rings at most once a second, on whole seconds");
        helper.assertTrue(UiSounds.MACHINE_GAP_TICKS >= 10, "machine sound at most twice a second");
        helper.succeed();
    }
}
