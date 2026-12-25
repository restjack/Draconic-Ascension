package dev.restjack.draconicascension.vault;

import java.util.Locale;

/**
 * Rift Vault rules with no Minecraft types (job 19), so they can be unit-tested: tiers, slots and multipliers, side
 * I/O, who may open and change what (rule A: settings change only at the vault), when to ask before a re-key, and the
 * comparator.
 */
public final class VaultLogic {
    private VaultLogic() {}

    public static final int DRAKE = 0, WYVERN = 1, DRACONIC = 2, CHAOTIC = 3, TIERS = 4;
    public static final String[] TIER_NAMES = {"drake", "wyvern", "draconic", "chaotic"};
    /**
     * Default slots per tier (the owner, 2026-12-03). Run 2g: the tier sets slots and card slots; without a stack card a slot
     * holds one stack. The per-tier stack multiplier is gone (upgrade cards replace it, docs/jobs/19-run-2f-2g.md).
     */
    public static final int[] DEFAULT_SLOTS = {60, 90, 135, 180};
    /** Card slots per tier (run 2g): Drake 1, Wyvern 2, Draconic 3, Chaotic 4. A double vault gets no extra. */
    public static final int[] DEFAULT_CARD_SLOTS = {1, 2, 3, 4};
    /** Stacks per slot with the Drake / Wyvern / Draconic / Chaotic Stack card (run 2g). */
    public static final int[] DEFAULT_STACK_CARD = {4, 16, 64, 1024};
    /** Most card slots any tier has (the screen's sockets and the channel file's list). */
    public static final int MAX_CARDS = 4;
    /** Default data limits: 1 MB per channel, 64 KB per item. */
    public static final long DEFAULT_CHANNEL_BYTES = 1 << 20, DEFAULT_ITEM_BYTES = 64 << 10;
    /** Columns in the screen's grid; slot counts are whole rows of it. */
    public static final int COLUMNS = 15;
    /** Tag/mod chips on a vault's filter (run 2f; was the 18-item insert whitelist). */
    public static final int FILTER_CHIPS = VaultFilter.CHIPS;
    /**
     * Most slots a channel file may have (run 2d, audit finding 9). The config allows 600; a saved slot index at or above
     * this is a corrupt entry, never a reason to grow the channel (a huge index would run the server out of memory).
     */
    public static final int MAX_SLOTS = 4096;
    /**
     * Creative Vault (#181): the stack multiplier of a channel with a Creative Vault loaded. 2^24, so 64 x it (2^30)
     * still fits an int; a slot then holds about a billion (the model's cap), shown as ∞. Counts are ints already, so
     * neither the save nor the channel's byte budget grows.
     */
    public static final int CREATIVE_MULT = 1 << 24;

    /** Whether a slot index read from a channel file is one the channel may have. */
    public static boolean savedSlotOk(int slot) {
        return slot >= 0 && slot < MAX_SLOTS;
    }

    /**
     * #297: does a middle click sort the vault? Over the grid only (not the settings page). In creative a middle click
     * on an item picks it (vanilla), and with an item on the cursor it spreads copies: there only an empty spot with
     * nothing held sorts. In survival the middle click does nothing else, so it sorts anywhere over the grid.
     */
    public static boolean middleClickSorts(boolean overGrid, boolean settingsOpen, boolean creative, boolean overItem, boolean holding) {
        if (!overGrid || settingsOpen) return false;
        return !creative || !overItem && !holding;
    }

    public static int tier(int t) {
        return Math.max(0, Math.min(TIERS - 1, t));
    }

    /**
     * A channel's slots: what it has stored (it never shrinks) or what its tier gives now, doubled for a double vault
     * (run 2g: two vaults side by side; the doubling stays after one half is broken), whichever is more.
     */
    public static int effectiveSlots(int stored, int tier, int[] configSlots, boolean doubled) {
        return Math.max(Math.max(0, stored), configSlots[tier(tier)] * (doubled ? 2 : 1));
    }

    public static int effectiveSlots(int stored, int tier, int[] configSlots) {
        return effectiveSlots(stored, tier, configSlots, false);
    }

