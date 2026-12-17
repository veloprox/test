package dev.pfotenhain.musik;

import dev.pfotenhain.klang.Klang;
import dev.pfotenhain.klang.SoundCatalog;
import dev.pfotenhain.musik.Musikablauf.Schritt;
import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static dev.pfotenhain.musik.Musikablauf.Schritt.spiele;
import static dev.pfotenhain.musik.Musikablauf.Schritt.stoppe;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Weiche Musikwechsel: Stückende, Taktgrenze mit Ausklang, Glocke, Weltwechsel. */
class MusikablaufTest {

    static final Path SOUNDS = Path.of("..", "resourcepack", "assets", "pfotenhain", "sounds");

    /** Ein kleiner Katalog: Takte alle 2 s, Schlusstakt bei 58 s (bzw. 38 s). */
    static final class Fake implements Musikablauf.Katalog {
        final Map<String, Long> dauer = new HashMap<>();
        final Map<String, int[]> takte = new HashMap<>();
        final Map<String, Long> weiter = new HashMap<>();

        Fake stueck(String id, long ms, boolean mitTakt, boolean mitAusklang) {
            dauer.put("musik." + id, ms);
            if (mitTakt) {
                int n = (int) (ms / 2000);
                int[] t = new int[n];
                for (int i = 0; i < n; i++) t[i] = i * 2000;
                takte.put("musik." + id, t);
            }
            if (mitAusklang) {
                dauer.put("ausklang." + id, 4000L);
                weiter.put("ausklang." + id, 3000L);
            }
            return this;
        }

        @Override
        public long dauerMs(String klang) {
            return dauer.getOrDefault(klang, 0L);
        }

        @Override
        public int[] takteMs(String klang) {
            return takte.getOrDefault(klang, new int[0]);
        }

        @Override
        public long weiterMs(String klang) {
            return weiter.getOrDefault(klang, 0L);
        }

        @Override
        public boolean gibt(String klang) {
            return dauer.containsKey(klang);
        }
    }

    static Musikablauf ablauf() {
        Fake k = new Fake()
                .stueck("stunde_08", 60_000, true, true)
                .stueck("stunde_09", 60_000, true, true)
                .stueck("regen_tag", 60_000, true, true)
                .stueck("laden", 40_000, true, true)
                .stueck("ohne_takt", 30_000, false, false);
        k.dauer.put(Musikablauf.GLOCKE, 3000L);
        Musikablauf a = new Musikablauf(k);
        a.einstellen(2500, true);
        return a;
    }

    @Test
    void ersterStartSofort() {
        Musikablauf a = ablauf();
        assertTrue(a.faellig(0));
        assertEquals(List.of(spiele("musik.stunde_08")), a.weiter(0, "stunde_08"));
        assertEquals("stunde_08", a.laeuft());
        assertFalse(a.faellig(10_000));
        assertEquals(List.of(), a.weiter(10_000, "stunde_08"));
    }

    @Test
    void stundenwechselWartetAufsEndeDannGlocke() {
        Musikablauf a = ablauf();
        a.weiter(0, "stunde_08");
        // neue Stunde: kein Schnitt, das Stück spielt zu Ende
        assertEquals(List.of(), a.weiter(10_000, "stunde_09"));
        assertFalse(a.schnittGeplant());
        assertEquals(List.of(), a.weiter(60_000, "stunde_09")); // Pause nach dem Stück
        assertFalse(a.faellig(62_499));
        assertTrue(a.faellig(62_500));
        assertEquals(List.of(spiele(Musikablauf.GLOCKE)), a.weiter(62_500, "stunde_09"));
        assertEquals("jingle", a.laeuft());
        assertEquals(List.of(), a.weiter(65_999, "stunde_09"));
        assertEquals(List.of(spiele("musik.stunde_09")), a.weiter(66_000, "stunde_09"));
    }

    @Test
    void ohneGlockeGehtEsDirektWeiter() {
        Musikablauf a = ablauf();
        a.einstellen(2500, false);
        a.weiter(0, "stunde_08");
        assertEquals(List.of(spiele("musik.stunde_09")), a.weiter(62_500, "stunde_09"));
    }

