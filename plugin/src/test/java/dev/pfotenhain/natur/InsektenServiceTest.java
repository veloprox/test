package dev.pfotenhain.natur;

import dev.pfotenhain.item.ItemCatalog;
import dev.pfotenhain.zeit.Moment;
import dev.pfotenhain.zeit.Season;
import dev.pfotenhain.zeit.WeatherForecast;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static dev.pfotenhain.natur.Kreatur.Ort.BLUMEN;
import static dev.pfotenhain.natur.Kreatur.Ort.BODEN;
import static dev.pfotenhain.natur.Kreatur.Ort.LUFT;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Wer erscheint wo? Die Plätze selbst sucht das Plugin in der Welt, hier geht es um die Auswahl. */
class InsektenServiceTest {

    private final ItemCatalog katalog = ItemCatalog.load(
            YamlConfiguration.loadConfiguration(VerfuegbarkeitTest.RES.resolve("items.yml").toFile()),
            YamlConfiguration.loadConfiguration(VerfuegbarkeitTest.RES.resolve("kreaturen.yml").toFile()), new ArrayList<>());

    private Kreatur insekt(String id) {
        Kreatur k = katalog.kreaturen(Kreatur.Art.INSEKT).stream().filter(i -> i.id().equals(id)).findFirst().orElse(null);
        assertNotNull(k, id);
        return k;
    }

    @Test
    void falterGaukelnAuchUeberWiesenOhneBlumen() {
        Kreatur falter = insekt("kohlweissling");
        assertEquals(BLUMEN, InsektenService.ortFuer(falter, true, Set.of(BLUMEN, LUFT, BODEN)), "am liebsten an der Blüte");
        assertEquals(LUFT, InsektenService.ortFuer(falter, true, Set.of(LUFT, BODEN)));
        assertNull(InsektenService.ortFuer(falter, true, Set.of(BODEN)));
        assertNull(InsektenService.ortFuer(insekt("hummel"), false, Set.of(LUFT, BODEN)), "eine Hummel braucht eine Blüte");
        assertEquals(BODEN, InsektenService.ortFuer(insekt("ameise"), false, Set.of(LUFT, BODEN)));
        assertNull(InsektenService.ortFuer(insekt("ameise"), false, Set.of(LUFT)));
    }

    /** Im Frühling und Sommer sind tagsüber über einer Wiese, auch ohne Blumen, mehr Falter unterwegs als Ameisen. */
    @Test
    void aufDerWieseIstMehrLosAlsAmeisen() {
        List<Kreatur> alle = katalog.kreaturen(Kreatur.Art.INSEKT).stream().filter(k -> !k.insel()).toList();
        Set<String> falter = Set.of("kohlweissling", "zitronenfalter", "tagpfauenauge", "admiral", "schwalbenschwanz");
        for (int monat = 4; monat <= 9; monat++) {
            ZonedDateTime t = ZonedDateTime.of(2026, monat, 15, 11, 0, 0, 0, ZoneId.of("Europe/Berlin"));
            Moment m = new Moment(t, t.toLocalDate(), Season.of(t.toLocalDate(), false), WeatherForecast.Weather.KLAR, false);
            int summe = 0, ameisen = 0;
            for (Kreatur k : alle) {
                if (!Verfuegbarkeit.jetzt(k, m, false)) continue;
                if (InsektenService.ortFuer(k, falter.contains(k.id()), Set.of(LUFT, BODEN)) == null) continue;
                summe += k.seltenheit();
                if (k.id().equals("ameise")) ameisen += k.seltenheit();
            }
            assertTrue(ameisen * 3 < summe, "Monat " + monat + ": " + ameisen + " von " + summe);
        }
    }
}