    /**
     * The end of the vault screen's tier title (#186), as a lang key under {@code screen.draconicascension.rift_vault.}:
     * " · double" only when the opened block is one half of a double vault; null (nothing) otherwise. A single vault on a
     * channel that was once double has no title end (#218: " · 2x slots" was unclear); {@link #slotsNoteKey} says it in
     * words in the title's and the storage card's tooltips.
     */
    public static @org.jetbrains.annotations.Nullable String titleSuffixKey(boolean blockDouble) {
        return blockDouble ? "tier_title.double" : null;
    }

    /**
     * Why the channel has twice its tier's slots (#218), as a lang key under {@code screen.draconicascension.rift_vault.}
     * for the title and storage tooltips: "slots.double" at a double vault, "slots.kept" on a channel that was once double
     * and keeps the extra slots (a single vault or a remote open), null when the slots are not doubled.
     */
    public static @org.jetbrains.annotations.Nullable String slotsNoteKey(boolean blockDouble, boolean channelDoubled) {
        if (blockDouble) return "slots.double";
        return channelDoubled ? "slots.kept" : null;
    }

    // ------------------------------------------------------------------ side I/O

    /**
     * Side modes: what pipes on that side may do. Run 2f: Off, In, Out, Both (the screen draws In as a blue arrow into the
     * vault, Out orange out of it, Both green both ways, Off a grey cross). The export switch is gone: the sides alone
     * decide, so a Personal or Team vault starts with every side on In (the protection export-off gave).
     */
    public static final int OFF = 0, INSERT = 1, EXTRACT = 2, BOTH = 3, MODES = 4;
    public static final String[] MODE_NAMES = {"off", "insert", "extract", "both"};
    /** Mode for a side value that is out of range (an old or broken save): Off, the safe one. */
    public static final int DEFAULT_MODE = OFF;

    public static int mode(int m) {
        return m >= 0 && m < MODES ? m : DEFAULT_MODE;
    }

    /** Off -> In -> Out -> Both -> Off (back: the other way). */
    public static int nextMode(int m, boolean back) {
        return Math.floorMod(mode(m) + (back ? -1 : 1), MODES);
    }

    /**
     * A new vault's mode on every side (run 2f, owner 2026-12-05): Both for Public; In for Team and Personal, so a hopper or
     * pipe someone puts against it can feed it but never empty it until the owner sets a side to Out or Both.
     */
    public static int defaultMode(VaultKey.Scope scope) {
        return scope == VaultKey.Scope.PUBLIC ? BOTH : INSERT;
    }

    /** Pipes may put this item in through a side: the side takes input and the vault's filter lets the item in. */
    public static boolean mayInsert(int mode, boolean filterAllows) {
        int m = mode(mode);
        return (m == INSERT || m == BOTH) && filterAllows;
    }

    /** Pipes may take items out through a side: the side gives output (pinned slots are skipped by the caller). */
    public static boolean mayExtract(int mode) {
        int m = mode(mode);
        return m == EXTRACT || m == BOTH;
    }

    /**
     * #677: a side shows what the channel holds: always on a Public channel, else only on a side set Out or Both. A side
     * set Off or In of a Personal or Team channel shows its slots as empty (their number and size only).
     */
    public static boolean showsContents(boolean isPublic, int mode) {
        return isPublic || mayExtract(mode);
    }

    /**
     * #677: a computer (which has no side of its own here) reads a channel's contents under the same rule: a Public
     * channel, or a block with at least one side set Out or Both.
     */
    public static boolean computerReads(boolean isPublic, int[] modes) {
        if (isPublic) return true;
        for (int m : modes) if (mayExtract(m)) return true;
        return false;
    }

    /**
     * A side saved before run 2f, with the old export switch: export off took away every side's output, so Both
     * becomes In and Out becomes Off (the same protection as before); export on keeps the mode.
     */
    public static int migrateMode(int oldMode, boolean exportOn) {
        int m = mode(oldMode);
        if (exportOn) return m;
        return m == BOTH ? INSERT : m == EXTRACT ? OFF : m;
    }

    /** Export's old default (before run 2f), for migrating saves that never stored it: on only for Public. */
    public static boolean oldExportDefault(VaultKey.Scope scope) {
        return scope == VaultKey.Scope.PUBLIC;
    }

    // ------------------------------------------------------------------ access

