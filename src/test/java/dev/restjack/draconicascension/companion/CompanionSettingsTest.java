package dev.restjack.draconicascension.companion;

import static org.junit.jupiter.api.Assertions.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;

/**
 * #671: the Crystal Companion's own settings (its screen): the start values keep the old behaviour, every value is
 * clamped, bad text changes nothing, the lists stay short and clean, the radius never passes the server's, the
 * "players can hurt it" rule never overrides PvP, and the look bits and save / load round trip.
 */
class CompanionSettingsTest {
    private static final CompanionSettings D = CompanionSettings.DEFAULT;

    @Test
    void defaultsKeepTheOldBehaviour() {
        assertEquals(2, D.stay(), "stays as close as before");
        assertEquals(10F, D.followStart(), "starts following at 10 blocks, as before");
        assertEquals(2F, D.followStop(), "stops at 2, as before");
        assertTrue(D.defend() && D.assist(), "a Fighter defends and joins in, as before");
        assertFalse(D.hostiles() || D.retreat(), "no new fighting by itself");
        assertTrue(D.teleport(), "teleports to its owner");
        assertTrue(D.teleportsAt(12 * 12) && !D.teleportsAt(11 * 11), "from 12 blocks, as vanilla");
        assertEquals(CompanionSettings.HurtBy.ANYONE, D.hurt(), "players can hurt it as before (PvP still rules)");
        assertEquals(CompanionSettings.NO_RGB, D.rgb(), "the tier's own colour");
        assertEquals(1F, D.glowFactor());
        assertEquals(1F, D.volume());
        assertTrue(D.collar() && D.nameTag() && D.replant() && D.bonemeal() && D.xp());
        assertEquals(8, D.guardRadius(8), "the server's guard radius until changed");
        assertEquals(12, D.workRadius(12), "the server's work radius until changed");
        assertTrue(D.save().isEmpty(), "nothing saved for the defaults");
    }

    @Test
    void valuesAreClamped() {
        assertEquals(CompanionSettings.STAY_MAX, D.with(CompanionSettings.STAY, "999").stay());
        assertEquals(CompanionSettings.STAY_MIN, D.with(CompanionSettings.STAY, "-3").stay());
        assertEquals(CompanionSettings.TELEPORT_MAX, D.with(CompanionSettings.TELEPORT_FROM, "1000").teleportFrom());
        assertEquals(CompanionSettings.TELEPORT_MIN, D.with(CompanionSettings.TELEPORT_FROM, "0").teleportFrom());
        assertEquals(CompanionSettings.RADIUS_MAX, D.with(CompanionSettings.GUARD_RADIUS, "5000").guardRadius());
        assertEquals(CompanionSettings.RADIUS_MIN, D.with(CompanionSettings.WORK_RADIUS, "1").workRadius());
        assertEquals(0, D.with(CompanionSettings.WORK_RADIUS, "0").workRadius(), "0 is the server's");
        assertEquals(2, D.with(CompanionSettings.GLOW, "9").glow());
        assertEquals(0, D.with(CompanionSettings.SOUND, "-1").sound());
        assertEquals(CompanionSettings.FILTER_DENY, D.with(CompanionSettings.FILTER_MODE, "7").filterMode());
    }

    @Test
    void badTextChangesNothing() {
        assertEquals(D, D.with(CompanionSettings.STAY, "lots"));
        assertEquals(D, D.with(CompanionSettings.TELEPORT, "maybe"));
        assertEquals(D, D.with(CompanionSettings.HURT, "everyone"));
        assertEquals(D, D.with("no_such_key", "1"));
        assertEquals(D, D.with(CompanionSettings.RGB, "zz"));
        assertSame(CompanionSettings.HurtBy.NOT_OWNER, CompanionSettings.HurtBy.fromId("not_owner"));
        assertNull(CompanionSettings.HurtBy.fromId("nope"));
    }

