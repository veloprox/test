package dev.pfotenhain.moebel;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Die Einrichtung einer Stadt: Nummern, Drehen, Schalten und Speichern in staedte.yml. */
class EinrichtungTest {

    @Test
    void nummernWerdenNieDoppeltVergeben() {
        Einrichtung e = new Einrichtung();
        Einrichtung.Stueck a = e.aufstellen("kirsch_stuhl", 1, 65, 2, 0, true);
        Einrichtung.Stueck b = e.aufstellen("kirsch_stuhl", 2, 65, 2, 1, true);
        Einrichtung.Stueck c = e.aufstellen("kirsch_tisch", 3, 65, 2, 2, true);
        assertEquals(List.of(1, 2, 3), List.of(a.nr(), b.nr(), c.nr()));
        assertEquals(2, e.anzahl("kirsch_stuhl"));
        assertTrue(e.wegnehmen(3).isPresent());
        assertTrue(e.wegnehmen(3).isEmpty());
        assertEquals(4, e.aufstellen("leselampe", 0, 65, 0, 0, true).nr(), "weggenommene Nummern kommen nicht wieder");
        assertEquals(3, e.anzahl());
    }

    @Test
    void drehenUndSchaltenBehaltenDieNummer() {
        Einrichtung e = new Einrichtung();
        Einrichtung.Stueck s = e.aufstellen("leselampe", 5, 65, -2, 7, true);
        assertEquals(3, s.drehung(), "Drehung wird auf 0 bis 3 gebracht");
        assertEquals(1, new Einrichtung.Stueck(1, "x", 0, 0, 0, -3, true).drehung());
        e.ersetzen(s.gedreht(0).geschaltet(false));
        Einrichtung.Stueck neu = e.stueck(s.nr()).orElseThrow();
        assertEquals(0, neu.drehung());
        assertFalse(neu.an());
        assertEquals(s.anker(), neu.anker());
        // Ersetzen legt nichts Neues an
        e.ersetzen(new Einrichtung.Stueck(42, "kirsch_stuhl", 0, 0, 0, 0, true));
        assertEquals(1, e.anzahl());
        // Zellen in der Welt: gedreht um den Anker
        assertEquals(new Raster.Pos(6, 65, -2), new Einrichtung.Stueck(1, "kirsch_sofa", 5, 65, -2, 0, true)
                .welt(new Raster.Pos(1, 0, 0)));
        assertEquals(new Raster.Pos(5, 65, -1), new Einrichtung.Stueck(1, "kirsch_sofa", 5, 65, -2, 1, true)
                .welt(new Raster.Pos(1, 0, 0)));
    }

    @Test
    void speichernUndLadenUeberYaml() throws Exception {
        Einrichtung e = new Einrichtung();
        e.aufstellen("kirsch_stuhl", -1234, 65, 98765, 1, true);
        e.aufstellen("leselampe", 3, -20, 4, 3, false);
        e.wegnehmen(1);
        e.aufstellen("pfotenteppich", 0, 70, 0, 2, true);

        YamlConfiguration y = new YamlConfiguration();
        y.set("staedte.abc.einrichtung", e.alsListe());
        YamlConfiguration wieder = new YamlConfiguration();
        wieder.loadFromString(y.saveToString());

        Einrichtung geladen = new Einrichtung();
        List<String> probleme = new ArrayList<>();
        geladen.laden(wieder.getMapList("staedte.abc.einrichtung"), probleme);
        assertEquals(List.of(), probleme);
        assertEquals(e.alle(), geladen.alle());
        assertFalse(geladen.stueck(2).orElseThrow().an());
        assertEquals(4, geladen.aufstellen("kaktus", 0, 65, 0, 0, true).nr(), "nach dem Laden geht es mit der größten Nummer weiter");
        // Nur ausgeschaltete Lampen speichern "an"
        assertFalse(e.alsListe().get(1).containsKey("an"));
        assertEquals(false, e.alsListe().get(0).get("an"));
    }

    /** Lieblingsmöbel der Nachbarn stehen in derselben Einrichtung, gehören aber dem Nachbarn. */
    @Test
    void moebelVonNachbarn() throws Exception {
        Einrichtung e = new Einrichtung();
        e.aufstellen("kirsch_stuhl", 1, 65, 2, 0, true);
        Einrichtung.Stueck sockel = e.aufstellen("kirsch_tisch", 10, 65, 10, 3, true, "odette");
        Einrichtung.Stueck vase = e.aufstellen("bluetenvase", 10, 66, 10, 3, true, "odette");
        e.aufstellen("leselampe", 20, 65, 20, 3, true, "wolke");
        assertEquals(4, e.anzahl());
        assertEquals(1, e.anzahlOhneNachbarn(), "Was Nachbarn mitbringen, zählt nicht zur Einrichtung der Stadt");
        assertEquals(List.of(sockel, vase), e.vonNachbar("odette"));
        assertEquals(List.of(), e.vonNachbar("niemand"));
        assertTrue(vase.vonNachbar());
        assertFalse(e.stueck(1).orElseThrow().vonNachbar());
        assertEquals("odette", vase.gedreht(1).geschaltet(false).nachbar(), "Drehen und Schalten behalten den Nachbarn");
        assertNull(new Einrichtung.Stueck(1, "x", 0, 0, 0, 0, true, " ").nachbar(), "leer heißt: der Stadt");

        YamlConfiguration y = new YamlConfiguration();
        y.set("staedte.abc.einrichtung", e.alsListe());
        YamlConfiguration wieder = new YamlConfiguration();
        wieder.loadFromString(y.saveToString());
        Einrichtung geladen = new Einrichtung();
        List<String> probleme = new ArrayList<>();
        geladen.laden(wieder.getMapList("staedte.abc.einrichtung"), probleme);
        assertEquals(List.of(), probleme);
        assertEquals(e.alle(), geladen.alle());
        assertEquals(List.of(sockel, vase), geladen.vonNachbar("odette"));
        assertFalse(e.alsListe().get(0).containsKey("nachbar"), "Möbel der Stadt speichern keinen Nachbarn");
        assertEquals("wolke", e.alsListe().get(3).get("nachbar"));
    }

    @Test
    void kaputteEintraegeWerdenUebersprungen() {
        List<Map<?, ?>> liste = List.of(
                Map.of("nr", 1, "id", "kirsch_stuhl", "pos", List.of(1, 65, 2), "d", 1),
                Map.of("nr", 2, "id", "kirsch_tisch", "pos", List.of(1, 65)),
                Map.of("nr", 0, "id", "kirsch_tisch", "pos", List.of(1, 65, 3)),
                Map.of("nr", 3, "pos", List.of(1, 65, 3)),
                Map.of("nr", 4, "id", "kaktus", "pos", List.of("a", 65, 3)),
                Map.of("nr", 1, "id", "kaktus", "pos", List.of(5, 65, 3)),
                Map.of("nr", 7, "id", "kaktus", "pos", List.of(5, 65, 3)));
        Einrichtung e = new Einrichtung();
        List<String> probleme = new ArrayList<>();
        e.laden(liste, probleme);
        assertEquals(5, probleme.size(), probleme.toString());
        assertEquals(List.of(1, 7), e.alle().stream().map(Einrichtung.Stueck::nr).toList());
        assertEquals("kirsch_stuhl", e.stueck(1).orElseThrow().moebel(), "die erste Nummer 1 gewinnt");
        assertEquals(8, e.aufstellen("kaktus", 0, 65, 0, 0, true).nr());
    }
}
