package dev.pfotenhain.gemeinde;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GemeindeTest {

    private static final LocalDate TAG = LocalDate.of(2026, 12, 8);
    private static final UUID FUCHS = UUID.randomUUID();

    /** Ein Bericht mit genau so vielen Pfoten (frische Stadt = 3, mit Bauwerken mehr). */
    static Stadtbericht bericht(LocalDate tag, int pfoten) {
        Stadtbericht b = switch (pfoten) {
            case 1 -> new Stadtbericht(tag, 0, 0, 9, 0);
            case 2 -> new Stadtbericht(tag, 100, 60, 3, 0);
            case 3 -> new Stadtbericht(tag, 180, 120, 0, 0);
            case 4 -> new Stadtbericht(tag, 180, 120, 0, 1);
            default -> new Stadtbericht(tag, 180, 300, 0, 4);
        };
        assertEquals(pfoten, b.pfoten(), "Testbericht");
        return b;
    }

    // ---- Bauwerke -----------------------------------------------------------------------------------

    @Test
    void oneOpenSiteAtATimeAndNumbersAreNeverReused() {
        Gemeinde g = new Gemeinde();
        Bauwerk a = Bauwerk.baustelle(g.naechsteNr(), "laterne", 0, 64, 0, 0, 2000, TAG);
        g.setzen(a);
        assertEquals(a, g.baustelle().orElseThrow());
        assertEquals(List.of(), g.fertige());

        g.setzen(a.mitSpende(FUCHS, "Fuchs", 2000, TAG));
        assertEquals(Bauwerk.Status.BEZAHLT, g.baustelle().orElseThrow().status(), "bezahlt zählt noch als Baustelle");
        g.setzen(g.baustelle().orElseThrow().gebaut(TAG.plusDays(1)));
        assertEquals(1, g.bauwerke().size(), "gleiche Nummer ersetzt");
        assertTrue(g.baustelle().isEmpty());
        assertEquals(1, g.fertige().size());

        assertTrue(g.entfernen(1));
        assertFalse(g.entfernen(1));
        assertEquals(2, g.naechsteNr(), "Nummern werden nicht wiederverwendet");
    }

    // ---- Charta -------------------------------------------------------------------------------------

    @Test
    void aNewRuleAppliesFromTheNextGameDay() {
        Gemeinde g = new Gemeinde();
        assertNull(g.regel(TAG));
        assertEquals(Gemeinde.Wahl.OK, g.waehlen(Charta.FUNDGRUBE, TAG));
        assertNull(g.regel(TAG), "Mira stempelt die Akte über Nacht");
        assertEquals(Charta.FUNDGRUBE, g.beantragt(TAG));
        assertEquals(Gemeinde.Wahl.SCHON_HEUTE, g.waehlen(Charta.FLEISS, TAG), "einmal am Tag");

        LocalDate morgen = TAG.plusDays(1);
        assertEquals(Charta.FUNDGRUBE, g.regel(morgen));
        assertNull(g.beantragt(morgen));
        assertEquals(Gemeinde.Wahl.GILT_SCHON, g.waehlen(Charta.FUNDGRUBE, morgen));
        assertEquals(Gemeinde.Wahl.OK, g.waehlen(Charta.ANGLERGLUECK, morgen));
        assertEquals(Charta.FUNDGRUBE, g.regel(morgen), "die alte Regel gilt bis zum nächsten Tag");
        assertEquals(Charta.ANGLERGLUECK, g.regel(morgen.plusDays(1)));
        assertEquals(Charta.ANGLERGLUECK, g.regel(morgen.plusDays(30)), "bleibt, bis jemand eine andere wählt");
    }

    @Test
    void adminRuleAppliesAtOnceAndDropsTheRequest() {
        Gemeinde g = new Gemeinde();
        g.waehlen(Charta.FUNDGRUBE, TAG);
        g.regelSofort(Charta.WILDBLUMEN);
        assertEquals(Charta.WILDBLUMEN, g.regel(TAG));
        assertEquals(Charta.WILDBLUMEN, g.regel(TAG.plusDays(1)));
        assertNull(g.beantragt(TAG.plusDays(1)));
    }

    // ---- Bericht ------------------------------------------------------------------------------------

    @Test
    void miraWritesOnlyForANewBestFromFourPaws() {
        Gemeinde g = new Gemeinde();
        assertFalse(g.bericht(bericht(TAG, 3)));
        assertTrue(g.bericht(bericht(TAG, 4)));
        assertFalse(g.bericht(bericht(TAG, 4)), "gleich gut: kein neuer Brief");
        assertFalse(g.bericht(bericht(TAG, 3)));
        assertTrue(g.bericht(bericht(TAG, 5)));
        assertFalse(g.bericht(bericht(TAG, 5)));
        assertEquals(5, g.bestePfoten());
        assertEquals(5, g.bericht().pfoten());
        assertTrue(g.berichtVon(TAG));
        assertFalse(g.berichtVon(TAG.plusDays(1)));
    }

    // ---- Treibgut -----------------------------------------------------------------------------------

    @Test
    void driftwoodIsCollectedOnceAndOnlyOldPiecesCount() {
        Gemeinde g = new Gemeinde();
        g.anspuelen(TAG, List.of(new Treibgut(10, 70, "seetang", TAG)));
        g.anspuelen(TAG.plusDays(1), List.of(new Treibgut(-30, 75, "dose", TAG.plusDays(1))));
        assertEquals(TAG.plusDays(1), g.treibgutTag());
        assertEquals(1, g.liegtSeitGestern(TAG.plusDays(1)), "was heute kam, zählt noch nicht");
        assertEquals(2, g.liegtSeitGestern(TAG.plusDays(2)));
        assertEquals("seetang", g.aufsammeln(10, 70).orElseThrow().item());
        assertTrue(g.aufsammeln(10, 70).isEmpty(), "schon eingesammelt");
        assertEquals(1, g.treibgut().size());
    }

    // ---- Speichern ----------------------------------------------------------------------------------

    @Test
    void everythingSurvivesTheTownFile() throws InvalidConfigurationException {
        Gemeinde g = new Gemeinde();
        g.setzen(Bauwerk.baustelle(g.naechsteNr(), "laterne", 5, 64, 7, 0, 2000, TAG).gebaut(TAG));
        g.setzen(Bauwerk.baustelle(g.naechsteNr(), "brunnen", -20, 64, 10, 2, 27_000, TAG).mitSpende(FUCHS, "Fuchs", 1234, TAG));
        g.regelSofort(Charta.NACHBARSCHAFT);
        g.waehlen(Charta.FLEISS, TAG);
        g.bericht(bericht(TAG, 4));
        g.anspuelen(TAG, List.of(new Treibgut(10, 70, "seetang", TAG), new Treibgut(-30, 75, "dose", TAG)));
        g.tafel(-2, -20, 4);
        g.blumenTag(TAG);
        g.neuigkeit(1);

        Gemeinde wieder = new Gemeinde();
        List<String> probleme = new ArrayList<>();
        wieder.laden(ueberDatei(g.alsMap()), probleme);

        assertEquals(List.of(), probleme);
        assertEquals(g.alsMap(), wieder.alsMap());
        assertEquals(Charta.NACHBARSCHAFT, wieder.regel(TAG));
        assertEquals(Charta.FLEISS, wieder.regel(TAG.plusDays(1)));
        assertEquals(4, wieder.bestePfoten());
        assertArrayEquals(new int[]{-2, -20, 0}, wieder.tafel());
        assertEquals(TAG, wieder.blumenTag());
        assertEquals(1, wieder.neuigkeit());
        assertEquals(2, wieder.treibgut().size());
        assertEquals(1234, wieder.baustelle().orElseThrow().gespendet());
        assertEquals(3, wieder.naechsteNr());
    }

    @Test
    void brokenEntriesAreReportedTheRestLoads() {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("bauwerke", List.of(
                Map.of("nr", 2, "projekt", "bank", "lage", List.of(1, 64, 2), "begonnen", "2026-12-08"),
                Map.of("nr", 5, "projekt", "bank"),
                "kein Bauwerk"));
        m.put("charta", Map.of("regel", "gibtsnicht", "neu", "fleiss"));
        m.put("bericht", Map.of("tag", "morgen"));
        m.put("beste", 99);
        m.put("treibgut", Map.of("stuecke", List.of(Map.of("x", 1, "z", 2, "item", "dose", "tag", "kaputt"))));
        m.put("tafel", List.of(1, 2));
        Gemeinde g = new Gemeinde();
        List<String> probleme = new ArrayList<>();
        g.laden(m, probleme);

        assertEquals(1, probleme.size(), probleme.toString());
        assertEquals(1, g.bauwerke().size());
        assertEquals(1, g.bauwerke().getFirst().preis(), "fehlender Preis: nichts mehr zu spenden");
        assertEquals(3, g.naechsteNr());
        assertNull(g.regel(TAG.plusDays(1)), "unbekannte Regel, Antrag ohne Tag");
        assertNull(g.bericht());
        assertEquals(Stadtbericht.MAX_PFOTEN, g.bestePfoten());
        assertEquals(List.of(), g.treibgut());
        assertNull(g.tafel());
    }

    @Test
    void townsFromBeforeVersion06StartEmpty() {
        Gemeinde g = new Gemeinde();
        g.laden(null, new ArrayList<>());
        assertEquals(Map.of(), g.alsMap(), "nichts zu speichern");
        assertTrue(g.baustelle().isEmpty());
        assertNull(g.regel(TAG));
        assertNull(g.bericht());
        assertNull(g.tafel());
        assertEquals(1, g.naechsteNr());
    }

    /** Schreibt den Abschnitt wie StadtService in eine YAML-Datei und liest ihn wieder. */
    private static Map<String, Object> ueberDatei(Map<String, Object> abschnitt) throws InvalidConfigurationException {
        YamlConfiguration y = new YamlConfiguration();
        y.createSection("staedte.x.gemeinde", abschnitt);
        YamlConfiguration z = new YamlConfiguration();
        z.loadFromString(y.saveToString());
        return alsMap(z.getConfigurationSection("staedte.x.gemeinde"));
    }

    private static Map<String, Object> alsMap(ConfigurationSection c) {
        Map<String, Object> m = new LinkedHashMap<>();
        c.getValues(false).forEach((k, v) -> m.put(k, v instanceof ConfigurationSection u ? alsMap(u) : v));
        return m;
    }
}