    /**
     * May this player (or a vault's owner, for pipes) use a channel? Public: anyone. Team: members of the key's team.
     * Personal: the key's player only. Ops always may (players only; pipes never count as op).
     */
    public static boolean mayUse(VaultKey.Scope scope, boolean isKeyOwner, boolean inKeyTeam, boolean op) {
        if (op) return true;
        return switch (scope) {
            case PUBLIC -> true;
            case TEAM -> inKeyTeam;
            case PERSONAL -> isKeyOwner;
        };
    }

    /**
     * The team-leave rule: pipes act as the vault's owner, so a vault whose owner left the key's team stops its
     * automation (its channel and items stay with the team).
     */
    public static boolean automationAllowed(VaultKey.Scope scope, boolean ownerIsKeyOwner, boolean ownerInKeyTeam) {
        return mayUse(scope, ownerIsKeyOwner, ownerInKeyTeam, false);
    }

    /** A current team member may take over a Team vault whose owner left the team. */
    public static boolean mayTakeOver(VaultKey.Scope scope, boolean playerInKeyTeam, boolean ownerInKeyTeam, boolean playerIsOwner) {
        return scope == VaultKey.Scope.TEAM && playerInKeyTeam && !ownerInKeyTeam && !playerIsOwner;
    }

    /** Settings a player can change. */
    public enum Change {
        /** Public / Team / Personal: owner only. */
        SCOPE,
        /** The channel's label. */
        NAME,
        /** One of the three colours (screen or colour key). */
        COLOURS,
        /** A side's I/O mode. */
        SIDE,
        /** The filter (allow or block list, items, tag and mod chips). */
        FILTER,
        /** Paste copied settings, or reset to defaults (sides and filter). */
        SETTINGS,
        /** Put upgrade cards in or out, or change a card's setup (run 2g). */
        CARDS,
        /** Become the owner of a Team vault whose owner left. */
        TAKE_OVER
    }

    /**
     * Why a change is refused, or null when it is allowed. Rule A (the owner, 2026-12-03): every change needs the screen to
     * have been opened at the vault itself (a remote screen, the Vault Tablet's, only views and moves items); the server
     * sets that flag, never the client. Then the player needs access to the channel; scope needs the vault's owner
     * (or an op).
     *
     * @return "not_at_vault", "no_access", "not_owner", or null
     */
    public static String refusal(Change change, boolean openedAtBlock, boolean hasAccess, boolean isVaultOwner, boolean op) {
        if (!openedAtBlock) return "not_at_vault";
        if (!hasAccess) return "no_access";
        if (change == Change.SCOPE && !isVaultOwner && !op) return "not_owner";
        return null;
    }

    /** Whether the screen shows a control for this change at all (rule A: hidden when opened remotely). */
    public static boolean showsControl(Change change, boolean openedAtBlock) {
        return openedAtBlock;
    }

    // ------------------------------------------------------------------ re-key

    /**
     * A vault's key change (colours or scope) moves the vault, never items. Ask first when it leaves a channel that
     * holds items, or joins one that does; a move between two empty channels needs no question.
     */
    public static boolean needsConfirm(long itemsInOld, long itemsInNew, boolean sameChannel) {
        return !sameChannel && (itemsInOld > 0 || itemsInNew > 0);
    }

    /** Pending confirmations run out after this many ticks (30 s). */
    public static final int CONFIRM_TICKS = 600;

    public static boolean confirmValid(long askedTick, long nowTick) {
        return nowTick >= askedTick && nowTick - askedTick <= CONFIRM_TICKS;
    }

    // ------------------------------------------------------------------ numbers

    /** Comparator: 0 when empty, else 1-15 by the share of slots in use. */
    public static int comparator(int used, int slots) {
        if (used <= 0 || slots <= 0) return 0;
        return Math.min(15, 1 + (int) ((long) Math.min(used, slots) * 14 / slots));
    }

    /** Percent of slots in use, rounded down. */
    public static int fillPercent(int used, int slots) {
        if (slots <= 0) return 0;
        return (int) Math.min(100, (long) used * 100 / slots);
    }

    /**
     * The fill as shown everywhere (Jade, the screen, the command): the whole percent rounded down, but "<1%" when
     * something is stored and that rounds to 0, so 1 used slot of 180 never reads as empty.
     */
    public static String fillText(int used, int slots) {
        int p = fillPercent(used, slots);
        return p == 0 && used > 0 && slots > 0 ? "<1%" : p + "%";
    }

