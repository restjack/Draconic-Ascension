package dev.restjack.draconicascension.celestial.client;

import dev.restjack.draconicascension.DAGameTests;
import net.minecraft.gametest.framework.GameTestHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * #426: the Celestial Manipulator's pendant is captured once as three parts (metal, trim, glass per tier) instead of
 * being written face by face every frame. {@link #old} is the per-frame code from main before #426, in pendant space
 * (both paths apply the pose the same way). The glass part must be the old glass draw vertex for vertex; the metal and
 * trim parts, with the tint and light the renderer gives them, the old metal draw's faces of that kind in the same
 * order. Runs on the test server (joml), so it reads the geometry class, not the renderer.
 */
public final class PendantPartsGameTests {
    private PendantPartsGameTests() {}

    public static List<DAGameTests.Test> tests() {
        return List.of(new DAGameTests.Test("celestial_pendant_parts_match_old", DAGameTests.AIR_5x4x5, 20, PendantPartsGameTests::parts));
    }

    private static final int FULL_BRIGHT = 0xF000F0;

    /** One written corner: x, y, z, colour, u, v, light, normal. */
    record V(float x, float y, float z, int colour, float u, float v, int light, float nx, float ny, float nz) {}

    /** The old per-frame emit (PendantModel before #426), the pose and the (always empty) overlay left out. */
    private static List<V> old(int tier, int light, boolean glass) {
        List<V> out = new ArrayList<>();
        for (PendantGeo.Face f : PendantGeo.FACES) {
            boolean lit = f.kind() == PendantGeo.K_CRYSTAL || f.kind() == PendantGeo.K_GLOW;
            if (lit != glass) continue;
            int argb = switch (f.kind()) {
                case PendantGeo.K_TRIM -> PendantGeo.TRIM_RGB[tier];
                case PendantGeo.K_CRYSTAL -> PendantGeo.CRYSTAL_RGB[tier];
                case PendantGeo.K_GLOW -> PendantGeo.GLOW_RGB[tier];
                default -> PendantGeo.METAL_RGB[tier];
            };
            int l = lit ? FULL_BRIGHT : light;
            for (int i = 0; i < 4; i++) out.add(v(f, i, argb, l, 1));
            for (int i = 3; i >= 0; i--) out.add(v(f, i, argb, l, -1));
        }
        return out;
    }

    private static V v(PendantGeo.Face f, int i, int argb, int light, float sign) {
        return new V(f.xyz()[i * 3], f.xyz()[i * 3 + 1], f.xyz()[i * 3 + 2], argb, f.uv()[i * 2], f.uv()[i * 2 + 1], light,
                f.nx() * sign, f.ny() * sign, f.nz() * sign);
    }

    private static List<V> part(int kind, int tier, int light) {
        List<V> out = new ArrayList<>();
        PendantGeo.emit((x, y, z, c, u, vv, l, nx, ny, nz) -> out.add(new V(x, y, z, c, u, vv, l, nx, ny, nz)), kind, tier, light);
        return out;
    }

    /** What the tinted draw shows: every corner in the tint and light ({@code CachedGeo.submitTinted}). */
    private static List<V> tinted(List<V> part, int argb, int light) {
        List<V> out = new ArrayList<>();
        for (V v : part) out.add(new V(v.x, v.y, v.z, argb, v.u, v.v, light, v.nx, v.ny, v.nz));
        return out;
    }

    /** Compares bit for bit (records compare floats with Float.compare, so -0 and 0 count as different, as wanted). */
    private static void same(GameTestHelper helper, List<V> was, List<V> now, String what) {
        if (was.size() != now.size()) helper.fail(what + ": " + was.size() + " corners before, " + now.size() + " now");
        for (int i = 0; i < was.size(); i++)
            if (!was.get(i).equals(now.get(i))) helper.fail(what + ", corner " + i + ": was " + was.get(i) + ", now " + now.get(i));
    }

    static void parts(GameTestHelper helper) {
        int[] lights = {0, 0x00F000, 0xF000F0, 0x7000A0};
        for (int tier = 0; tier < 4; tier++) {
            same(helper, old(tier, FULL_BRIGHT, true), part(-1, tier, FULL_BRIGHT), "glass, tier " + tier);
            for (int light : lights) {
                List<V> was = old(tier, light, false), wasMetal = new ArrayList<>(), wasTrim = new ArrayList<>();
                int at = 0;
                for (PendantGeo.Face f : PendantGeo.FACES) {
                    if (f.kind() != PendantGeo.K_METAL && f.kind() != PendantGeo.K_TRIM) continue;
                    (f.kind() == PendantGeo.K_METAL ? wasMetal : wasTrim).addAll(was.subList(at, at + 8));
                    at += 8;
                }
                if (at != was.size()) helper.fail("an old metal corner is in neither part");
                same(helper, wasMetal, tinted(part(PendantGeo.K_METAL, -1, 0), PendantGeo.METAL_RGB[tier], light), "metal, tier " + tier);
                same(helper, wasTrim, tinted(part(PendantGeo.K_TRIM, -1, 0), PendantGeo.TRIM_RGB[tier], light), "trim, tier " + tier);
            }
        }
        int written = part(PendantGeo.K_METAL, -1, 0).size() + part(PendantGeo.K_TRIM, -1, 0).size() + part(-1, 0, FULL_BRIGHT).size();
        if (written != PendantGeo.FACES.size() * 8) helper.fail("the parts hold " + written + " corners, the faces " + PendantGeo.FACES.size() * 8);
        helper.succeed();
    }
}
