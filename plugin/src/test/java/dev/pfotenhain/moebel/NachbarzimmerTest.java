package dev.pfotenhain.moebel;

import dev.pfotenhain.bewohner.Bewohner;
import dev.pfotenhain.bewohner.BewohnerKatalog;
import dev.pfotenhain.bewohner.Charakter;
import dev.pfotenhain.bewohner.Zimmerstueck;
import dev.pfotenhain.haus.Innenweg;
import dev.pfotenhain.stadt.Bauplan;
import dev.pfotenhain.stadt.Nachbarzimmer;
import dev.pfotenhain.stadt.StadtLayout;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Die Zimmer der Nachbarn: Plan, Häuschen darüber und die Einrichtung jedes Nachbarn aus bewohner.yml. */
class NachbarzimmerTest {

    private static MoebelKatalog katalog;
    private static BewohnerKatalog nachbarn;

    @BeforeAll
    static void laden() throws Exception {
        katalog = MoebelKatalogTest.echterKatalog();
        List<String> probleme = new ArrayList<>();
        nachbarn = BewohnerKatalog.laden(YamlConfiguration.loadConfiguration(
                MoebelKatalogTest.RES.resolve("bewohner.yml").toFile()), probleme);
        assertEquals(List.of(), probleme);
    }

    /** Das Zimmer aus dem Plan als Welt für die Regeln zum Aufstellen (Lagen relativ zum Zimmer). */
    private static final class Zimmer implements Platzierung.Welt {
        private final Bauplan plan = Bauplan.nachbarZimmer();

        private char zeichen(int x, int y, int z) {
            if (!Nachbarzimmer.imBereich(x, y, z)) return ' ';
            return plan.zeichen(x - Nachbarzimmer.ecke(), y, z - Nachbarzimmer.ecke());
        }

        @Override
        public boolean frei(int x, int y, int z) {
            return zeichen(x, y, z) == '.';
        }

        @Override
        public boolean traegt(int x, int y, int z, int dx, int dy, int dz) {
            // Holz, Ausblick und der Stein drumherum tragen; Glas, Tür, Bett und Hobby-Block nicht
            return "BWCPMS ".indexOf(zeichen(x, y, z)) >= 0;
        }
    }

    @Test
    void derPlanPasstZuDenLagen() {
        Bauplan p = Bauplan.nachbarZimmer();
        int e = -Nachbarzimmer.ecke();
        assertEquals(2 * Nachbarzimmer.RAND + 1, p.breite());
        assertEquals(2 * Nachbarzimmer.RAND + 1, p.tiefe());
        assertEquals(Nachbarzimmer.HOEHE + 2, p.hoehe());
        assertEquals('H', zeichen(p, Nachbarzimmer.BETT_KOPF));
        assertEquals('h', zeichen(p, Nachbarzimmer.BETT_FUSS));
        assertEquals('X', zeichen(p, Nachbarzimmer.HOBBY));
        assertEquals('D', zeichen(p, Nachbarzimmer.TUER));
        assertEquals('d', zeichen(p, Nachbarzimmer.TUER.plus(0, 1, 0)));
        for (Nachbarzimmer.Pos f : Nachbarzimmer.FENSTER) {
            assertTrue("GI".indexOf(zeichen(p, f)) >= 0, "Fenster bei " + f);
            assertTrue("GI".indexOf(zeichen(p, f.plus(0, 1, 0))) >= 0, "Fenster zwei hoch bei " + f);
        }
        assertEquals(1, p.finde('H').size());
        assertEquals(1, p.finde('X').size());
        assertEquals(2 * Nachbarzimmer.FENSTER.size(), p.finde('G').size() + p.finde('I').size(), "drei Fenster, je zwei hoch");
        // Luft genau im Inneren, Boden und Decke ganz
        for (int x = -Nachbarzimmer.RAND; x <= Nachbarzimmer.RAND; x++) {
            for (int z = -Nachbarzimmer.RAND; z <= Nachbarzimmer.RAND; z++) {
                for (int y = 0; y <= Nachbarzimmer.HOEHE + 1; y++) {
                    char c = p.zeichen(x + e, y, z + e);
                    boolean innen = Nachbarzimmer.innen(x, y, z);
                    if (c == '.') assertTrue(innen, "Luft nur im Zimmer: " + x + " " + y + " " + z);
                    if (innen) assertTrue(c == '.' || c == 'H' || c == 'h' || c == 'X', "im Zimmer: " + x + " " + y + " " + z);
                }
                if (Math.abs(x) <= Nachbarzimmer.HALB + 1 && Math.abs(z) <= Nachbarzimmer.HALB + 1) {
                    assertEquals('B', p.zeichen(x + e, 0, z + e));
                    assertEquals('C', p.zeichen(x + e, Nachbarzimmer.HOEHE + 1, z + e));
                }
            }
        }
        for (Nachbarzimmer.Pos frei : Nachbarzimmer.FREI) assertEquals('.', zeichen(p, frei), "frei: " + frei);
        assertEquals('.', zeichen(p, Nachbarzimmer.LICHT));
        assertEquals('.', zeichen(p, Nachbarzimmer.LIEBLINGSPLATZ));
    }