    @Test
    void gleichesStueckBeginntNachDerPauseVonVorn() {
        Musikablauf a = ablauf();
        a.weiter(0, "laden");
        assertEquals(List.of(), a.weiter(41_000, "laden"));
        assertEquals(List.of(spiele("musik.laden")), a.weiter(42_500, "laden"));
    }

    @Test
    void ortWechseltAufDerNaechstenTaktgrenzeMitAusklang() {
        Musikablauf a = ablauf();
        a.weiter(0, "stunde_08");
        assertEquals(List.of(), a.weiter(5_000, "laden"));
        assertTrue(a.schnittGeplant());
        // Taktgrenze bei 6 s: geschnitten wird im letzten Tick davor
        assertFalse(a.faellig(5_949));
        assertTrue(a.faellig(5_950));
        assertEquals(List.of(), a.weiter(5_900, "laden"));
        assertEquals(List.of(stoppe("musik.stunde_08"), spiele("ausklang.stunde_08")), a.weiter(5_950, "laden"));
        assertNull(a.laeuft());
        // das neue Stück erst, wenn der Schlussakkord leise ist
        assertEquals(List.of(), a.weiter(8_949, "laden"));
        assertEquals(List.of(spiele("musik.laden")), a.weiter(8_950, "laden"));
    }

    @Test
    void knappVorDerTaktgrenzeNimmtDieNaechste() {
        Musikablauf a = ablauf();
        a.weiter(0, "stunde_08");
        a.weiter(5_950, "laden"); // nur noch 50 ms bis 6 s: zu knapp
        assertFalse(a.faellig(7_900));
        assertTrue(a.faellig(7_950));
    }

    @Test
    void werVorDerTaktgrenzeUmkehrtHoertKeinenWechsel() {
        Musikablauf a = ablauf();
        a.weiter(0, "stunde_08");
        a.weiter(5_000, "laden");
        assertTrue(a.schnittGeplant());
        assertEquals(List.of(), a.weiter(5_500, "stunde_08"));
        assertFalse(a.schnittGeplant());
        assertEquals(List.of(), a.weiter(5_950, "stunde_08"));
        assertEquals("stunde_08", a.laeuft());
    }

    @Test
    void vorDemSchlusstaktKlingtDasStueckVonSelbstAus() {
        Musikablauf a = ablauf();
        a.weiter(0, "stunde_08");
        // nächste Grenze wäre der Schlusstakt (58 s): kein Schnitt
        assertEquals(List.of(), a.weiter(56_500, "laden"));
        assertFalse(a.schnittGeplant());
        assertEquals(List.of(), a.weiter(60_000, "laden"));
        assertEquals(List.of(spiele("musik.laden")), a.weiter(62_500, "laden")); // keine Glocke
    }

    @Test
    void ohneTaktrasterSofortUndOhneAusklang() {
        Musikablauf a = ablauf();
        a.weiter(0, "ohne_takt");
        assertEquals(List.of(stoppe("musik.ohne_takt")), a.weiter(1_000, "stunde_08"));
        assertEquals(List.of(), a.weiter(1_499, "stunde_08"));
        assertEquals(List.of(spiele("musik.stunde_08")), a.weiter(1_500, "stunde_08"));
    }

    @Test
    void hintergrundZuHintergrundWartetAufsEnde() {
        Musikablauf a = ablauf();
        a.weiter(0, "regen_tag");
        assertEquals(List.of(), a.weiter(20_000, "stunde_08")); // Regen hört auf
        assertFalse(a.schnittGeplant());
        assertEquals(List.of(spiele("musik.stunde_08")), a.weiter(62_500, "stunde_08"));
    }

