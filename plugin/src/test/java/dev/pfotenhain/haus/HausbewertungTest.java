package dev.pfotenhain.haus;

import dev.pfotenhain.bewohner.BewohnerKatalog;
import dev.pfotenhain.bewohner.Charakter;
import dev.pfotenhain.moebel.Moebel;
import dev.pfotenhain.moebel.MoebelKatalog;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Wie Nachbarn das Haus bewerten: Punkte je Zimmer, Pfoten, Lob und Tipp. */
class HausbewertungTest {

    private static final Path RES = Path.of("src", "main", "resources");
    private static MoebelKatalog katalog;
    private static Map<String, Hausbewertung.Stilset> sets;

    @BeforeAll
    static void laden() throws Exception {
        List<String> probleme = new ArrayList<>();
        try (Reader r = Files.newBufferedReader(RES.resolve("moebel-modelle.json"))) {
            katalog = MoebelKatalog.laden(YamlConfiguration.loadConfiguration(RES.resolve("moebel.yml").toFile()), r, probleme);
        }
        assertEquals(List.of(), probleme);
        sets = Hausrundgang.stilsets(katalog);
    }

    private static List<Moebel> m(String... ids) {
        return Arrays.stream(ids).map(id -> katalog.moebel(id).orElseThrow(() -> new AssertionError(id + " fehlt"))).toList();
    }

    private static Hausbewertung.Zimmer zimmer(Raumplan.Raum r, int flaeche, List<Moebel> moebel) {
        return new Hausbewertung.Zimmer(r, flaeche, moebel, 0, 0, false);
    }

    private static Hausbewertung.Ergebnis bewerten(Hausbewertung.Zimmer... z) {
        return Hausbewertung.bewerten(List.of(z), sets, Hausbewertung.Geschmack.KEINER);
    }

    @Test
    void punkteJeKategorie() {
        assertEquals(0, Hausbewertung.menge(0, 49));
        assertEquals(1, Hausbewertung.menge(1, 49));
        assertEquals(2, Hausbewertung.menge(3, 49));
        assertEquals(3, Hausbewertung.menge(5, 49));
        assertEquals(4, Hausbewertung.menge(8, 49));
        assertEquals(5, Hausbewertung.menge(10, 49));
        // Große Zimmer müssen nicht voller sein als 9 × 9
        assertEquals(5, Hausbewertung.menge(17, 121));
        assertEquals(1, Hausbewertung.stil(0, false, true), "Tapete allein: ein Punkt");
        assertEquals(4, Hausbewertung.stil(5, false, false));
        assertEquals(5, Hausbewertung.stil(3, true, false), "das ganze Set im Zimmer");
        assertEquals(5, Hausbewertung.stil(5, false, true));
        assertEquals(0, Hausbewertung.zahl(0));
        assertEquals(3, Hausbewertung.zahl(1));
        assertEquals(4, Hausbewertung.zahl(2));
        assertEquals(5, Hausbewertung.zahl(7));
    }

    @Test
    void einLeeresHausBekommtEinePfote() {
        Hausbewertung.Ergebnis e = bewerten(zimmer(Raumplan.Raum.HAUPT, 49, List.of()));
        assertEquals(1, e.pfoten());
        assertEquals("wenig", e.stufe());
        assertEquals("den vielen Platz", e.lob());
        assertEquals("Das große Zimmer ist noch ganz leer.", e.tipp());
        assertFalse(e.geschmack());
        assertNull(e.lieblingsstueck());
    }

    @Test
    void einGanzesSetMitLichtUndPflanzenIstPerfekt() {
        List<Moebel> drin = new ArrayList<>(katalog.set("kirschgarten"));
        drin.addAll(m("sturmlaterne", "muschellampe", "leselampe", "kaktus", "tulpentopf"));
        Hausbewertung.Ergebnis e = bewerten(zimmer(Raumplan.Raum.HAUPT, 49, drin));
        Hausbewertung.Note n = e.noten().getFirst();
        for (Hausbewertung.Kategorie k : Hausbewertung.Kategorie.values()) assertEquals(5, n.punkte(k), k.name());
        assertTrue(n.ganzesSet());
        assertEquals(3, n.lampen());
        assertEquals(3, n.pflanzen(), "die Blütenvase zählt als Pflanze");
        assertEquals(5, e.pfoten());
        assertEquals("toll", e.stufe());
        assertEquals("das ganze Set „Kirschgarten“ im großen Zimmer", e.lob());
        assertEquals(Hausbewertung.ALLES_DA, e.tipp());
    }

    @Test
    void leereZimmerZiehenDenSchnittHerunter() {
        List<Moebel> drin = new ArrayList<>(katalog.set("kirschgarten"));
        drin.addAll(m("sturmlaterne", "muschellampe", "leselampe", "kaktus", "tulpentopf"));
        Hausbewertung.Ergebnis e = bewerten(zimmer(Raumplan.Raum.HAUPT, 49, drin), zimmer(Raumplan.Raum.KELLER, 49, List.of()));
        assertEquals(12.5, e.schnitt(), 0.01);
        assertEquals(3, e.pfoten());
        assertEquals("Der Keller ist noch ganz leer.", e.tipp());
    }