    @Test
    void dasHaeuschenIstInnenZuUndLeuchtetDurchDieFenster() {
        Bauplan h = Bauplan.bewohnerHaus();
        List<int[]> nischen = h.finde('N');
        assertEquals(3, nischen.size(), "hinter jedem Fenster eine Nische");
        for (int[] n : nischen) {
            int fenster = 0;
            for (int[] r : new int[][]{{1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0}, {0, -1, 0}}) {
                char c = h.zeichen(n[0] + r[0], n[1] + r[1], n[2] + r[2]);
                if (c == 'G' || c == 'I') fenster++;
                else assertTrue("VPW".indexOf(c) >= 0, "Nische " + n[0] + "," + n[1] + "," + n[2] + " ist rundum zu: " + c);
            }
            assertEquals(1, fenster, "jede Nische liegt an genau einem Fenster");
        }
        // innen kein Durchblick: Im Häuschen (3 × 3, Schicht 1 bis 3) ist außer den Nischen alles zu
        for (int y = 1; y <= 3; y++) {
            for (int z = 2; z <= 4; z++) {
                for (int x = 2; x <= 4; x++) assertTrue(h.zeichen(x, y, z) != '.', "zu bei " + x + "," + y + "," + z);
            }
        }
        // die Klingel hängt neben der Tür an der Wand
        int[] k = h.finde('K').getFirst();
        int[] t = h.finde('d').getFirst();
        assertEquals(t[1], k[1], "Klingel auf Höhe der oberen Türhälfte");
        assertEquals(1, Math.abs(k[0] - t[0]));
        assertEquals('W', h.zeichen(k[0], k[1], k[2] - 1), "die Klingel hängt an einer Wand");
        assertEquals(t[2] + 1, k[2]);
        assertEquals(0, h.finde('H').size(), "kein Bett mehr im Häuschen, das steht jetzt im Zimmer");
    }

    @Test
    void dasZimmerLiegtTiefImSteinUndUnterDenEigenenInnenraeumen() {
        assertTrue(Nachbarzimmer.Y + Nachbarzimmer.HOEHE + 1 < dev.pfotenhain.haus.Raumplan.Y + dev.pfotenhain.haus.Raumplan.BEREICH.y1());
        assertTrue(Nachbarzimmer.Y > -60, "über dem Grundgestein");
        // Zimmer zweier Grundstücke berühren sich nie
        StadtLayout l = StadtLayout.erzeugen(7);
        for (int i = 0; i < l.grundstuecke().size(); i++) {
            for (int j = i + 1; j < l.grundstuecke().size(); j++) {
                StadtLayout.Punkt a = l.grundstuecke().get(i);
                StadtLayout.Punkt b = l.grundstuecke().get(j);
                int abstand = Math.max(Math.abs(a.x() - b.x()), Math.abs(a.z() - b.z()));
                assertTrue(abstand > 2 * Nachbarzimmer.RAND, "Grundstücke " + i + " und " + j);
            }
        }
        assertTrue(Nachbarzimmer.RAND <= StadtLayout.GRUND_RAND, "das Zimmer bleibt unter dem Grundstück");
    }

    /** Jeder Nachbar bekommt sein ganzes Zimmer: alles passt, in der Reihenfolge aus bewohner.yml. */
    @Test
    void jedeEinrichtungPasstInsZimmer() {
        List<String> fehler = new ArrayList<>();
        for (Bewohner b : nachbarn.alle()) fehler.addAll(einrichten(b));
        assertEquals(List.of(), fehler, String.join("\n", fehler));
    }

    /** In jedem Charakter-Zimmer gibt es eine Lampe, damit man sieht, ob jemand wach ist. */
    @Test
    void jedesZimmerHatEineLampe() {
        for (Charakter c : nachbarn.charaktere().values()) {
            assertFalse(c.zimmer().isEmpty(), c.id() + " hat kein Zimmer");
            assertTrue(c.zimmer().stream().anyMatch(st -> katalog.moebel(st.moebel()).map(Moebel::lampe).orElse(false)),
                    c.id() + ": keine Lampe im Zimmer");
        }
    }