    @Test
    void erzwingenWechseltSofortMitAusklangUndZurueck() {
        Musikablauf a = ablauf();
        a.weiter(0, "stunde_08");
        a.erzwingen("laden", false, 3_000);
        assertTrue(a.faellig(3_000));
        assertEquals(List.of(stoppe("musik.stunde_08"), spiele("ausklang.stunde_08")), a.weiter(3_000, "stunde_08"));
        assertEquals(List.of(spiele("musik.laden")), a.weiter(6_000, "stunde_08"));
        // erzwungen bleibt erzwungen, auch über das Stückende hinaus
        assertEquals(List.of(spiele("musik.laden")), a.weiter(48_500, "stunde_08"));
        a.erzwingen(null, false, 50_000);
        assertEquals(List.of(stoppe("musik.laden"), spiele("ausklang.laden")), a.weiter(50_000, "stunde_08"));
        assertEquals(List.of(spiele("musik.stunde_08")), a.weiter(53_000, "stunde_08"));
    }

    @Test
    void einmalDannWiederAutomatik() {
        Musikablauf a = ablauf();
        a.weiter(0, "stunde_08");
        a.erzwingen("laden", true, 1_000);
        a.weiter(1_000, "stunde_08");
        assertEquals(List.of(spiele("musik.laden")), a.weiter(4_000, "stunde_08"));
        assertEquals("laden", a.erzwungen());
        assertEquals(List.of(), a.weiter(44_000, "stunde_08"));
        assertNull(a.erzwungen());
        assertEquals(List.of(spiele("musik.stunde_08")), a.weiter(46_500, "stunde_08"));
    }

    @Test
    void zweiterAusklangStopptDenAlten() {
        Musikablauf a = ablauf();
        a.weiter(0, "stunde_08");
        a.erzwingen("laden", false, 1_000);
        a.weiter(1_000, "stunde_08");
        a.weiter(4_000, "stunde_08"); // laden beginnt, der alte Akkord klingt noch bis 5 s
        a.erzwingen(null, false, 4_500);
        assertEquals(List.of(stoppe("musik.laden"), stoppe("ausklang.stunde_08"), spiele("ausklang.laden")),
                a.weiter(4_500, "stunde_08"));
    }

    @Test
    void anhaltenStopptStueckGlockeUndAusklang() {
        Musikablauf a = ablauf();
        a.weiter(0, "stunde_08");
        a.weiter(5_000, "laden");
        a.weiter(5_950, "laden");
        assertEquals(List.of(stoppe("ausklang.stunde_08")), a.anhalten());
        assertEquals(List.of(), a.anhalten());
        assertTrue(a.faellig(6_000)); // wieder an: sofort
        assertEquals(List.of(spiele("musik.laden")), a.weiter(6_000, "laden"));

        Musikablauf b = ablauf();
        b.weiter(0, "stunde_08");
        b.weiter(62_500, "stunde_09"); // Glocke
        assertEquals(List.of(stoppe(Musikablauf.GLOCKE)), b.anhalten());
    }

    @Test
    void weltwechselBeginntKurzDanachNeu() {
        Musikablauf a = ablauf();
        a.weiter(0, "stunde_08");
        assertEquals(List.of(stoppe("musik.stunde_08")), a.weltwechsel(10_000));
        assertEquals(List.of(), a.weiter(10_500, "stunde_08"));
        assertEquals(List.of(spiele("musik.stunde_08")), a.weiter(11_000, "stunde_08"));
    }

    @Test
    void eineReiheSpieltIhreStueckeNacheinander() {
        Fake k = new Fake().stueck("club_a", 20_000, true, true).stueck("club_b", 20_000, true, true)
                .stueck("stunde_08", 60_000, true, true);
        Musikablauf a = new Musikablauf(k, id -> id.equals("club") ? List.of("club_a", "club_b") : List.of());
        a.einstellen(2500, true);
        assertEquals(List.of(spiele("musik.club_a")), a.weiter(0, "club"));
        assertEquals(List.of(), a.weiter(10_000, "club")); // passt zur Reihe: kein Wechsel
        assertFalse(a.schnittGeplant());
        assertEquals(List.of(spiele("musik.club_b")), a.weiter(22_500, "club"));
        assertEquals(List.of(spiele("musik.club_a")), a.weiter(45_000, "club"));
        // raus aus dem Club: Wechsel auf der nächsten Taktgrenze
        assertEquals(List.of(), a.weiter(46_000, "stunde_08"));
        assertTrue(a.schnittGeplant());
        assertTrue(a.passt("club", "club_b"));
        assertFalse(a.passt("club", "stunde_08"));
    }

