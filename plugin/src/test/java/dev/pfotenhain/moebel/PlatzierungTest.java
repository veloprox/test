package dev.pfotenhain.moebel;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

import static dev.pfotenhain.moebel.Platzierung.Ergebnis.BELEGT;
import static dev.pfotenhain.moebel.Platzierung.Ergebnis.KEINE_ABLAGE;
import static dev.pfotenhain.moebel.Platzierung.Ergebnis.KEINE_DECKE;
import static dev.pfotenhain.moebel.Platzierung.Ergebnis.KEINE_WAND;
import static dev.pfotenhain.moebel.Platzierung.Ergebnis.KEIN_BODEN;
import static dev.pfotenhain.moebel.Platzierung.Ergebnis.KEIN_PLATZ;
import static dev.pfotenhain.moebel.Platzierung.Ergebnis.OK;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Die Regeln zum Aufstellen in einem Testzimmer, mit echten Möbeln aus dem Katalog. */
class PlatzierungTest {

    private static MoebelKatalog katalog;

    private final UUID stadt = UUID.randomUUID();
    private final Zimmer welt = new Zimmer();
    private final Belegung belegung = new Belegung();
    private int nr = 1;

    @BeforeAll
    static void laden() throws Exception {
        katalog = MoebelKatalogTest.echterKatalog();
    }

    /**
     * Ein Zimmer: Boden bei y 64, Decke bei y 68, eine Wand bei z -3 (x und z von -6 bis 6). Barrieren
     * der Möbel sind nicht frei, tragen aber nichts (wie in der echten Welt).
     */
    private static final class Zimmer implements Platzierung.Welt {
        final Set<Raster.Pos> fest = new HashSet<>();
        final Set<Raster.Pos> barrieren = new HashSet<>();

        Zimmer() {
            for (int x = -6; x <= 6; x++) {
                for (int z = -6; z <= 6; z++) {
                    fest.add(new Raster.Pos(x, 64, z));
                    fest.add(new Raster.Pos(x, 68, z));
                }
                for (int y = 65; y <= 67; y++) fest.add(new Raster.Pos(x, y, -3));
            }
        }

        @Override
        public boolean frei(int x, int y, int z) {
            Raster.Pos p = new Raster.Pos(x, y, z);
            return !fest.contains(p) && !barrieren.contains(p);
        }

        @Override
        public boolean traegt(int x, int y, int z, int dx, int dy, int dz) {
            return fest.contains(new Raster.Pos(x, y, z));
        }
    }

    private static Moebel m(String id) {
        return katalog.moebel(id).orElseThrow();
    }

    private Platzierung.Ergebnis pruefen(String id, int x, int y, int z, int d) {
        return Platzierung.pruefen(m(id), x, y, z, d, welt, belegung);
    }

    /** Wie der Dienst: erst prüfen, dann eintragen; feste Zellen werden Barrieren. */
    private Einrichtung.Stueck aufstellen(String id, int x, int y, int z, int d) {
        assertEquals(OK, pruefen(id, x, y, z, d), id);
        Einrichtung.Stueck st = new Einrichtung.Stueck(nr++, id, x, y, z, d, true);
        belegung.eintragen(stadt, m(id), st);
        for (Moebel.Zelle zelle : m(id).zellen()) {
            if (zelle.fest()) welt.barrieren.add(st.welt(zelle.pos()));
        }
        return st;
    }

    @Test
    void bodenmoebelBrauchenBodenUndPlatz() {
        assertEquals(OK, pruefen("kirsch_stuhl", 0, 65, 0, 0));
        assertEquals(KEIN_BODEN, pruefen("kirsch_stuhl", 0, 66, 0, 0), "schwebt");
        assertEquals(KEIN_PLATZ, pruefen("kirsch_stuhl", 0, 65, -3, 0), "in der Wand");
        aufstellen("kirsch_stuhl", 0, 65, 0, 0);
        assertEquals(BELEGT, pruefen("kirsch_tisch", 0, 65, 0, 0));
        // Das Bett ragt nach hinten: mit dem Kopfende in die Wand geht nicht, umgedreht schon
        assertEquals(KEIN_PLATZ, pruefen("kirsch_bett", 3, 65, -2, 0));
        assertEquals(OK, pruefen("kirsch_bett", 3, 65, -2, 2));
        // Eine Leselampe braucht zwei Blöcke Platz übereinander
        welt.fest.add(new Raster.Pos(-3, 66, 1));
        assertEquals(KEIN_PLATZ, pruefen("leselampe", -3, 65, 1, 0));
        assertEquals(OK, pruefen("leselampe", -4, 65, 1, 0));
    }

    @Test
    void aufMoebelnStehtNurKleinesUndNurAufAblagen() {
        aufstellen("kirsch_tisch", 2, 65, 2, 0);
        aufstellen("kirsch_stuhl", 0, 65, 0, 0);
        aufstellen("buecherregal", -2, 65, 0, 0);
        assertEquals(KEIN_BODEN, pruefen("kirsch_stuhl", 2, 66, 2, 0), "kein Stuhl auf dem Tisch");
        assertEquals(OK, pruefen("teekanne", 2, 66, 2, 1), "Teekanne auf den Tisch");
        assertEquals(KEINE_ABLAGE, pruefen("teekanne", 0, 66, 0, 0), "nicht auf den Stuhl");
        assertEquals(OK, pruefen("teekanne", -2, 67, 0, 0), "aufs Regal");
        assertEquals(OK, pruefen("teekanne", 4, 65, 4, 0), "auf den Boden");
        assertEquals(KEIN_BODEN, pruefen("teekanne", 4, 66, 4, 0), "nicht in die Luft");
        aufstellen("teekanne", 2, 66, 2, 1);
        assertEquals(BELEGT, pruefen("bluetenvase", 2, 66, 2, 0), "eins pro Ablage");
    }

