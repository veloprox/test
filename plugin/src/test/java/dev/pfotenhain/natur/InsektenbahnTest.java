package dev.pfotenhain.natur;

import org.junit.jupiter.api.Test;

import java.util.Random;
import java.util.Set;
import java.util.random.RandomGenerator;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.fail;

/**
 * Die Bewegungsrechnung der Insekten auf einer gedachten Wiese: Boden auf Höhe 64 (bis 10 Blöcke um den
 * Ursprung), darüber Luft, ein Baumstamm bei x, z in [0, 1) bis Höhe 70, ein Teich (Oberfläche 63,89)
 * im Bereich x in [20, 26).
 */
class InsektenbahnTest {

    static final double WASSER = 63 + InsektenService.WASSER_HOEHE;
    static final Set<String> FASSUNGEN = Set.of("flug", "rast", "ruhe", "glimmt");

    static boolean stamm(double x, double z) {
        return x >= 0 && x < 1 && z >= 0 && z < 1;
    }

    static boolean teich(double x, double z) {
        return x >= 20 && x < 26 && Math.abs(z) < 3;
    }

    static final Insektenbahn.Gelaende WIESE = new Insektenbahn.Gelaende() {
        @Override
        public boolean frei(double x, double y, double z) {
            if (stamm(x, z) && y < 70) return false;
            return y >= 64 && y < 90;
        }

        @Override
        public double boden(double x, double y, double z) {
            if (teich(x, z)) return Math.floor(y + 0.5) >= 63 && Math.floor(y - 1) <= 63 ? WASSER : Double.NaN;
            if (Math.abs(x) > 10 || Math.abs(z) > 10 || stamm(x, z)) return Double.NaN;
            return Math.floor(y + 0.5) >= 63 && Math.floor(y - 1) <= 63 ? 64 : Double.NaN;
        }

        @Override
        public boolean rinde(double x, double y, double z) {
            return stamm(x, z) && y >= 64 && y < 70;
        }
    };

    private static Insektenbahn bahn(String bewegung, Insektenbahn.Halt halt, double x, double y, double z,
                                     boolean licht, double groesse, RandomGenerator r) {
        // am Stamm: Südseite (Außenseite +z)
        return new Insektenbahn(bewegung, halt, x, y, z, 0, halt == Insektenbahn.Halt.STAMM ? 1 : 0, licht, groesse, r);
    }

    private static void pruefeSchritt(Insektenbahn.Schritt s, String was) {
        assertTrue(s.ticks() >= 1 && s.ticks() <= 59, was + ": " + s.ticks() + " Ticks");
        assertTrue(FASSUNGEN.contains(s.fassung()), was + ": Fassung " + s.fassung());
        assertFalse(Double.isNaN(s.x() + s.y() + s.z()), was + ": keine Stelle");
    }

    @Test
    void fliegerBleibenInDerLuftUndNaheAmPlatz() {
        record Fall(String bewegung, Insektenbahn.Halt halt, double y, boolean licht) {
        }
        Fall[] faelle = {
                new Fall("flattern", Insektenbahn.Halt.BLUETE, 64.63, false),
                new Fall("flattern", Insektenbahn.Halt.LUFT, 65.5, true),
                new Fall("flattern", Insektenbahn.Halt.LUFT, 66.0, false),
                new Fall("schwirren", Insektenbahn.Halt.BLUETE, 64.63, false),
                new Fall("schwirren", Insektenbahn.Halt.LUFT, 66.0, false),
                new Fall("schweben", Insektenbahn.Halt.LUFT, 64.6, false),
                new Fall("glimmen", Insektenbahn.Halt.LUFT, 66.0, false),
        };
        for (Fall f : faelle) {
            for (long seed = 1; seed <= 8; seed++) {
                Random r = new Random(seed);
                Insektenbahn b = bahn(f.bewegung(), f.halt(), 4.5, f.y(), 4.5, f.licht(), 0.3, r);
                String was = f.bewegung() + "/" + f.halt() + (f.licht() ? "/Licht" : "") + " #" + seed;
                assertTrue(b.fliegt(), was);
                double weg = 0, px = b.x(), pz = b.z();
                for (int i = 0; i < 1500; i++) {
                    Insektenbahn.Schritt s = b.weiter(WIESE, r);
                    pruefeSchritt(s, was);
                    assertTrue(WIESE.frei(s.x(), s.y(), s.z()), was + ": im Boden oder Stamm bei " + s);
                    assertTrue(Math.hypot(s.x() - 4.5, s.z() - 4.5) < Insektenbahn.LEINE + 1, was + ": zu weit weg " + s);
                    assertTrue(s.y() < f.y() + 3, was + ": zu hoch " + s);
                    if (f.licht()) assertEquals("flug", s.fassung(), was + ": am Licht wird nicht gelandet");
                    weg += Math.hypot(s.x() - px, s.z() - pz);
                    px = s.x();
                    pz = s.z();
                }
                assertTrue(weg > 10, was + ": bewegt sich kaum (" + weg + ")");
            }
        }
    }

