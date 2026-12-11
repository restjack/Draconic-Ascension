package dev.restjack.draconicascension.weave.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.restjack.draconicascension.client.LineGeo;
import dev.restjack.draconicascension.gadget.client.LookGeo;
import dev.restjack.draconicascension.weave.WeaveLinkChannels;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;

/**
 * The Binder strands (#188, mockup v6): one thin line per channel, side by side, in the channel's colour; threads draw
 * these (#189). Items are dashed, fluids wavy, energy a zigzag spark, redstone a dotted glow
 * ({@link WeaveStrandLook}, #321). The dashes, waves, zigzags, sparks and dots move from the In end to the Out end (still
 * when the channel goes both ways, or with "Moving dashes" off). At most {@link WeaveLinkChannels#MAX_DRAWN}. Links draw
 * as {@link #spiral} instead (option C). #325: no allocation per frame.
 */
final class WeaveStrandGeo {
    private WeaveStrandGeo() {}

    /** Space between strands, dash and gap, wave length and height, all in blocks; speed in blocks per tick. */
    private static final float GAP = 0.07F, DASH = 0.32F, DASH_GAP = 0.2F, WAVE = 0.5F, WAVE_H = 0.025F, DOT = 0.05F, DOT_GAP = 0.18F,
            SPEED = 0.04F;
    /** #321: energy's zigzag length and height, and its sparks' length and gap, in blocks. */
    private static final float ZIG = 0.3F, ZIG_H = 0.03F, SPARK = 0.08F, SPARK_GAP = 0.45F;

    /** Draws the strands {@code st} (type, colour, flags triples) from (x0, y0, z0) to (x1, y1, z1); {@code t}: client ticks, 0 for still. */
    static void strands(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float z0, float x1, float y1, float z1, int[] st, float t) {
        strands(vc, p, x0, y0, z0, x1, y1, z1, st, 0, t);
    }

    /** {@link #strands} with the triples starting at {@code st[from]} (#262: a thread row's strands, without copying them out). */
    static void strands(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float z0, float x1, float y1, float z1, int[] st, int from, float t) {
        float lx = x1 - x0, ly = y1 - y0, lz = z1 - z0, len = (float) Math.sqrt(lx * lx + ly * ly + lz * lz);
        if (len < 1e-3F) return;
        final float dx = lx / len, dy = ly / len, dz = lz / len;
        // u: across the link, level; v: across the link, the other way (for the waves)
        float ul = (float) Math.sqrt(dz * dz + dx * dx);
        final float ux = ul < 1e-3F ? 1 : -dz / ul, uy = 0, uz = ul < 1e-3F ? 0 : dx / ul;
        float vx = dy * uz - dz * uy, vy = dz * ux - dx * uz, vz = dx * uy - dy * ux;
        int n = Math.min((st.length - from) / 3, WeaveLinkChannels.MAX_DRAWN);
        for (int i = 0; i < n; i++) {
            int type = st[from + i * 3], dye = st[from + i * 3 + 1], flags = st[from + i * 3 + 2];
            float off = (i - (n - 1) / 2F) * GAP;
            float sx = x0 + ux * off, sy = y0 + uy * off, sz = z0 + uz * off;
            int rgb = DyeColor.byId(Math.clamp(dye, 0, 15)).getTextureDiffuseColor() & 0xFFFFFF;
            // moving from In to Out: +t along the link for a→b, -t for b→a, still both ways
            WeaveStrandLook.Look look = WeaveStrandLook.of(type);
            float speed = SPEED * WeaveStrandLook.speed(look);
            float shift = flags == 1 ? t * speed : flags == 2 ? -t * speed : 0;
            if (look == WeaveStrandLook.Look.DASHES) {
                dashes(vc, p, sx, sy, sz, dx, dy, dz, len, DASH, DASH_GAP, shift, LookGeo.argb(rgb, 0.95F), 2.5F);
            } else if (look == WeaveStrandLook.Look.WAVE) {
                int col = LookGeo.argb(rgb, 0.95F);
                int steps = Math.max(8, (int) (len / WAVE * 8));
                float px = sx, py = sy, pz = sz;
                for (int k = 1; k <= steps; k++) {
                    float a = len * k / steps, w = (float) Math.sin((a - shift) / WAVE * Math.PI * 2) * WAVE_H;
                    float qx = sx + dx * a + vx * w, qy = sy + dy * a + vy * w, qz = sz + dz * a + vz * w;
                    LineGeo.line(vc, p, px, py, pz, qx, qy, qz, col, 2.5F);
                    px = qx;
                    py = qy;
                    pz = qz;
                }
            } else if (look == WeaveStrandLook.Look.ZIGZAG) { // #321: energy, a lightning line in the colour, bright sparks on it
                int col = LookGeo.argb(LookGeo.mix(rgb, 0xFFFFFF, 0.2F), 0.95F);
                int steps = Math.max(8, (int) (len / ZIG * 8));
                float px = sx, py = sy, pz = sz;
                for (int k = 1; k <= steps; k++) {
                    float a = len * k / steps, w = k == steps ? 0 : WeaveStrandLook.zig(a - shift, ZIG) * ZIG_H; // ends on the point
                    float qx = sx + dx * a + vx * w, qy = sy + dy * a + vy * w, qz = sz + dz * a + vz * w;
                    LineGeo.line(vc, p, px, py, pz, qx, qy, qz, col, 2F);
                    px = qx;
                    py = qy;
                    pz = qz;
                }
                dashes(vc, p, sx, sy, sz, dx, dy, dz, len, SPARK, SPARK_GAP, shift, LookGeo.argb(LookGeo.mix(rgb, 0xFFFFFF, 0.7F), 1F), 4F);
            } else {
                seg(vc, p, sx, sy, sz, dx, dy, dz, 0, len, LookGeo.argb(rgb, 0.3F), 4.5F); // the glow
                dashes(vc, p, sx, sy, sz, dx, dy, dz, len, DOT, DOT_GAP, shift, LookGeo.argb(LookGeo.mix(rgb, 0xFFFFFF, 0.35F), 1F), 3F);
            }
        }
    }