    @Test
    void radiusNeverBeyondTheServer() {
        CompanionSettings s = D.with(CompanionSettings.GUARD_RADIUS, "40").with(CompanionSettings.WORK_RADIUS, "3");
        assertEquals(8, s.guardRadius(8), "the server's is the most");
        assertEquals(3, s.workRadius(12), "smaller is fine");
        assertEquals(2, CompanionSettings.radius(1, 8), "never under 2");
        assertEquals(1, CompanionSettings.radius(5, 1), "a server limit under 2 still wins");
        assertEquals(8, CompanionSettings.radius(0, 8), "0: the server's");
    }

    @Test
    void playerHurtNeverOverridesPvp() {
        for (boolean pvp : new boolean[]{true, false}) {
            assertFalse(CompanionSettings.mayHurt(CompanionSettings.HurtBy.NOBODY, true, pvp));
            assertFalse(CompanionSettings.mayHurt(CompanionSettings.HurtBy.NOBODY, false, pvp));
            assertFalse(CompanionSettings.mayHurt(CompanionSettings.HurtBy.NOT_OWNER, true, pvp), "Not me: never the owner");
            assertEquals(pvp, CompanionSettings.mayHurt(CompanionSettings.HurtBy.NOT_OWNER, false, pvp), "others only with PvP");
            assertTrue(CompanionSettings.mayHurt(CompanionSettings.HurtBy.ANYONE, true, pvp), "the owner can");
            assertEquals(pvp, CompanionSettings.mayHurt(CompanionSettings.HurtBy.ANYONE, false, pvp), "Anyone never overrides PvP");
        }
    }

    @Test
    void followAndRetreat() {
        CompanionSettings s = D.with(CompanionSettings.STAY, "6");
        assertEquals(6F, s.followStop());
        assertEquals(6F + CompanionSettings.FOLLOW_GAP, s.followStart());
        assertFalse(D.retreats(1F, 30F), "off: never");
        CompanionSettings r = D.with(CompanionSettings.RETREAT, "true");
        assertTrue(r.retreats(8F, 30F), "under a third");
        assertFalse(r.retreats(20F, 30F));
        assertFalse(D.with(CompanionSettings.TELEPORT, "false").teleportsAt(1e6), "teleport off: never");
    }

    @Test
    void listsAndFilter() {
        assertTrue(CompanionSettings.validId("minecraft:wheat"));
        assertTrue(CompanionSettings.validId("mod_x:some/crop.v2"));
        assertFalse(CompanionSettings.validId("Minecraft:Wheat"), "no capitals");
        assertFalse(CompanionSettings.validId("a:b:c"), "one colon");
        assertFalse(CompanionSettings.validId(""));
        assertFalse(CompanionSettings.validId("x".repeat(CompanionSettings.ID_MAX + 1)));
        List<String> many = new ArrayList<>();
        for (int i = 0; i < 40; i++) many.add("minecraft:item_" + i);
        many.add("BAD ID");
        many.add("minecraft:item_0");
        CompanionSettings s = D.withList(CompanionSettings.FILTER, many);
        assertEquals(CompanionSettings.FILTER_MAX, s.filter().size(), "the filter stays short");
        assertFalse(s.filter().contains("BAD ID"));
        assertEquals(CompanionSettings.CROPS_MAX, D.withList(CompanionSettings.CROPS_OFF, many).cropsOff().size());
        CompanionSettings allow = D.withList(CompanionSettings.FILTER, List.of("minecraft:diamond"))
                .with(CompanionSettings.FILTER_MODE, Integer.toString(CompanionSettings.FILTER_ALLOW));
        assertTrue(allow.allowsItem("minecraft:diamond"));
        assertFalse(allow.allowsItem("minecraft:dirt"));
        CompanionSettings deny = allow.with(CompanionSettings.FILTER_MODE, Integer.toString(CompanionSettings.FILTER_DENY));
        assertFalse(deny.allowsItem("minecraft:diamond"));
        assertTrue(deny.allowsItem("minecraft:dirt"));
        assertTrue(D.allowsItem("minecraft:dirt"), "filter off: everything");
        List<String> off = CompanionSettings.toggled(List.of(), "minecraft:wheat");
        assertEquals(List.of("minecraft:wheat"), off);
        assertTrue(CompanionSettings.toggled(off, "minecraft:wheat").isEmpty());
        assertFalse(D.withList(CompanionSettings.CROPS_OFF, off).worksCrop("minecraft:wheat"));
        assertTrue(D.worksCrop("minecraft:wheat"));
    }

