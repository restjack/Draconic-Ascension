package dev.restjack.draconicascension.vault;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

/**
 * Rift Vault upgrade card rules (job 19, run 2g), no Minecraft types so they can be unit-tested. Cards belong to the
 * channel: every vault on it shows the same cards. The tier sets how many card slots a channel has (Drake 1 to Chaotic
 * 4; a double vault gets no extra).
 * <ul>
 * <li>Stack cards (Drake / Wyvern / Draconic / Chaotic: 4 / 16 / 64 / 1,024 stacks a slot). One per channel. It needs a
 * channel of its tier or higher. Without one a slot holds one stack.</li>
 * <li>Void, Compacting, Push / Pull, Remote Range (part 2: any Vault Tablet reaches the channel from anywhere): one of
 * each per channel.</li>
 * <li>Public channels can't hold cards.</li>
 * <li>No item loss: taking out or swapping a stack card is refused while any slot holds more than the new limit
 * ({@link VaultModel#overCapacity}).</li>
 * </ul>
 */
public final class VaultCards {
    private VaultCards() {}

    public enum Kind {
        // REMOTE_RANGE (part 2) last: the index card mask and saved cards use the ordinal
        STACK, VOID, COMPACTING, PUSH_PULL, REMOTE_RANGE;

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public static Kind of(int ordinal) {
            return ordinal >= 0 && ordinal < values().length ? values()[ordinal] : null;
        }
    }

    /** What a card is: its kind, and its tier for a stack card (-1 for the others). */
    public record Card(Kind kind, int tier) {
        public Card {
            if (kind == null) throw new IllegalArgumentException("kind");
            tier = kind == Kind.STACK ? VaultLogic.tier(tier) : -1;
        }

        public static Card stack(int tier) {
            return new Card(Kind.STACK, tier);
        }

        public static Card of(Kind kind) {
            return new Card(kind, -1);
        }

        public boolean isStack() {
            return kind == Kind.STACK;
        }

        /** Item id path: {@code drake_stack_card}, {@code void_card}... */
        public String itemName() {
            return isStack() ? VaultLogic.TIER_NAMES[tier] + "_stack_card" : kind.id() + "_card";
        }
    }

    /** Every card item there is, in creative-tab order. */
    public static final List<Card> ALL = List.of(Card.stack(0), Card.stack(1), Card.stack(2), Card.stack(3), Card.of(Kind.VOID),
            Card.of(Kind.COMPACTING), Card.of(Kind.PUSH_PULL), Card.of(Kind.REMOTE_RANGE));

    /** Card slots a channel of {@code tier} has; none on Public. */
    public static int sockets(int tier, boolean isPublic, int[] cardSlots) {
        if (isPublic) return 0;
        return Math.max(0, Math.min(VaultLogic.MAX_CARDS, cardSlots[VaultLogic.tier(tier)]));
    }

    /** Stacks per slot: the stack card's (in a working socket), else 1. */
    public static int multiplier(Card[] cards, int sockets, int[] stackCard) {
        int m = 1;
        for (int i = 0; i < Math.min(sockets, cards.length); i++)
            if (cards[i] != null && cards[i].isStack()) m = Math.max(m, stackCard[cards[i].tier()]);
        return m;
    }

    /** The multiplier the cards would give with socket {@code socket} holding {@code card} (null: emptied). */
    public static int multiplierWith(Card[] cards, int sockets, int socket, Card card, int[] stackCard) {
        Card[] c = Arrays.copyOf(cards, Math.max(cards.length, socket + 1));
        c[socket] = card;
        return multiplier(c, sockets, stackCard);
    }

