package dev.pfotenhain.tutorial;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BahnTest {

    private static Bahn.Wegpunkt p(double x, double y, double z, double bx, double by, double bz) {
        return new Bahn.Wegpunkt(x, y, z, bx, by, bz, null);
    }

    private static double abstand(Bahn.Stand a, Bahn.Stand b) {
        return Math.sqrt(Math.pow(a.x() - b.x(), 2) + Math.pow(a.y() - b.y(), 2) + Math.pow(a.z() - b.z(), 2));
    }

    @Test
    void startsAndEndsExactlyOnTheWaypoints() {
        Bahn b = new Bahn(List.of(p(0, 70, 0, 0, 70, 10), p(20, 80, 5, 30, 70, 5), p(40, 75, -10, 40, 70, -20)));
        Bahn.Stand a = b.stand(0);
        assertEquals(0, a.x(), 1e-9);
        assertEquals(70, a.y(), 1e-9);
        assertEquals(0, a.z(), 1e-9);
        assertEquals(0f, a.yaw(), 1e-3, "nach Süden schauen ist yaw 0");
        assertEquals(0f, a.pitch(), 1e-3);
        assertEquals(0, a.abschnitt());
        Bahn.Stand e = b.stand(1);
        assertEquals(40, e.x(), 1e-6);
        assertEquals(75, e.y(), 1e-6);
        assertEquals(-10, e.z(), 1e-6);
        assertEquals(180f, Math.abs(e.yaw()), 1e-3, "nach Norden schauen ist yaw ±180");
        assertTrue(e.pitch() > 0, "nach unten schauen ist pitch > 0");
        assertEquals(2, e.abschnitt());
        assertThrows(IllegalArgumentException.class, () -> new Bahn(List.of(p(0, 0, 0, 1, 0, 0))));
    }

    @Test
    void yawAndPitchMatchMinecraft() {
        Bahn b = new Bahn(List.of(p(0, 70, 0, 10, 70, 0), p(0, 70, 10, -10, 80, 10)));
        assertEquals(-90f, b.stand(0).yaw(), 1e-3, "Osten");
        Bahn.Stand e = b.stand(1);
        assertEquals(90f, e.yaw(), 1e-3, "Westen");
        assertTrue(e.pitch() < 0, "nach oben schauen ist pitch < 0");
    }

    @Test
    void glidesEvenlyThroughEveryWaypoint() {
        List<Bahn.Wegpunkt> w = List.of(p(0, 70, 0, 0, 70, 9), p(30, 72, 0, 40, 70, 0), p(30, 70, 30, 30, 60, 40),
                p(0, 90, 30, -10, 80, 30), p(-10, 80, 0, -10, 80, -10));
        Bahn b = new Bahn(w);
        int n = 4000;
        double summe = 0;
        double groesster = 0;
        int abschnitt = 0;
        Bahn.Stand vorher = b.stand(0);
        double[] naechster = new double[w.size()];
        java.util.Arrays.fill(naechster, Double.MAX_VALUE);
        for (int i = 0; i <= n; i++) {
            Bahn.Stand s = b.stand(i / (double) n);
            if (i > 0) {
                double d = abstand(s, vorher);
                summe += d;
                groesster = Math.max(groesster, d);
            }
            assertTrue(s.abschnitt() >= abschnitt, "Abschnitte nur vorwärts");
            abschnitt = s.abschnitt();
            for (int k = 0; k < w.size(); k++) {
                Bahn.Wegpunkt q = w.get(k);
                double d = Math.sqrt(Math.pow(s.x() - q.x(), 2) + Math.pow(s.y() - q.y(), 2) + Math.pow(s.z() - q.z(), 2));
                naechster[k] = Math.min(naechster[k], d);
            }
            vorher = s;
        }
        assertEquals(b.laenge(), summe, b.laenge() * 0.01, "Länge der Kurve");
        // sanftes Anfahren und Bremsen: in der Mitte kaum schneller als im Mittel, nie ein Sprung
        double spitze = 1 / (1 - Bahn.ANFAHREN);
        assertTrue(groesster <= summe / n * spitze * 1.15, "gleichmäßig: " + groesster + " gegen " + summe / n);
        for (int k = 0; k < w.size(); k++) assertTrue(naechster[k] < 0.25, "Wegpunkt " + k + " liegt auf der Kurve");
        assertEquals(w.size() - 1, abschnitt);
    }

    @Test
    void easingStartsAndStopsGently() {
        assertEquals(0, Bahn.glatt(0), 1e-12);
        assertEquals(1, Bahn.glatt(1), 1e-12);
        assertEquals(0.5, Bahn.glatt(0.5), 1e-12);
        assertTrue(Bahn.glatt(0.01) < 0.001, "kein Ruck am Anfang");
        assertTrue(1 - Bahn.glatt(0.99) < 0.001, "kein Ruck am Ende");
        double vorher = 0;
        for (int i = 1; i <= 1000; i++) {
            double g = Bahn.glatt(i / 1000.0);
            assertTrue(g >= vorher, "immer vorwärts");
            assertTrue(g - vorher <= 1 / (1 - Bahn.ANFAHREN) / 1000 + 1e-9, "nie schneller als die Spitze");
            vorher = g;
        }
    }
}
