package dev.pfotenhain.club;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.pfotenhain.sprache.Sprache;
import org.junit.jupiter.api.Test;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static java.time.DayOfWeek.FRIDAY;
import static java.time.DayOfWeek.MONDAY;
import static java.time.DayOfWeek.SATURDAY;
import static java.time.DayOfWeek.WEDNESDAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Öffnungszeiten, Schilder und Takt-Licht des Sternenkellers (ohne Server). */
class ClubTest {

    private static final Path RES = Path.of("src", "main", "resources");
    /** Ein Freitag. */
    private static final LocalDate FR = LocalDate.of(2026, 12, 18);

    private static LocalDateTime fr(int tage, int stunde, int minute) {
        return FR.plusDays(tage).atTime(stunde, minute);
    }

    @Test
    void derAbendGehtUeberMitternacht() {
        Clubzeiten z = Clubzeiten.STANDARD;
        assertEquals(FRIDAY, FR.getDayOfWeek());
        assertFalse(z.offen(fr(0, 19, 59)));
        assertEquals(Optional.of(FR), z.abend(fr(0, 20, 0)));
        assertEquals(Optional.of(FR), z.abend(fr(1, 1, 59)), "Samstag früh gehört noch zum Freitagabend");
        assertFalse(z.offen(fr(1, 2, 0)));
        assertFalse(z.offen(fr(1, 12, 0)));
        assertEquals(Optional.of(FR.plusDays(1)), z.abend(fr(1, 23, 0)));
        assertEquals(Optional.of(FR.plusDays(1)), z.abend(fr(2, 0, 30)), "Sonntag früh gehört zum Samstagabend");
        assertFalse(z.offen(fr(2, 20, 0)), "sonntags ist zu");
        assertFalse(z.offen(fr(-1, 23, 0)), "donnerstags ist zu");
        assertEquals(Optional.of(fr(1, 2, 0)), z.schluss(fr(0, 21, 15)));
        assertEquals(Optional.empty(), z.schluss(fr(0, 12, 0)));

        assertEquals(Optional.of(fr(0, 20, 0)), z.naechsteOeffnung(fr(-1, 12, 0)));
        assertEquals(Optional.of(fr(1, 20, 0)), z.naechsteOeffnung(fr(0, 20, 0)), "während des Abends: der nächste");
        assertEquals(Optional.of(fr(1, 20, 0)), z.naechsteOeffnung(fr(1, 3, 0)));
        assertEquals(Optional.of(fr(7, 20, 0)), z.naechsteOeffnung(fr(2, 3, 0)), "nach Samstag erst wieder Freitag");
    }

    @Test
    void einAbendOhneMitternachtUndOhneTage() {
        Clubzeiten z = new Clubzeiten(EnumSet.of(MONDAY), 18, 23);
        LocalDateTime mo = fr(3, 0, 0);
        assertEquals(MONDAY, mo.getDayOfWeek());
        assertFalse(z.offen(mo.withHour(17)));
        assertTrue(z.offen(mo.withHour(18)));
        assertTrue(z.offen(mo.withHour(22).withMinute(59)));
        assertFalse(z.offen(mo.withHour(23)));
        assertFalse(z.offen(mo.plusDays(1).withHour(1)));

        Clubzeiten nie = new Clubzeiten(Set.of(), 20, 2);
        assertFalse(nie.offen(fr(0, 21, 0)));
        assertEquals(Optional.empty(), nie.naechsteOeffnung(fr(0, 12, 0)));
        assertEquals(List.of("", "Geschlossen", "", ""), nie.schild(fr(0, 12, 0), false, null, true));
    }

    @Test
    void zeitenAusDerConfig() {
        List<String> probleme = new ArrayList<>();
        Clubzeiten z = Clubzeiten.aus(List.of("Freitag", "saturday", "Partytag"), 21, 24, probleme);
        assertEquals(EnumSet.of(FRIDAY, SATURDAY), z.tage());
        assertEquals(21, z.von());
        assertEquals(0, z.bis(), "24 Uhr ist Mitternacht");
        assertEquals(1, probleme.size(), probleme.toString());
        assertTrue(z.offen(fr(0, 23, 59)));
        assertFalse(z.offen(fr(1, 0, 0)));

        probleme.clear();
        Clubzeiten falsch = Clubzeiten.aus(List.of(), 25, -1, probleme);
        assertEquals(Clubzeiten.STANDARD, falsch);
        assertEquals(2, probleme.size(), probleme.toString());
    }

