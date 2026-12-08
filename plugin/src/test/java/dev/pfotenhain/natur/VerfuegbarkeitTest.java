package dev.pfotenhain.natur;

import dev.pfotenhain.item.Genus;
import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.Season;
import dev.pfotenhain.zeit.WeatherForecast;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VerfuegbarkeitTest {

    static final Path RES = Path.of("src", "main", "resources");

    private static Kreatur fisch(int monate, List<int[]> zeiten) {
        return new Kreatur("x", "Testfisch", Genus.M, Kreatur.Art.FISCH, Kreatur.Ort.FLUSS, monate, zeiten,
                Kreatur.Wetter.ALLE, 10, 20, 100, 10, "Blubb.", false);
    }

    private static int bits(int... monate) {
        int b = 0;
        for (int m : monate) b |= 1 << m;
        return b;
    }

    @Test
    void timeWindowsWrapAroundMidnight() {
        assertTrue(Verfuegbarkeit.inFenster(21, 4, 23));
        assertTrue(Verfuegbarkeit.inFenster(21, 4, 0));
        assertFalse(Verfuegbarkeit.inFenster(21, 4, 4));
        assertFalse(Verfuegbarkeit.inFenster(21, 4, 12));
        assertTrue(Verfuegbarkeit.inFenster(9, 16, 9));
        assertFalse(Verfuegbarkeit.inFenster(9, 16, 16));
        assertTrue(Verfuegbarkeit.inFenster(5, 5, 17), "von == bis heißt ganztags");
    }

    @Test
    void southernHemisphereIsShiftedByHalfAYear() {
        assertEquals(7, Verfuegbarkeit.nordMonat(1, true));
        assertEquals(1, Verfuegbarkeit.nordMonat(7, true));
        assertEquals(6, Verfuegbarkeit.nordMonat(12, true));
        assertEquals(12, Verfuegbarkeit.nordMonat(12, false));
        Kreatur winter = fisch(bits(11, 12, 1, 2, 3), List.of());
        assertEquals("Nov–Mär", Verfuegbarkeit.monate(winter, false));
        assertEquals("Mai–Sep", Verfuegbarkeit.monate(winter, true));
        assertEquals("Mär–Jun, Sep–Nov", Verfuegbarkeit.monate(fisch(bits(3, 4, 5, 6, 9, 10, 11), List.of()), false));
        assertEquals("ganzjährig", Verfuegbarkeit.monate(fisch(bits(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12), List.of()), false));
        assertEquals("16–9 Uhr", Verfuegbarkeit.zeiten(fisch(0, List.of(new int[]{16, 9}))));
    }

    /** Zu jeder Stunde jedes Monats beißt im Fluss und im Meer etwas an, und irgendwo krabbelt ein Insekt. */
    @Test
    void somethingIsAlwaysAround() {
        ItemCatalog c = ItemCatalog.load(YamlConfiguration.loadConfiguration(RES.resolve("items.yml").toFile()),
                YamlConfiguration.loadConfiguration(RES.resolve("kreaturen.yml").toFile()), new ArrayList<>());
        List<String> luecken = new ArrayList<>();
        for (int monat = 1; monat <= 12; monat++) {
            for (int stunde = 0; stunde < 24; stunde++) {
                for (WeatherForecast.Weather w : List.of(WeatherForecast.Weather.KLAR, WeatherForecast.Weather.REGEN)) {
                    ZonedDateTime t = ZonedDateTime.of(2026, monat, 15, stunde, 30, 0, 0, ZoneId.of("Europe/Berlin"));
                    Moment m = new Moment(t, t.toLocalDate(), Season.of(t.toLocalDate(), false), w, false);
                    for (Kreatur.Ort ort : List.of(Kreatur.Ort.FLUSS, Kreatur.Ort.MEER)) {
                        if (Verfuegbarkeit.verfuegbar(c.kreaturen(Kreatur.Art.FISCH), ort, m, false).isEmpty()) {
                            luecken.add(ort + " " + monat + "/" + stunde + " " + w);
                        }
                    }
                    long insekten = c.kreaturen(Kreatur.Art.INSEKT).stream().filter(k -> Verfuegbarkeit.jetzt(k, m, false)).count();
                    if (insekten == 0) luecken.add("Insekten " + monat + "/" + stunde + " " + w);
                }
            }
        }
        assertEquals(List.of(), luecken);
    }
}
