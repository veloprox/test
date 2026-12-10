package dev.pfotenhain.tagebuch;

import dev.pfotenhain.spieler.Spielstand;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Das Tagebuch: Einträge, Kapitel und Seiten, die in ein Buch passen. */
class TagebuchTest {

    private static final LocalDate TAG = LocalDate.of(2026, 9, 30);

    private static Map<Kapitel, LocalDate> alleFrei() {
        Map<Kapitel, LocalDate> frei = new EnumMap<>(Kapitel.class);
        for (Kapitel k : Kapitel.values()) frei.put(k, TAG);
        return frei;
    }

    private static List<Tagebuch.Eintrag> viele(int anzahl) {
        List<Tagebuch.Eintrag> e = new ArrayList<>();
        for (int i = 0; i < anzahl; i++) {
            e.add(new Tagebuch.Eintrag(TAG.plusDays(i / 3), "Eintrag " + i + ": Zum ersten Mal einen Regenbogenforellenschwarm "
                    + "gefangen und dann noch lange am Ufer gesessen."));
        }
        return e;
    }

    private static void pruefeSeiten(List<String> seiten) {
        assertFalse(seiten.isEmpty());
        assertTrue(seiten.size() <= Tagebuch.SEITEN_HOECHSTENS, "zu viele Seiten: " + seiten.size());
        for (String s : seiten) {
            assertTrue(s.length() <= Tagebuch.SEITE_ZEICHEN, "Seite zu lang (" + s.length() + "): " + s);
            String[] zeilen = s.split("\n", -1);
            assertTrue(zeilen.length <= Tagebuch.SEITE_ZEILEN, "zu viele Zeilen (" + zeilen.length + "): " + s);
            for (String z : zeilen) assertTrue(z.length() <= Tagebuch.ZEILE_ZEICHEN, "Zeile zu lang: " + z);
            assertFalse(s.isBlank(), "leere Seite");
        }
    }

    @Test
    void seitenPassenInsBuch() {
        String name = "Wolkenkratzerin_1";
        String stadt = "Sonnenblumenhausen";
        pruefeSeiten(Tagebuch.seiten(name, stadt, Tagebuch.Stand.LEER, Map.of(Kapitel.ANFANG, TAG), List.of()));
        pruefeSeiten(Tagebuch.seiten(name, stadt, Tagebuch.Stand.LEER, alleFrei(), viele(5)));
        pruefeSeiten(Tagebuch.seiten(name, stadt, Tagebuch.Stand.LEER, Map.of(Kapitel.ANFANG, TAG),
                viele(Tagebuch.EINTRAEGE_HOECHSTENS)));
    }

    @Test
    void dieNeuestenEintraegeBleibenDrin() {
        List<Tagebuch.Eintrag> e = viele(Tagebuch.EINTRAEGE_HOECHSTENS);
        List<String> seiten = Tagebuch.seiten("Kim", "Lindenau", Tagebuch.Stand.LEER, alleFrei(), e);
        assertEquals(Tagebuch.SEITEN_HOECHSTENS, seiten.size());
        String letzte = seiten.getLast().replace("\n", " ");
        assertTrue(letzte.contains("Eintrag " + (e.size() - 1) + ":"), letzte);
        assertTrue(seiten.getFirst().startsWith("Tagebuch"));
        assertFalse(String.join(" ", seiten).replace("\n", " ").contains("Eintrag 0:"));
    }

    @Test
    void jedesKapitelHatEineEigeneSeite() {
        List<String> seiten = Tagebuch.seiten("Kim", "Lindenau", Tagebuch.Stand.LEER, alleFrei(), List.of());
        for (Kapitel k : Kapitel.values()) {
            String text = k.text().replace("{stadt}", "Sonnenblumenhausen");
            List<String> zeilen = new ArrayList<>(Tagebuch.umbrechen("✿ " + k.titel()));
            zeilen.add(Tagebuch.datum(LocalDate.of(2026, 9, 30)));
            zeilen.add("");
            zeilen.addAll(Tagebuch.umbrechen(text));
            assertTrue(zeilen.size() <= Tagebuch.SEITE_ZEILEN, k + " passt nicht auf eine Seite: " + zeilen.size());
            assertTrue(String.join("\n", zeilen).length() <= Tagebuch.SEITE_ZEICHEN, k + " ist zu lang");
            assertTrue(seiten.stream().anyMatch(s -> s.startsWith("✿ " + k.titel().split(" ")[0])), k.titel());
        }
        // Alles aufgeschlagen: keine Seite „Noch verschlossen“
        assertFalse(seiten.stream().anyMatch(s -> s.startsWith("Noch verschlossen")));
    }

    @Test
    void verschlosseneKapitelSagenWasFehlt() {
        Tagebuch.Stand s = new Tagebuch.Stand(7, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0);
        List<String> seiten = Tagebuch.seiten("Kim", "Lindenau", s, Map.of(Kapitel.ANFANG, TAG), List.of());
        String alles = String.join("\n", seiten);
        assertTrue(alles.contains("○ Angelglück 7/10"), alles);
        assertTrue(alles.contains("Noch verschlossen"));
        assertTrue(alles.replace("\n", " ").contains("Fange zehn verschiedene Fische."));
    }