    @Test
    void falterUndHummelnSetzenSichAufDieBluete() {
        for (String bewegung : new String[]{"flattern", "schwirren"}) {
            for (long seed = 1; seed <= 8; seed++) {
                Random r = new Random(seed);
                Insektenbahn b = bahn(bewegung, Insektenbahn.Halt.BLUETE, 4.5, 64.63, 4.5, false, 0.3, r);
                boolean gelandet = false;
                for (int i = 0; i < 600 && !gelandet; i++) {
                    Insektenbahn.Schritt s = b.weiter(WIESE, r);
                    if ("rast".equals(s.fassung())) {
                        assertEquals(4.5, s.x(), 1e-9);
                        assertEquals(64.63, s.y(), 1e-9);
                        assertEquals(4.5, s.z(), 1e-9);
                        assertEquals(Insektenbahn.Modus.SITZT, b.modus());
                        gelandet = true;
                    }
                }
                assertTrue(gelandet, bewegung + " #" + seed + " landet nie auf der Blüte");
            }
        }
    }

    @Test
    void kaeferUndSchneckenLaufenAufDemBoden() {
        double[] wege = new double[2];
        String[] arten = {"krabbeln", "schleichen"};
        for (int a = 0; a < arten.length; a++) {
            for (long seed = 1; seed <= 6; seed++) {
                Random r = new Random(seed);
                Insektenbahn b = bahn(arten[a], Insektenbahn.Halt.BODEN, 4.5, 64, 4.5, false, 0.15, r);
                assertFalse(b.fliegt());
                double px = b.x(), pz = b.z();
                int ticks = 0;
                for (int i = 0; i < 1500; i++) {
                    Insektenbahn.Schritt s = b.weiter(WIESE, r);
                    pruefeSchritt(s, arten[a]);
                    assertEquals(64, s.y(), 1e-9, arten[a] + ": nicht auf dem Boden " + s);
                    assertFalse(stamm(s.x(), s.z()), arten[a] + ": läuft in den Stamm");
                    assertTrue(Math.hypot(s.x() - 4.5, s.z() - 4.5) < 2.6, arten[a] + ": zu weit weg " + s);
                    wege[a] += Math.hypot(s.x() - px, s.z() - pz);
                    px = s.x();
                    pz = s.z();
                    ticks += s.ticks();
                }
                assertTrue(ticks > 1500, "Schritte dauern");
            }
        }
        assertTrue(wege[0] > 6 * 5, "Käfer laufen sichtbar umher: " + wege[0]);
        assertTrue(wege[1] > 0 && wege[1] < wege[0], "Schnecken sind langsamer: " + wege[1] + " / " + wege[0]);
    }

    @Test
    void aufDerBlueteBleibtEsAufDerBluete() {
        for (String bewegung : new String[]{"krabbeln", "lauern"}) {
            Random r = new Random(3);
            Insektenbahn b = bahn(bewegung, Insektenbahn.Halt.BLUETE, 4.5, 64.63, 4.5, false, 0.1, r);
            for (int i = 0; i < 800; i++) {
                Insektenbahn.Schritt s = b.weiter(WIESE, r);
                pruefeSchritt(s, bewegung);
                assertEquals(64.63, s.y(), 1e-9, bewegung);
                assertTrue(Math.hypot(s.x() - 4.5, s.z() - 4.5) < 0.2, bewegung + ": fällt von der Blüte " + s);
            }
        }
    }

    @Test
    void kletterAmStammBleibenAufDerRinde() {
        // Südseite des Stamms: Außenseite +z, die Rinde liegt bei z = 1
        for (long seed = 1; seed <= 6; seed++) {
            Random r = new Random(seed);
            Insektenbahn b = new Insektenbahn("klettern", Insektenbahn.Halt.STAMM, 0.5, 64.5, 1.02, 0, 1, false, 0.2, r);
            boolean oben = false, unten = false;
            for (int i = 0; i < 2000; i++) {
                Insektenbahn.Schritt s = b.weiter(WIESE, r);
                pruefeSchritt(s, "klettern");
                assertEquals(1.02, s.z(), 1e-9, "klebt an der Rinde");
                assertTrue(WIESE.rinde(s.x(), s.y(), s.z() - 0.1), "nicht auf der Rinde: " + s);
                oben |= s.y() > 64.8;
                unten |= s.y() < 64.3;
            }
            assertTrue(oben && unten, "klettert hinauf und hinunter (#" + seed + ")");
        }
    }

