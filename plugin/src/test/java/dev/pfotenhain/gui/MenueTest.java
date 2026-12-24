package dev.pfotenhain.gui;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MenueTest {

    @Test
    void jedeReiheStehtMittigImMenue() {
        for (int n = 1; n <= 9; n++) {
            List<Integer> spalten = new ArrayList<>();
            for (int i = 0; i < n; i++) spalten.add(Menue.spalte(i, n));
            int rand = n <= 7 ? 1 : 0; // bis sieben bleibt links und rechts Platz
            for (int i = 0; i < n; i++) {
                int s = spalten.get(i);
                assertTrue(s >= rand && s <= 8 - rand, n + " Stück: Spalte " + s + " liegt außerhalb");
                if (i > 0) assertTrue(s > spalten.get(i - 1), n + " Stück: Spalten steigen");
            }
            for (int i = 0; i < n; i++) {
                assertEquals(8, spalten.get(i) + spalten.get(n - 1 - i), n + " Stück: links wie rechts, " + spalten);
            }
        }
        assertEquals(List.of(1, 3, 5, 7), List.of(Menue.spalte(0, 4), Menue.spalte(1, 4), Menue.spalte(2, 4), Menue.spalte(3, 4)));
        assertEquals(4, Menue.spalte(0, 1));
        assertEquals(List.of(1, 2, 3, 5, 6, 7), IntStream.range(0, 6).map(i -> Menue.spalte(i, 6)).boxed().toList());
    }
}
