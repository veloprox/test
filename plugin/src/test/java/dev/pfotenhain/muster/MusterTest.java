package dev.pfotenhain.muster;

import org.bukkit.map.MapPalette;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.File;
import java.nio.file.Files;
import java.time.Duration;
import java.time.Instant;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Logger;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class MusterTest {

    private static final Instant T0 = Instant.parse("2026-12-10T12:00:00Z");
    private static final UUID ANNA = UUID.fromString("00000000-0000-0000-0000-00000000000a");
    private static final UUID BEN = UUID.fromString("00000000-0000-0000-0000-00000000000b");

    private static byte[] punkte(int farbe) {
        byte[] p = new byte[Muster.PUNKTE];
        p[0] = (byte) farbe;
        p[Muster.PUNKTE - 1] = (byte) farbe;
        return p;
    }

    private static Muster muster(int id, UUID wer, String name) {
        return new Muster(id, wer, "Anna", new Muster.Fassung(name, punkte(118), T0), T0);
    }

    @Test
    @SuppressWarnings({"deprecation", "removal"})
    void kartenfarbenSindGenauDieDesSpiels() {
        int deckend = 0;
        for (int b = 0; b < 256; b++) {
            java.awt.Color c;
            try {
                c = MapPalette.getColor((byte) b);
            } catch (RuntimeException e) {
                assertFalse(b != 0 && Kartenfarben.erlaubt(b), "Byte " + b + " kennt das Spiel nicht");
                continue;
            }
            if (c.getAlpha() < 255) {
                assertEquals(-1, Kartenfarben.rgb((byte) b), "Byte " + b + " ist durchsichtig");
                continue;
            }
            deckend++;
            assertEquals(c.getRGB() & 0xFFFFFF, Kartenfarben.rgb((byte) b), "Farbe von Byte " + b);
            assertEquals(b, MapPalette.matchColor(Kartenfarben.farbe((byte) b)) & 0xFF, "genau diese Farbe auf der Karte");
        }
        assertEquals(deckend, Kartenfarben.anzahl());
        assertTrue(Kartenfarben.anzahl() >= 61 * 4);
        assertTrue(Kartenfarben.erlaubt(0));
        assertFalse(Kartenfarben.erlaubt(1), "Grundfarbe 0 ist nur als Byte 0 erlaubt");
        assertFalse(Kartenfarben.erlaubt(255));
    }

    @Test
    void namenSindKurzUndHarmlos() {
        assertEquals(Optional.of("Kirschblüten am See"), Muster.name("  Kirschblüten   am\tSee "));
        assertEquals(Optional.of("Ö-Ü & ß (2)!"), Muster.name("Ö-Ü & ß (2)!"));
        assertEquals("x".repeat(24), Muster.name("x".repeat(24)).orElseThrow());
        assertTrue(Muster.name("x".repeat(25)).isEmpty());
        assertTrue(Muster.name("").isEmpty());
        assertTrue(Muster.name("   ").isEmpty());
        assertTrue(Muster.name(null).isEmpty());
        for (String boese : new String[]{"<script>", "a\"b", "§cRot", "a/b", "x;y", "a\u0000b", "{spieler}", "a\\b"}) {
            assertTrue(Muster.name(boese).isEmpty(), boese);
        }
    }

    @Test
    void punkteKommenAlsHexUndNurInKartenfarben() {
        byte[] p = punkte(118);
        String hex = Muster.hex(p);
        assertEquals(2 * Muster.PUNKTE, hex.length());
        assertArrayEquals(p, Muster.punkte(hex, Kartenfarben::erlaubt).orElseThrow());
        assertArrayEquals(p, Muster.punkte(hex.toUpperCase(), Kartenfarben::erlaubt).orElseThrow());
        assertTrue(Muster.punkte(hex.substring(2), Kartenfarben::erlaubt).isEmpty(), "zu kurz");
        assertTrue(Muster.punkte(hex + "00", Kartenfarben::erlaubt).isEmpty(), "zu lang");
        assertTrue(Muster.punkte("zz" + hex.substring(2), Kartenfarben::erlaubt).isEmpty(), "kein Hex");
        assertTrue(Muster.punkte("01" + hex.substring(2), Kartenfarben::erlaubt).isEmpty(), "durchsichtig nur als 00");
        assertTrue(Muster.punkte("ff" + hex.substring(2), Kartenfarben::erlaubt).isEmpty(), "keine Kartenfarbe");
        assertTrue(Muster.punkte(null, Kartenfarben::erlaubt).isEmpty());
        assertTrue(Muster.leer(new byte[Muster.PUNKTE]));
        assertFalse(Muster.leer(p));
    }

    @Test
    void jederMusterpunktWirdVierMalVierKartenpunkte() {
        assertEquals(0, Muster.musterpunkt(0, 0));
        assertEquals(0, Muster.musterpunkt(3, 3));
        assertEquals(1, Muster.musterpunkt(4, 0));
        assertEquals(Muster.N, Muster.musterpunkt(0, 4));
        assertEquals(Muster.PUNKTE - 1, Muster.musterpunkt(127, 127));
        int[] zaehler = new int[Muster.PUNKTE];
        for (int y = 0; y < 128; y++) for (int x = 0; x < 128; x++) zaehler[Muster.musterpunkt(x, y)]++;
        for (int z : zaehler) assertEquals(16, z);
    }

    @Test
    void imMusterbuchLandetNurGepruftes() {
        Muster m = muster(1, ANNA, "Blüten");
        assertEquals("Nur für dich", m.status());
        assertFalse(m.geteilt());
        assertTrue(m.kannTeilen());
        assertFalse(m.freigeben("Admin", T0), "nichts wartet");

        assertTrue(m.teilen(T0));
        assertTrue(m.wartet());
        assertFalse(m.kannTeilen(), "einmal warten reicht");
        assertFalse(m.teilen(T0));
        // Bearbeiten während der Prüfung ändert die wartende Fassung nicht
        m.bearbeiten("Blüten 2", punkte(4 * 20 + 2), T0.plusSeconds(60));
        assertEquals("Blüten", m.pruefung().orElseThrow().name());

        assertTrue(m.freigeben("Admin", T0.plusSeconds(120)));
        assertTrue(m.imBuch());
        assertFalse(m.wartet());
        Muster.Buch b = m.buch().orElseThrow();
        assertEquals("Blüten", b.fassung().name());
        assertArrayEquals(punkte(118), b.fassung().punkte());
        assertEquals("Admin", b.von());
        assertTrue(m.buchAelter(), "die eigene Fassung ist schon weiter");
        assertEquals("Im Musterbuch (ältere Fassung)", m.status());
        assertTrue(m.kannTeilen(), "die neue Fassung darf zur Prüfung");

        // Bearbeiten ändert das Buch nicht, erst eine neue Freigabe
        assertTrue(m.teilen(T0.plusSeconds(180)));
        assertEquals("Blüten", m.buch().orElseThrow().fassung().name());
        assertTrue(m.ablehnen());
        assertEquals("Blüten", m.buch().orElseThrow().fassung().name(), "abgelehnt: das Buch bleibt, wie es war");
        assertTrue(m.teilen(T0.plusSeconds(240)));
        assertTrue(m.freigeben("Admin", T0.plusSeconds(300)));
        assertEquals("Blüten 2", m.buch().orElseThrow().fassung().name());
        assertFalse(m.kannTeilen(), "genau diese Fassung steht schon im Buch");
        assertEquals("Im Musterbuch", m.status());

        assertTrue(m.nichtMehrTeilen());
        assertFalse(m.imBuch());
        assertTrue(m.buch().isPresent(), "Gedrucktes behält seine Fassung");
        assertFalse(m.nichtMehrTeilen());
        assertTrue(m.kannTeilen());
    }

    @Test
    void fassungenSindVorAenderungenGeschuetzt() {
        byte[] p = punkte(118);
        Muster.Fassung f = new Muster.Fassung("A", p, T0);
        p[5] = 42;
        assertEquals(0, f.punkt(5, 0));
        f.punkte()[0] = 0;
        assertEquals(118, f.punkt(0, 0) & 0xFF);
        assertTrue(f.gleich(new Muster.Fassung("A", punkte(118), T0.plusSeconds(9))));
        assertFalse(f.gleich(new Muster.Fassung("B", punkte(118), T0)));
    }

    @Test
    void codesSindLesbarEindeutigUndVerfallen() {
        Codes codes = new Codes(new Random(7), Duration.ofMinutes(60));
        Set<String> gesehen = new HashSet<>();
        Codes.Code letzter = null;
        for (int i = 0; i < 500; i++) {
            letzter = codes.neu(new UUID(1, i), "S" + i, Codes.NEU, T0);
            assertEquals(Codes.LAENGE, letzter.wert().length());
            assertTrue(letzter.wert().chars().allMatch(ch -> Codes.ZEICHEN.indexOf(ch) >= 0), letzter.wert());
            assertTrue(gesehen.add(letzter.wert()), "eindeutig");
        }
        for (char verwechselbar : "IO01".toCharArray()) assertEquals(-1, Codes.ZEICHEN.indexOf(verwechselbar));

        // Eingaben dürfen klein, mit Leerzeichen oder Strich sein
        String w = letzter.wert();
        assertTrue(codes.finden(w.toLowerCase(), T0).isPresent());
        assertTrue(codes.finden(w.substring(0, 3) + " - " + w.substring(3), T0).isPresent());
        assertTrue(codes.finden(w + "X", T0).isEmpty());
        assertTrue(codes.finden(w.substring(1), T0).isEmpty());
        assertTrue(codes.finden("<" + w + ">", T0).isEmpty());
        assertTrue(codes.finden("", T0).isEmpty());
        assertTrue(codes.finden(null, T0).isEmpty());

        // Ein neuer Code ersetzt den alten derselben Person
        Codes c = new Codes(new Random(1), Duration.ofMinutes(60));
        Codes.Code a1 = c.neu(ANNA, "Anna", Codes.NEU, T0);
        Codes.Code b1 = c.neu(BEN, "Ben", 4, T0);
        Codes.Code a2 = c.neu(ANNA, "Anna", 3, T0);
        assertTrue(c.finden(a1.wert(), T0).isEmpty());
        assertEquals(3, c.finden(a2.wert(), T0).orElseThrow().muster());
        assertTrue(c.finden(b1.wert(), T0).isPresent());

        // Verfallen, aber Gebrauch verlängert
        Instant spaeter = T0.plus(Duration.ofMinutes(50));
        c.verlaengern(a2, spaeter);
        assertTrue(c.finden(a2.wert(), T0.plus(Duration.ofMinutes(100))).isPresent());
        assertTrue(c.finden(b1.wert(), T0.plus(Duration.ofMinutes(60))).isEmpty(), "genau nach 60 Minuten vorbei");
        assertTrue(c.finden(a2.wert(), spaeter.plus(Duration.ofMinutes(60))).isEmpty());

        // Binden, Verwerfen, Prüf-Codes
        Codes.Code n = c.neu(BEN, "Ben", Codes.NEU, T0);
        Codes.Code gebunden = c.binden(n, 9, T0);
        assertEquals(9, c.finden(n.wert(), T0).orElseThrow().muster());
        assertEquals(gebunden, c.finden(n.wert(), T0).orElseThrow());
        Codes.Code admin = c.admin(BEN, "Ben", T0);
        assertEquals(Codes.LAENGE_ADMIN, admin.wert().length());
        assertTrue(admin.admin());
        c.verwerfen(9);
        assertTrue(c.finden(n.wert(), T0).isEmpty());
        assertTrue(c.finden(admin.wert(), T0).isPresent(), "Prüf-Code bleibt");
        assertTrue(c.finden(c.neu(BEN, "Ben", Codes.NEU, T0).wert(), T0).isPresent());
        assertTrue(c.finden(admin.wert(), T0).isPresent(), "ein Zeichen-Code ersetzt keinen Prüf-Code");
        c.aufraeumen(T0.plus(Duration.ofDays(1)));
        assertEquals(0, c.anzahl());
    }

    @Test
    void bremseZaehltImGleitendenFenster() {
        Bremse b = new Bremse(3, 1000);
        assertFalse(b.voll("ip", 0));
        b.zaehlen("ip", 0);
        b.zaehlen("ip", 100);
        assertFalse(b.voll("ip", 200));
        b.zaehlen("ip", 200);
        assertTrue(b.voll("ip", 300));
        assertFalse(b.voll("andere", 300));
        assertTrue(b.voll("ip", 999));
        assertFalse(b.voll("ip", 1000), "das erste Ereignis ist aus dem Fenster");
        Bremse z = new Bremse(2, 1000);
        assertFalse(z.zaehlenUndVoll("x", 0));
        assertFalse(z.zaehlenUndVoll("x", 1));
        assertTrue(z.zaehlenUndVoll("x", 2));
        z.aufraeumen(5000);
        assertFalse(z.voll("x", 5000));
    }

    @Test
    void ablageSchreibtJedesMusterInEineEigeneDatei(@TempDir File ordner) throws Exception {
        MusterAblage ablage = new MusterAblage(new File(ordner, "muster"), Logger.getLogger("test"));
        assertTrue(ablage.laden().isEmpty());
        assertEquals(1, ablage.naechste(Map.of()));

        Muster m = muster(7, ANNA, "Blüten: 2 & mehr!");
        m.karte = 12;
        m.teilen(T0);
        m.freigeben("Admin", T0.plusSeconds(5));
        m.buch.karte = 13;
        m.buch.drucke = 4;
        m.bearbeiten("Blüten neu", punkte(0), T0.plusSeconds(9));
        m.teilen(T0.plusSeconds(10));
        ablage.speichern(m);
        Muster n = muster(8, BEN, "Nur meins");
        ablage.speichern(n);
        ablage.zaehler(9);

        Map<Integer, Muster> geladen = ablage.laden();
        assertEquals(Set.of(7, 8), geladen.keySet());
        Muster g = geladen.get(7);
        assertEquals(ANNA, g.besitzer());
        assertEquals("Blüten neu", g.name());
        assertTrue(Muster.leer(g.aktuell().punkte()));
        assertEquals(12, g.karte());
        assertEquals("Blüten neu", g.pruefung().orElseThrow().name());
        Muster.Buch b = g.buch().orElseThrow();
        assertEquals("Blüten: 2 & mehr!", b.fassung().name());
        assertArrayEquals(punkte(118), b.fassung().punkte());
        assertEquals(13, b.karte());
        assertEquals(4, b.drucke());
        assertEquals("Admin", b.von());
        assertTrue(b.sichtbar());
        assertEquals(T0, g.erstellt());
        assertFalse(geladen.get(8).geteilt());
        assertEquals(-1, geladen.get(8).karte());
        assertEquals(9, ablage.naechste(geladen));

        // Kaputte oder fremde Dateien bleiben liegen und stören nicht
        Files.writeString(new File(ordner, "muster/9.yml").toPath(), "besitzer: kaputt\n");
        Files.writeString(new File(ordner, "muster/notiz.txt").toPath(), "hallo");
        assertEquals(Set.of(7, 8), ablage.laden().keySet());
        assertEquals(10, ablage.naechste(Map.of(9, n)), "nie unter einer vorhandenen Nummer");

        ablage.loeschen(8);
        assertEquals(Set.of(7), ablage.laden().keySet());
        assertNotEquals(0, new File(ordner, "muster/7.yml").length());
    }

    @Test
    void rahmenVersteckenUndZeigen() {
        // Karte eingesetzt, ohne zu schleichen: Rahmen verschwindet
        assertEquals(MusterRahmen.Schritt.VERSTECKEN, MusterRahmen.schritt(true, true, false, true));
        // geschlichen: Rahmen bleibt
        assertEquals(MusterRahmen.Schritt.NICHTS, MusterRahmen.schritt(true, true, false, false));
        // schon unsichtbar (etwa von Admins): nichts tun, auch beim Herausnehmen nicht
        assertEquals(MusterRahmen.Schritt.NICHTS, MusterRahmen.schritt(true, false, false, true));
        assertEquals(MusterRahmen.Schritt.NICHTS, MusterRahmen.schritt(false, false, false, false));
        // Karte heraus: von uns versteckter Rahmen kommt zurück
        assertEquals(MusterRahmen.Schritt.ZEIGEN, MusterRahmen.schritt(false, false, true, false));
        // anderer Gegenstand hinein (Einsetzen ohne Muster): ebenfalls zurück
        assertEquals(MusterRahmen.Schritt.ZEIGEN, MusterRahmen.schritt(false, false, true, false));
        // Karte steckt noch (Treffer ohne Herausfallen): bleibt versteckt
        assertEquals(MusterRahmen.Schritt.NICHTS, MusterRahmen.schritt(true, false, true, false));
    }
}