    /** Rows of the grid for a slot count. */
    public static int rows(int slots) {
        return (Math.max(0, slots) + COLUMNS - 1) / COLUMNS;
    }

    // ------------------------------------------------------------------ the screen's own settings (run 2f, VaultClientConfig)

    /** Search history: {@code q} first, then the older ones without it, at most {@code max}; a blank search is not kept. */
    public static java.util.List<String> withRecent(java.util.List<String> old, String q, int max) {
        String t = q == null ? "" : q.trim();
        java.util.List<String> out = new java.util.ArrayList<>();
        if (!t.isEmpty()) out.add(t);
        for (String s : old) if (!s.equals(t) && out.size() < max) out.add(s);
        return out;
    }

    // ------------------------------------------------------------------ the screen's grid (run 2c)

    /** Most rows the screen shows before it would rather widen the grid; fewest and most columns; fewest rows shown. */
    public static final int GRID_ROWS = 10, MIN_COLUMNS = 9, MAX_COLUMNS = 24, MIN_VISIBLE_ROWS = 3;

    /**
     * The vault screen's grid, like Draconic's 260-slot chest: every slot on screen, no scrolling. {@code visibleRows}
     * is below {@code rows} when the window can't fit them at the current GUI scale, or (run 2g) when there are more
     * than {@link #GRID_ROWS} rows (a double vault); then it scrolls.
     */
    public record Grid(int columns, int rows, int visibleRows) {
        public boolean scrolls() {
            return visibleRows < rows;
        }

        public int maxScroll() {
            return Math.max(0, rows - visibleRows);
        }

        /** The channel slot at a visible cell, or -1 past the last slot. */
        public int slotAt(int scroll, int col, int row, int slots) {
            if (col < 0 || col >= columns || row < 0 || row >= visibleRows) return -1;
            int i = (scroll + row) * columns + col;
            return i < slots ? i : -1;
        }

        public int row(int slot) {
            return slot / columns;
        }
    }

    /**
     * Columns for a slot count: {@link #COLUMNS} (15) while that is {@link #GRID_ROWS} rows or fewer, else the fewest
     * that bring it to 10 rows (up to 24). Drake 60 = 15x4, Wyvern 90 = 15x6, Draconic 135 = 15x9, Chaotic 180 = 18x10.
     */
    public static int columnsFor(int slots) {
        for (int c = COLUMNS; c < MAX_COLUMNS; c++) if (rows(slots, c) <= GRID_ROWS) return c;
        return MAX_COLUMNS;
    }

    public static int rows(int slots, int columns) {
        int c = Math.max(1, columns);
        return (Math.max(0, slots) + c - 1) / c;
    }

    /**
     * The grid for a slot count when at most {@code maxColumns} and {@code maxRows} fit on screen: fewer columns (not
     * below 9) when the screen is too narrow, then rows scroll when it is too short (at least 3 show).
     */
    public static Grid grid(int slots, int maxColumns, int maxRows) {
        int cols = Math.max(MIN_COLUMNS, Math.min(columnsFor(slots), maxColumns));
        int rows = Math.max(1, rows(slots, cols));
        // run 2g: at most 10 rows show; a bigger channel (a double vault) scrolls instead of growing the window
        int visible = Math.min(rows, Math.max(MIN_VISIBLE_ROWS, Math.min(GRID_ROWS, maxRows)));
        return new Grid(cols, rows, visible);
    }

    /** Highest first visible row when {@code visible} rows show. */
    public static int maxScroll(int slots, int visible) {
        return Math.max(0, rows(slots) - visible);
    }

    /** Short size: 512 B, 64 KB, 1 MB. */
    public static String bytes(long b) {
        if (b >= 1 << 20 && b % (1 << 20) == 0) return (b >> 20) + " MB";
        if (b >= 1 << 20) return String.format(Locale.ROOT, "%.1f MB", b / (double) (1 << 20));
        if (b >= 1 << 10) return (b + 512 >> 10) + " KB";
        return b + " B";
    }

    // ------------------------------------------------------------------ the look (run 2b, docs/jobs/19-vault-design.md)

    /** Lid speed per tick (1 s to open or close; vanilla's chest is twice as fast), and the kit burst's. */
    public static final float LID_SPEED = 0.05F, BURST_SPEED = 0.25F;
    /** How long the kit burst holds the lid up before it closes slowly. */
    public static final int BURST_TICKS = 18;

