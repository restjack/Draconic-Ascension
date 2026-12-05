package dev.restjack.draconicascension.vault;

import java.util.Locale;
import java.util.UUID;

/**
 * A Rift Vault channel's key: scope plus 3 colours (job 19). Public keys have no owner; Team keys carry the team id and
 * Personal keys the player's UUID, so every player and team has the whole colour space. The channel's name is a label
 * on the channel, not part of the key: renaming never moves items. Plain Java, so it can be unit-tested.
 * <p>
 * String form: {@code public/0.0.0}, {@code team/<uuid>/1.2.3}, {@code personal/<uuid>/15.0.4}.
 */
public record VaultKey(Scope scope, UUID owner, int c1, int c2, int c3) {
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
    }

    public static boolean validColour(int c) {
        return c >= 0 && c < COLOURS;
    }

    public static VaultKey ofPublic(int c1, int c2, int c3) {
        return new VaultKey(Scope.PUBLIC, null, c1, c2, c3);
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
        return new VaultKey(scope, owner, i == 0 ? c : c1, i == 1 ? c : c2, i == 2 ? c : c3);
    }

    /** The same colours in another scope (owner ignored for Public). */
    public VaultKey withScope(Scope s, UUID newOwner) {
        return new VaultKey(s, s == Scope.PUBLIC ? null : newOwner, c1, c2, c3);
    }

    public String asString() {
        String c = c1 + "." + c2 + "." + c3;
        return scope == Scope.PUBLIC ? "public/" + c : scope.id() + "/" + owner + "/" + c;
    }

    @Override
    public String toString() {
        return asString();
    }

    /** The key from {@link #asString()}, or null when the text is not a valid key. */
    public static VaultKey parse(String s) {
        if (s == null) return null;
        String[] p = s.trim().split("/");
        if (p.length < 2) return null;
        Scope scope = Scope.parse(p[0]);
        if (scope == null) return null;
        if ((scope == Scope.PUBLIC) != (p.length == 2)) return null;
        if (scope != Scope.PUBLIC && p.length != 3) return null;
        UUID owner = null;
        if (scope != Scope.PUBLIC) {
            try {
                owner = UUID.fromString(p[1]);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }
        String[] c = p[p.length - 1].split("\\.");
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
        return new VaultKey(scope, owner, v[0], v[1], v[2]);
    }
}
