package dev.pfotenhain.tutorial;

import dev.pfotenhain.spieler.Spielstand;
import dev.pfotenhain.sprache.Sprache;
import dev.pfotenhain.sprache.T;
import dev.pfotenhain.tagebuch.Kapitel;
import dev.pfotenhain.tagebuch.Tagebuch;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Die ersten Schritte: was abgehakt wird, was als Nächstes kommt und wie die Liste im Tagebuch steht. */
class ErsteSchritteTest {

    private static final LocalDate TAG = LocalDate.of(2026, 12, 11);

    @AfterEach
    void zurueck() {
        Sprache.setzen(Sprache.Code.DE, Map.of());
    }

    private static Map<String, String> englisch() throws IOException {
        try (Reader r = Files.newBufferedReader(Path.of("src/main/resources/sprache/en.yml"), StandardCharsets.UTF_8)) {
            return Sprache.tabelle(r);
        }
    }

    /** Eine Lage, in der nur das i-te Feld erfüllt ist. */
    private static ErsteSchritte.Lage nur(int i) {
        boolean[] b = new boolean[7];
        b[i] = true;
        return new ErsteSchritte.Lage(b[0], b[1], b[2], b[3], b[4], b[5], b[6]);
    }

    @Test
    void jederSchrittHaengtAnSeinemFeld() {
        assertEquals(7, ErsteSchritte.values().length, "Lage und Schritte gehören paarweise zusammen");
        assertEquals(7, ErsteSchritte.Lage.class.getRecordComponents().length);
        assertEquals(List.of(), ErsteSchritte.neu(new ErsteSchritte.Lage(false, false, false, false, false, false, false),
                ErsteSchritte.keine()));
        for (int i = 0; i < 7; i++) {
            assertEquals(List.of(ErsteSchritte.values()[i]), ErsteSchritte.neu(nur(i), ErsteSchritte.keine()));
        }
    }

    @Test
    void hakenAbWasGeschafftIstUndNichtsDoppelt() {
        Set<ErsteSchritte> erledigt = ErsteSchritte.keine();
        assertEquals(ErsteSchritte.GIESSEN, ErsteSchritte.naechster(erledigt));
        ErsteSchritte.Lage lage = new ErsteSchritte.Lage(false, false, true, true, false, false, true);
        List<ErsteSchritte> neu = ErsteSchritte.neu(lage, erledigt);
        assertEquals(List.of(ErsteSchritte.HALLO, ErsteSchritte.FISCH, ErsteSchritte.RATHAUS), neu);
        erledigt.addAll(neu);
        assertEquals(List.of(), ErsteSchritte.neu(lage, erledigt), "schon abgehakt");
        assertEquals(ErsteSchritte.GIESSEN, ErsteSchritte.naechster(erledigt), "der erste offene Schritt");
        erledigt.add(ErsteSchritte.GIESSEN);
        assertEquals(ErsteSchritte.OBST, ErsteSchritte.naechster(erledigt));
        erledigt.add(ErsteSchritte.OBST);
        assertEquals(ErsteSchritte.INSEKT, ErsteSchritte.naechster(erledigt));
        assertNull(ErsteSchritte.naechster(EnumSet.allOf(ErsteSchritte.class)));
        List<String> zeilen = ErsteSchritte.zeilen(erledigt);
        assertEquals("✔ " + ErsteSchritte.GIESSEN.titel(), zeilen.get(0));
        assertEquals("✔ " + ErsteSchritte.OBST.titel(), zeilen.get(1));
        assertEquals("○ " + ErsteSchritte.INSEKT.titel(), zeilen.get(4));
    }

    @Test
    void lohnLohntSich() {
        assertTrue(ErsteSchritte.LOHN > 0 && ErsteSchritte.BONUS > ErsteSchritte.LOHN);
    }

    @Test
    void dieListeStehtImTagebuchSolangeSieLaeuft() {
        Spielstand s = new Spielstand(UUID.randomUUID(), "Fuchs");
        assertEquals(List.of(), ErsteSchritteService.zeilen(s), "vor der Vorstellung keine Seite");
        s.notiz(ErsteSchritteService.BEGONNEN, TAG.toString());
        s.notiz(ErsteSchritteService.NOTIZ + ErsteSchritte.GIESSEN.id(), TAG.toString());
        List<String> z = ErsteSchritteService.zeilen(s);
        assertEquals("✔ " + ErsteSchritte.GIESSEN.titel(), z.get(0));
        assertEquals("○ " + ErsteSchritte.OBST.titel(), z.get(1));
        assertTrue(z.contains(T.t("Als Nächstes: {0}", ErsteSchritte.OBST.aufgabe())), z.toString());

        List<String> ohne = Tagebuch.seiten("Fuchs", "Moosbach", Tagebuch.Stand.LEER, Map.of(Kapitel.ANFANG, TAG), List.of());
        List<String> mit = Tagebuch.seiten("Fuchs", "Moosbach", Tagebuch.Stand.LEER, Map.of(Kapitel.ANFANG, TAG), List.of(), z);
        assertEquals(ohne, Tagebuch.seiten("Fuchs", "Moosbach", Tagebuch.Stand.LEER, Map.of(Kapitel.ANFANG, TAG), List.of(), List.of()));
        assertTrue(mit.get(1).startsWith(T.t("Erste Schritte") + "\n"), "gleich nach der Titelseite: " + mit.get(1));
        assertEquals(ohne.get(1), mit.get(mit.size() - ohne.size() + 1), "danach geht es weiter wie immer");

        s.notiz(ErsteSchritteService.FERTIG, TAG.plusDays(2).toString());
        assertEquals(List.of(), ErsteSchritteService.zeilen(s), "geschafft: keine Seite mehr");
    }

    @Test
    void dieSeitenPassenInsBuchAufDeutschUndEnglisch() throws IOException {
        Spielstand s = new Spielstand(UUID.randomUUID(), "Wolkenkratzerin_1");
        s.notiz(ErsteSchritteService.BEGONNEN, TAG.toString());
        for (Sprache.Code sprache : List.of(Sprache.Code.DE, Sprache.Code.EN)) {
            Sprache.setzen(sprache, sprache == Sprache.Code.EN ? englisch() : Map.of());
            for (ErsteSchritte x : ErsteSchritte.values()) {
                List<String> seiten = Tagebuch.seiten("Wolkenkratzerin_1", "Sonnenblumenhausen", Tagebuch.Stand.LEER,
                        Map.of(Kapitel.ANFANG, TAG), List.of(), ErsteSchritteService.zeilen(s));
                for (String seite : seiten) {
                    assertTrue(seite.length() <= Tagebuch.SEITE_ZEICHEN, sprache + ": Seite zu lang: " + seite);
                    String[] zeilen = seite.split("\n", -1);
                    assertTrue(zeilen.length <= Tagebuch.SEITE_ZEILEN, sprache + ": zu viele Zeilen: " + seite);
                    for (String zeile : zeilen) assertTrue(zeile.length() <= Tagebuch.ZEILE_ZEICHEN, sprache + ": Zeile zu lang: " + zeile);
                    assertFalse(seite.isBlank(), "leere Seite");
                }
                s.notiz(ErsteSchritteService.NOTIZ + x.id(), TAG.toString());
            }
            for (ErsteSchritte x : ErsteSchritte.values()) s.notiz(ErsteSchritteService.NOTIZ + x.id(), null);
        }
    }
}