    @Test
    void kapitelSchlagenSichAuf() {
        Tagebuch.Stand s = new Tagebuch.Stand(10, 9, 99, 3, 0, 4, 5, 1, 2, 5, 19);
        List<Kapitel> neu = Tagebuch.neueKapitel(s, Map.of(Kapitel.ANFANG, TAG));
        assertEquals(List.of(Kapitel.ANGELGLUECK, Kapitel.NACHBARSCHAFT, Kapitel.GASTGEBER, Kapitel.WOLKEN,
                Kapitel.BRIEFE), neu);
        Map<Kapitel, LocalDate> frei = new EnumMap<>(Kapitel.class);
        frei.put(Kapitel.ANFANG, TAG);
        neu.forEach(k -> frei.put(k, TAG));
        assertTrue(Tagebuch.neueKapitel(s, frei).isEmpty(), "schon aufgeschlagene Kapitel kommen nicht noch einmal");
        Tagebuch.Stand mehr = new Tagebuch.Stand(10, 10, 100, 3, 1, 5, 5, 1, 3, 5, 20);
        assertEquals(List.of(Kapitel.KRABBELKUNDE, Kapitel.GROSSER_FANG, Kapitel.BESTE_FREUNDE, Kapitel.ZUHAUSE,
                Kapitel.FESTTAGE, Kapitel.EINGERICHTET), Tagebuch.neueKapitel(mehr, frei));
    }

    @Test
    void fortschritt() {
        Tagebuch.Stand s = new Tagebuch.Stand(7, 12, 80, 0, 0, 0, 0, 0, 0, 0, 0);
        assertEquals("7/10", Kapitel.ANGELGLUECK.fortschritt(s));
        assertEquals("10/10", Kapitel.KRABBELKUNDE.fortschritt(s));
        assertEquals("", Kapitel.GROSSER_FANG.fortschritt(s));
        assertEquals("", Kapitel.WOLKEN.fortschritt(s));
        assertTrue(Kapitel.ANFANG.erfuellt(Tagebuch.Stand.LEER));
    }

    @Test
    void eintraegeImSpielstand() {
        Tagebuch.Eintrag e = new Tagebuch.Eintrag(TAG, "Mira | Bo und ich sind jetzt befreundet.");
        assertEquals(e, Tagebuch.Eintrag.von(e.zeile()).orElseThrow());
        assertTrue(Tagebuch.Eintrag.von("kaputt").isEmpty());
        assertTrue(Tagebuch.Eintrag.von("2026-13-01|zu spät").isEmpty());
        assertTrue(Tagebuch.Eintrag.von("2026-01-01|").isEmpty());
        assertEquals("2026-09-30|Zwei Zeilen", new Tagebuch.Eintrag(TAG, "Zwei\nZeilen").zeile());
    }

    @Test
    void spielstandMerktSichDieNeuesten() {
        Spielstand s = new Spielstand(UUID.randomUUID(), "Kim");
        for (int i = 0; i < 12; i++) s.tagebuch(new Tagebuch.Eintrag(TAG, "Nummer " + i).zeile(), 10);
        s.tagebuch("  ", 10);
        assertEquals(10, s.tagebuch().size());
        assertTrue(s.tagebuch().getFirst().endsWith("Nummer 2"));
        s.notiz(TagebuchService.KAPITEL + Kapitel.ANGELGLUECK.id(), "2026-09-30");
        s.notiz(Erlebnis.BRIEF.zaehler(), "3");
        s.notiz(TagebuchService.ERHALTEN, "2026-09-01");
        Spielstand geladen = Spielstand.from(s.uuid(), s.toYaml());
        assertEquals(s.tagebuch(), geladen.tagebuch());
        assertEquals(3, geladen.notizZahl(Erlebnis.BRIEF.zaehler()));
        assertEquals(Map.of(Kapitel.ANGELGLUECK, TAG), TagebuchService.frei(geladen));
        assertEquals("2026-09-01", geladen.notiz(TagebuchService.ERHALTEN));
    }

    @Test
    void umbrechen() {
        assertEquals(List.of("Heute war ein", "schöner Tag."), Tagebuch.umbrechen("Heute war ein schöner Tag."));
        assertEquals(List.of("Donaudampfschifffah", "rt"), Tagebuch.umbrechen("Donaudampfschifffahrt"));
        assertEquals(List.of(""), Tagebuch.umbrechen("   "));
    }

    @Test
    void texteSindNeutralUndVollstaendig() {
        for (Kapitel k : Kapitel.values()) {
            for (String t : List.of(k.titel(), k.text(), k.bedingung())) {
                assertFalse(t.matches("(?s).*\\bLieb(e|er)\\b.*"), k + ": " + t);
            }
            assertFalse(k.titel().isBlank());
            assertFalse(k.text().isBlank());
            assertTrue(k == Kapitel.ANFANG || !k.bedingung().isBlank(), k + " braucht eine Bedingung");
        }
        assertEquals("30. September 2026", Tagebuch.datum(TAG));
    }
}