    @Test
    void colourAndLook() {
        CompanionSettings s = D.withColour(0x123456, false);
        assertEquals(0x123456, s.rgb());
        assertEquals(CompanionSettings.NO_RGB, D.withColour(-5, false).rgb(), "below 0: the tier's own");
        CompanionSettings r = s.withColour(s.rgb(), true);
        assertTrue(r.rainbow());
        int bits = D.with(CompanionSettings.GLOW, "1").with(CompanionSettings.COLLAR, "false").with(CompanionSettings.NAME_TAG, "false")
                .with(CompanionSettings.AREA, "true").with(CompanionSettings.SOUND, "0").withColour(-1, true).lookBits();
        assertEquals(0.5F, CompanionSettings.glowOf(bits));
        assertFalse(CompanionSettings.collarOf(bits));
        assertFalse(CompanionSettings.nameTagOf(bits));
        assertTrue(CompanionSettings.areaOf(bits));
        assertTrue(CompanionSettings.rainbowOf(bits));
        assertEquals(0F, CompanionSettings.volumeOf(bits));
        int d = CompanionSettings.DEFAULT_LOOK;
        assertEquals(1F, CompanionSettings.glowOf(d));
        assertTrue(CompanionSettings.collarOf(d) && CompanionSettings.nameTagOf(d) && !CompanionSettings.areaOf(d) && !CompanionSettings.rainbowOf(d));
        assertEquals(1F, CompanionSettings.volumeOf(d));
        assertEquals(0xFF0000, CompanionSettings.hsv(0F, 1F, 1F));
        assertEquals(0x00FF00, CompanionSettings.hsv(1F / 3F, 1F, 1F));
        assertEquals(0xFFFFFF, CompanionSettings.hsv(0.5F, 0F, 1F));
        assertNotEquals(CompanionSettings.rainbowAt(0), CompanionSettings.rainbowAt(60), "the rainbow moves");
        assertEquals(CompanionSettings.rainbowAt(0), CompanionSettings.rainbowAt(180), "and comes round");
    }

    @Test
    void saveAndLoad() {
        CompanionSettings s = D.with(CompanionSettings.STAY, "5").with(CompanionSettings.HURT, "nobody").with(CompanionSettings.TELEPORT, "false")
                .withList(CompanionSettings.FILTER, List.of("minecraft:diamond", "minecraft:emerald")).withColour(0x33CC99, false);
        Map<String, String> saved = s.save();
        assertFalse(saved.containsKey(CompanionSettings.COLLAR), "only what changed");
        assertEquals(s, CompanionSettings.load(saved));
        assertEquals(s, CompanionSettings.load(s.values()));
        assertEquals(D, CompanionSettings.load(Map.of("stay", "x", "junk", "1")), "bad saved values load as the start ones");
        assertEquals(s.hashCode(), CompanionSettings.load(saved).hashCode());
    }

    @Test
    void areaBoxes() {
        int[] g = CompanionRules.areaBox(CompanionRules.Role.GUARD, 8);
        assertArrayEquals(new int[]{-8, -1, -8, 8, 3, 8}, g);
        int[] f = CompanionRules.areaBox(CompanionRules.Role.FARMER, 5);
        assertEquals(-5, f[0]);
        assertEquals(5, f[5]);
    }
}