    /** Option C (2026-12-09 mockup): tube half-width, stripe radius, one turn per PITCH, segments per block, colour band length. */
    private static final float TUBE = 0.05F, RADIUS = 0.06F, PITCH = 0.8F, PER_BLOCK = 14, BAND = 0.3F;

    /**
     * A link while the Binder is held (option C, "candy stripe on a glass tube"): a soft glass tube with two stripes
     * winding round it, each changing colour every {@link #BAND} through the link's channels, turning from the In end
     * to the Out end (the way most channels go; still when they go both ways, or with "Moving dashes" off). Every
     * channel shows, whatever how many. #321: an energy channel's bands flicker toward white. {@code st}: type, colour, flags triples; empty: an idle tube only.
     */
    static void spiral(VertexConsumer vc, PoseStack.Pose p, float x0, float y0, float z0, float x1, float y1, float z1, int[] st, float t, int idle) {
        float lx = x1 - x0, ly = y1 - y0, lz = z1 - z0, len = (float) Math.sqrt(lx * lx + ly * ly + lz * lz);
        if (len < 1e-3F) return;
        float dx = lx / len, dy = ly / len, dz = lz / len;
        float ul = (float) Math.sqrt(dz * dz + dx * dx);
        float ux = ul < 1e-3F ? 1 : -dz / ul, uy = 0, uz = ul < 1e-3F ? 0 : dx / ul;
        float vx = dy * uz - dz * uy, vy = dz * ux - dx * uz, vz = dx * uy - dy * ux;
        int n = st.length / 3;
        int[] rgb = rgbScratch(n);
        int r = 0, g = 0, b = 0, ab = 0, ba = 0;
        for (int i = 0; i < n; i++) {
            rgb[i] = DyeColor.byId(Math.clamp(st[i * 3 + 1], 0, 15)).getTextureDiffuseColor() & 0xFFFFFF;
            r += rgb[i] >> 16 & 0xFF;
            g += rgb[i] >> 8 & 0xFF;
            b += rgb[i] & 0xFF;
            if (st[i * 3 + 2] == 1) ab++;
            else if (st[i * 3 + 2] == 2) ba++;
        }
        // the glass: two wide soft lines (a tube seen from any side)
        int glass = n == 0 ? idle : LookGeo.mix((r / n) << 16 | (g / n) << 8 | b / n, 0xFFFFFF, 0.5F);
        float glassA = n == 0 ? 0.35F : 0.28F;
        LineGeo.line(vc, p, x0, y0, z0, x1, y1, z1, LookGeo.argb(glass, glassA * 0.6F), TUBE * 160);
        LineGeo.line(vc, p, x0, y0, z0, x1, y1, z1, LookGeo.argb(glass, glassA), TUBE * 80);
        if (n == 0) return;
        float shift = ab > ba ? t * SPEED : ba > ab ? -t * SPEED : 0;
        int steps = Math.max(8, (int) (len * PER_BLOCK));
        for (int h = 0; h < 2; h++) {
            double phase = h * Math.PI;
            float pxp = 0, pyp = 0, pzp = 0;
            for (int k = 0; k <= steps; k++) {
                float a = len * k / steps;
                double ang = (a - shift) / PITCH * Math.PI * 2 + phase;
                float cs = (float) Math.cos(ang) * RADIUS, sn = (float) Math.sin(ang) * RADIUS;
                float qx = x0 + dx * a + ux * cs + vx * sn, qy = y0 + dy * a + uy * cs + vy * sn, qz = z0 + dz * a + uz * cs + vz * sn;
                if (k > 0) {
                    float mid = a - len / steps / 2;
                    int ch = Math.floorMod((int) Math.floor((mid - shift) / BAND) + 2 * h, n);
                    float white = WeaveStrandLook.bandWhite(st[ch * 3], t); // #321: an energy band flickers toward white
                    int c = white > 0 ? LookGeo.mix(rgb[ch], 0xFFFFFF, white) : rgb[ch];
                    LineGeo.line(vc, p, pxp, pyp, pzp, qx, qy, qz, LookGeo.argb(c, 0.95F), 2.5F);
                }
                pxp = qx;
                pyp = qy;
                pzp = qz;
            }
        }
    }

