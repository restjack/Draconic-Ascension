package dev.restjack.draconicascension.vault;

import java.util.Locale;
import java.util.UUID;

/**
 * A Rift Vault channel's key: scope plus 3 colours plus tier (job 19; the tier since run 2g, owner 2026-12-05: each tier
 * is its own channel, so Red/Red/Blue Drake and Red/Red/Blue Wyvern are different stores). Public keys have no owner;
 * Team keys carry the team id and Personal keys the player's UUID, so every player and team has the whole colour space.
 * The channel's name is a label on the channel, not part of the key: renaming never moves items. Plain Java, so it can
 * be unit-tested.
 * <p>
 * String form: {@code public/0.0.0/drake}, {@code team/<uuid>/1.2.3/wyvern}, {@code personal/<uuid>/15.0.4/chaotic}.
 * Text saved before run 2g has no tier ({@code public/0.0.0}): {@link #parse(String, int)} takes the tier the caller
 * knows (the channel's saved tier, or the vault block's own).
 */
public record VaultKey(Scope scope, UUID owner, int c1, int c2, int c3, int tier) {
    public enum Scope {
        PUBLIC, TEAM, PERSONAL;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Scope parse(String s) {
            if (s == null) return null;
            for (Scope v : values()) if (v.id().equals(s.toLowerCase(Locale.ROOT))) return v;
            return null;
        }

        public static Scope of(int ordinal) {
            return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : PUBLIC;
        }
    }

    public static final int COLOURS = 16;

    public VaultKey {
        if (scope == null) throw new IllegalArgumentException("scope");
        if (scope == Scope.PUBLIC) owner = null;
        else if (owner == null) throw new IllegalArgumentException("a " + scope.id() + " key needs an owner");
        if (!validColour(c1) || !validColour(c2) || !validColour(c3)) throw new IllegalArgumentException("colour out of range");
        if (tier < 0 || tier >= VaultLogic.TIERS) throw new IllegalArgumentException("tier out of range");
    }

    /** A Drake key (tests and fresh vaults; game code names the tier). */
    public VaultKey(Scope scope, UUID owner, int c1, int c2, int c3) {
        this(scope, owner, c1, c2, c3, VaultLogic.DRAKE);
    }

    public static boolean validColour(int c) {
        return c >= 0 && c < COLOURS;
    }

    public static VaultKey ofPublic(int c1, int c2, int c3) {
        return new VaultKey(Scope.PUBLIC, null, c1, c2, c3, VaultLogic.DRAKE);
    }

    public int colour(int i) {
        return switch (i) {
            case 0 -> c1;
            case 1 -> c2;
            default -> c3;
        };
    }

    public int[] colours() {
        return new int[]{c1, c2, c3};
    }

    /** The same key with colour {@code i} (0-2) set to {@code c}. */
    public VaultKey withColour(int i, int c) {
        return new VaultKey(scope, owner, i == 0 ? c : c1, i == 1 ? c : c2, i == 2 ? c : c3, tier);
    }

    /** The same colours and tier in another scope (owner ignored for Public). */
    public VaultKey withScope(Scope s, UUID newOwner) {
        return new VaultKey(s, s == Scope.PUBLIC ? null : newOwner, c1, c2, c3, tier);
    }

    /** The same scope, owner and colours on another tier (run 2g: each tier is its own channel). */
    public VaultKey withTier(int t) {
        return new VaultKey(scope, owner, c1, c2, c3, VaultLogic.tier(t));
    }

    /** Same scope, owner and colours, whatever the tier. */
    public boolean sameColours(VaultKey o) {
        return o != null && scope == o.scope && java.util.Objects.equals(owner, o.owner) && c1 == o.c1 && c2 == o.c2 && c3 == o.c3;
    }

    public String asString() {
        String c = c1 + "." + c2 + "." + c3 + "/" + VaultLogic.TIER_NAMES[tier];
        return scope == Scope.PUBLIC ? "public/" + c : scope.id() + "/" + owner + "/" + c;
    }

    @Override
    public String toString() {
        return asString();
    }

    /** The key from {@link #asString()}, or null; text without a tier (saved before run 2g) reads as Drake. */
    public static VaultKey parse(String s) {
        return parse(s, VaultLogic.DRAKE);
    }

    /** Whether the text carries a tier (run 2g and later). False for old text and for text that is not a key. */
    public static boolean hasTier(String s) {
        VaultKey k = parse(s, -1);
        return k != null;
    }

    /**
     * The key from {@link #asString()}, or null when the text is not a valid key. Old text without a tier takes
     * {@code tierIfMissing}; a negative {@code tierIfMissing} refuses old text (null).
     */
    public static VaultKey parse(String s, int tierIfMissing) {
        if (s == null) return null;
        String[] p = s.trim().split("/");
        if (p.length < 2) return null;
        Scope scope = Scope.parse(p[0]);
        if (scope == null) return null;
        int base = scope == Scope.PUBLIC ? 2 : 3;
        int tier;
        if (p.length == base) {
            if (tierIfMissing < 0) return null;
            tier = VaultLogic.tier(tierIfMissing);
        } else if (p.length == base + 1) {
            tier = tierId(p[base]);
            if (tier < 0) return null;
        } else return null;
        UUID owner = null;
        if (scope != Scope.PUBLIC) {
            try {
                owner = UUID.fromString(p[1]);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
        String[] c = p[base - 1].split("\\.");
        if (c.length != 3) return null;
        int[] v = new int[3];
        for (int i = 0; i < 3; i++) {
            try {
                v[i] = Integer.parseInt(c[i]);
            } catch (NumberFormatException e) {
                return null;
            }
            if (!validColour(v[i])) return null;
        }
        return new VaultKey(scope, owner, v[0], v[1], v[2], tier);
    }

    /** A tier from its name ({@code drake}...) or number, or -1. */
    public static int tierId(String s) {
        if (s == null) return -1;
        String t = s.toLowerCase(Locale.ROOT);
        for (int i = 0; i < VaultLogic.TIERS; i++) if (VaultLogic.TIER_NAMES[i].equals(t)) return i;
        try {
            int v = Integer.parseInt(t);
            return v >= 0 && v < VaultLogic.TIERS ? v : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