    /** The lid's openness (0-1) {@code since} ticks after it was told to open or close, starting from {@code from}. */
    public static float lid(boolean open, float from, float since) {
        float s = Math.max(0, since);
        return open ? Math.min(1, from + s * LID_SPEED) : Math.max(0, from - s * LID_SPEED);
    }

    /** The kit burst's lid (0-1) {@code since} ticks after it began: snaps open, holds, then closes slowly; 0 when over. */
    public static float burst(float since) {
        if (since < 0) return 0;
        if (since < BURST_TICKS) return Math.min(1, since * BURST_SPEED);
        return Math.max(0, 1 - (since - BURST_TICKS) * LID_SPEED);
    }

    /** #480: ticks the kit burst moves the lid: up, held, then down ({@link #burst} is 0 again after this). */
    public static final int BURST_LENGTH = BURST_TICKS + Math.round(1 / LID_SPEED);

    /**
     * #480: true while the lid is shut and still: not told to open, closed again ({@code lidNow} 0), and no kit burst
     * under way ({@code burstSince} ticks since the last one). Then the closed lid is in the chunk mesh with the base, so
     * it shows at any distance; else the block renderer draws it.
     */
    public static boolean lidShut(boolean open, float lidNow, float burstSince) {
        return !open && lidNow <= 0 && burstSince > BURST_LENGTH;
    }

    /**
     * #480: ticks the block renderer keeps drawing the closed lid after it went back to the chunk mesh, until the chunk is
     * built again with it (a chunk rebuild takes a frame or a few), so the lid never blinks out.
     */
    public static final int LID_HANDOVER_TICKS = 5;

    /** #480: whether the block renderer draws the lid: while it is out of the chunk mesh, and a short handover after. */
    public static boolean rendererDrawsLid(boolean lidInChunk, float sinceInChunk) {
        return !lidInChunk || sinceInChunk < LID_HANDOVER_TICKS;
    }

    /** Eased openness for the lid's angle, as vanilla's chest: 1 - (1 - x)^3. */
    public static float eased(float open) {
        float x = 1 - Math.max(0, Math.min(1, open));
        return 1 - x * x * x;
    }

    /** The swirl's alpha under the lid: none when closed. */
    public static float swirlAlpha(float eased) {
        return Math.max(0, Math.min(1, eased * 1.6F));
    }

    /**
     * Inlay brightness while someone else has the channel open: 0.55-1 at 1 Hz (inlay {@code i} a little later than the
     * one before); 1 when nobody else has it open.
     */
    public static float pulse(boolean others, double seconds, int i) {
        if (!others) return 1;
        return (float) (0.55 + 0.45 * (0.5 + 0.5 * Math.sin(seconds * Math.PI * 2 + i)));
    }

    /** Whether "someone else" has the channel open: more viewers than this player's own screen. */
    public static boolean othersViewing(int viewers, boolean meViewing) {
        return viewers > (meViewing ? 1 : 0);
    }

    /**
     * The 16 dyes' {@code DyeColor.getTextureDiffuseColor()} in id order, copied here so the look maths can be tested
     * without Minecraft. The game passes DyeColor's own value.
     */
    public static final int[] DYE_RGB = {0xF9FFFE, 0xF9801D, 0xC74EBD, 0x3AB3DA, 0xFED83D, 0x80C71F, 0xF38BAA, 0x474F52,
            0x9D9D97, 0x169C9C, 0x8932B8, 0x3C44AA, 0x835432, 0x5E7C16, 0xB02E26, 0x1D1D21};

    /** Darkest lightness (HSL) an inlay is drawn at, so black, gray, brown, blue and purple still read as lit. */
    public static final float INLAY_MIN_LIGHTNESS = 0.2F;

    /**
     * An inlay's lit colour: the dye colour with its HSL lightness lifted when dark ({@code L < 0.5} is mapped onto
     * {@link #INLAY_MIN_LIGHTNESS}-0.5, so the order of the dark dyes and their hue stay the same; light dyes are left
     * alone), times {@code factor} (the pulse). The block, the item and the screen's swatches all use this.
     */
    public static int inlayColour(int rgb, float factor) {
        int lifted = liftLightness(rgb & 0xFFFFFF, INLAY_MIN_LIGHTNESS);
        int out = 0;
        float f = Math.max(0, factor);
        for (int shift = 16; shift >= 0; shift -= 8)
            out |= Math.min(255, Math.round((lifted >> shift & 0xFF) * f)) << shift;
        return 0xFF000000 | out;
    }