    @Test
    void texteAufDeutsch() {
        Clubzeiten z = Clubzeiten.STANDARD;
        assertEquals("freitags und samstags von 20 bis 2 Uhr", z.text(0));
        assertEquals("Fr und Sa", z.tageKurz());
        assertEquals("Mi bis Sa", new Clubzeiten(EnumSet.range(WEDNESDAY, SATURDAY), 20, 2).tageKurz());
        assertEquals("jeden Abend", new Clubzeiten(EnumSet.allOf(DayOfWeek.class), 20, 2).tageKurz());
        assertEquals("4 Abende", new Clubzeiten(EnumSet.of(MONDAY, WEDNESDAY, FRIDAY, DayOfWeek.SUNDAY), 20, 2)
                .tageKurz());
        assertEquals("heute ab 20 Uhr", Clubzeiten.wann(fr(0, 9, 0), fr(0, 20, 0)));
        assertEquals("morgen ab 20 Uhr", Clubzeiten.wann(fr(0, 21, 0), fr(1, 20, 0)));
        assertEquals("am Freitag ab 20 Uhr", Clubzeiten.wann(fr(2, 3, 0), fr(7, 20, 0)));
        assertEquals("23:30 Uhr", Clubzeiten.uhr(23, 30));

        assertEquals(List.of("Offen!", "bis 2 Uhr", "Lux legt auf", ""), z.schild(fr(0, 21, 0), true, fr(1, 2, 0), true));
        assertEquals(List.of("Heute", "ab 20 Uhr", "geöffnet", ""), z.schild(fr(0, 9, 0), false, null, true));
        assertEquals(List.of("Geöffnet", "Fr und Sa", "20 bis 2 Uhr", ""), z.schild(fr(-1, 9, 0), false, null, true));
        assertEquals(List.of("", "Geschlossen", "", ""), z.schild(fr(0, 9, 0), false, null, false));
        assertEquals(List.of("Sternenkeller", "heute Abend", "ab 20 Uhr", ""), z.aushang(fr(0, 9, 0), false, null, true));
    }

    /** Wer woanders wohnt, liest die Zeiten so, wie sie auf der eigenen Uhr stehen. */
    @Test
    void zeitenAufDerEigenenUhr() {
        Clubzeiten z = Clubzeiten.STANDARD;
        assertEquals("freitags und samstags von 11 bis 17 Uhr", z.text(-9 * 60), "Los Angeles");
        assertEquals("samstags und sonntags von 4 bis 10 Uhr", z.text(8 * 60), "Tokio");
        assertEquals("samstags und sonntags von 0:30 bis 6:30 Uhr", z.text(4 * 60 + 30), "Kalkutta");
        Clubzeiten immer = new Clubzeiten(EnumSet.allOf(DayOfWeek.class), 20, 2);
        assertEquals("jeden Abend von 20 bis 2 Uhr", immer.text(0));
        assertEquals("jeden Tag von 11 bis 17 Uhr", immer.text(-9 * 60));
        assertEquals("gerade gar nicht", new Clubzeiten(Set.of(), 20, 2).text(60));
    }

    /** Jede Zeile auf Schild und Aushang passt aufs Schild (15 Zeichen), auf Deutsch und auf Englisch. */
    @Test
    void schilderPassenAufDeutschUndEnglisch() throws Exception {
        pruefeSchilder();
        try (Reader r = Files.newBufferedReader(RES.resolve("sprache/en.yml"), StandardCharsets.UTF_8)) {
            Sprache.setzen(Sprache.Code.EN, Sprache.tabelle(r));
        }
        try {
            Clubzeiten z = Clubzeiten.STANDARD;
            assertEquals("Fridays and Saturdays from 8 PM to 2 AM", z.text(0));
            assertEquals("Fri and Sat", z.tageKurz());
            assertEquals("tomorrow from 8 PM", Clubzeiten.wann(fr(0, 21, 0), fr(1, 20, 0)));
            assertEquals(List.of("Open!", "until 2 AM", "Lux is playing", ""),
                    z.schild(fr(0, 21, 0), true, fr(1, 2, 0), true));
            pruefeSchilder();
        } finally {
            Sprache.setzen(Sprache.Code.DE, Map.of());
        }
    }

