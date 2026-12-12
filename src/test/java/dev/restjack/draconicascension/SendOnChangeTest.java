package dev.restjack.draconicascension;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** #462: a value goes to the players near a block once, again only when it changes or a player comes near. */
class SendOnChangeTest {
    @Test
    void sendsOnlyOnChangeOrToNewcomers() {
        SendOnChange<String> s = new SendOnChange<>();
        List<String> got = new ArrayList<>();
        String a = new String("a"), b = new String("b");
        assertEquals(1, s.push(List.of(a), new long[]{1, 2}, got::add));
        assertEquals(0, s.push(List.of(a), new long[]{1, 2}, got::add), "nothing changed: nothing sent");
        assertEquals(1, s.push(List.of(a, b), new long[]{1, 2}, got::add), "only the newcomer");
        assertEquals(2, s.push(List.of(a, b), new long[]{1, 3}, got::add), "changed: everyone near");
        assertEquals(0, s.push(List.of(b), new long[]{1, 3}, got::add), "a walked away");
        assertEquals(1, s.push(List.of(a, b), new long[]{1, 3}, got::add), "a came back: sent again");
        assertEquals(1, s.push(List.of(new String("a"), b), new long[]{1, 3}, got::add), "a new player object (logged in again)");
        assertEquals(List.of("a", "b", "a", "b", "a", "a"), got);
        s.reset();
        assertEquals(1, s.push(List.of(b), new long[]{1, 3}, got::add), "after reset");
    }
}