    /** Lifts a dark colour's HSL lightness: L below 0.5 maps linearly onto minL-0.5; hue and saturation stay. */
    public static int liftLightness(int rgb, float minL) {
        float r = (rgb >> 16 & 0xFF) / 255F, g = (rgb >> 8 & 0xFF) / 255F, b = (rgb & 0xFF) / 255F;
        float max = Math.max(r, Math.max(g, b)), min = Math.min(r, Math.min(g, b));
        float l = (max + min) / 2;
        if (l >= 0.5F) return rgb;
        float d = max - min;
        float s = d == 0 ? 0 : d / (max + min);
        float h = 0;
        if (d != 0) {
            if (max == r) h = ((g - b) / d) % 6;
            else if (max == g) h = (b - r) / d + 2;
            else h = (r - g) / d + 4;
            h /= 6;
            if (h < 0) h += 1;
        }
        float nl = minL + l * (0.5F - minL) / 0.5F;
        float q = nl < 0.5F ? nl * (1 + s) : nl + s - nl * s, p = 2 * nl - q;
        int R = Math.round(hue(p, q, h + 1 / 3F) * 255), G = Math.round(hue(p, q, h) * 255), B = Math.round(hue(p, q, h - 1 / 3F) * 255);
        return Math.min(255, R) << 16 | Math.min(255, G) << 8 | Math.min(255, B);
    }

    private static float hue(float p, float q, float t) {
        if (t < 0) t += 1;
        if (t > 1) t -= 1;
        if (t < 1 / 6F) return p + (q - p) * 6 * t;
        if (t < 1 / 2F) return q;
        if (t < 2 / 3F) return p + (q - p) * (2 / 3F - t) * 6;
        return p;
    }

    /**
     * The look's clock wraps at this many ticks (run 2d, audit finding 11): a float can't hold a big game time to a tenth
     * of a tick, so the animations would stutter on an old world. A multiple of the pulse (20 ticks) and the swirl (32).
     */
    public static final int LOOK_WRAP = 24_000;

    /** The look's clock: game time wrapped at {@link #LOOK_WRAP} (in long first), plus the partial tick. */
    public static float lookTime(long gameTime, float partial) {
        return Math.floorMod(gameTime, (long) LOOK_WRAP) + partial;
    }

    /** Ticks since {@code at}, subtracted in long first, capped so a float keeps its precision; never below 0. */
    public static float since(long now, long at, float partial) {
        long d = now - at;
        if (d < 0) return 0;
        return d > 1_000_000 ? 1_000_000F : d + partial;
    }

    /** Swirl frame stepping: 16 frames, 2 ticks each, crossfaded. Returns {frame, next frame, weight of next}. */
    public static float[] swirlFrame(float ticks) {
        float ft = Math.max(0, ticks) / 2F;
        int f = (int) Math.floor(ft) % 16;
        return new float[]{f, (f + 1) % 16, ft - (float) Math.floor(ft)};
    }

    /**
     * Which inlay (0-2, left to right as you face the vault) a click is on, from the hit in front-face pixels: {@code x}
     * from the viewer's left edge, {@code y} up from the floor. -1 when it is not on an inlay (the latch, a gap).
     */
    public static int inlayAt(double x, double y) {
        if (y < 9.5 || y > 12.5) return -1;
        if (x >= 2.5 && x <= 5.5) return 0;
        if (x >= 6.5 && x <= 9.5) return 1;
        if (x >= 10.5 && x <= 13.5) return 2;
        return -1;
    }

    /** Dye names in DyeColor id order, for commands and the screen. */
    public static final String[] COLOUR_NAMES = {"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray",
            "light_gray", "cyan", "purple", "blue", "brown", "green", "red", "black"};

    /** Colour index from a dye name or a number, or -1. */
    public static int colourId(String s) {
        if (s == null) return -1;
        String t = s.toLowerCase(Locale.ROOT);
        for (int i = 0; i < COLOUR_NAMES.length; i++) if (COLOUR_NAMES[i].equals(t)) return i;
        try {
            int v = Integer.parseInt(t);
            return VaultKey.validColour(v) ? v : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