    /** #325: the channel colours of {@link #spiral}, reused every frame (render thread only); grows when a link has more channels. */
    private static int[] channelRgb = new int[16];

    private static int[] rgbScratch(int n) {
        if (channelRgb.length < n) channelRgb = new int[Math.max(n, channelRgb.length * 2)];
        return channelRgb;
    }

    /**
     * The part of a strand from {@code a} to {@code b} blocks along it; the strand starts at (sx, sy, sz) and runs
     * along (dx, dy, dz). #325: a plain method, so no lambda is made per strand per frame.
     */
    private static void seg(VertexConsumer vc, PoseStack.Pose p, float sx, float sy, float sz, float dx, float dy, float dz, float a, float b, int col, float width) {
        LineGeo.line(vc, p, sx + dx * a, sy + dy * a, sz + dz * a, sx + dx * b, sy + dy * b, sz + dz * b, col, width);
    }

    /** Dashes of length {@code on} with gaps {@code off} on a strand ({@link #seg}), moved {@code shift} along the link. */
    private static void dashes(VertexConsumer vc, PoseStack.Pose p, float sx, float sy, float sz, float dx, float dy, float dz, float len,
                               float on, float off, float shift, int col, float width) {
        float period = on + off, start = Math.floorMod((int) Math.floor(shift / period * 1000), 1000) / 1000F * period - period;
        for (float a = start; a < len; a += period) {
            float a0 = Math.max(0, a), a1 = Math.min(len, a + on);
            if (a1 > a0) seg(vc, p, sx, sy, sz, dx, dy, dz, a0, a1, col, width);
        }
    }

    /** "+N" facing the camera at (x, y, z). */
    static void more(PoseStack pose, SubmitNodeCollector collector, CameraRenderState camera, float x, float y, float z, int n) {
        Font font = Minecraft.getInstance().font;
        var text = Component.literal("+" + n).getVisualOrderText();
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(camera.orientation);
        pose.scale(0.025F, -0.025F, 0.025F);
        collector.submitText(pose, -font.width(text) / 2F, 0, text, false, Font.DisplayMode.NORMAL, LookGeo.FULL_BRIGHT, 0xFFFFFFFF, 0x60000000, 0);
        pose.popPose();
    }
}
