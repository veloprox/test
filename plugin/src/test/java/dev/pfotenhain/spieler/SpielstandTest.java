package dev.pfotenhain.spieler;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SpielstandTest {

    @Test
    void survivesSavingAndLoading() throws Exception {
        UUID id = UUID.randomUUID();
        Spielstand s = new Spielstand(id, "Fuchs_42");
        s.eicheln(1234);
        assertTrue(s.sammeln("aal"));
        assertFalse(s.sammeln("aal"));
        s.sammeln("ammonit");
        assertFalse(s.rekord("aal", 40), "erster Fang ist kein Rekord");
        assertTrue(s.rekord("aal", 55));
        assertFalse(s.rekord("aal", 50));
        assertTrue(s.dirty());

        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(s.toYaml().saveToString());
        Spielstand t = Spielstand.from(id, y);
        assertEquals("Fuchs_42", t.name());
        assertEquals(1234, t.eicheln());
        assertEquals(2, t.anzahl("aal"));
        assertEquals(1, t.anzahl("ammonit"));
        assertTrue(t.kennt("ammonit"));
        assertFalse(t.kennt("hecht"));
        assertEquals(55, t.rekord("aal"));
        assertFalse(t.dirty());
    }

    @Test
    void friendshipsAndWishesSurviveSaving() throws Exception {
        UUID id = UUID.randomUUID();
        LocalDate heute = LocalDate.of(2026, 12, 8);
        Spielstand s = new Spielstand(id, "Fuchs_42");
        Spielstand.Beziehung b = s.beziehung("broesel");
        b.plus(12);
        b.gefeiert(1);
        b.gesprochen(heute);
        b.beschenkt(heute);
        b.wunsch(heute, "pfotenhain:hecht", "einen Hecht", 600);
        b.wunschErfuellt();
        s.beziehung("flitz").wunsch(heute, null, null, 0); // gefragt, aber heute kein Wunsch
        assertTrue(s.dirty());

        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(s.toYaml().saveToString());
        Spielstand t = Spielstand.from(id, y);
        assertFalse(t.dirty());
        assertEquals(Set.of("broesel", "flitz"), t.beziehungen().keySet());
        Spielstand.Beziehung c = t.beziehung("broesel");
        assertEquals(12, c.punkte());
        assertEquals(1, c.gefeiert());
        assertTrue(c.heuteGesprochen(heute));
        assertFalse(c.heuteGesprochen(heute.plusDays(1)));
        assertTrue(c.heuteBeschenkt(heute));
        assertEquals("pfotenhain:hecht", c.wunsch(heute));
        assertNull(c.wunsch(heute.plusDays(1)), "Wünsche gelten nur einen Tag");
        assertEquals("einen Hecht", c.wunschText());
        assertEquals(600, c.wunschLohn());
        assertTrue(c.wunschErfuellt(heute));
        assertFalse(c.wunschErfuellt(heute.plusDays(1)));
        Spielstand.Beziehung f = t.beziehung("flitz");
        assertTrue(f.heuteGefragt(heute));
        assertNull(f.wunsch(heute));
        assertFalse(f.heuteGefragt(heute.plusDays(1)));
    }

    @Test
    void birthdayAndLettersSurviveSaving() throws Exception {
        UUID id = UUID.randomUUID();
        LocalDate heute = LocalDate.of(2026, 12, 8);
        Spielstand s = new Spielstand(id, "x");
        assertNull(s.geburtstag());
        assertFalse(s.hatGeburtstag(heute));
        s.geburtstag("02-29");
        s.beziehung("knorz").geschrieben(heute);

        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(s.toYaml().saveToString());
        Spielstand t = Spielstand.from(id, y);
        assertEquals("02-29", t.geburtstag());
        assertTrue(t.hatGeburtstag(LocalDate.of(2028, 2, 29)));
        assertTrue(t.hatGeburtstag(LocalDate.of(2027, 2, 28)), "ohne 29. Februar am 28.");
        assertFalse(t.hatGeburtstag(LocalDate.of(2028, 2, 28)));
        assertTrue(t.beziehung("knorz").heuteGeschrieben(heute));
        assertFalse(t.beziehung("knorz").heuteGeschrieben(heute.plusDays(1)));
    }

    /** Woran sich ein Nachbar erinnert und wann er zuletzt nach einem neuen Wort gefragt hat. */
    @Test
    void memoriesAndWordQuestionsSurviveSaving() throws Exception {
        UUID id = UUID.randomUUID();
        LocalDate heute = LocalDate.of(2026, 12, 8);
        Spielstand s = new Spielstand(id, "x");
        assertNull(s.beziehung("tau").erinnerung());
        s.beziehung("tau").erinnern(new Spielstand.Erinnerung("geschenk", "den Riesenzackenbarsch", heute));
        s.beziehung("tau").erinnern(new Spielstand.Erinnerung("wunsch", "die Süßbeeren", heute.plusDays(1)));
        s.beziehung("tau").spruchGefragt(heute);
        s.beziehung("linse").erinnern(new Spielstand.Erinnerung("geschenk", "das Herz des Meeres", heute));
        s.beziehung("linse").vergessen();

        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(s.toYaml().saveToString());
        Spielstand t = Spielstand.from(id, y);
        assertEquals(new Spielstand.Erinnerung("wunsch", "die Süßbeeren", heute.plusDays(1)), t.beziehung("tau").erinnerung(),
                "nur die letzte Erinnerung zählt");
        assertEquals(heute, t.beziehung("tau").spruchGefragt());
        assertNull(t.beziehung("linse").erinnerung(), "Erzähltes ist vergessen");
        assertNull(t.beziehung("linse").spruchGefragt());

        // Kaputte Erinnerungen werden übersprungen
        y.set("beziehung.tau.erinnerung.tag", "gestern");
        assertNull(Spielstand.from(id, y).beziehung("tau").erinnerung());
    }

    /** Seit 1.1 muss man Geburtstage herausfinden; befreundete Nachbarn aus 1.0 behalten ihren. */
    @Test
    void knownBirthdaysSurviveSavingAndOldFriendsKeepTheirs() throws Exception {
        assertEquals(dev.pfotenhain.bewohner.Freundschaft.AB[2], Spielstand.ALTE_FREUNDE, "„Freunde“");
        UUID id = UUID.randomUUID();
        Spielstand s = new Spielstand(id, "x");
        assertFalse(s.beziehung("tau").geburtstagBekannt());
        s.beziehung("tau").plus(50);
        assertTrue(s.beziehung("linse").geburtstagErfahren());
        assertFalse(s.beziehung("linse").geburtstagErfahren(), "nur einmal neu");

        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(s.toYaml().saveToString());
        Spielstand t = Spielstand.from(id, y);
        assertTrue(t.beziehung("linse").geburtstagBekannt());
        assertFalse(t.beziehung("tau").geburtstagBekannt(), "neue Spielstände: auch Freunde verraten ihn erst");

        // Ein Spielstand aus 1.0 (ohne Fassung)
        y.set("fassung", null);
        y.set("beziehung.knorz.punkte", 29);
        Spielstand alt = Spielstand.from(id, y);
        assertTrue(alt.beziehung("tau").geburtstagBekannt(), "Freunde aus 1.0");
        assertFalse(alt.beziehung("knorz").geburtstagBekannt(), "Bekannte aus 1.0");
        assertTrue(alt.beziehung("linse").geburtstagBekannt());
    }

    @Test
    void furnitureCatalogSurvivesSaving() throws Exception {
        UUID id = UUID.randomUUID();
        Spielstand s = new Spielstand(id, "x");
        assertTrue(s.moebelKatalog().isEmpty());
        assertTrue(s.moebelEntdecken("kirsch_stuhl"));
        assertFalse(s.moebelEntdecken("kirsch_stuhl"), "nur einmal neu");
        assertTrue(s.moebelEntdecken("globus"));

        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString(s.toYaml().saveToString());
        Spielstand t = Spielstand.from(id, y);
        assertTrue(t.kenntMoebel("kirsch_stuhl"));
        assertTrue(t.kenntMoebel("globus"));
        assertFalse(t.kenntMoebel("kaktus"));
        assertEquals(2, t.moebelKatalog().size());
        assertThrows(UnsupportedOperationException.class, () -> t.moebelKatalog().add("kaktus"));
    }

    @Test
    void friendshipPointsNeverGoNegative() {
        Spielstand.Beziehung b = new Spielstand(UUID.randomUUID(), "x").beziehung("knorz");
        b.plus(3);
        b.plus(-10);
        assertEquals(0, b.punkte());
    }

    @Test
    void acornsNeverGoNegative() {
        Spielstand s = new Spielstand(UUID.randomUUID(), "x");
        s.eicheln(-5);
        assertEquals(0, s.eicheln());
    }
}
