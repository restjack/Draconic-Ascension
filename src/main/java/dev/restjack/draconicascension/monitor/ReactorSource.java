package dev.restjack.draconicascension.monitor;

/**
 * #15: a Draconic Reactor as the Monitor sees it. Plain Java so tests and GameTests can hand in a mock reactor;
 * {@link DeReactorSource} wraps Draconic's own reactor core. Read-only except {@link #shutDown}, which is Draconic's own
 * Shutdown button (never anything that stops the field's input).
 */
public interface ReactorSource {
    /** Draconic's state name: INVALID, COLD, WARMING_UP, RUNNING, STOPPING, COOLING or BEYOND_HOPE. */
    String state();

    /** Core temperature in degrees C (20 when cold, 10000 at most). */
    double temperature();

    /** Containment field now and at most. */
    double field();

    double maxField();

    /** Energy saturation now and at most. */
    long saturation();

    long maxSaturation();

    /** Fuel not yet used, and fuel already turned into chaos. */
    double fuelLeft();

    double fuelConverted();

    /** OP/t made. */
    double generation();

    /** OP/t the field needs to hold its level. */
    double fieldInput();

    /** True when Draconic's Shutdown would do something now (running or warming up). */
    boolean canStop();

    /** Draconic's own Shutdown (running or warming up goes to stopping). Does nothing when {@link #canStop} is false. */
    void shutDown();
}
