package dev.pfotenhain.anzeige;

import dev.pfotenhain.dialog.hud.BrettComposer;
import dev.pfotenhain.sprache.Sprache;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.Season;
import dev.pfotenhain.zeit.WeatherForecast;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BrettchenTest {

    private static final ZoneId BERLIN = ZoneId.of("Europe/Berlin");

    @AfterEach
    void zurueck() {
        Sprache.setzen(Sprache.Code.DE, Map.of());
    }

    private static Map<String, String> englisch() throws IOException {
        try (Reader r = Files.newBufferedReader(Path.of("src/main/resources/sprache/en.yml"), StandardCharsets.UTF_8)) {
            return Sprache.tabelle(r);
        }
    }

    private static Moment um(int stunde, int minute, WeatherForecast.Weather wetter) {
        ZonedDateTime t = ZonedDateTime.of(2026, 12, 17, stunde, minute, 0, 0, BERLIN);
        return new Moment(t, t.toLocalDate(), Season.WINTER, wetter, false);
    }

    @Test
    void deutschMitVierundzwanzigStunden() {
        BrettComposer.Inhalt i = Brettchen.inhalt(um(14, 30, WeatherForecast.Weather.KLAR), 1234, "E", 1);
        assertEquals("sonne", i.wetter());
        assertEquals("14:30", i.zeit());
        assertEquals("", i.ampm());
        assertEquals("Do. 17. Dez.", i.tag());
        assertEquals("E 1.234", i.eicheln());
        assertEquals(1, i.phase());
        assertEquals("07:05", Brettchen.inhalt(um(7, 5, WeatherForecast.Weather.KLAR), 0, "E", 0).zeit());
    }

    @Test
    void englischMitAmUndPm() throws IOException {
        Sprache.setzen(Sprache.Code.EN, englisch());
        BrettComposer.Inhalt i = Brettchen.inhalt(um(0, 7, WeatherForecast.Weather.KLAR), 52480, "E", 0);
        assertEquals("12:07", i.zeit());
        assertEquals("AM", i.ampm());
        assertEquals("Thu, Dec 17", i.tag());
        assertEquals("E 52,480", i.eicheln());
        assertEquals("PM", Brettchen.inhalt(um(12, 0, WeatherForecast.Weather.KLAR), 0, "E", 0).ampm());
        assertEquals("9:41", Brettchen.inhalt(um(21, 41, WeatherForecast.Weather.KLAR), 0, "E", 0).zeit());
        assertTrue(Brettchen.text(um(14, 30, WeatherForecast.Weather.KLAR), 1).startsWith("2:30 PM"));
    }

    @Test
    void wetterbildNachWetterUndTageszeit() {
        assertEquals("mond", Brettchen.inhalt(um(23, 0, WeatherForecast.Weather.KLAR), 0, "E", 0).wetter());
        assertEquals("regen", Brettchen.inhalt(um(23, 0, WeatherForecast.Weather.REGEN), 0, "E", 0).wetter());
        assertEquals("schnee", Brettchen.inhalt(um(12, 0, WeatherForecast.Weather.SCHNEE), 0, "E", 0).wetter());
        // der Streifen am Schild geht mit der Tageszeit
        assertEquals("nacht", Brettchen.inhalt(um(23, 0, WeatherForecast.Weather.KLAR), 0, "E", 0).himmel());
        assertEquals("morgen", Brettchen.inhalt(um(7, 0, WeatherForecast.Weather.KLAR), 0, "E", 0).himmel());
        assertEquals("tag", Brettchen.inhalt(um(12, 0, WeatherForecast.Weather.REGEN), 0, "E", 0).himmel());
        assertEquals("abend", Brettchen.inhalt(um(18, 0, WeatherForecast.Weather.KLAR), 0, "E", 0).himmel());
    }

    @Test
    void eichelnZaehlenZumNeuenStand() {
        long gezeigt = 100;
        int schritte = 0;
        while (gezeigt != 1100) {
            long vorher = gezeigt;
            gezeigt = Brettchen.naeher(gezeigt, 1100);
            assertTrue(gezeigt > vorher && gezeigt <= 1100);
            schritte++;
        }
        // eine Sekunde (zehn Takte zu zwei Ticks) reicht für tausend Eicheln
        assertTrue(schritte <= 11, "Schritte: " + schritte);
        assertEquals(7, Brettchen.naeher(9, 5));
        assertEquals(42, Brettchen.naeher(42, 42));
        assertEquals(0, Brettchen.naeher(1, 0));
    }

    @Test
    void schlichteFassungUndTagesleiste() {
        assertEquals("14:30 Uhr  ·  Do. 17. Dez.  ·  1.234 Eicheln",
                Brettchen.text(um(14, 30, WeatherForecast.Weather.KLAR), 1234));
        assertEquals("00:00 Uhr  ·  Do. 17. Dez.  ·  1 Eichel", Brettchen.text(um(0, 0, WeatherForecast.Weather.KLAR), 1));
        assertEquals(0f, Brettchen.tagesanteil(um(0, 0, WeatherForecast.Weather.KLAR)));
        assertEquals(0.5f, Brettchen.tagesanteil(um(12, 0, WeatherForecast.Weather.KLAR)));
        assertTrue(Brettchen.tagesanteil(um(23, 59, WeatherForecast.Weather.KLAR)) < 1f);
    }
}
