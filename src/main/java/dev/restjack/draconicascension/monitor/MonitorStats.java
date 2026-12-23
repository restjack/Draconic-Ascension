package dev.restjack.draconicascension.monitor;

import codechicken.lib.data.MCDataOutput;
import com.brandon3055.draconicevolution.blocks.tileentity.TileEnergyCore;
import dev.restjack.draconicascension.rift.RiftWatch;
import org.jetbrains.annotations.Nullable;

/**
 * #462: what one stats packet holds: averages and the 5 min, 1 h and 24 h series. #657: split from
 * {@link TileCoreMonitor}, with the reading of a core's or a channel's history.
 */
record MonitorStats(long avg, long peakIn, long peakOut, float low, int minutes, long[][] series) {
    void write(MCDataOutput out) {
        out.writeLong(avg); out.writeLong(peakIn); out.writeLong(peakOut); out.writeFloat(low); out.writeVarInt(minutes);
        for (long[] s : series) { out.writeVarInt(s.length); for (long v : s) out.writeLong(v); }
    }

    /** Every value in one array, to tell whether anything changed. */
    long[] key() {
        int n = 5;
        for (long[] s : series) n += 1 + s.length;
        long[] k = new long[n];
        k[0] = avg; k[1] = peakIn; k[2] = peakOut; k[3] = Float.floatToIntBits(low); k[4] = minutes;
        int i = 5;
        for (long[] s : series) {
            k[i++] = s.length;
            for (long v : s) k[i++] = v;
        }
        return k;
    }

    /** The stats to send, or null when there is nothing to send (the core's chunk is not loaded, no rift history). */
    @Nullable
    static MonitorStats of(TileCoreMonitor m) {
        if (m.watchesRift()) { // #107: the channel's last minute, in minus out (no hourly or daily history)
            long[] recent = RiftWatch.netHistory(m.riftId());
            if (recent.length == 0) return null;
            return new MonitorStats(0, 0, 0, -1, 0, new long[][]{recent, new long[0], new long[0]});
        }
        TileEnergyCore core = m.findCore();
        // Core's chunk not loaded: send nothing, so the graph and stat cards keep the last series like the main
        // numbers keep their "last seen" values (DA 1.1.1). Before, empty arrays blanked them.
        if (core == null) return null;
        long[] recent = core.recentHistory();
        int n = core.minuteCount;
        long sum = 0, peakIn = 0, peakOut = 0;
        float low = 2;
        long[] hour = new long[Math.min(60, n)], day;
        int last = TileEnergyCore.MINUTE_SAMPLES;
        for (int i = 0; i < hour.length; i++) {
            int j = last - hour.length + i;
            hour[i] = core.minuteNet[j];
            sum += core.minuteNet[j];
            peakIn = Math.max(peakIn, core.minutePeakIn[j]);
            peakOut = Math.max(peakOut, core.minutePeakOut[j]);
        }
        for (int i = last - n; i < last; i++) if (core.minuteLowFill[i] >= 0) low = Math.min(low, core.minuteLowFill[i]);
        int bars = Math.min(60, (n + 23) / 24); // 24 minutes per bar, newest on the right
        day = new long[bars];
        for (int b = 0; b < bars; b++) {
            int end = last - (bars - 1 - b) * 24, start = Math.max(last - n, end - 24);
            long s = 0;
            for (int i = start; i < end; i++) s += core.minuteNet[i];
            day[b] = end > start ? s / (end - start) : 0;
        }
        long avg = hour.length == 0 ? 0 : sum / hour.length;
        return new MonitorStats(avg, peakIn, peakOut, low > 1 ? -1 : low * 100, n, new long[][]{recent, hour, day});
    }
}