    /** Stellt alles auf und prüft die freien Felder. @return Fehler */
    private static List<String> einrichten(Bewohner b) {
        List<String> fehler = new ArrayList<>();
        Zimmer welt = new Zimmer();
        Belegung belegung = new Belegung();
        UUID stadt = UUID.randomUUID();
        Map<String, Moebel> raum = new HashMap<>();
        int nr = 1;
        for (Zimmerstueck st : b.einrichtung()) {
            Optional<Moebel> om = katalog.moebel(st.moebel());
            if (om.isEmpty()) {
                fehler.add(b.id() + ": " + st.moebel() + " gibt es nicht");
                continue;
            }
            Moebel m = om.get();
            Platzierung.Ergebnis e = Platzierung.pruefen(m, st.x(), st.y(), st.z(), st.drehung(), welt, belegung);
            if (!e.ok()) {
                fehler.add(b.id() + " (" + b.charakter().id() + "): " + st + " → " + e);
                continue;
            }
            Einrichtung.Stueck s = new Einrichtung.Stueck(nr++, m.id(), st.x(), st.y(), st.z(), st.drehung(), true);
            belegung.eintragen(stadt, m, s);
            for (Moebel.Zelle z : m.zellen()) {
                Raster.Pos w = s.welt(z.pos());
                if (w.x() == Nachbarzimmer.LICHT.x() && w.y() == Nachbarzimmer.LICHT.y() && w.z() == Nachbarzimmer.LICHT.z()) {
                    fehler.add(b.id() + ": " + st + " hängt am Licht unter der Decke");
                }
                if (Belegung.Ebene.von(m) == Belegung.Ebene.RAUM) raum.put(w.x() + "," + w.y() + "," + w.z(), m);
            }
        }
        // Platz vor den Fenstern
        for (Nachbarzimmer.Pos f : Nachbarzimmer.FENSTER) {
            int x = f.x() - Integer.signum(f.x());
            int z = f.z() - Integer.signum(f.z());
            for (int y = 2; y <= 3; y++) {
                if (raum.containsKey(x + "," + y + "," + z)) fehler.add(b.id() + ": vor dem Fenster " + f + " steht etwas");
            }
        }
        // Eingang, Stehplatz und Bettkante frei und miteinander verbunden
        Innenweg.Frei begehbar = (x, z) -> Nachbarzimmer.innen(x, 1, z) && welt.frei(x, 1, z)
                && !raum.containsKey(x + ",1," + z) && !fest(raum.get(x + ",2," + z));
        for (Nachbarzimmer.Pos p : Nachbarzimmer.FREI) {
            if (!begehbar.frei(p.x(), p.z())) fehler.add(b.id() + ": " + p + " ist nicht frei");
        }
        StadtLayout.Punkt eingang = new StadtLayout.Punkt(Nachbarzimmer.EINGANG.x(), Nachbarzimmer.EINGANG.z());
        for (Nachbarzimmer.Pos ziel : List.of(Nachbarzimmer.STEHPLATZ, Nachbarzimmer.BETTKANTE)) {
            if (Innenweg.suchen(eingang, new StadtLayout.Punkt(ziel.x(), ziel.z()), begehbar, 100).isEmpty()) {
                fehler.add(b.id() + ": kein Weg vom Eingang zu " + ziel);
            }
        }
        return fehler;
    }

    private static boolean fest(Moebel m) {
        return m != null && m.zellen().stream().anyMatch(Moebel.Zelle::fest);
    }

    private static char zeichen(Bauplan p, Nachbarzimmer.Pos pos) {
        return p.zeichen(pos.x() - Nachbarzimmer.ecke(), pos.y(), pos.z() - Nachbarzimmer.ecke());
    }

    /** Wo man im leeren Zimmer stehen kann, stimmt mit dem Plan überein (Bett und Hobby-Block stehen im Weg). */
    @Test
    void begehbarWieImPlan() {
        Bauplan p = Bauplan.nachbarZimmer();
        for (int x = -Nachbarzimmer.RAND; x <= Nachbarzimmer.RAND; x++) {
            for (int z = -Nachbarzimmer.RAND; z <= Nachbarzimmer.RAND; z++) {
                boolean frei = zeichen(p, new Nachbarzimmer.Pos(x, 1, z)) == '.' && zeichen(p, new Nachbarzimmer.Pos(x, 2, z)) == '.';
                assertEquals(frei, Nachbarzimmer.begehbar(x, z), x + "," + z);
            }
        }
    }

