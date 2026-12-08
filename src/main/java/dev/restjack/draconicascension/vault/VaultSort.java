package dev.restjack.draconicascension.vault;

import java.util.Comparator;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;

/**
 * The vault's sort orders (run 2f): right-click the sort button to pick one; the button's badge shows it. Name sort
 * uses the server's names, so on a server it follows English (the owner, 2026-12-05). Each player's choice is remembered on
 * their own computer ({@link VaultClientConfig}) and sent with each sort. No Minecraft types.
 */
public final class VaultSort {
    private VaultSort() {}

    public enum Order {
        NAME_AZ("name_az", "A↓"), NAME_ZA("name_za", "Z↓"), COUNT_DESC("count_desc", "9↓"), COUNT_ASC("count_asc", "1↓"),
        MOD_AZ("mod_az", "@↓"), MOD_ZA("mod_za", "@↑");

        public final String id, badge;

        Order(String id, String badge) {
            this.id = id;
            this.badge = badge;
        }

        public static Order of(int i) {
            Order[] v = values();
            return i >= 0 && i < v.length ? v[i] : NAME_AZ;
        }

        public static Order of(String id) {
            for (Order o : values()) if (o.id.equals(id)) return o;
            return NAME_AZ;
        }
    }

    /** What a sort reads from an item kind. */
    public interface Info<K> {
        String name(K k);

        String mod(K k);

        /** The registry id plus anything that tells two kinds of one item apart (components): the last tie-break. */
        String id(K k);
    }

    /**
     * The comparator for an order. Count orders use {@code totals}, the channel's total per kind; ties fall back to the
     * name, then the id, so the same contents always sort the same way.
     */
    public static <K> Comparator<K> comparator(Order order, Info<K> info, Map<K, Long> totals) {
        Function<K, String> name = k -> lower(info.name(k));
        Comparator<K> byName = Comparator.comparing(name);
        Comparator<K> tie = Comparator.comparing(info::id);
        Function<K, Long> count = k -> totals == null ? 0L : totals.getOrDefault(k, 0L);
        return switch (order) {
            case NAME_AZ -> byName.thenComparing(tie);
            case NAME_ZA -> byName.reversed().thenComparing(tie);
            case COUNT_DESC -> Comparator.comparing(count).reversed().thenComparing(byName).thenComparing(tie);
            case COUNT_ASC -> Comparator.comparing(count).thenComparing(byName).thenComparing(tie);
            case MOD_AZ -> Comparator.comparing((K k) -> lower(info.mod(k))).thenComparing(byName).thenComparing(tie);
            case MOD_ZA -> Comparator.comparing((K k) -> lower(info.mod(k))).reversed().thenComparing(byName).thenComparing(tie);
        };
    }

    private static String lower(String s) {
        return s == null ? "" : s.toLowerCase(Locale.ROOT);
    }
}
