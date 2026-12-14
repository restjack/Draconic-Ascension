package dev.restjack.draconicascension.quarry;

/**
 * Crystal Quarry rules (#511), plain Java so they are unit tested: the tiers and their numbers, the Lane job's chunk
 * order, the cost of one block with the distance fee, the chunk cap, and the states the screen and Jade show.
 * <p>
 * A Lane job starts at the chunk next to the controller's chunk in the picked direction and walks away from it, one
 * chunk at a time, {@code length} steps long and {@code width} chunks wide (the tier's lane width; across the lane the
 * chunks are centred on the controller's chunk, the extra one of an even width on the right). With Turn on it then
 * shifts one lane width to the right and comes back. Each chunk is mined from its highest block down to the floor Y,
 * one layer at a time, row by row. The whole job's area (every chunk it will mine) must fit under the chunk cap.
 */
public final class QuarryMath {
    private QuarryMath() {}

    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3, CREATIVE = 4, TIERS = 5;
    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic", "creative"};
    /** Mining heads per tier (a stat for now; Extra Head modules are part 4 of #511). */
    public static final int[] HEADS = {1, 1, 2, 3, 3};
    /** Module slots per tier (part 4 of #511; shown as a stat). Creative has every module built in. */
    public static final int[] MODULE_SLOTS = {2, 4, 6, 8, 0};

    /** Directions: north (-z), east (+x), south (+z), west (-x). */
    public static final int NORTH = 0, EAST = 1, SOUTH = 2, WEST = 3;
    public static final String[] DIR_NAMES = {"north", "east", "south", "west"};
    /** The floor setting that means "down to bedrock" (the world's lowest Y; bedrock itself is never mined). */
    public static final int FLOOR_BEDROCK = Integer.MIN_VALUE;
    /** Blocks in one layer of a chunk. */
    public static final int CELLS = 256;

    /** The server's numbers, one array entry per tier (Drake to Creative). */
    public record Tuning(boolean chunkLoading, boolean onlyOwnerOnline, int maxChunks, double[] speed, long[] opPerBlock,
                         double[] feePercent, int[] laneWidth, long[] buffer, long[] input) {
        public static final Tuning DEFAULT = new Tuning(true, false, 144,
                new double[]{2, 4, 16, 64, 128},
                new long[]{5_000, 4_000, 3_200, 2_500, 0},
                new double[]{2, 2, 2, 1, 0},
                new int[]{1, 1, 2, 3, 3},
                new long[]{2_000_000, 8_000_000, 32_000_000, 128_000_000, 1_000},
                new long[]{20_000, 80_000, 320_000, 1_280_000, 0});

        /** The same numbers with another cap (GameTests set it on their own block). */
        public Tuning withCap(int cap) {
            return new Tuning(chunkLoading, onlyOwnerOnline, cap, speed, opPerBlock, feePercent, laneWidth, buffer, input);
        }

        /** The same numbers with this speed for every tier (GameTests). */
        public Tuning withSpeed(double blocksPerSecond) {
            double[] s = new double[TIERS];
            java.util.Arrays.fill(s, blocksPerSecond);
            return new Tuning(chunkLoading, onlyOwnerOnline, maxChunks, s, opPerBlock, feePercent, laneWidth, buffer, input);
        }

        /** The same numbers with this lane width for every tier (GameTests). */
        public Tuning withWidth(int width) {
            int[] w = new int[TIERS];
            java.util.Arrays.fill(w, width);
            return new Tuning(chunkLoading, onlyOwnerOnline, maxChunks, speed, opPerBlock, feePercent, w, buffer, input);
        }

        public Tuning withLoading(boolean on, boolean ownerOnline) {
            return new Tuning(on, ownerOnline, maxChunks, speed, opPerBlock, feePercent, laneWidth, buffer, input);
        }
    }

    static int t(int tier) {
        return Math.max(0, Math.min(TIERS - 1, tier));
    }

    public static boolean creative(int tier) {
        return t(tier) == CREATIVE;
    }

    public static int width(Tuning u, int tier) {
        return Math.max(1, u.laneWidth()[t(tier)]);
    }

    public static double speed(Tuning u, int tier) {
        return Math.max(0, u.speed()[t(tier)]);
    }

    public static long buffer(Tuning u, int tier) {
        return Math.max(1, u.buffer()[t(tier)]);
    }

    public static long input(Tuning u, int tier) {
        return Math.max(0, u.input()[t(tier)]);
    }

    /**
     * OP for one block {@code distance} chunks from the controller: the tier's cost plus the fee, a share of it for each
     * chunk (2% a chunk, Chaotic 1%). Creative is free.
     */
    public static long cost(Tuning u, int tier, int distance) {
        int i = t(tier);
        if (i == CREATIVE) return 0;
        double base = Math.max(0, u.opPerBlock()[i]);
        double fee = Math.max(0, u.feePercent()[i]) / 100.0 * Math.max(0, distance);
        return Math.round(base * (1 + fee));
    }

    /** Chunks between two chunks, counted the long way round a square (a diagonal step is one). */
    public static int distance(int dx, int dz) {
        return Math.max(Math.abs(dx), Math.abs(dz));
    }

    // ------------------------------------------------------------------ the lane

