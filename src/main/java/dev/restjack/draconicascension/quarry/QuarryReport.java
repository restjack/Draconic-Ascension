package dev.restjack.draconicascension.quarry;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * #582: the ore report of a job: the ores mined by block (most first), then the totals: blocks mined, drops the Filter
 * voided and liquid sources cleared. The quarry keeps the report of the job now (live on the Jobs card) and the last
 * {@link #KEEP} finished jobs' reports (the Job reports window). Saved as a small tag; a report lists at most
 * {@link #KINDS_MAX} ore kinds (more are counted in {@code more}).
 */
public final class QuarryReport {
    /** Finished jobs' reports kept. */
    public static final int KEEP = 5;
    /** Ore kinds one report lists by name. */
    public static final int KINDS_MAX = 32;
    /** Ores named in the chat summary at a job's end. */
    public static final int CHAT_ORES = 5;

    private final Map<String, Long> ores = new LinkedHashMap<>();
    private long more, voided, liquids;

    /** One ore block (its id) mined. */
    public void ore(String id) {
        Long n = ores.get(id);
        if (n != null) ores.put(id, n + 1);
        else if (ores.size() < KINDS_MAX) ores.put(id, 1L);
        else more++;
    }

    /** {@code n} drops voided by the Filter. */
    public void voided(long n) {
        voided += Math.max(0, n);
    }

    /** A liquid source cleared (Liquid Void, Drain only). */
    public void liquid() {
        liquids++;
    }

    public void clear() {
        ores.clear();
        more = voided = liquids = 0;
    }

    public boolean isEmpty() {
        return ores.isEmpty() && more == 0 && voided == 0 && liquids == 0;
    }

    /** {o: {id: count}, more, v, l}; {@code mined}: the job's blocks mined (the tile counts those), written as {@code m}. */
    public CompoundTag save(long mined) {
        CompoundTag t = new CompoundTag();
        CompoundTag o = new CompoundTag();
        ores.forEach(o::putLong);
        if (!o.isEmpty()) t.put("o", o);
        if (more > 0) t.putLong("more", more);
        if (voided > 0) t.putLong("v", voided);
        if (liquids > 0) t.putLong("l", liquids);
        if (mined > 0) t.putLong("m", mined);
        return t;
    }

    public void load(CompoundTag t) {
        clear();
        CompoundTag o = t.getCompoundOrEmpty("o");
        for (String k : o.keySet()) if (ores.size() < KINDS_MAX) ores.put(k, Math.max(0, o.getLongOr(k, 0L)));
        more = Math.max(0, t.getLongOr("more", 0L));
        voided = Math.max(0, t.getLongOr("v", 0L));
        liquids = Math.max(0, t.getLongOr("l", 0L));
    }

    // ------------------------------------------------------------------ reading a saved report

    /** One ore line: the block id and how many. */
    public record Line(String id, long count) {}

    /** The ores of a saved report, most first (then by id, so the order is fixed). */
    public static List<Line> ores(CompoundTag report) {
        CompoundTag o = report.getCompoundOrEmpty("o");
        List<Line> out = new ArrayList<>();
        for (String k : o.keySet()) {
            long n = o.getLongOr(k, 0L);
            if (n > 0) out.add(new Line(k, n));
        }
        out.sort(Comparator.comparingLong(Line::count).reversed().thenComparing(Line::id));
        return out;
    }

    /** Ore blocks past the {@link #KINDS_MAX} kinds named. */
    public static long more(CompoundTag report) {
        return Math.max(0, report.getLongOr("more", 0L));
    }

    public static long mined(CompoundTag report) {
        return Math.max(0, report.getLongOr("m", 0L));
    }

    public static long voided(CompoundTag report) {
        return Math.max(0, report.getLongOr("v", 0L));
    }

    public static long liquids(CompoundTag report) {
        return Math.max(0, report.getLongOr("l", 0L));
    }

    /** Every ore block mined (named and past the list). */
    public static long oreTotal(CompoundTag report) {
        long n = more(report);
        for (Line l : ores(report)) n += l.count();
        return n;
    }

    // ------------------------------------------------------------------ the history

    /**
     * The history ({l: [report...]}, newest first) with {@code report} put first; at most {@link #KEEP}. {@code spec}:
     * the job's setup ({@link QuarrySpecs} tag), kept with it as {@code spec}; {@code ticks}: the time it worked.
     */
    public static CompoundTag push(CompoundTag history, CompoundTag report, CompoundTag spec, long ticks) {
        CompoundTag r = report.copy();
        if (!spec.isEmpty()) r.put("spec", spec.copy());
        if (ticks > 0) r.putLong("t", ticks);
        ListTag l = new ListTag();
        l.add(r);
        for (Tag e : history.getListOrEmpty("l")) if (l.size() < KEEP && e instanceof CompoundTag c) l.add(c.copy());
        CompoundTag out = new CompoundTag();
        out.put("l", l);
        return out;
    }

    /** The reports kept, newest first. */
    public static List<CompoundTag> list(CompoundTag history) {
        List<CompoundTag> out = new ArrayList<>();
        for (Tag e : history.getListOrEmpty("l")) if (e instanceof CompoundTag c && out.size() < KEEP) out.add(c);
        return out;
    }
}