    @Test
    void huepferSpringenImBogenUndLandenAufDemBoden() {
        Random r = new Random(5);
        Insektenbahn b = bahn("huepfen", Insektenbahn.Halt.BODEN, 4.5, 64, 4.5, false, 0.2, r);
        int spruenge = 0;
        double hoechster = 64;
        boolean inDerLuft = false;
        for (int i = 0; i < 3000; i++) {
            Insektenbahn.Schritt s = b.weiter(WIESE, r);
            pruefeSchritt(s, "huepfen");
            if (b.modus() == Insektenbahn.Modus.SPRINGT) {
                inDerLuft = true;
                hoechster = Math.max(hoechster, s.y());
                assertTrue(s.y() >= 64 - 1e-9, "unter dem Boden: " + s);
            } else {
                if (inDerLuft) spruenge++;
                inDerLuft = false;
                assertEquals(64, s.y(), 1e-9, "sitzt auf dem Boden");
            }
        }
        assertTrue(spruenge >= 5, "springt: " + spruenge);
        assertTrue(hoechster > 64.3, "im Bogen: " + hoechster);
    }

    @Test
    void wasserlaeuferFlitzenUeberDasWasser() {
        Random r = new Random(9);
        Insektenbahn b = bahn("flitzen", Insektenbahn.Halt.WASSER, 23, WASSER, 0, false, 0.18, r);
        double weg = 0, px = b.x(), pz = b.z();
        for (int i = 0; i < 2000; i++) {
            Insektenbahn.Schritt s = b.weiter(WIESE, r);
            pruefeSchritt(s, "flitzen");
            assertEquals(WASSER, s.y(), 1e-9, "auf dem Wasser");
            assertTrue(teich(s.x(), s.z()), "bleibt im Teich: " + s);
            weg += Math.hypot(s.x() - px, s.z() - pz);
            px = s.x();
            pz = s.z();
        }
        assertTrue(weg > 20, "flitzt: " + weg);
    }

    @Test
    void aufgescheuchtIstJedesInsektBaldFort() {
        record Fall(String bewegung, Insektenbahn.Halt halt, double x, double y, double z) {
        }
        Fall[] faelle = {
                new Fall("flattern", Insektenbahn.Halt.BLUETE, 4.5, 64.63, 4.5),
                new Fall("schweben", Insektenbahn.Halt.LUFT, 4.5, 64.6, 4.5),
                new Fall("krabbeln", Insektenbahn.Halt.BODEN, 4.5, 64, 4.5),
                new Fall("huepfen", Insektenbahn.Halt.BODEN, 4.5, 64, 4.5),
                new Fall("lauern", Insektenbahn.Halt.BLUETE, 4.5, 64.63, 4.5),
                new Fall("klettern", Insektenbahn.Halt.STAMM, 0.5, 64.5, 1.02),
                new Fall("flitzen", Insektenbahn.Halt.WASSER, 23, WASSER, 0),
        };
        for (Fall f : faelle) {
            Random r = new Random(11);
            Insektenbahn b = bahn(f.bewegung(), f.halt(), f.x(), f.y(), f.z(), false, 0.2, r);
            for (int i = 0; i < 30; i++) b.weiter(WIESE, r);
            double vorher = Math.hypot(b.x() - (f.x() - 3), b.z() - f.z());
            b.aufscheuchen(f.x() - 3, f.z());
            assertEquals(Insektenbahn.Modus.FLIEHT, b.modus());
            int schritte = 0;
            while (!b.fertig()) {
                Insektenbahn.Schritt s = b.weiter(WIESE, r);
                pruefeSchritt(s, f.bewegung() + " auf der Flucht");
                if (b.fliegt()) assertTrue(WIESE.frei(s.x(), s.y(), s.z()), f.bewegung() + ": flieht in den Boden " + s);
                if (++schritte > 10) fail(f.bewegung() + ": hört nicht auf zu fliehen");
            }
            if (b.fliegt()) {
                assertTrue(Math.hypot(b.x() - (f.x() - 3), b.z() - f.z()) > vorher + 2, f.bewegung() + ": fliegt nicht davon");
            }
        }
    }

    @Test
    void unterEinerDeckeFliehtEsSeitwaerts() {
        // ein Dach auf Höhe 65: nach oben ist kein Platz
        Insektenbahn.Gelaende dach = new Insektenbahn.Gelaende() {
            @Override
            public boolean frei(double x, double y, double z) {
                return y >= 64 && y < 65;
            }

            @Override
            public double boden(double x, double y, double z) {
                return 64;
            }

            @Override
            public boolean rinde(double x, double y, double z) {
                return false;
            }
        };
        Random r = new Random(2);
        Insektenbahn b = bahn("schweben", Insektenbahn.Halt.LUFT, 4.5, 64.5, 4.5, false, 0.3, r);
        b.aufscheuchen(2, 4.5);
        while (!b.fertig()) {
            Insektenbahn.Schritt s = b.weiter(dach, r);
            assertTrue(dach.frei(s.x(), s.y(), s.z()), "im Dach: " + s);
        }
    }
}
