package dev.restjack.draconicascension.quarry;

/**
 * Crystal Quarry rules (#511), plain Java so they are unit tested: the tiers and their numbers, the Lane job's chunk
 * order, the cost of one block with the distance fee, the chunk cap, and the states the screen and Jade show.
 * <p>
 * A Lane job starts at the chunk next to the controller's chunk in the picked direction and walks away from it, one
 * chunk at a time, {@code length} steps long and {@code width} chunks wide (the tier's lane width; across the lane the
 * chunks are centred on the controller's chunk, the extra one of an even width on the right). (#532: Turn at the end
 * was removed; an old save with it loads as the Box it covered, {@link #turnBox}.) Each chunk is mined from its highest block down to the floor Y,
 * one layer at a time, row by row. The whole job's area (every chunk it will mine) must fit under the chunk cap.
 */
public final class QuarryMath {
    private QuarryMath() {}

    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3, CREATIVE = 4, TIERS = 5;
    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic", "creative"};
    /**
     * The most mining heads per tier: the built-in head plus one for each Extra Head module fitted and on, never more than
     * this (#511 part 4b). The heads share the chunk being mined, a strip each (#520), and the Heads setting may use fewer
     * (#554, {@link QuarryHeads}).
     */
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

    /** Largest box side per tier (#511 part 2): Drake 32, Wyvern 64, Draconic 128, Chaotic and Creative 192. */
    public static final int[] BOX_SIDE = {32, 64, 128, 192, 192};
    /** Days the owner may be away before a quarry counts as forgotten (part 2; 0: never). */
    public static final int FORGOTTEN_DAYS = 7;