    @Test
    void naechsterTaktLaesstDenSchlusstaktAus() {
        int[] t = {0, 1000, 2000, 3000};
        assertEquals(1000, Musikablauf.naechsterTakt(0, t));
        assertEquals(2000, Musikablauf.naechsterTakt(950, t));
        assertEquals(2000, Musikablauf.naechsterTakt(1850, t));
        assertEquals(-1, Musikablauf.naechsterTakt(1950, t)); // danach nur noch der Schlusstakt
        assertEquals(-1, Musikablauf.naechsterTakt(0, new int[]{0, 1000}));
    }

    @Test
    void hintergrundmusik() {
        assertTrue(Musikablauf.hintergrund("stunde_23"));
        assertTrue(Musikablauf.hintergrund("regen_nacht"));
        assertTrue(Musikablauf.hintergrund("ankunft"));
        assertFalse(Musikablauf.hintergrund("laden"));
        assertFalse(Musikablauf.hintergrund("wolkeninsel"));
        assertFalse(Musikablauf.hintergrund(null));
    }

    /** Jedes Stück im Paket hat ein Taktraster und einen Ausklang, der zum Stück passt. */
    @Test
    void jedesStueckHatTaktrasterUndAusklang() throws Exception {
        SoundCatalog c;
        try (InputStream in = MusikablaufTest.class.getResourceAsStream("/klang-manifest.json")) {
            c = SoundCatalog.load(in);
        }
        assertFalse(c.musicIds().isEmpty());
        for (String id : c.musicIds()) {
            Klang m = c.get("musik." + id);
            int[] t = m.takteMs();
            assertTrue(t.length >= 8, id + ": Taktraster fehlt (python3 -m tools.music.ausklang)");
            assertEquals(0, t[0], id);
            for (int i = 1; i < t.length; i++) assertTrue(t[i] > t[i - 1], id + " Takt " + i);
            assertTrue(t[t.length - 1] < m.durationMs(), id + ": Schlusstakt nach dem Ende");
            assertTrue(c.has("ausklang." + id), id + ": Ausklang fehlt");
            Klang a = c.get("ausklang." + id);
            assertEquals("music", a.category(), id);
            assertFalse(a.stream(), id + ": Ausklang wird nicht gestreamt");
            assertTrue(a.durationMs() >= 1500 && a.durationMs() <= 8000, id + ": Ausklang " + a.durationMs() + " ms");
            assertTrue(a.weiterMs() >= 1000 && a.weiterMs() <= a.durationMs(), id + ": weiter_ms " + a.weiterMs());
            assertTrue(Files.isRegularFile(SOUNDS.resolve(a.file() + ".ogg")), a.file());
        }
    }

    /** Die Reihe "club" sind die Disco-Stücke aus dem Paket. Wer den Club verlässt, wechselt auf der Taktgrenze. */
    @Test
    void dieClubReiheKommtAusDemPaket() throws Exception {
        SoundCatalog c;
        try (InputStream in = MusikablaufTest.class.getResourceAsStream("/klang-manifest.json")) {
            c = SoundCatalog.load(in);
        }
        List<String> club = MusicDirector.reihe("club", c.musicIds());
        assertEquals(List.of("club_glitzerkugel", "club_mondscheintanz", "club_sternenfunk"), club);
        for (String id : club) {
            Klang m = c.get("musik." + id);
            assertEquals("music", m.category(), id);
            assertTrue(m.durationMs() > 90_000, id + ": " + m.durationMs() + " ms");
            assertFalse(Musikablauf.hintergrund(id), id);
        }
        assertEquals(List.of(), MusicDirector.reihe("stunde_", c.musicIds()));
        assertEquals(List.of(), MusicDirector.reihe(null, c.musicIds()));
    }
}
