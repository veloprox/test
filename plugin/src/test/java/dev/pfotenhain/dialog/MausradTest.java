package dev.pfotenhain.dialog;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Das Mausrad wählt Antworten, auch mit schnellem Finger und langsamer Leitung. */
class MausradTest {

    @Test
    void einSchrittVonJedemPlatzAus() {
        for (int fest = 0; fest < 9; fest++) {
            assertEquals(1, new Mausrad().schritte(fest, (fest + 1) % 9, 0), "nach unten von " + fest);
            assertEquals(-1, new Mausrad().schritte(fest, (fest + 8) % 9, 0), "nach oben von " + fest);
        }
    }

    /** Drei Rasten, bevor das erste Zurückstellen ankommt: drei Schritte, egal, welcher Platz fest ist. */
    @Test
    void schnellGedrehtZaehltJedeRaste() {
        for (int fest = 0; fest < 9; fest++) {
            Mausrad runter = new Mausrad();
            Mausrad hoch = new Mausrad();
            for (int i = 1; i <= 6; i++) {
                assertEquals(1, runter.schritte(fest, (fest + i) % 9, 30L * i), "Raste " + i + " nach unten von " + fest);
                assertEquals(-1, hoch.schritte(fest, Math.floorMod(fest - i, 9), 30L * i), "Raste " + i + " nach oben von " + fest);
            }
        }
    }

    /** Das Zurückstellen kommt mitten im Drehen an: Der Platz springt zurück, die Richtung bleibt. */
    @Test
    void zurueckstellenMittenImDrehen() {
        Mausrad m = new Mausrad();
        assertEquals(1, m.schritte(1, 2, 40));
        assertEquals(1, m.schritte(1, 3, 90));
        assertEquals(1, m.schritte(1, 2, 140));
        assertEquals(1, m.schritte(1, 3, 190));
    }

    @Test
    void richtungWechseln() {
        Mausrad m = new Mausrad();
        assertEquals(1, m.schritte(1, 2, 0));
        assertEquals(-1, m.schritte(1, 0, 250));
        assertEquals(1, m.schritte(1, 2, 500));
    }

    /** Nach einer Pause zählt wieder nur der Platz, den der Server festhält. */
    @Test
    void nachEinerPause() {
        Mausrad m = new Mausrad();
        assertEquals(1, m.schritte(4, 5, 0));
        assertEquals(2, m.schritte(4, 6, 5000));
    }
}
