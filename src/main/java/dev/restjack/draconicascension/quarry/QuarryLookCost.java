package dev.restjack.draconicascension.quarry;

/**
 * #592: what each "Quarry animation" look draws for one quarry, the plain counts (no game classes, so it is unit tested).
 * The client ({@code quarry.client.QuarryFrameFx}) draws from these, so Light costs clearly less than Full:
 * <ul>
 *   <li>Full: the crystal (core and 8 edges), the chunk frame (4 edges and 4 corner beams), {@value QuarrySwarm#SHARDS}
 *       shards a head each with its ray to the block, an arc of {@value QuarrySwarm#ARC_FULL} beams a head, the
 *       game's own break particles (up to {@value #VANILLA_BREAK} a block), sparks.</li>
 *   <li>Light: the crystal, the frame's 4 edges (no corner beams), one shard a head with one laser down to the block,
 *       an arc of {@value QuarrySwarm#ARC_LIGHT} beams, {@value #BREAK_LIGHT} break particles a block; no sparks.</li>
 *   <li>Off: each head's laser only, no break particles (the cheapest).</li>
 * </ul>
 */
public final class QuarryLookCost {
    private QuarryLookCost() {}

    /** The game's own break effect: 4 x 4 x 4 particles a block (Full). */
    public static final int VANILLA_BREAK = 64;
    /** Light's break particles a block. */
    public static final int BREAK_LIGHT = 4;
    /** The crystal's beams: its core and 8 edges. */
    public static final int CRYSTAL = 9;

    /** Break particles a mined block shows: Full the game's own effect, Light a few, Off none. */
    public static int breakParticles(QuarryFrame.Look look) {
        return switch (look) {
            case FULL -> VANILLA_BREAK;
            case LIGHT -> BREAK_LIGHT;
            case OFF -> 0;
        };
    }

    /** Shards orbiting each head. */
    public static int shardsPerHead(QuarryFrame.Look look) {
        return switch (look) {
            case FULL -> QuarrySwarm.SHARDS;
            case LIGHT -> 1;
            case OFF -> 0;
        };
    }

    /** Thin rays from each shard down to the block (Full only: one a shard). */
    public static int raysPerHead(QuarryFrame.Look look) {
        return look == QuarryFrame.Look.FULL ? shardsPerHead(look) : 0;
    }

    /** One laser a head down onto its block: Light (from its shard) and Off (from over the block). */
    public static int lasersPerHead(QuarryFrame.Look look) {
        return look == QuarryFrame.Look.FULL ? 0 : 1;
    }

    /** The crystal's beams (Full and Light). */
    public static int crystalBeams(QuarryFrame.Look look) {
        return look == QuarryFrame.Look.OFF ? 0 : CRYSTAL;
    }

    /** The chunk frame ({@link QuarryBorder}): Full its 4 edges and 4 corner beams, Light the edges only, Off none. */
    public static int frameBeams(QuarryFrame.Look look) {
        return switch (look) {
            case FULL -> 8;
            case LIGHT -> 4;
            case OFF -> 0;
        };
    }

    /** Beams one working quarry with {@code heads} heads draws at most (not counting ore, put-back, finish or Beacon beams). */
    public static int beams(QuarryFrame.Look look, int heads) {
        int perHead = shardsPerHead(look) + raysPerHead(look) + lasersPerHead(look) + QuarrySwarm.arcSegments(look);
        return crystalBeams(look) + frameBeams(look) + Math.max(0, heads) * perHead;
    }

    /**
     * #592: segment {@code seg} of an {@code n}-beam arc draws a glowing cap at its start: only the first one, at the
     * crystal (the joints in between had two caps on top of each other, hidden in the arc's own glow).
     */
    public static boolean arcCapStart(int seg, int n) {
        return seg == 0;
    }

    /** #592: and at its end: only the last one, at the head's shards. */
    public static boolean arcCapEnd(int seg, int n) {
        return seg == n - 1;
    }
}
