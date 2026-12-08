package dev.pfotenhain.dialog;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SplittableRandom;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GreetingPickTest {

    private static Map<String, Integer> groups() {
        Map<String, Integer> g = new LinkedHashMap<>();
        g.put("mira.gruss", 1);
        g.put("mira.gruss.tag", 2);
        g.put("mira.gruss.winter", 1);
        g.put("mira.gruss.regen", 3);
        return g;
    }

    @Test
    void weightedByGroup() {
        Set<String> exists = Set.of("mira.gruss", "mira.gruss.tag", "mira.gruss.tag.2", "mira.gruss.regen");
        SplittableRandom rng = new SplittableRandom(42);
        Map<String, Integer> count = new HashMap<>();
        int n = 60_000;
        for (int i = 0; i < n; i++) {
            String id = DialogEngine.pickGreeting(groups(), exists::contains, null, rng).orElseThrow();
            count.merge(id, 1, Integer::sum);
        }
        // Gruppen: Grundtext 1, Tageszeit 2 (zwei Varianten), Regen 3 -> 1/6, 1/6, 1/6, 3/6
        assertEquals(1 / 6.0, count.get("mira.gruss") / (double) n, 0.02);
        assertEquals(1 / 6.0, count.get("mira.gruss.tag") / (double) n, 0.02);
        assertEquals(1 / 6.0, count.get("mira.gruss.tag.2") / (double) n, 0.02);
        assertEquals(3 / 6.0, count.get("mira.gruss.regen") / (double) n, 0.02);
    }

    @Test
    void festivalsAndBirthdaysWinMostOfTheTimeButNotTwiceInARow() {
        Map<String, Integer> g = groups();
        g.put("mira.gruss.fest.neujahr", 50);
        Set<String> exists = Set.of("mira.gruss", "mira.gruss.tag", "mira.gruss.fest.neujahr");
        SplittableRandom rng = new SplittableRandom(3);
        int fest = 0;
        int n = 10_000;
        for (int i = 0; i < n; i++) {
            if (DialogEngine.pickGreeting(g, exists::contains, null, rng).orElseThrow().equals("mira.gruss.fest.neujahr")) fest++;
        }
        assertEquals(50 / 53.0, fest / (double) n, 0.02);
        assertNotEquals("mira.gruss.fest.neujahr",
                DialogEngine.pickGreeting(g, exists::contains, "mira.gruss.fest.neujahr", rng).orElseThrow());
    }

    @Test
    void neverTheSameTwiceInARow() {
        Set<String> exists = Set.of("mira.gruss", "mira.gruss.regen");
        SplittableRandom rng = new SplittableRandom(7);
        String last = null;
        for (int i = 0; i < 1000; i++) {
            String id = DialogEngine.pickGreeting(groups(), exists::contains, last, rng).orElseThrow();
            assertNotEquals(last, id);
            last = id;
        }
    }

    @Test
    void singleOptionAndNone() {
        SplittableRandom rng = new SplittableRandom(1);
        assertEquals(Optional.of("mira.gruss"),
                DialogEngine.pickGreeting(groups(), Set.of("mira.gruss")::contains, "mira.gruss", rng));
        assertTrue(DialogEngine.pickGreeting(groups(), id -> false, null, rng).isEmpty());
    }
}