    private static void pruefeSchilder() {
        List<Set<DayOfWeek>> tage = new ArrayList<>();
        for (int maske = 1; maske < 128; maske++) {
            Set<DayOfWeek> t = EnumSet.noneOf(DayOfWeek.class);
            for (DayOfWeek d : DayOfWeek.values()) {
                if ((maske & (1 << (d.getValue() - 1))) != 0) t.add(d);
            }
            tage.add(t);
        }
        int[][] zeiten = {{20, 2}, {18, 23}, {22, 4}, {0, 6}, {11, 13}};
        Set<String> gesehen = new HashSet<>();
        for (Set<DayOfWeek> t : tage) {
            for (int[] vb : zeiten) {
                Clubzeiten z = new Clubzeiten(t, vb[0], vb[1]);
                for (int stunde = 0; stunde < 24 * 8; stunde += 5) {
                    LocalDateTime jetzt = fr(0, 0, 0).plusHours(stunde).plusMinutes(stunde % 2 == 0 ? 0 : 30);
                    boolean offen = z.offen(jetzt);
                    LocalDateTime schluss = z.schluss(jetzt).orElse(null);
                    for (boolean aktiv : new boolean[]{true, false}) {
                        List<List<String>> schilder = List.of(z.schild(jetzt, offen, schluss, aktiv),
                                z.aushang(jetzt, offen, schluss, aktiv),
                                // ein Abend, der von Hand früher endet (/pfote club zu)
                                z.schild(jetzt, true, jetzt.withMinute(30), aktiv));
                        for (List<String> s : schilder) {
                            assertEquals(4, s.size(), s.toString());
                            for (String zeile : s) {
                                if (gesehen.add(zeile)) {
                                    assertTrue(zeile.length() <= 15, "zu lang fürs Schild: \"" + zeile + "\" in " + s);
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    /** Die Discokugel hängt als ItemDisplay im Club: Ihr Modell und ihre Textur liegen im Paket. */
    @Test
    void discokugelIstImPaket() throws Exception {
        Path assets = Path.of("..", "resourcepack", "assets");
        Path def = datei(assets, ClubService.KUGEL, "items", ".json");
        assertTrue(Files.exists(def), def + " fehlt (python3 -m tools.pack.build)");
        String modell = JsonParser.parseString(Files.readString(def)).getAsJsonObject().getAsJsonObject("model")
                .get("model").getAsString();
        Path m = datei(assets, modell, "models", ".json");
        assertTrue(Files.exists(m), m + " fehlt");
        JsonObject j = JsonParser.parseString(Files.readString(m)).getAsJsonObject();
        assertTrue(j.getAsJsonArray("elements").size() > 10, "die Kugel ist aus vielen Quadern gebaut");
        Path tex = datei(assets, j.getAsJsonObject("textures").get("0").getAsString(), "textures", ".png");
        assertTrue(Files.exists(tex), tex + " fehlt");
    }

    private static Path datei(Path assets, String id, String ordner, String endung) {
        String[] t = id.split(":", 2);
        return assets.resolve(t[0]).resolve(ordner).resolve(t[1] + endung);
    }

    @Test
    void schlaegeFolgenDenTakten() {
        int[] takte = {0, 2000, 4000, 6000};
        assertEquals(-1, Discolicht.schlag(-5, takte));
        assertEquals(0, Discolicht.schlag(0, takte));
        assertEquals(0, Discolicht.schlag(499, takte));
        assertEquals(1, Discolicht.schlag(500, takte));
        assertEquals(3, Discolicht.schlag(1999, takte));
        assertEquals(4, Discolicht.schlag(2000, takte));
        assertEquals(13, Discolicht.schlag(6500, takte), "nach dem letzten Takt geht es gleichmäßig weiter");
        assertEquals(5, Discolicht.schlag(2600, new int[]{0, 2000, 4400}), "ein längerer Takt hat längere Schläge");

        assertEquals(0, Discolicht.abstand(1000, takte));
        assertEquals(10, Discolicht.abstand(510, takte));
        assertEquals(10, Discolicht.abstand(990, takte));
        assertEquals(250, Discolicht.abstand(750, takte));
        assertEquals(Long.MAX_VALUE, Discolicht.abstand(-1, takte));
        // vor dem ersten Takt (Auftakt): kein negativer Abstand, der immer "im Takt" wäre
        assertEquals(100, Discolicht.abstand(200, new int[]{300, 2300, 4300}));
        assertTrue(Discolicht.schlag(200, new int[]{300, 2300, 4300}) < 0);

        // ohne Taktanfänge: 118 Schläge pro Minute
        assertEquals(0, Discolicht.schlag(500, null));
        assertEquals(2, Discolicht.schlag(1017, null));
        assertEquals(118, Discolicht.schlag(60_000, new int[0]));
        assertTrue(Discolicht.abstand(1017, null) <= 1);
    }

    @Test
    void tanzflaecheLeuchtetInAllenFarben() {
        int breite = 7;
        int tiefe = 7;
        Set<Integer> farben = new HashSet<>();
        Set<String> bilder = new HashSet<>();
        String vorher = "";
        int gleich = 0;
        for (long s = 0; s < Discolicht.SCHLAEGE_JE_MUSTER * Discolicht.MUSTER * 2L; s++) {
            int an = 0;
            StringBuilder bild = new StringBuilder();
            for (int x = 0; x < breite; x++) {
                for (int z = 0; z < tiefe; z++) {
                    int f = Discolicht.farbe(s, x, z, breite, tiefe);
                    assertTrue(f == Discolicht.AUS || f >= 0 && f < Discolicht.FARBEN.size(), "Farbe " + f);
                    if (f != Discolicht.AUS) {
                        an++;
                        farben.add(f);
                    }
                    bild.append((char) ('a' + f + 1));
                }
            }
            assertTrue(an > 0, "Schlag " + s + ": die Tanzfläche bleibt dunkel");
            bilder.add(bild.toString());
            if (bild.toString().equals(vorher)) gleich++;
            vorher = bild.toString();
        }
        assertEquals(Discolicht.FARBEN.size(), farben.size(), "jede Farbe kommt vor");
        assertEquals(0, gleich, "auf jedem Schlag ändert sich das Licht");
        assertTrue(bilder.size() >= 60, "fünf Muster mit vielen Bildern: nur " + bilder.size());
        assertEquals(Discolicht.FARBEN.size(), Discolicht.RGB.length);
        assertEquals(Discolicht.AUS, Discolicht.farbe(-1, 0, 0, breite, tiefe));
    }
}