    /**
     * Schlafend liegt die Figur im Bett: Ohne Bett-Richtung zeichnet Minecraft den Körper vom Standort aus
     * in Blickrichtung, also stehen die Füße an der Bettkante und der Kopf liegt auf dem Kissen, knapp
     * über der Matratze (Betten sind 9/16 hoch; so liegen auch Spieler im Bett).
     */
    @Test
    void imBettLiegtManRichtig() {
        double fuss = Nachbarzimmer.BETT_KOPF.z() + 0.5 + Nachbarzimmer.SCHLAF_VERSATZ;
        assertEquals(Nachbarzimmer.BETTKANTE.z(), (int) Math.floor(fuss), "Füße an der Bettkante");
        assertEquals(Nachbarzimmer.BETT_KOPF.z(), (int) Math.floor(fuss - 1.8), "Kopf auf dem Kissen");
        assertEquals(Nachbarzimmer.BETT_FUSS.z(), Nachbarzimmer.BETT_KOPF.z() + 1, "Kopfende im Norden");
        assertEquals(270f, Nachbarzimmer.SCHLAF_YAW, "Blick nach Norden liegend: wie im Bett mit facing=north");
        assertEquals(Nachbarzimmer.BETT_KOPF.y() + 0.6875, Nachbarzimmer.SCHLAF_HOEHE, 1e-9);
    }

    @Test
    void zimmerstueckeAusBewohnerYml() {
        assertEquals(Optional.of(new Zimmerstueck("ohrensessel", -2, 1, 2, 3)), Zimmerstueck.lesen(" ohrensessel  -2 1 2 3 "));
        assertEquals(Optional.empty(), Zimmerstueck.lesen("ohrensessel -2 1 2"));
        assertEquals(Optional.empty(), Zimmerstueck.lesen("ohrensessel -4 1 2 0"), "außerhalb des Zimmers");
        assertEquals(Optional.empty(), Zimmerstueck.lesen("ohrensessel 0 0 0 0"), "im Boden");
        assertEquals(Optional.empty(), Zimmerstueck.lesen("ohrensessel 0 1 0 4"), "Drehung");
        assertEquals(Optional.empty(), Zimmerstueck.lesen("Ohrensessel 0 1 0 0"));
        assertEquals(Optional.empty(), Zimmerstueck.lesen(null));
        YamlConfiguration y = new YamlConfiguration();
        y.set("charaktere.c.name", "c");
        y.set("charaktere.c.wach", List.of(8, 22));
        y.set("charaktere.c.zimmer", List.of("ohrensessel 0 1 0 0", "quatsch"));
        List<String> probleme = new ArrayList<>();
        BewohnerKatalog k = BewohnerKatalog.laden(y, probleme);
        assertEquals(1, probleme.size(), String.valueOf(probleme));
        assertTrue(probleme.getFirst().contains("charaktere.c.zimmer"));
        assertEquals(List.of(new Zimmerstueck("ohrensessel", 0, 1, 0, 0)), k.charaktere().get("c").zimmer());
    }

    @Test
    void dasLieblingsmoebelStehtNebenDemBett() {
        Bewohner bommel = nachbarn.bewohner("bommel").orElseThrow(); // Brotkorb auf dem Küchenschrank
        List<Zimmerstueck> e = bommel.einrichtung();
        Nachbarzimmer.Pos p = Nachbarzimmer.LIEBLINGSPLATZ;
        assertEquals(new Zimmerstueck("kuechenschrank", p.x(), p.y(), p.z(), Nachbarzimmer.LIEBLINGSDREHUNG), e.get(e.size() - 2));
        assertEquals(new Zimmerstueck("brotkorb", p.x(), p.y() + 1, p.z(), Nachbarzimmer.LIEBLINGSDREHUNG), e.getLast());
        Bewohner ohne = bommel.ohneLieblingsmoebel();
        assertEquals(bommel.charakter().zimmer(), ohne.einrichtung());
        for (Charakter c : nachbarn.charaktere().values()) {
            for (Zimmerstueck st : c.zimmer()) {
                assertFalse(st.x() == p.x() && st.z() == p.z() && st.y() <= p.y() + 1,
                        c.id() + ": " + st + " steht auf dem Platz fürs Lieblingsmöbel");
            }
        }
    }
}