    /**
     * Why putting {@code card} into {@code socket} is refused, or null when it may go in (a card already in the socket is
     * swapped out). Codes: "public", "locked" (the tier has fewer card slots), "one_stack" (another socket holds a stack
     * card: swap it in that slot), "have" (one of that card is in already), "tier" (a stack card above the channel's
     * tier). The no-loss check is separate ({@link VaultModel#overCapacity}).
     */
    public static String insertRefusal(Card[] cards, int sockets, int socket, Card card, int channelTier, boolean isPublic) {
        if (isPublic) return "public";
        if (socket < 0 || socket >= sockets) return "locked";
        if (card.isStack() && card.tier() > VaultLogic.tier(channelTier)) return "tier";
        for (int i = 0; i < cards.length; i++) {
            if (i == socket || cards[i] == null) continue;
            if (card.isStack() && cards[i].isStack()) return "one_stack";
            if (!card.isStack() && cards[i].kind() == card.kind()) return "have";
        }
        return null;
    }

    /** Taking a card out: refused on a socket that is empty or locked; the no-loss check is separate. */
    public static String takeRefusal(Card[] cards, int sockets, int socket) {
        if (socket < 0 || socket >= cards.length || cards[socket] == null) return "empty";
        return null;
    }

    /** The cards a channel has that do something: those in working sockets. */
    public static boolean has(Card[] cards, int sockets, Kind kind) {
        for (int i = 0; i < Math.min(sockets, cards.length); i++) if (cards[i] != null && cards[i].kind() == kind) return true;
        return false;
    }

    /** The result of moving one channel's cards into another's on an upgrade. */
    public record Merge<T>(List<T> sockets, List<T> extras) {}

    /**
     * Moving a lower tier's cards into the higher tier's channel (the owner, 2026-12-05): the higher channel's own cards stay
     * where they are; the stronger stack card of the two is kept (the other goes to the player); each other card goes
     * into the first free socket, unless one of its kind is there already or no socket is free (then to the player).
     * Nothing is ever dropped: every card ends up in {@code sockets} or {@code extras}.
     *
     * @param lower   the lower channel's sockets (nulls for empty)
     * @param higher  the higher channel's sockets (nulls for empty)
     * @param sockets the higher channel's card slots; a higher card past them (config lowered) goes to the player too
     */
    public static <T> Merge<T> merge(List<T> lower, List<T> higher, int sockets, Function<T, Card> what) {
        List<T> out = new ArrayList<>();
        for (int i = 0; i < VaultLogic.MAX_CARDS; i++) out.add(null);
        List<T> extras = new ArrayList<>();
        for (int i = 0; i < higher.size(); i++) {
            T c = higher.get(i);
            if (c == null) continue;
            if (i < sockets && i < out.size()) out.set(i, c);
            else extras.add(c);
        }
        for (T c : lower) {
            if (c == null) continue;
            Card card = what.apply(c);
            int same = -1;
            for (int i = 0; i < out.size(); i++) {
                T o = out.get(i);
                if (o == null) continue;
                Card oc = what.apply(o);
                if (card.isStack() ? oc.isStack() : oc.kind() == card.kind()) same = i;
            }
            if (same >= 0) {
                Card oc = what.apply(out.get(same));
                if (card.isStack() && card.tier() > oc.tier()) {
                    extras.add(out.get(same));
                    out.set(same, c);
                } else extras.add(c);
                continue;
            }
            int free = -1;
            for (int i = 0; i < sockets && i < out.size(); i++) if (out.get(i) == null) {
                free = i;
                break;
            }
            if (free >= 0) out.set(free, c);
            else extras.add(c);
        }
        return new Merge<>(out, extras);
    }

    /**
     * Run 2g migration (the owner, 2026-12-05): a channel that is not Public and has a slot over what it holds without a card
     * ({@code overCapacityWithoutCard}) gets a free stack card of its tier, so nothing it held before is over capacity.
     */
    public static boolean freeCard(VaultKey.Scope scope, boolean overCapacityWithoutCard, boolean hasStackCard) {
        return scope != VaultKey.Scope.PUBLIC && overCapacityWithoutCard && !hasStackCard;
    }
}
