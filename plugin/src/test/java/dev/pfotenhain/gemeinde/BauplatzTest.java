package dev.pfotenhain.gemeinde;

import dev.pfotenhain.gemeinde.Bauplatz.Ergebnis;
import dev.pfotenhain.gemeinde.Bauplatz.Grund;
import dev.pfotenhain.stadt.Bauplan;
import dev.pfotenhain.stadt.StadtLayout;
import dev.pfotenhain.stadt.StadtLayout.Feld;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BauplatzTest {

    private static final long[] SEEDS = {1L, 42L, 20261207L, -7L, 123456789L, 99L, 7777L, 31337L};
    private static final Path RES = Path.of("src", "main", "resources");
    private static ProjektKatalog katalog;

    /** Eine gefundene Stelle: worauf man gezeigt hat, in welcher Drehung, und was herauskam. */
    private record Fund(int ankerX, int ankerZ, int drehung, Ergebnis ergebnis) {
    }

    @BeforeAll
    static void laden() {
        List<String> probleme = new ArrayList<>();
        katalog = ProjektKatalog.laden(YamlConfiguration.loadConfiguration(RES.resolve("projekte.yml").toFile()), probleme);
        assertEquals(List.of(), probleme);
    }

    private static Projekt projekt(String id) {
        return katalog.projekt(id).orElseThrow();
    }

    /** Sucht vom Platz aus in Ringen nach außen die erste Stelle, an der das Projekt passt. */
    private static Fund irgendwo(StadtLayout l, Projekt p, List<int[]> belegt) {
        int px = l.platz().x();
        int pz = l.platz().z();
        for (int r = 0; r <= 2 * StadtLayout.HALB; r++) {
            for (int[] d : ring(r)) {
                for (int v = 0; v < 4; v++) {
                    Ergebnis e = Bauplatz.pruefen(l, p, px + d[0], pz + d[1], v, belegt);
                    if (e.ok()) return new Fund(px + d[0], pz + d[1], v, e);
                }
            }
        }
        return null;
    }

    private static List<int[]> ring(int r) {
        List<int[]> out = new ArrayList<>();
        if (r == 0) return List.of(new int[]{0, 0});
        for (int i = -r; i <= r; i++) {
            out.add(new int[]{i, -r});
            out.add(new int[]{i, r});
        }
        for (int j = -r + 1; j < r; j++) {
            out.add(new int[]{-r, j});
            out.add(new int[]{r, j});
        }
        return out;
    }

    @Test
    void everyProjectFitsSomewhereInEveryTown() {
        for (long seed : SEEDS) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            for (Projekt p : katalog.alle()) {
                String s = "Seed " + seed + ", " + p.id();
                Fund f = irgendwo(l, p, List.of());
                assertNotNull(f, s + ": nirgends Platz");
                Ergebnis e = f.ergebnis();
                Bauplan g = p.plan().gedreht(f.drehung());
                assertEquals(g.breite(), e.plan().breite(), s);
                int[] fl = e.flaeche();
                assertEquals(fl[0] + g.breite() - 1, fl[2], s);
                assertEquals(fl[1] + g.tiefe() - 1, fl[3], s);
                assertTrue(fl[0] <= f.ankerX() && f.ankerX() <= fl[2] && fl[1] <= f.ankerZ() && f.ankerZ() <= fl[3],
                        s + ": man zeigt auf das Bauwerk");
                if (p.platz() == Projekt.Platz.BRUECKE) {
                    assertFalse(l.feld(f.ankerX(), f.ankerZ()).nass(), s + ": vorderes Ende an Land");
                    assertTrue(ueberFluss(l, fl), s + ": über dem Fluss");
                } else {
                    assertTrue(e.y() > StadtLayout.WASSER, s + ": Bodenhöhe " + e.y());
                }
                if (p.platz() == Projekt.Platz.STRAND) {
                    assertEquals(Feld.SAND, l.feld(f.ankerX(), f.ankerZ()), s);
                }
                // Wo schon etwas steht, geht es nicht noch einmal.
                assertEquals(Grund.BELEGT, Bauplatz.pruefen(l, p, f.ankerX(), f.ankerZ(), f.drehung(), List.of(fl)).grund(), s);
            }
        }
    }

    private static boolean ueberFluss(StadtLayout l, int[] fl) {
        for (int z = fl[1]; z <= fl[3]; z++) {
            for (int x = fl[0]; x <= fl[2]; x++) {
                if (l.feld(x, z) == Feld.FLUSS) return true;
            }
        }
        return false;
    }

    @Test
    void bridgesSlideAlongUntilBothEndsAreOnLand() {
        Projekt bruecke = projekt("holzbruecke");
        for (long seed : SEEDS) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            Fund f = irgendwo(l, bruecke, List.of());
            assertNotNull(f);
            int[] laengs = Bauplatz.richtung(f.drehung());
            for (int s : new int[]{-3, -1, 2, 4}) {
                Ergebnis e = Bauplatz.suchen(l, bruecke, f.ankerX() + laengs[0] * s, f.ankerZ() + laengs[1] * s, f.drehung(), List.of());
                assertTrue(e.ok(), "Seed " + seed + ", um " + s + " verschoben: " + e.grund());
            }
        }
    }

    @Test
    void theTownPlanSaysWhereNot() {
        for (long seed : SEEDS) {
            StadtLayout l = StadtLayout.erzeugen(seed);
            String s = "Seed " + seed;
            Projekt laterne = projekt("laterne");
            assertEquals(Grund.PLATZMITTE, grund(l, laterne, l.platz().x(), l.platz().z()), s);
            assertEquals(Grund.HAUS, grund(l, laterne, l.haus().x(), l.haus().z()), s);
            StadtLayout.Punkt lot = l.grundstuecke().getFirst();
            assertEquals(Grund.GRUNDSTUECK, grund(l, laterne, lot.x(), lot.z()), s);
            assertEquals(Grund.BAHNHOF, grund(l, laterne, 0, StadtLayout.GLEIS + 3), s);
            assertEquals(Grund.AUSSERHALB, grund(l, laterne, StadtLayout.HALB + 3, 0), s);
            StadtLayout.Rampe rampe = l.rampen().getFirst();
            assertEquals(Grund.RAMPE, grund(l, laterne, rampe.x(), rampe.z()), s);
            // auf dem Platzring ja, aber kein Leuchtturm und keine Brücke
            int px = l.platz().x();
            int pz = l.platz().z();
            assertEquals(Grund.OK, grund(l, laterne, px + 7, pz), s);
            assertEquals(Grund.KEIN_STRAND, grund(l, projekt("leuchtturm"), px + 7, pz), s);
            assertEquals(Grund.BELEGT, grund(l, projekt("holzbruecke"), px, pz + 7), s);
        }
    }

    @Test
    void nothingButBridgesStandsInTheRiver() {
        StadtLayout l = StadtLayout.erzeugen(42);
        int fluss = 0;
        for (int z = StadtLayout.NORD; z < StadtLayout.GRENZE; z++) {
            for (int x = -StadtLayout.HALB; x <= StadtLayout.HALB; x++) {
                if (l.feld(x, z) != Feld.FLUSS) continue;
                fluss++;
                for (String id : List.of("laterne", "bank", "leuchtturm")) {
                    for (int v = 0; v < 4; v++) {
                        assertFalse(Bauplatz.pruefen(l, projekt(id), x, z, v, List.of()).ok(), id + " im Fluss bei " + x + ", " + z);
                    }
                }
            }
        }
        assertTrue(fluss > 100, "Fluss gefunden");
    }

    private static Grund grund(StadtLayout l, Projekt p, int x, int z) {
        return Bauplatz.pruefen(l, p, x, z, 0, List.of()).grund();
    }

    // ---- Stadttafel ---------------------------------------------------------------------------------

    @Test
    void theBoardFindsASpotInEveryTown() {
        for (long seed = 1; seed <= 120; seed++) {
            StadtLayout l = StadtLayout.erzeugen(seed * 7919);
            int[] platz = null;
            for (int[] k : Tafel.kandidaten(l)) {
                if (Tafel.passt(l, k, List.of())) {
                    platz = k;
                    break;
                }
            }
            assertNotNull(platz, "Seed " + seed * 7919 + ": keine Stelle für die Stadttafel");
            assertFalse(Tafel.passt(l, platz, List.of(Tafel.flaeche(platz))), "besetzt ist besetzt");
        }
    }

    @Test
    void theSignsFaceThePlaza() {
        StadtLayout l = StadtLayout.erzeugen(42);
        Map<String, int[]> blick = Map.of("north", new int[]{0, -1}, "south", new int[]{0, 1}, "east", new int[]{1, 0},
                "west", new int[]{-1, 0});
        Bauplan tafel = Bauplan.tafel();
        List<int[]> schilder = tafel.finde('Y');
        assertEquals(3, schilder.size());
        for (int[] k : Tafel.kandidaten(l)) {
            String id = Tafel.plan(k[2]).palette().get('Y');
            String richtung = id.replaceAll(".*facing=([a-z]+).*", "$1");
            int[] b = blick.get(richtung);
            assertNotNull(b, id);
            for (int[] y : schilder) {
                int[] d = Bauplan.drehen(y[0], y[2], tafel.breite(), tafel.tiefe(), k[2]);
                int sx = k[0] + d[0];
                int sz = k[1] + d[1];
                int zurMitte = (l.platz().x() - sx) * b[0] + (l.platz().z() - sz) * b[1];
                assertTrue(zurMitte > 0, "Schild bei " + sx + ", " + sz + " schaut nach " + richtung);
            }
        }
    }
}