    /** One Lane job: direction, width (chunks across), length (chunks along), turn at the end. */
    public record Lane(int dir, int width, int length, boolean turn) {
        public Lane {
            dir = Math.floorMod(dir, 4);
            width = Math.max(1, width);
            length = Math.max(1, length);
        }

        public int passes() {
            return turn ? 2 : 1;
        }

        /** Every chunk the job mines. */
        public int total() {
            return width * length * passes();
        }

        /** {x, z} chunk offset from the controller's chunk of the job's {@code i}th chunk (0 first). */
        public int[] offset(int i) {
            int perPass = width * length;
            int pass = Math.min(passes() - 1, Math.max(0, i) / perPass), r = Math.max(0, i) % perPass;
            int step = r / width, across = r % width;
            int along = pass == 0 ? step + 1 : length - step;
            int side = across - (width - 1) / 2 + pass * width;
            int dx = dx(dir), dz = dz(dir), rx = -dz, rz = dx; // the right-hand side of the direction
            return new int[]{dx * along + rx * side, dz * along + rz * side};
        }
    }

    public static int dx(int dir) {
        return switch (Math.floorMod(dir, 4)) {
            case EAST -> 1;
            case WEST -> -1;
            default -> 0;
        };
    }

    public static int dz(int dir) {
        return switch (Math.floorMod(dir, 4)) {
            case NORTH -> -1;
            case SOUTH -> 1;
            default -> 0;
        };
    }

    /** The longest lane this tier may set with Turn on or off under the cap (0: not even one step fits). */
    public static int maxLength(Tuning u, int tier, boolean turn) {
        int per = width(u, tier) * (turn ? 2 : 1);
        return Math.max(0, u.maxChunks()) / per;
    }

    /** True when the whole job's area fits under the cap. */
    public static boolean fits(Tuning u, Lane lane) {
        return lane.total() <= Math.max(0, u.maxChunks());
    }

    /** The floor Y a job mines down to in a world whose lowest Y is {@code minY}. */
    public static int floor(int setting, int minY, int maxY) {
        return setting == FLOOR_BEDROCK ? minY : Math.max(minY, Math.min(maxY, setting));
    }

    // ------------------------------------------------------------------ the cursor inside one job

    /**
     * Where a job is: the chunk ({@link #index}), the top Y found when that chunk began ({@link #top}, or
     * {@link #UNSET} before), the layer and the block in it. {@link #advance} steps one block, layer by layer down.
     */
    public static final class Cursor {
        public static final int UNSET = Integer.MIN_VALUE;
        public int index, top = UNSET, y, cell;

        /** Starts the current chunk at {@code top} (its highest block); returns false when it has nothing above the floor. */
        public boolean begin(int top, int floor) {
            this.top = top;
            y = top;
            cell = 0;
            if (top < floor) {
                nextChunk();
                return false;
            }
            return true;
        }

        public boolean started() {
            return top != UNSET;
        }

        /** One block on; returns true when the chunk is done (then the cursor is on the next chunk, not started). */
        public boolean advance(int floor) {
            if (++cell < CELLS) return false;
            cell = 0;
            if (--y >= floor) return false;
            nextChunk();
            return true;
        }

        public void nextChunk() {
            index++;
            top = UNSET;
            y = 0;
            cell = 0;
        }

        public int localX() {
            return cell & 15;
        }

        public int localZ() {
            return cell >> 4;
        }
    }

    // ------------------------------------------------------------------ states

    /** What the quarry is doing; the screen, Jade and the item tooltip use the same words ({@code state.<key>}). */
    public enum State {
        IDLE("idle"), RUNNING("running"), STOPPED("stopped"), FINISHED("finished"), NOT_FORMED("not_formed"),
        FEATURE_OFF("feature_off"), NO_POWER("no_power"), OUTPUT_FULL("output_full"), PROTECTED("protected"),
        BORDER("border"), OWNER_AWAY("owner_away"), LOADING("loading");

        private final String key;

        State(String key) {
            this.key = key;
        }

        public String key() {
            return key;
        }

        public static State of(int i) {
            State[] v = values();
            return i >= 0 && i < v.length ? v[i] : IDLE;
        }

        /** True while the job is paused and waits for something (not stopped, not done). */
        public boolean waiting() {
            return this == NO_POWER || this == OUTPUT_FULL || this == PROTECTED || this == BORDER || this == OWNER_AWAY
                    || this == NOT_FORMED || this == FEATURE_OFF;
        }
    }

    /** What the screen paints a state as: 0 working, 1 waiting, 2 stopped (the shared StatusState colours). */
    public static int colour(State s) {
        return switch (s) {
            case RUNNING, LOADING, FINISHED -> 0;
            case IDLE, STOPPED, OUTPUT_FULL, PROTECTED, BORDER, OWNER_AWAY -> 1;
            default -> 2;
        };
    }

    /**
     * Chunks the quarry keeps loaded in a state: its own and the one it mines while it runs (or waits at a protected
     * spot, so it sees the protection go), its own alone while it waits for power or room, none otherwise.
     */
    public static int loadedChunks(State s) {
        return switch (s) {
            case RUNNING, LOADING, PROTECTED, BORDER -> 2;
            case NO_POWER, OUTPUT_FULL -> 1;
            default -> 0;
        };
    }
}
