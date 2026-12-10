package dev.pfotenhain.fest;

import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Der Festkalender: welche Feste wann laufen, auch über den Jahreswechsel. */
class FestTest {

    private static Festkalender kalender() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        try (var in = FestTest.class.getClassLoader().getResourceAsStream("feste.yml")) {
            assertTrue(in != null);
            y.load(new InputStreamReader(in, StandardCharsets.UTF_8));
        }
        List<String> probleme = new ArrayList<>();
        Festkalender k = Festkalender.laden(y, probleme);
        assertEquals(List.of(), probleme);
        return k;
    }

    private static List<String> laufend(Festkalender k, String zeit) {
        return k.laufend(LocalDateTime.parse(zeit)).stream().map(Festkalender.Laufend::termin).toList();
    }

    @Test
    void newYearRunsAcrossMidnightAndBelongsToTheOldYear() throws Exception {
        Festkalender k = kalender();
        assertEquals(List.of(), laufend(k, "2026-12-31T17:59"));
        assertEquals(List.of("neujahr.2026"), laufend(k, "2026-12-31T18:00"));
        assertEquals(List.of("neujahr.2026"), laufend(k, "2027-01-01T00:00"));
        assertEquals(List.of("neujahr.2026"), laufend(k, "2027-01-01T02:59"));
        assertEquals(List.of(), laufend(k, "2027-01-01T03:00"));
    }

    @Test
    void theOtherFestivalsKeepTheirDays() throws Exception {
        Festkalender k = kalender();
        assertEquals(List.of("geschenketag.2026"), laufend(k, "2026-12-24T05:00"));
        assertEquals(List.of("geschenketag.2026"), laufend(k, "2026-12-25T04:59"));
        assertEquals(List.of(), laufend(k, "2026-12-24T04:59"));
        assertEquals(List.of("laternenfest.2027"), laufend(k, "2027-11-11T18:30"));
        assertEquals(List.of(), laufend(k, "2027-11-11T15:00"));
        assertEquals(List.of("kirschbluetenfest.2027"), laufend(k, "2027-04-10T23:00"));
        assertEquals(List.of(), laufend(k, "2027-04-11T05:00"));
        assertEquals(List.of("gluehwuermchennacht.2027"), laufend(k, "2027-06-24T23:30"));
        assertEquals(List.of("gluehwuermchennacht.2027"), laufend(k, "2027-06-25T02:59"));
        assertEquals(List.of(), laufend(k, "2027-06-25T03:00"));
        assertEquals(List.of("kuerbiswiegen.2027"), laufend(k, "2027-10-25T09:00"));
        assertEquals(List.of(), laufend(k, "2027-10-25T20:00"));
        assertEquals(6, k.feste().size());
        assertTrue(k.fest("neujahr").orElseThrow().effekt().equals("feuerwerk"));
        // Die Wettbewerbe finden ihr Fest über den Effekt, darum je genau eins
        assertEquals(1, k.feste().stream().filter(f -> f.effekt().equals("kuerbis")).count());
        assertEquals(1, k.feste().stream().filter(f -> f.effekt().equals("gluehwuermchen")).count());
    }

    /** Dialog-Varianten ("mira.gruss.fest.neujahr") und Briefe ("fest.neujahr:") gibt es nur zu echten Festen. */
    @Test
    void everyFestivalHasATextAndEveryFestivalVariantNamesOne() throws Exception {
        Festkalender k = kalender();
        for (Fest f : k.feste()) {
            assertFalse(f.text().isBlank(), f.id() + ": text fehlt");
            assertTrue(f.text().length() <= 120, f.id() + ": text zu lang für eine Chatzeile");
        }
        Set<String> ids = k.feste().stream().map(Fest::id).collect(Collectors.toSet());
        Pattern variante = Pattern.compile("^\\s*(?:[a-z_0-9]+\\.)*fest\\.([a-z_]+)(?:\\.[0-9])?:\\s*$");
        Path res = Path.of("src", "main", "resources");
        List<Path> dateien;
        try (Stream<Path> s = Files.walk(res.resolve("dialoge"))) {
            dateien = new ArrayList<>(s.filter(p -> p.toString().endsWith(".yml")).toList());
        }
        dateien.add(res.resolve("briefe.yml"));
        List<String> falsch = new ArrayList<>();
        int gefunden = 0;
        for (Path d : dateien) {
            for (String zeile : Files.readAllLines(d, StandardCharsets.UTF_8)) {
                Matcher m = variante.matcher(zeile);
                if (!m.matches()) continue;
                gefunden++;
                if (!ids.contains(m.group(1))) falsch.add(d.getFileName() + ": " + zeile.trim());
            }
        }
        assertEquals(List.of(), falsch, "Varianten zu Festen, die es in feste.yml nicht gibt");
        assertTrue(gefunden > 20, "keine Fest-Varianten gefunden?");
    }

    @Test
    void badEntriesAreReportedAndSkipped() throws Exception {
        YamlConfiguration y = new YamlConfiguration();
        y.loadFromString("""
                feste:
                  kaputt:
                    von: "13-45"
                    bis: "01-01"
                  komisch:
                    von: "02-29"
                    bis: "03-01 7:30"
                    effekt: konfetti
                  nur: "text"
                """);
        List<String> probleme = new ArrayList<>();
        Festkalender k = Festkalender.laden(y, probleme);
        assertEquals(3, probleme.size(), probleme.toString());
        assertEquals(List.of("komisch"), k.feste().stream().map(Fest::id).toList());
        // 29. Februar gibt es nicht jedes Jahr: dann gilt der 28.
        assertEquals(List.of("komisch.2027"), laufend(k, "2027-02-28T12:00"));
        assertEquals(List.of("komisch.2028"), laufend(k, "2028-03-01T07:29"));
        assertEquals("", k.feste().getFirst().effekt());
    }
}