    /** The server's numbers, one array entry per tier (Drake to Creative). */
    public record Tuning(boolean chunkLoading, boolean onlyOwnerOnline, int maxChunks, double[] speed, long[] opPerBlock,
                         double[] feePercent, int[] laneWidth, long[] buffer, long[] input, int[] boxSide, int forgottenDays) {
        public static final Tuning DEFAULT = new Tuning(true, false, 144,
                new double[]{1, 2, 6, 16, 48}, // #572: was 2 / 4 / 16 / 64 / 128 (QuarrySpeedMigration)
                new long[]{5_000, 4_000, 3_200, 2_500, 0},
                new double[]{2, 2, 2, 1, 0},
                new int[]{1, 1, 2, 3, 3},
                new long[]{2_000_000, 8_000_000, 32_000_000, 128_000_000, 1_000},
                new long[]{20_000, 80_000, 320_000, 1_280_000, 0},
                BOX_SIDE.clone(), FORGOTTEN_DAYS);

        /** Part 1's numbers (the box sides and forgotten days at their defaults). */
        public Tuning(boolean chunkLoading, boolean onlyOwnerOnline, int maxChunks, double[] speed, long[] opPerBlock,
                      double[] feePercent, int[] laneWidth, long[] buffer, long[] input) {
            this(chunkLoading, onlyOwnerOnline, maxChunks, speed, opPerBlock, feePercent, laneWidth, buffer, input, BOX_SIDE.clone(), FORGOTTEN_DAYS);
        }

        /** The same numbers with another cap (GameTests set it on their own block). */
        public Tuning withCap(int cap) {
            return new Tuning(chunkLoading, onlyOwnerOnline, cap, speed, opPerBlock, feePercent, laneWidth, buffer, input, boxSide, forgottenDays);
        }

        /** The same numbers with this speed for every tier (GameTests). */
        public Tuning withSpeed(double blocksPerSecond) {
            double[] s = new double[TIERS];
            java.util.Arrays.fill(s, blocksPerSecond);
            return new Tuning(chunkLoading, onlyOwnerOnline, maxChunks, s, opPerBlock, feePercent, laneWidth, buffer, input, boxSide, forgottenDays);
        }

        /** The same numbers with this lane width for every tier (GameTests). */
        public Tuning withWidth(int width) {
            int[] w = new int[TIERS];
            java.util.Arrays.fill(w, width);
            return new Tuning(chunkLoading, onlyOwnerOnline, maxChunks, speed, opPerBlock, feePercent, w, buffer, input, boxSide, forgottenDays);
        }

        public Tuning withLoading(boolean on, boolean ownerOnline) {
            return new Tuning(on, ownerOnline, maxChunks, speed, opPerBlock, feePercent, laneWidth, buffer, input, boxSide, forgottenDays);
        }

        /** The same numbers with this forgotten-owner limit in days (0: off; GameTests). */
        public Tuning withForgotten(int days) {
            return new Tuning(chunkLoading, onlyOwnerOnline, maxChunks, speed, opPerBlock, feePercent, laneWidth, buffer, input, boxSide, days);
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

    /** #572: the default for how much each head past the first adds, in percent of one head's speed. */
    public static final int EXTRA_HEAD_PERCENT = 50;

    /**
     * #572: the quarry's speed with {@code heads} heads, as a multiple of one head's: each head past the first adds
     * {@code extraPercent} of it (50: two heads 1.5x, three 2x). The heads share it.
     */
    public static double headsFactor(int heads, int extraPercent) {
        return 1 + Math.max(0, extraPercent) / 100.0 * (Math.max(1, heads) - 1);
    }

    /** #572: what each of {@code heads} heads mines a second when the quarry's one-head speed is {@code speed}. */
    public static double perHead(double speed, int heads, int extraPercent) {
        return speed * headsFactor(heads, extraPercent) / Math.max(1, heads);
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

    /** One Lane job: direction, width (chunks across), length (chunks along). */
    public record Lane(int dir, int width, int length) {
        public Lane {
            dir = Math.floorMod(dir, 4);
            width = Math.max(1, width);
            length = Math.max(1, length);
        }

        /** Every chunk the job mines. */
        public int total() {
            return width * length;
        }

        /** {x, z} chunk offset from the controller's chunk of the job's {@code i}th chunk (0 first). */
        public int[] offset(int i) {
            int r = Math.max(0, i) % (width * length);
            int along = r / width + 1, side = r % width - (width - 1) / 2;
            int dx = dx(dir), dz = dz(dir), rx = -dz, rz = dx; // the right-hand side of the direction
            return new int[]{dx * along + rx * side, dz * along + rz * side};
        }
    }

    /**
     * #532: the Box an old Lane with Turn at the end covered: that lane went {@code width} chunks wide out along its
     * direction, moved one lane width to the right and came back, so it is a box of whole chunks 2 x {@code width}
     * across and {@code length} along, placed by hand ({@link #SIDE_MARKED}), from the world's top down to the lane's
     * floor. The controller is at (px, py, pz); {@code minY} / {@code maxY}: the world's.
     */
    public static Spec turnBox(Spec s, int width, int px, int py, int pz, int minY, int maxY) {
        int w = Math.max(1, width), d = s.dir(), dx = dx(d), dz = dz(d), rx = -dz, rz = dx;
        int s0 = -(w - 1) / 2, s1 = s0 + 2 * w - 1, ocx = px >> 4, ocz = pz >> 4;
        int minCx = Integer.MAX_VALUE, minCz = Integer.MAX_VALUE, maxCx = Integer.MIN_VALUE, maxCz = Integer.MIN_VALUE;
        for (int along : new int[]{1, s.length()})
            for (int side : new int[]{s0, s1}) {
                int cx = ocx + dx * along + rx * side, cz = ocz + dz * along + rz * side;
                minCx = Math.min(minCx, cx);
                minCz = Math.min(minCz, cz);
                maxCx = Math.max(maxCx, cx);
                maxCz = Math.max(maxCz, cz);
            }
        int bottom = floor(s.floor(), minY, maxY);
        return s.withMode(BOX).withBox(SIDE_MARKED, (minCx << 4) - px, bottom - py, (minCz << 4) - pz, (maxCx - minCx + 1) * 16,
                Math.max(1, maxY - bottom + 1), (maxCz - minCz + 1) * 16);
    }

    /**
     * #540: an old Turn lane as the Box it covered ({@link #turnBox}) when that Box fits the tier ({@code boxSide}); one
     * too wide stays the plain Lane it was (Turn dropped), so it is never refused or dropped from the queue.
     */
    public static Spec unturn(Spec s, int width, int boxSide, int px, int py, int pz, int minY, int maxY) {
        Spec b = turnBox(s, width, px, py, pz, minY, maxY);
        return b.bw() > boxSide || b.bl() > boxSide ? s : b;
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

    /** The longest lane this tier may set under the cap (0: not even one step fits). */
    public static int maxLength(Tuning u, int tier) {
        return Math.max(0, u.maxChunks()) / width(u, tier);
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
        /** Part 2: the piece of the chunk it walks ({@link #shape}): its west / north corner (chunk-local), width and cells. */
        int x0, z0, w = 16, cells = CELLS;

        /** Part 2: walk only this piece of the chunk (a box or tunnel's part); a whole chunk by default. */
        public void shape(Part p) {
            x0 = p.x0() & 15;
            z0 = p.z0() & 15;
            w = p.width();
            cells = p.cells();
            if (cell >= cells) cell = 0;
        }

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
            if (++cell < cells) return false;
            cell = 0;
            if (--y >= floor) return false;
            nextChunk();
            return true;
        }

        /**
         * #516: the rest of this layer at once (Drain only, whose layer pass already cleared it); returns true when the
         * chunk is done, as {@link #advance}.
         */
        public boolean skipLayer(int floor) {
            cell = cells - 1;
            return advance(floor);
        }

        public void nextChunk() {
            index++;
            top = UNSET;
            y = 0;
            cell = 0;
        }

        public int localX() {
            return x0 + cell % w;
        }

        public int localZ() {
            return z0 + cell / w;
        }
    }

    // ------------------------------------------------------------------ part 2: modes, box, tunnel, the plan of a job

    /**
     * #586: {@link #FLAT}, the Flatten shape: a Box's area (Where, Mark, Start after, Size) levelled at one Y: everything
     * above it is mined and every column below it filled up to it ({@link QuarryFlatten}). Its Y is the box's
     * {@code by} (relative to the controller); its {@code bh} is kept only for going back to Box.
     */
    public static final int LANE = 0, BOX = 1, TUNNEL = 2, FLAT = 3, MODES = 4;
    public static final String[] MODE_NAMES = {"lane", "box", "tunnel", "flatten"};
    /**
     * Box presets: flatten mountain (#586: a shortcut to the Flatten shape, {@link #FLAT}), basement (down from the
     * multiblock's corner), clear to sky (all round).
     */
    public static final int FLATTEN = 0, BASEMENT = 1, CLEAR_SKY = 2;
    public static final String[] PRESET_NAMES = {"flatten", "basement", "sky"};
    public static final int TUNNEL_MIN = 3, TUNNEL_MAX = 9, TUNNEL_LENGTH_MAX = 1024;
    /** A box placed by hand (Laser Drill corners or a preset): resizing keeps its corner, not a side. */
    public static final int SIDE_MARKED = -1;
    /** Torches in a tunnel: one every this many blocks along it. */
    public static final int LIGHT_EVERY = 8;
    /** Jobs waiting in the queue at most. */
    public static final int QUEUE_MAX = 6;
    /** #540: the most a box's corner (relative) and size may be, so sums with a world position never overflow. */
    public static final int BOX_LIMIT = 1 << 24;
    /** The distance from the controller to a box or tunnel's near edge: just past the casings. */
    public static final int GAP = 2;

    /** The largest box side for a tier. */
    public static int boxSide(Tuning u, int tier) {
        return Math.max(1, u.boxSide()[t(tier)]);
    }

    /**
     * One job's settings, as the screen sets them and the queue keeps them. Lane: direction, length, floor (an
     * absolute Y or {@link #FLOOR_BEDROCK}). Box: its west-bottom-north corner relative to the controller and its size
     * (width x, height, length z) and the side it was placed on ({@link #SIDE_MARKED}: by hand). Tunnel: size (3 to 9
     * square), length in blocks, the floor Y relative to the controller, floor and lights on or off. The direction is
     * the Lane's and the Tunnel's; the box keeps its own side. #537: {@code after}, the blocks a Tunnel goes along its
     * direction past the casings before it starts (0: just past them); {@code tmark}: the Tunnel's start was marked with
     * the Laser Drill at ({@code tx}, {@code tz}) relative to the controller (then {@code after} is not used). #540:
     * {@code drain}, Drain only (the Mine row) belongs to the job, so a queued job keeps its own; the box's corner
     * and size are held to {@link #BOX_LIMIT} so no sum with them overflows (a far box is refused, {@link #refusal}).
     */
    public record Spec(int mode, int dir, int length, int floor,
                       int side, int bx, int by, int bz, int bw, int bh, int bl,
                       int tsize, int tlength, int ty, boolean lights, int after, boolean tmark, int tx, int tz, boolean drain) {
        public static final Spec DEFAULT = defaults();

        private static Spec defaults() {
            int[] at = placeBox(NORTH, 16, 16);
            return new Spec(LANE, NORTH, 4, FLOOR_BEDROCK, NORTH, at[0], -15, at[1], 16, 16, 16, TUNNEL_MIN, 32, 0, true, 0, false, 0, 0, false);
        }

        public Spec {
            mode = Math.floorMod(mode, MODES);
            dir = Math.floorMod(dir, 4);
            length = Math.max(1, length);
            side = side < 0 ? SIDE_MARKED : Math.floorMod(side, 4);
            bx = Math.max(-BOX_LIMIT, Math.min(BOX_LIMIT, bx));
            by = Math.max(-BOX_LIMIT, Math.min(BOX_LIMIT, by));
            bz = Math.max(-BOX_LIMIT, Math.min(BOX_LIMIT, bz));
            bw = Math.max(1, Math.min(BOX_LIMIT, bw));
            bh = Math.max(1, Math.min(BOX_LIMIT, bh));
            bl = Math.max(1, Math.min(BOX_LIMIT, bl));
            tsize = Math.max(TUNNEL_MIN, Math.min(TUNNEL_MAX, tsize));
            tlength = Math.max(1, Math.min(TUNNEL_LENGTH_MAX, tlength));
            after = Math.max(0, after);
        }

        public Spec withMode(int m) {
            return new Spec(m, dir, length, floor, side, bx, by, bz, bw, bh, bl, tsize, tlength, ty, lights, after, tmark, tx, tz, drain);
        }

        public Spec withLane(int d, int len, int fl) {
            return new Spec(mode, d, len, fl, side, bx, by, bz, bw, bh, bl, tsize, tlength, ty, lights, after, tmark, tx, tz, drain);
        }

        /** The box as it is (corner and size; {@code sd}: the side it sits on or {@link #SIDE_MARKED}). */
        public Spec withBox(int sd, int x, int y, int z, int w, int h, int l) {
            return new Spec(mode, dir, length, floor, sd, x, y, z, w, h, l, tsize, tlength, ty, lights, after, tmark, tx, tz, drain);
        }

        /**
         * The box resized to {@code w} x {@code h} x {@code l}: on its side it stays centred there; placed by hand it keeps
         * its north-west corner. The top stays where it is (the height grows down).
         */
        public Spec resized(int w, int h, int l) {
            int top = by + bh - 1;
            if (side == SIDE_MARKED) return withBox(side, bx, top - h + 1, bz, w, h, l);
            int[] at = placeBox(side, w, l, after);
            return withBox(side, at[0], top - h + 1, at[1], w, h, l);
        }

        /** The box moved to this side of the controller (same size), {@link #after} blocks out (#538). */
        public Spec onSide(int sd) {
            int[] at = placeBox(sd, bw, bl, after);
            return withBox(sd, at[0], by, at[1], bw, bh, bl);
        }

        public Spec withTunnel(int size, int len, int y, boolean l) {
            return new Spec(mode, dir, length, floor, side, bx, by, bz, bw, bh, bl, size, len, y, l, after, tmark, tx, tz, drain);
        }

        /** #537: where the Tunnel starts: {@code a} blocks past the casings, or (marked) at ({@code x}, {@code z}). */
        public Spec withStart(int a, boolean marked, int x, int z) {
            return new Spec(mode, dir, length, floor, side, bx, by, bz, bw, bh, bl, tsize, tlength, ty, lights, a, marked, x, z, drain);
        }

        /** #540: Drain only (shown as Mine: Drain only) for this job; a Tunnel always digs, so it never has it. */
        public Spec withDrain(boolean d) {
            return new Spec(mode, dir, length, floor, side, bx, by, bz, bw, bh, bl, tsize, tlength, ty, lights, after, tmark, tx, tz, d);
        }

        /** The box's top Y (relative to the controller). */
        public int boxTop() {
            return by + bh - 1;
        }

        /** #586: a Box's area kind (a Box or a Flatten): Where, Mark, Start after and Size work the same. */
        public boolean boxArea() {
            return mode == BOX || mode == FLAT;
        }
    }

    /**
     * Where a box of {@code w} (x) by {@code l} (z) sits on a side of the controller: its near edge {@link #GAP} blocks
     * out (just past the casings), centred across (an even size has the extra block east or south). {x, z} of its
     * north-west corner, relative to the controller.
     */
    public static int[] placeBox(int side, int w, int l) {
        return placeBox(side, w, l, 0);
    }

    /** #538: the same with the box's near edge {@code after} more blocks out (Start after; still centred across). */
    public static int[] placeBox(int side, int w, int l, int after) {
        int g = GAP + Math.max(0, after);
        return switch (Math.floorMod(side, 4)) {
            case NORTH -> new int[]{-(w - 1) / 2, -g - l + 1};
            case SOUTH -> new int[]{-(w - 1) / 2, g};
            case EAST -> new int[]{g, -(l - 1) / 2};
            default -> new int[]{-g - w + 1, -(l - 1) / 2};
        };
    }

    /**
     * A preset applied to a box spec. Flatten (#586): a shortcut to the Flatten shape with the same footprint (on its
     * side, or where it was marked), level at one under the box's depth Y (what the old preset left: everything from
     * the sky down to the depth Y mined); its height is kept for going back to Box. Clear sky: centred on the controller (round the multiblock, which is never mined),
     * from the sky down to its bottom Y. Basement: from just under the controller down, its height kept, one corner
     * touching the multiblock's corner on the picked side (the box runs to the right of that side). {@code py}: the
     * controller's Y; {@code maxY}: the world's highest Y.
     */
    public static Spec preset(Spec s, int preset, int py, int maxY) {
        int side = s.side() == SIDE_MARKED ? NORTH : s.side();
        int bottom = s.by();
        switch (preset) {
            case FLATTEN -> {
                return s.withMode(FLAT).withBox(s.side(), s.bx(), bottom - 1, s.bz(), s.bw(), s.bh(), s.bl());
            }
            case CLEAR_SKY -> {
                int h = Math.max(1, maxY - py - bottom + 1);
                return s.withBox(SIDE_MARKED, -(s.bw() - 1) / 2, bottom, -(s.bl() - 1) / 2, s.bw(), h, s.bl());
            }
            default -> {
                // the box's corner diagonal to the multiblock's left corner (seen from the controller looking to that side)
                int along = side == EAST || side == WEST ? s.bw() : s.bl(), across = side == EAST || side == WEST ? s.bl() : s.bw();
                int x, z;
                switch (side) {
                    case NORTH -> { x = -1; z = -GAP - along + 1; }
                    case SOUTH -> { x = 1 - across + 1; z = GAP; }
                    case EAST -> { x = GAP; z = -1; }
                    default -> { x = -GAP - along + 1; z = 1 - across + 1; }
                }
                int h = s.bh();
                return s.withBox(SIDE_MARKED, x, -h, z, s.bw(), h, s.bl());
            }
        }
    }

    /**
     * #520: head {@code h}'s section of piece {@code p} when {@code n} heads share it: the piece cut into {@code n} strips
     * across its longer side (north to south when it is as long as it is wide), as even as they go. Null when the piece is
     * too narrow to give this head a strip (a piece 2 blocks wide has 2 strips; a third head waits for the next piece).
     */
    public static @org.jetbrains.annotations.Nullable Part strip(Part p, int h, int n) {
        if (n <= 1) return h == 0 ? p : null;
        boolean alongZ = p.z1() - p.z0() >= p.x1() - p.x0();
        int len = alongZ ? p.z1() - p.z0() + 1 : p.width(), k = Math.min(n, len);
        if (h < 0 || h >= k) return null;
        int a = h * len / k, b = (h + 1) * len / k - 1;
        return alongZ ? new Part(p.cx(), p.cz(), p.x0(), p.z0() + a, p.x1(), p.z0() + b, p.top(), p.bottom())
                : new Part(p.cx(), p.cz(), p.x0() + a, p.z0(), p.x0() + b, p.z1(), p.top(), p.bottom());
    }

    /**
     * #523: the chunk borders inside an area from block {@code min} to block {@code max} (inclusive) along one axis: each
     * world coordinate that is a multiple of 16 strictly between the area's two edges ({@code min} and {@code max + 1}).
     */
    public static int[] chunkBorders(int min, int max) {
        int first = Math.floorDiv(min, 16) * 16 + 16, n = Math.max(0, Math.floorDiv(max, 16) - Math.floorDiv(min, 16));
        int[] out = new int[n];
        for (int k = 0; k < n; k++) out[k] = first + 16 * k;
        return out;
    }

    /** The piece of one chunk a job mines: the chunk, the blocks across it (world x0..x1, z0..z1), top and bottom Y. */
    public record Part(int cx, int cz, int x0, int z0, int x1, int z1, int top, int bottom) {
        public int width() {
            return x1 - x0 + 1;
        }

        public int cells() {
            return width() * (z1 - z0 + 1);
        }
    }

    /**
     * A job's plan: its pieces in order. {@link #total} pieces; {@link #chunks} what counts against the cap. #519: in
     * every mode that is the chunks the job touches (one piece each), so the Setup estimate, the Jobs tab's count and
     * the cap all count the same thing. A box that crosses chunk lines touches more chunks than its area (a 16 x 16 box
     * off the grid touches 4).
     */
    public interface Plan {
        int total();

        Part part(int i);

        int chunks();

        /** The outline: world {minX, minY, minZ, maxX, maxY, maxZ} (for the preview). */
        int[] bounds();
    }

    /** A Lane as a plan, from the controller's chunk ({@code ocx}, {@code ocz}). */
    public record LanePlan(Lane lane, int ocx, int ocz, int floor, int maxY) implements Plan {
        public int total() {
            return lane.total();
        }

        public int chunks() {
            return lane.total();
        }

        public Part part(int i) {
            int[] off = lane.offset(i);
            int cx = ocx + off[0], cz = ocz + off[1];
            return new Part(cx, cz, cx << 4, cz << 4, (cx << 4) + 15, (cz << 4) + 15, maxY, floor);
        }

        public int[] bounds() {
            int minX = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
            for (int i = 0; i < total(); i++) {
                Part p = part(i);
                minX = Math.min(minX, p.x0);
                minZ = Math.min(minZ, p.z0);
                maxX = Math.max(maxX, p.x1);
                maxZ = Math.max(maxZ, p.z1);
            }
            return new int[]{minX, floor, minZ, maxX, maxY, maxZ};
        }
    }

    /**
     * A box or tunnel as a plan: the blocks from (minX, minZ) to (maxX, maxZ), top to bottom, cut into chunk pieces.
     * The pieces go along {@code dir} first, nearest first (a box: rows away from the controller; a tunnel: down its
     * length), then across, west to east or north to south.
     */
    public record AreaPlan(int minX, int minZ, int maxX, int maxZ, int top, int bottom, int dir, boolean box) implements Plan {
        private int cminX() { return minX >> 4; }
        private int cmaxX() { return maxX >> 4; }
        private int cminZ() { return minZ >> 4; }
        private int cmaxZ() { return maxZ >> 4; }

        private boolean alongX() {
            return dir == EAST || dir == WEST;
        }

        private int alongCount() {
            return alongX() ? cmaxX() - cminX() + 1 : cmaxZ() - cminZ() + 1;
        }

        private int acrossCount() {
            return alongX() ? cmaxZ() - cminZ() + 1 : cmaxX() - cminX() + 1;
        }

        public int total() {
            return alongCount() * acrossCount();
        }

        /** #519: the chunks it touches, as {@link #total} (was its area in whole chunks for a box). */
        public int chunks() {
            return total();
        }

        public Part part(int i) {
            int n = acrossCount();
            int a = Math.max(0, i) / n, c = Math.max(0, i) % n;
            int cx, cz;
            if (alongX()) {
                cx = dir == EAST ? cminX() + a : cmaxX() - a;
                cz = cminZ() + c;
            } else {
                cz = dir == SOUTH ? cminZ() + a : cmaxZ() - a;
                cx = cminX() + c;
            }
            return new Part(cx, cz, Math.max(minX, cx << 4), Math.max(minZ, cz << 4), Math.min(maxX, (cx << 4) + 15), Math.min(maxZ, (cz << 4) + 15),
                    top, bottom);
        }

        public int[] bounds() {
            return new int[]{minX, bottom, minZ, maxX, top, maxZ};
        }

        /** Blocks inside it. */
        public long volume() {
            return (long) (maxX - minX + 1) * (maxZ - minZ + 1) * Math.max(0, top - bottom + 1);
        }
    }

    /**
     * #537: the point the tunnel's along / across count from, relative to the controller, and its first block along
     * that count: {ox, oz, a0}. Past the casings: the controller, from {@link #GAP} + Start after; marked with the Laser
     * Drill: the marked start block, from 0.
     */
    public static int[] tunnelOrigin(Spec s) {
        return s.tmark() ? new int[]{s.tx(), s.tz(), 0} : new int[]{0, 0, GAP + s.after()};
    }

    /**
     * #537: the furthest a Tunnel may start from the controller (Start after, or a marked start), per tier: its box side.
     * #538: a Box's Start after too.
     */
    public static int tunnelRange(Tuning u, int tier) {
        return boxSide(u, tier);
    }

    /**
     * #540: how far a box may be from the controller: its nearest block at most the tunnel's range past the casings'
     * {@link #GAP} (a box on a side with Start after at its top sits right there).
     */
    public static int boxRange(Tuning u, int tier) {
        return tunnelRange(u, tier) + GAP;
    }

    /** #540: blocks from the controller to the box's nearest block, along x or z, whichever is more (0: over it). */
    public static int boxDistance(Spec s) {
        long x1 = (long) s.bx() + s.bw() - 1, z1 = (long) s.bz() + s.bl() - 1;
        long dx = s.bx() > 0 ? s.bx() : x1 < 0 ? -x1 : 0, dz = s.bz() > 0 ? s.bz() : z1 < 0 ? -z1 : 0;
        return (int) Math.min(Integer.MAX_VALUE, Math.max(dx, dz));
    }

    /** The tunnel's blocks across and along for a spec, relative to the controller: {minX, minZ, maxX, maxZ}. */
    public static int[] tunnelRect(Spec s) {
        int d = s.dir(), dx = dx(d), dz = dz(d), rx = -dz, rz = dx;
        int[] o = tunnelOrigin(s);
        int a0 = o[2], a1 = a0 + s.tlength() - 1, c0 = -(s.tsize() - 1) / 2, c1 = s.tsize() / 2;
        int xa = o[0] + dx * a0 + rx * c0, za = o[1] + dz * a0 + rz * c0, xb = o[0] + dx * a1 + rx * c1, zb = o[1] + dz * a1 + rz * c1;
        return new int[]{Math.min(xa, xb), Math.min(za, zb), Math.max(xa, xb), Math.max(za, zb)};
    }

    /**
     * The plan a spec makes for a controller at (px, py, pz) in a world from {@code minY} to {@code maxY}, with the
     * tier's lane width. Every Y is cut to the world (bedrock itself is never mined: it can't be broken).
     */
    public static Plan plan(Spec s, Tuning u, int tier, int px, int py, int pz, int minY, int maxY) {
        switch (s.mode()) {
            case BOX -> {
                int top = Math.min(maxY, py + s.boxTop()), bottom = Math.max(minY, py + s.by());
                return new AreaPlan(px + s.bx(), pz + s.bz(), px + s.bx() + s.bw() - 1, pz + s.bz() + s.bl() - 1, top, bottom,
                        s.side() == SIDE_MARKED ? SOUTH : s.side(), true);
            }
            case FLAT -> { // #586: from the sky down to just above the level; the fill goes up to it (QuarryFlatten)
                int level = flatY(s, py, minY, maxY);
                return new AreaPlan(px + s.bx(), pz + s.bz(), px + s.bx() + s.bw() - 1, pz + s.bz() + s.bl() - 1, maxY, level + 1,
                        s.side() == SIDE_MARKED ? SOUTH : s.side(), true);
            }
            case TUNNEL -> {
                int[] r = tunnelRect(s);
                int bottom = Math.max(minY, Math.min(maxY, py + s.ty())), top = Math.min(maxY, bottom + s.tsize() - 1);
                return new AreaPlan(px + r[0], pz + r[1], px + r[2], pz + r[3], top, bottom, s.dir(), false);
            }
            default -> {
                Lane lane = new Lane(s.dir(), width(u, tier), s.length());
                return new LanePlan(lane, px >> 4, pz >> 4, floor(s.floor(), minY, maxY), maxY);
            }
        }
    }

    /** #586: a Flatten's level Y for a controller at {@code py}, held to the world (at most one under its top). */
    public static int flatY(Spec s, int py, int minY, int maxY) {
        return (int) Math.max(minY, Math.min(maxY - 1L, (long) py + s.by()));
    }

    /**
     * Why a spec can't run (a refusal's key) or null: over the cap, a box wider than the tier allows, or (#540) a box
     * further from the controller than {@link #boxRange}.
     */
    public static @org.jetbrains.annotations.Nullable String refusal(Spec s, Plan p, Tuning u, int tier) {
        if (s.boxArea() && (s.bw() > boxSide(u, tier) || s.bl() > boxSide(u, tier))) return "box_too_wide";
        if (s.boxArea() && boxDistance(s) > boxRange(u, tier)) return "box_far";
        if (p.chunks() > Math.max(0, u.maxChunks())) return "too_big";
        return null;
    }

    /** The preview's estimate: blocks at most (lane: from the controller's level down), OP and seconds. */
    public record Estimate(long blocks, long op, long seconds) {}

    /**
     * An estimate of a plan's work. A box or tunnel: its whole volume (air and stone alike: the most it can be). A
     * lane: every chunk from the controller's Y down to its floor (the ground is not known before it is mined). OP: each
     * piece at its distance fee from the controller's chunk; seconds at the tier's speed.
     */
    public static Estimate estimate(Plan p, Tuning u, int tier, int px, int py, int pz) {
        long blocks = 0;
        double op = 0;
        int ocx = px >> 4, ocz = pz >> 4;
        for (int i = 0; i < p.total(); i++) {
            Part part = p.part(i);
            int top = p instanceof LanePlan ? Math.min(part.top(), py) : part.top();
            long n = (long) part.cells() * Math.max(0, top - part.bottom() + 1);
            blocks += n;
            op += (double) n * cost(u, tier, distance(part.cx() - ocx, part.cz() - ocz));
        }
        double speed = speed(u, tier);
        long secs = speed <= 0 ? 0 : (long) Math.ceil(blocks / speed);
        return new Estimate(blocks, Math.round(op), secs);
    }

    /** #538: the torches a tunnel puts up at most (one every {@link #LIGHT_EVERY} blocks along it, from the fourth). */
    public static int lightsIn(Spec s) {
        int n = 0, a0 = tunnelOrigin(s)[2];
        for (int a = a0; a < a0 + s.tlength(); a++) if (lightAt(s, a)) n++;
        return n;
    }

    /**
     * True for the tunnel's light spots: every {@link #LIGHT_EVERY} blocks along it from the fourth, on its left wall.
     * {@code along} counts from {@link #tunnelOrigin} (#537).
     */
    public static boolean lightAt(Spec s, int along) {
        return Math.floorMod(along - tunnelOrigin(s)[2] - LIGHT_EVERY / 2, LIGHT_EVERY) == 0;
    }

    /** Has the owner been away too long: away (not online) for at least {@code days} days ({@code days} 0: never). */
    public static boolean forgotten(long nowMs, long seenMs, int days) {
        if (days <= 0 || seenMs <= 0) return false;
        return nowMs - seenMs >= days * 86_400_000L;
    }

    // ------------------------------------------------------------------ states

    /** What the quarry is doing; the screen, Jade and the item tooltip use the same words ({@code state.<key>}). */
    public enum State {
        IDLE("idle"), RUNNING("running"), STOPPED("stopped"), FINISHED("finished"), NOT_FORMED("not_formed"),
        FEATURE_OFF("feature_off"), NO_POWER("no_power"), OUTPUT_FULL("output_full"), PROTECTED("protected"),
        BORDER("border"), OWNER_AWAY("owner_away"), LOADING("loading"), FORGOTTEN("forgotten"),
        /** #511 follow-up: the job is mined and the Restore module puts the land back ({@link QuarryRestore}). */
        RESTORING("restoring"),
        /** #515: the redstone Control stops it (With signal / Without signal / Always off); the job is kept. */
        REDSTONE("redstone"),
        /** #527 redesign: Put land back or Restore is out of dirt and stone; it carries on when more arrive in the storage. */
        NO_BLOCKS("no_blocks");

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
                    || this == NOT_FORMED || this == FEATURE_OFF || this == FORGOTTEN || this == REDSTONE || this == NO_BLOCKS;
        }
    }

    /** What the screen paints a state as: 0 working, 1 waiting, 2 stopped (the shared StatusState colours). */
    public static int colour(State s) {
        return switch (s) {
            case RUNNING, LOADING, FINISHED, RESTORING -> 0;
            case IDLE, STOPPED, OUTPUT_FULL, PROTECTED, BORDER, OWNER_AWAY, FORGOTTEN, REDSTONE, NO_BLOCKS -> 1;
            default -> 2;
        };
    }

    /** #514: the crystal's status codes ({@code QuarryCrystalBlock.Status} in this order). */
    public static final int GLOW_IDLE = 0, GLOW_WORKING = 1, GLOW_WAITING = 2, GLOW_DONE = 3;

    /**
     * #514: what a formed quarry's crystal shows in a state: working while it mines (or loads a chunk, or restores),
     * done when the job is finished, waiting while the job waits for something, idle with no job, stopped, or the
     * feature off.
     */
    public static int glow(State s) {
        return switch (s) {
            case RUNNING, LOADING, RESTORING -> GLOW_WORKING;
            case FINISHED -> GLOW_DONE;
            case IDLE, STOPPED, FEATURE_OFF, NOT_FORMED -> GLOW_IDLE;
            default -> GLOW_WAITING;
        };
    }

    /**
     * #515: the comparator's reading of the job: 0 with no job, 15 when it is finished, 1 to 14 for the job percent
     * (0 to 99) while it runs or waits.
     */
    public static int comparator(boolean job, boolean finished, int percent) {
        if (!job) return finished ? 15 : 0;
        return 1 + Math.min(13, Math.max(0, percent) * 14 / 100);
    }

    /**
     * Chunks the quarry keeps loaded in a state: its own and the one it mines while it runs (or waits at a protected
     * spot, so it sees the protection go), its own alone while it waits for power or room, none otherwise.
     */
    public static int loadedChunks(State s) {
        return switch (s) {
            case RUNNING, LOADING, PROTECTED, BORDER, RESTORING -> 2;
            case NO_POWER, OUTPUT_FULL, REDSTONE, NO_BLOCKS -> 1; // #515: a redstone pause lets the mined chunk go
            default -> 0;
        };
    }

    // ------------------------------------------------------------------ #516: liquids made solid before mining

    /**
     * #516: what a block holds, for the liquid pass: a plain water block (source or flowing), a lava source, flowing lava,
     * a waterlogged block, water held by a block that can't be drained (kelp, seagrass, a bubble column), another fluid
     * (a modded one: left as before), or none.
     */
    public enum Liquid { NONE, WATER, LAVA_SOURCE, LAVA_FLOWING, WATERLOGGED, WATER_PLANT, OTHER }

    /**
     * #516: what the quarry does with one liquid block: Lava to Power pumps it, Liquid Void sends it to a tank (or clears
     * it), or it is made solid (packed ice, obsidian, cobblestone) and then mined; a waterlogged block is drained (its
     * water to the tank with Liquid Void) and then mined; NONE leaves it (stepped over, as before #516).
     */
    public enum LiquidStep { NONE, POWER, VOID, ICE, OBSIDIAN, COBBLE, DRAIN;
        /** True when the step leaves a solid block in place (to be mined, or kept as the area's edge wall). */
        public boolean solid() {
            return this == ICE || this == OBSIDIAN || this == COBBLE || this == DRAIN;
        }
    }

    /**
     * #516: the step for a liquid. Lava to Power ({@code lavaPower}) takes a lava source first, then Liquid Void
     * ({@code liquidVoid}) any water or lava; else water freezes to packed ice, a lava source turns to obsidian and
     * flowing lava to cobblestone. {@code wall}: the built-in edge seal keeps this block as its wall (liquid just outside the area),
     * so it is always made solid, never pumped away. Other fluids are left alone.
     */
    public static LiquidStep liquidStep(Liquid l, boolean lavaPower, boolean liquidVoid, boolean wall) {
        return switch (l) {
            case NONE, OTHER -> LiquidStep.NONE;
            case WATERLOGGED -> LiquidStep.DRAIN;
            case WATER, WATER_PLANT -> liquidVoid && !wall ? LiquidStep.VOID : LiquidStep.ICE;
            case LAVA_SOURCE -> wall ? LiquidStep.OBSIDIAN : lavaPower ? LiquidStep.POWER : liquidVoid ? LiquidStep.VOID : LiquidStep.OBSIDIAN;
            case LAVA_FLOWING -> liquidVoid && !wall ? LiquidStep.VOID : LiquidStep.COBBLE;
        };
    }

    /** #516: the default cost of making one liquid block solid, in percent of a block's cost (server config). */
    public static final int SOLIDIFY_PERCENT = 100;

    /** #516: OP to make one liquid block solid: {@code percent} of a block's {@code cost} (never below 0). */
    public static long solidifyCost(long cost, int percent) {
        if (cost <= 0 || percent <= 0) return 0;
        return cost > Long.MAX_VALUE / percent ? Long.MAX_VALUE / 100 : cost * percent / 100;
    }

    /** #588: how often (ticks) a working quarry picks up loose items, and how old (ticks) an item must be first. */
    public static final int PICKUP_TICKS = 20, PICKUP_AGE = 60;

    /**
     * #588: may the quarry pick up a loose item: not while its pickup delay runs (just thrown by a player), and only once
     * it has lain {@link #PICKUP_AGE} ticks (so a player sees what they dropped before it goes).
     */
    public static boolean pickable(boolean pickupDelay, int age) {
        return !pickupDelay && age >= PICKUP_AGE;
    }
}
