package dev.restjack.draconicascension.monitor;

/**
 * #15: one look at a reactor, taken once a second by the Monitor (plain Java). The percents are what the screens,
 * alarms and redstone use.
 */
public record ReactorReading(ReactorWatch.State state, double temperature, double field, double maxField, long saturation,
                             long maxSaturation, double fuelLeft, double fuelConverted, double generation, double fieldInput) {
    /** Draconic's flow numbers run off the scale in a meltdown or with a full field (its field input divides by the
     * missing field): read as 0 rather than shown as Long.MAX_VALUE OP/t. */
    public static final double FLOW_MAX = 1e15;

    public ReactorReading {
        generation = flow(generation);
        fieldInput = flow(fieldInput);
    }

    private static double flow(double v) {
        return Double.isFinite(v) && Math.abs(v) <= FLOW_MAX ? v : 0;
    }

    /** Nothing read yet (no reactor). */
    public static final ReactorReading NONE = new ReactorReading(ReactorWatch.State.INVALID, 0, 0, 0, 0, 0, 0, 0, 0, 0);

    /** A reading of {@code r} now. */
    public static ReactorReading of(ReactorSource r) {
        return new ReactorReading(ReactorWatch.State.of(r.state()), r.temperature(), r.field(), r.maxField(), r.saturation(),
                r.maxSaturation(), r.fuelLeft(), r.fuelConverted(), r.generation(), r.fieldInput());
    }

    /** Field strength, 0 to 100 (0 with no field at all). */
    public double fieldPct() {
        return pct(field, maxField);
    }

    /** Energy saturation, 0 to 100. */
    public double saturationPct() {
        return pct(saturation, maxSaturation);
    }

    /** Fuel conversion, 0 to 100 (0 with no fuel). */
    public double fuelPct() {
        return pct(fuelConverted, fuelLeft + fuelConverted);
    }

    /** What the reactor gives you per tick: what it makes minus what its field takes. */
    public long net() {
        return Math.round(generation) - Math.round(fieldInput);
    }

    private static double pct(double now, double max) {
        if (!(max > 0) || Double.isNaN(now)) return 0;
        return Math.max(0, Math.min(100, now * 100D / max));
    }
}