    @Test
    void teppicheLiegenUnterMoebeln() {
        aufstellen("kirsch_stuhl", 4, 65, 4, 0);
        // Der Teppich darf unter den schon stehenden Stuhl geschoben werden …
        aufstellen("pfotenteppich", 4, 65, 4, 0);
        // … und ein Tisch darf auf den Teppich
        assertEquals(OK, pruefen("kirsch_tisch", 5, 65, 3, 0));
        // Zwei Teppiche übereinander gehen nicht
        assertEquals(BELEGT, pruefen("laeufer", 4, 65, 3, 0));
        assertEquals(OK, pruefen("laeufer", 0, 65, 1, 0));
        assertEquals(KEIN_BODEN, pruefen("laeufer", 0, 66, 1, 0));
        // Kleines darf auch auf den Teppich
        assertEquals(OK, pruefen("teekanne", 5, 65, 4, 0));
    }

    @Test
    void bilderBrauchenEineWandUndLampenEineDecke() {
        assertEquals(OK, pruefen("landschaftsbild", 0, 66, -2, 0));
        assertEquals(KEINE_WAND, pruefen("landschaftsbild", 0, 66, -2, 2), "mit dem Rücken zum Zimmer");
        assertEquals(KEINE_WAND, pruefen("landschaftsbild", 0, 66, 0, 0), "mitten im Raum");
        assertEquals(KEINE_WAND, pruefen("landschaftsbild", 6, 66, -2, 0), "ragt über die Wand hinaus");
        // Eine Standuhr ist keine Wand, auch wenn ihre Barriere fest aussieht
        aufstellen("standuhr", 3, 65, 0, 0);
        assertEquals(KEINE_WAND, pruefen("pfotenbild", 3, 66, 1, 0));
        assertEquals(OK, pruefen("haengelampe", 0, 67, 0, 0));
        assertEquals(KEINE_DECKE, pruefen("haengelampe", 0, 66, 0, 0));
    }

    @Test
    void dieBelegungKenntStuetzenUndRaeumtAuf() {
        Einrichtung.Stueck stuhl = aufstellen("kirsch_stuhl", 0, 65, 0, 0);
        Einrichtung.Stueck bild = aufstellen("landschaftsbild", 0, 66, -2, 0);
        Einrichtung.Stueck lampe = aufstellen("haengelampe", 2, 67, 2, 0);
        Einrichtung.Stueck teppich = aufstellen("laeufer", 0, 65, 2, 0);
        assertEquals(1, belegung.traegt(new Raster.Pos(0, 64, 0)).size(), "Boden unter dem Stuhl");
        assertEquals(1, belegung.traegt(new Raster.Pos(1, 66, -3)).size(), "Wand hinter dem Bild");
        assertEquals(1, belegung.traegt(new Raster.Pos(2, 68, 2)).size(), "Decke über der Lampe");
        assertTrue(belegung.platz(Belegung.Ebene.TEPPICH, new Raster.Pos(-1, 65, 2)).isPresent());
        assertTrue(belegung.platz(new Raster.Pos(0, 65, 0)).orElseThrow().moebel().id().equals("kirsch_stuhl"));
        assertEquals(1 + 2 + 1 + 3, belegung.groesse());

        belegung.austragen(stadt, m("kirsch_stuhl"), stuhl);
        assertTrue(belegung.traegt(new Raster.Pos(0, 64, 0)).isEmpty());
        assertFalse(belegung.belegt(new Raster.Pos(0, 65, 0)));
        // Austragen mit anderer Nummer oder aus einer anderen Stadt lässt die Einträge stehen
        belegung.austragen(stadt, m("landschaftsbild"), new Einrichtung.Stueck(99, "landschaftsbild", bild.x(), bild.y(),
                bild.z(), bild.drehung(), true));
        belegung.austragen(UUID.randomUUID(), m("haengelampe"), lampe);
        assertTrue(belegung.belegt(new Raster.Pos(1, 66, -2)));
        assertTrue(belegung.belegt(new Raster.Pos(2, 67, 2)));
        belegung.stadtAustragen(stadt);
        assertEquals(0, belegung.groesse());
        assertTrue(belegung.traegt(new Raster.Pos(2, 68, 2)).isEmpty());
        assertFalse(belegung.belegt(teppich.anker()));
    }

    @Test
    void stuetzenJeNachArt() {
        Einrichtung.Stueck bett = new Einrichtung.Stueck(1, "kirsch_bett", 0, 65, 0, 1, true);
        // Bodenmöbel: der Boden unter jeder Zelle in Bodenhöhe
        assertEquals(Set.of(new Raster.Pos(0, 64, 0), new Raster.Pos(1, 64, 0)),
                new HashSet<>(Belegung.stuetzen(m("kirsch_bett"), bett)));
        Einrichtung.Stueck lampe = new Einrichtung.Stueck(2, "leselampe", 0, 65, 0, 0, true);
        assertEquals(java.util.List.of(new Raster.Pos(0, 64, 0)), Belegung.stuetzen(m("leselampe"), lampe));
        // Wandbilder: der Block hinter jeder Zelle, je nach Drehung
        Einrichtung.Stueck bild = new Einrichtung.Stueck(3, "pfotenbild", 0, 66, 0, 3, true);
        assertEquals(java.util.List.of(new Raster.Pos(-1, 66, 0)), Belegung.stuetzen(m("pfotenbild"), bild));
    }
}
