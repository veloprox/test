package dev.pfotenhain.stadt;

import dev.pfotenhain.haus.Hausstufe;
import dev.pfotenhain.haus.Raumplan;
import org.junit.jupiter.api.Test;

import org.bukkit.configuration.file.YamlConfiguration;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StadtTest {

    private static final UUID BESITZER = UUID.randomUUID();
    private static final UUID FREUND = UUID.randomUUID();
    private static final UUID GAST = UUID.randomUUID();

    private static Stadt stadt(Stadt.Tor tor) {
        return new Stadt(BESITZER, "Fuchs_42", "Fuchshain", new Parzellen.Zelle(1, 0), LocalDate.of(2026, 12, 8),
                tor, "cherry", "birch");
    }

    @Test
    void neighboursGetFreeLots() {
        Stadt s = stadt(Stadt.Tor.OFFEN);
        LocalDate tag = LocalDate.of(2026, 12, 8);
        assertEquals(0, s.freiesGrundstueck(6));
        assertNull(s.letzterEinzug());
        s.einziehen(new Stadt.Nachbar("broesel", 0, tag));
        s.einziehen(new Stadt.Nachbar("flitz", 2, tag.plusDays(1)));
        assertEquals(1, s.freiesGrundstueck(6));
        assertEquals(tag.plusDays(1), s.letzterEinzug());
        s.einziehen(new Stadt.Nachbar("viola", 1, tag.plusDays(2)));
        assertEquals(3, s.freiesGrundstueck(6));
        assertEquals(-1, s.freiesGrundstueck(3), "alle drei Grundstücke belegt");
        // Wer noch einmal einzieht, wechselt nur das Grundstück
        s.einziehen(new Stadt.Nachbar("broesel", 4, tag.plusDays(3)));
        assertEquals(0, s.freiesGrundstueck(6));
        assertEquals(3, s.nachbarn().size());
        assertEquals(4, s.nachbar("broesel").orElseThrow().grundstueck());
        assertTrue(s.ausziehen("flitz"));
        assertFalse(s.ausziehen("flitz"));
        assertTrue(s.nachbar("flitz").isEmpty());
    }

    @Test
    void neighboursSurviveSavingAndBrokenEntriesAreSkipped() throws Exception {
        Stadt s = stadt(Stadt.Tor.FREUNDE);
        LocalDate tag = LocalDate.of(2026, 12, 8);
        s.einziehen(new Stadt.Nachbar("mathilda", 3, tag));
        s.einziehen(new Stadt.Nachbar("linus", 0, tag.plusDays(2)));
        YamlConfiguration y = new YamlConfiguration();
        y.set("nachbarn", s.nachbarnAlsListe());
        YamlConfiguration z = new YamlConfiguration();
        z.loadFromString(y.saveToString());
        assertEquals(s.nachbarn(), Stadt.nachbarnAusListe(z.getMapList("nachbarn"), tag));

        List<Map<?, ?>> kaputt = List.of(Map.of("id", "kora", "grundstueck", 1, "seit", "gestern"),
                Map.of("grundstueck", 2), Map.of("id", "odette", "grundstueck", "zwei"), Map.of("id", "funkel", "grundstueck", -1));
        assertEquals(List.of(new Stadt.Nachbar("kora", 1, tag)), Stadt.nachbarnAusListe(kaputt, tag));
        assertNull(Stadt.datum("31.12."));
        assertEquals(tag, Stadt.datum("2026-12-08"));
    }

    /** Lieblingswort, Umzugsfrage, Zusage und „Bleib doch!“ hängen am Nachbarn und überstehen das Speichern. */
    @Test
    void neighbourWordsAndMovesSurviveSaving() throws Exception {
        Stadt s = stadt(Stadt.Tor.OFFEN);
        LocalDate tag = LocalDate.of(2026, 12, 8);
        s.einziehen(new Stadt.Nachbar("wolke", 0, tag).mitSpruch("potztausend"));
        s.einziehen(new Stadt.Nachbar("linse", 1, tag));
        s.einziehen(new Stadt.Nachbar("knorz", 2, tag));
        assertTrue(s.aendern("linse", n -> n.fragtNachUmzug(tag.plusDays(20))));
        assertTrue(s.aendern("knorz", n -> n.bleibtBis(tag.plusDays(50))));
        assertFalse(s.aendern("gibtsnicht", n -> n.mitSpruch("hui")), "wer hier nicht wohnt, ändert sich nicht");

        Stadt.Nachbar linse = s.nachbar("linse").orElseThrow();
        assertTrue(linse.fragt());
        assertEquals(tag, linse.seit(), "Ändern lässt Grundstück und Einzugstag, wie sie sind");
        Stadt.Nachbar zieht = linse.ziehtAus(tag.plusDays(21));
        assertFalse(zieht.fragt(), "nach der Zusage wird nicht mehr gefragt");
        assertNull(zieht.umzug());
        assertEquals(tag.plusDays(21), zieht.auszug());
        assertNull(linse.bleibtBis(tag.plusDays(40)).umzug(), "„Bleib doch!“ beendet die Frage");
        assertEquals("potztausend", s.nachbar("wolke").orElseThrow().fragtNachUmzug(tag).spruch(), "das Wort bleibt");

        YamlConfiguration y = new YamlConfiguration();
        y.set("nachbarn", s.nachbarnAlsListe());
        YamlConfiguration z = new YamlConfiguration();
        z.loadFromString(y.saveToString());
        assertEquals(s.nachbarn(), Stadt.nachbarnAusListe(z.getMapList("nachbarn"), tag));
        assertFalse(s.nachbarnAlsListe().get(2).containsKey("spruch"), "ohne beigebrachtes Wort kein Eintrag");
        // Ein leeres Wort heißt: das eigene
        assertNull(Stadt.nachbarnAusListe(List.of(Map.of("id", "tau", "grundstueck", 0, "spruch", " ")), tag)
                .getFirst().spruch());
    }

    /** Wer auszieht, wird eine Weile gemerkt, mit neuem Zuhause und dem Wort, das hier beigebracht war. */
    @Test
    void movesOutAreRememberedForAWhile() throws Exception {
        Stadt s = stadt(Stadt.Tor.OFFEN);
        LocalDate tag = LocalDate.of(2026, 12, 8);
        assertEquals(Map.of(), s.umzuegeAlsMap(), "ohne Umzüge nichts zu speichern");
        s.ausgezogen("tau", tag.plusDays(2));
        s.einziehen(new Stadt.Nachbar("fibel", 0, tag).mitSpruch("famos"));
        s.ausziehen("fibel");
        s.ausgezogen("fibel", tag.plusDays(30), "famos");
        s.neuesZuhause("fibel", "Kleeheim");
        s.neuesZuhause("gibtsnicht", "Kleeheim");
        s.umzugGeprueft(tag.plusDays(30));
        assertEquals(tag.plusDays(30), s.letzterAuszug());
        assertEquals(new Stadt.Ehemalig(tag.plusDays(30), "Kleeheim", "famos"), s.ehemalige().get("fibel"));
        assertEquals(new Stadt.Ehemalig(tag.plusDays(2), null), s.ehemalige().get("tau"));
        assertEquals(2, s.ehemalige().size());

        YamlConfiguration y = new YamlConfiguration();
        y.createSection("umzuege", s.umzuegeAlsMap());
        YamlConfiguration z = new YamlConfiguration();
        z.loadFromString(y.saveToString());
        Stadt t = stadt(Stadt.Tor.OFFEN);
        t.umzuegeLaden(StadtService.alsMap(z.getConfigurationSection("umzuege")));
        assertEquals(s.ehemalige(), t.ehemalige());
        assertEquals(tag.plusDays(30), t.letzterAuszug());
        assertEquals(tag.plusDays(30), t.umzugGeprueft());

        // Nach einer Weile wird vergessen, wer hier gewohnt hat
        t.ehemaligeAufraeumen(tag.plusDays(40), 30);
        assertEquals(Set.of("fibel"), t.ehemalige().keySet());
        t.umzuegeLaden(null);
        assertEquals(Map.of(), t.ehemalige());
        assertNull(t.letzterAuszug());
    }

    @Test
    void suggestedNamesAreValidVariedAndFree() {
        for (boolean englisch : new boolean[]{false, true}) {
            Set<String> gesehen = new java.util.HashSet<>();
            for (long seed = 0; seed < 300; seed++) {
                String n = Stadtnamen.vorschlag(seed, List.of(), englisch);
                assertTrue(Stadt.gueltigerName(n), n);
                assertFalse(n.toLowerCase(java.util.Locale.ROOT).endsWith("hain"), n);
                assertEquals(n, Stadtnamen.vorschlag(seed, List.of(), englisch), "dieselbe Gegend, derselbe Name");
                gesehen.add(n);
            }
            assertTrue(gesehen.size() > 200, "genug Abwechslung: " + gesehen.size());
            String erster = Stadtnamen.vorschlag(7, List.of(), englisch);
            String anderer = Stadtnamen.vorschlag(7, List.of(erster.toUpperCase(java.util.Locale.ROOT)), englisch);
            assertFalse(anderer.equalsIgnoreCase(erster), "schon vergebene Namen werden übersprungen");
        }
        // Wortteile ohne Namen von Figuren und ohne Zeichen, die die Kartenschrift nicht kennt
        for (String[] teile : new String[][]{Stadtnamen.VORNE_DE, Stadtnamen.HINTEN_DE, Stadtnamen.VORNE_EN, Stadtnamen.HINTEN_EN}) {
            for (String t : teile) {
                assertFalse(t.contains("ß"), t);
                assertFalse(List.of("Mira", "Rowan", "Juniper", "Penny", "Elio").contains(t), t);
            }
        }
    }

    @Test
    void townNamesAreShortAndReadable() {
        assertTrue(Stadt.gueltigerName("Neu-Bärenstadt"));
        assertTrue(Stadt.gueltigerName("Am Weiher"));
        assertFalse(Stadt.gueltigerName("Ab"));
        assertFalse(Stadt.gueltigerName("Stadt123"));
        assertFalse(Stadt.gueltigerName("-Hain"));
        assertFalse(Stadt.gueltigerName("Einsehrsehrlangername"));
        assertFalse(Stadt.gueltigerName("<rot>Hain"));
        assertFalse(Stadt.gueltigerName(null));
    }

    @Test
    void ownerAndFriendsBuildGateDecidesVisits() {
        Stadt s = stadt(Stadt.Tor.FREUNDE);
        assertTrue(s.darfBauen(BESITZER));
        assertFalse(s.darfBauen(FREUND));
        assertTrue(s.freundUmschalten(FREUND));
        assertTrue(s.darfBauen(FREUND));
        assertTrue(s.darfBesuchen(FREUND));
        assertFalse(s.darfBesuchen(GAST));
        s.tor(Stadt.Tor.OFFEN);
        assertTrue(s.darfBesuchen(GAST));
        assertFalse(s.darfBauen(GAST));
        s.tor(Stadt.Tor.ZU);
        assertFalse(s.darfBesuchen(GAST));
        assertTrue(s.darfBesuchen(FREUND), "Freunde dürfen immer");
        assertFalse(s.freundUmschalten(FREUND));
        assertFalse(s.darfBauen(FREUND));
        assertEquals(Stadt.Tor.OFFEN, Stadt.Tor.of(" Offen "));
        assertEquals(Stadt.Tor.FREUNDE, Stadt.Tor.of("quatsch"));
    }

    @Test
    void digSpotsResetOnANewDay() {
        Stadt s = stadt(Stadt.Tor.OFFEN);
        LocalDate heute = LocalDate.of(2026, 12, 8);
        s.graben(heute, 2);
        s.graben(heute, 0);
        assertEquals(Set.of(0, 2), s.gegraben(heute));
        assertEquals(Set.of(), s.gegraben(heute.plusDays(1)));
        s.graben(heute.plusDays(1), 1);
        assertEquals(Set.of(1), s.gegraben(heute.plusDays(1)));
        assertEquals(heute.plusDays(1), s.grabTag());
    }

    /** Speichern wie StadtService#speichern, laden wie StadtService beim Start. */
    private static Stadt ueberYaml(Stadt s) throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        s.hausAlsMap().forEach((k, v) -> {
            if (v instanceof Map<?, ?> a) a.forEach((ak, av) -> y.set("haus." + k + "." + ak, av));
            else y.set("haus." + k, v);
        });
        YamlConfiguration z = new YamlConfiguration();
        z.loadFromString(y.saveToString());
        Stadt t = stadt(Stadt.Tor.OFFEN);
        t.gebaut(true);
        t.hausLaden(StadtService.hausAusYaml(z.getConfigurationSection("haus")));
        return t;
    }

    @Test
    void townsFromOlderVersionsKeepTheirOldHouse() {
        Stadt s = stadt(Stadt.Tor.OFFEN);
        s.gebaut(true);
        s.hausLaden(null);
        assertTrue(s.altesHaus());
        assertNull(s.innenStufe());
        assertEquals(Hausstufe.HAEUSCHEN, s.hausStufe());
        Stadt neu = stadt(Stadt.Tor.OFFEN);
        neu.hausLaden(null);
        assertFalse(neu.altesHaus(), "noch nicht gebaut: bekommt gleich das neue Haus");
    }

    @Test
    void brunoBuildsOvernightOneStageAtATime() {
        Stadt s = stadt(Stadt.Tor.OFFEN);
        LocalDate tag = LocalDate.of(2026, 12, 8);
        assertTrue(s.ausbauBestellen(tag));
        assertFalse(s.ausbauBestellen(tag), "nur ein Ausbau gleichzeitig");
        assertEquals(Hausstufe.HAUS, s.ausbau());
        assertFalse(s.ausbauFaellig(tag), "nicht am selben Spieltag");
        assertTrue(s.ausbauFaellig(tag.plusDays(1)));
        s.ausgebaut(Hausstufe.HAUS);
        assertNull(s.ausbau());
        assertEquals(Hausstufe.HAUS, s.innenStufe());
        assertFalse(s.ausbauFaellig(tag.plusDays(2)));
        s.ausgebaut(Hausstufe.KELLER);
        assertFalse(s.ausbauBestellen(tag), "größer geht es nicht");
    }

    @Test
    void houseStateSurvivesSavingAndLoading() throws Exception {
        Stadt s = stadt(Stadt.Tor.OFFEN);
        s.gebaut(true);
        s.hausLaden(null);
        LocalDate tag = LocalDate.of(2026, 12, 8);
        s.ausbauBestellen(tag);
        s.hausNeuigkeit(true);
        s.ausstattung().setzen(Raumplan.Raum.HAUPT, Raumplan.Teil.WAND, "minecraft:oak_planks");
        s.ausstattung().setzen(Raumplan.Raum.KELLER, Raumplan.Teil.BODEN, "minecraft:moss_block");
        Stadt t = ueberYaml(s);
        assertEquals(s.hausAlsMap(), t.hausAlsMap());
        assertTrue(t.altesHaus());
        assertEquals(Hausstufe.HAUS, t.ausbau());
        assertEquals(tag, t.ausbauTag());
        assertTrue(t.hausNeuigkeit());
        assertEquals("minecraft:oak_planks", t.ausstattung().block(Raumplan.Raum.HAUPT, Raumplan.Teil.WAND, "birch"));
        assertEquals("minecraft:moss_block", t.ausstattung().block(Raumplan.Raum.KELLER, Raumplan.Teil.BODEN, "birch"));

        // Admin baut außen zurück: die größeren Zimmer bleiben (auch nach dem Neuladen)
        t.ausgebaut(Hausstufe.GROSSES_HAUS);
        t.hausStufe(Hausstufe.HAUS);
        Stadt u = ueberYaml(t);
        assertEquals(Hausstufe.HAUS, u.hausStufe());
        assertEquals(Hausstufe.GROSSES_HAUS, u.innenStufe());
        assertFalse(u.altesHaus());
    }
}