    @Test
    void derTippNenntWasAmMeistenFehlt() {
        Hausbewertung.Ergebnis ohneLicht = bewerten(zimmer(Raumplan.Raum.LINKS, 49,
                m("ohrensessel", "huettentisch", "stammhocker", "kaktus", "fensterblatt")));
        assertEquals("Im Westzimmer fehlt noch eine Lampe.", ohneLicht.tipp());
        Hausbewertung.Ergebnis ohneGruen = bewerten(zimmer(Raumplan.Raum.OBEN, 49,
                m("ohrensessel", "huettentisch", "stammhocker", "sturmlaterne")));
        assertEquals("Auf dem Dachboden fehlt noch etwas Grünes.", ohneGruen.tipp());
        // Pflanzen aus Minecraft (Blumentöpfe) zählen mit
        Hausbewertung.Ergebnis mitTopf = Hausbewertung.bewerten(List.of(new Hausbewertung.Zimmer(Raumplan.Raum.OBEN, 49,
                m("ohrensessel", "huettentisch", "stammhocker", "sturmlaterne"), 1, 0, false)), sets, Hausbewertung.Geschmack.KEINER);
        assertEquals(3, mitTopf.noten().getFirst().punkte(Hausbewertung.Kategorie.PFLANZEN));
    }

    @Test
    void dasLieblingsstueckGibtEinePfoteMehr() {
        Hausbewertung.Zimmer z = zimmer(Raumplan.Raum.HINTEN, 49, m("ohrensessel"));
        Hausbewertung.Ergebnis ohne = bewerten(z);
        Hausbewertung.Ergebnis mit = Hausbewertung.bewerten(List.of(z), sets, new Hausbewertung.Geschmack("ohrensessel", List.of()));
        assertEquals(ohne.pfoten() + 1, mit.pfoten());
        assertTrue(mit.geschmack());
        assertEquals("den Ohrensessel im Hinterzimmer", mit.lob());
        assertEquals("ohrensessel", mit.lieblingsstueck().id());
        assertEquals("Mein Lieblingsstück!", Hausbewertung.gedanke(mit.noten().getFirst(), mit.lieblingsstueck()));
    }

    @Test
    void einLieblingssetZaehltAbDreiStueckenInEinemZimmer() {
        Hausbewertung.Geschmack g = new Hausbewertung.Geschmack(null, List.of("waldhuette"));
        Hausbewertung.Ergebnis zwei = Hausbewertung.bewerten(List.of(zimmer(Raumplan.Raum.HAUPT, 49,
                m("ohrensessel", "stammhocker"))), sets, g);
        assertFalse(zwei.geschmack());
        Hausbewertung.Ergebnis drei = Hausbewertung.bewerten(List.of(zimmer(Raumplan.Raum.HAUPT, 49,
                m("ohrensessel", "stammhocker", "huettentisch"))), sets, g);
        assertTrue(drei.geschmack());
        assertEquals(Math.min(5, bewerten(zimmer(Raumplan.Raum.HAUPT, 49, m("ohrensessel", "stammhocker", "huettentisch"))).pfoten() + 1),
                drei.pfoten());
        assertEquals("die passenden Möbel im großen Zimmer", drei.lob());
    }

    @Test
    void stufenFuerDieDialoge() {
        List<Hausbewertung.Note> keine = List.of();
        assertEquals("wenig", new Hausbewertung.Ergebnis(keine, 1, false, null, "", "").stufe());
        assertEquals("wenig", new Hausbewertung.Ergebnis(keine, 2, false, null, "", "").stufe());
        assertEquals("gut", new Hausbewertung.Ergebnis(keine, 3, false, null, "", "").stufe());
        assertEquals("gut", new Hausbewertung.Ergebnis(keine, 4, false, null, "", "").stufe());
        assertEquals("toll", new Hausbewertung.Ergebnis(keine, 5, false, null, "", "").stufe());
    }

    @Test
    void setsOhneStilUndPflanzenGibtEs() {
        for (String id : Hausrundgang.OHNE_STIL) assertTrue(katalog.sets().containsKey(id), id);
        for (String id : Hausrundgang.OHNE_STIL) assertFalse(sets.containsKey(id), id + " hat keinen eigenen Stil");
        assertTrue(sets.size() >= 8);
        assertTrue(katalog.sets().containsKey(Hausbewertung.PFLANZEN_SET));
        for (String id : Hausbewertung.PFLANZEN) assertTrue(katalog.moebel(id).isPresent(), id);
    }

    @Test
    void lieblingssetsDerCharaktereGibtEs() {
        List<String> probleme = new ArrayList<>();
        BewohnerKatalog b = BewohnerKatalog.laden(YamlConfiguration.loadConfiguration(RES.resolve("bewohner.yml").toFile()), probleme);
        assertEquals(List.of(), probleme);
        for (Charakter c : b.charaktere().values()) {
            assertFalse(c.einrichtung().isEmpty(), c.id() + " hat keine Lieblingssets");
            for (String set : c.einrichtung()) assertTrue(sets.containsKey(set), c.id() + ": " + set + " ist kein Set mit Stil");
        }
    }
}
