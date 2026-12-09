package dev.pfotenhain.schatz;

import dev.pfotenhain.schatz.Schatz.Art;
import dev.pfotenhain.schatz.Schatz.Beute;
import dev.pfotenhain.schatz.Schatz.Temperatur;
import dev.pfotenhain.schatz.Schatz.Tendenz;
import dev.pfotenhain.stadt.StadtLayout;
import dev.pfotenhain.stadt.StadtLayout.Punkt;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SchatzTest {

    private static final List<String> FERNWEH = List.of("kofferstapel", "fernrohr", "weltkarte", "seekiste",
            "kompassteppich", "lampion");
    private static final List<String> KURIOS = List.of("papierkrone", "schokotaler", "drachenei", "glasperle");

    @Test
    void temperaturVonEiskaltBisGluehend() {
        assertEquals(Temperatur.GLUEHEND, Schatz.temperatur(0));
        assertEquals(Temperatur.GLUEHEND, Schatz.temperatur(1.5));
        assertEquals(Temperatur.GANZ_HEISS, Schatz.temperatur(2.9));
        assertEquals(Temperatur.HEISS, Schatz.temperatur(5));
        assertEquals(Temperatur.WARM, Schatz.temperatur(11));
        assertEquals(Temperatur.LAUWARM, Schatz.temperatur(19));
        assertEquals(Temperatur.KUEHL, Schatz.temperatur(31));
        assertEquals(Temperatur.KALT, Schatz.temperatur(47));
        assertEquals(Temperatur.EISKALT, Schatz.temperatur(48.5));
        assertEquals(Temperatur.EISKALT, Schatz.temperatur(500));
        // je näher, desto heißer: nie kälter beim Näherkommen
        Temperatur vorher = Temperatur.EISKALT;
        for (double d = 200; d >= 0; d -= 0.25) {
            Temperatur t = Schatz.temperatur(d);
            assertTrue(t.ordinal() >= vorher.ordinal(), "bei " + d);
            vorher = t;
        }
    }

    @Test
    void tendenzUndAnzeige() {
        assertEquals(Tendenz.WAERMER, Schatz.tendenz(10, 8));
        assertEquals(Tendenz.KAELTER, Schatz.tendenz(8, 10));
        assertEquals(Tendenz.GLEICH, Schatz.tendenz(8, 8.5));
        assertEquals("Lauwarm · es wird wärmer", Schatz.anzeige(Temperatur.LAUWARM, Tendenz.WAERMER));
        assertEquals("Heiß · es wird kälter", Schatz.anzeige(Temperatur.HEISS, Tendenz.KAELTER));
        assertEquals("Warm", Schatz.anzeige(Temperatur.WARM, Tendenz.GLEICH));
        assertEquals(Temperatur.GLUEHEND.text(), Schatz.anzeige(Temperatur.GLUEHEND, Tendenz.WAERMER));
        for (Temperatur t : Temperatur.values()) {
            assertTrue(t.text().length() <= 48, t.name());
            for (Tendenz d : Tendenz.values()) assertTrue(Schatz.anzeige(t, d).length() <= 48);
        }
    }

    @Test
    void karteUndStadtPassenZusammen() {
        assertEquals(0, Schatz.pixel(-Schatz.SICHT), 1e-9);
        assertEquals(Schatz.PIXEL, Schatz.pixel(Schatz.SICHT), 1e-9);
        assertEquals(64, Schatz.pixel(0), 1e-9);
        for (int px = 0; px < Schatz.PIXEL; px++) {
            int b = Schatz.block(px);
            assertTrue(Schatz.pixel(b) <= px + 1 && Schatz.pixel(b + 1) >= px, "Pixel " + px + " → Block " + b);
        }
        // Markierungen wie bei Minecraft: Mitte 0, Rand ±127/−128
        assertEquals(0, Schatz.marke(0));
        assertEquals(21, Schatz.marke(10.3));
        assertEquals(-20, Schatz.marke(-10.3));
        assertEquals(127, Schatz.marke(70));
        assertEquals(-128, Schatz.marke(-63));
        assertTrue(Schatz.aufKarte(0, 62.9));
        assertFalse(Schatz.aufKarte(63.5, 0));
    }

    @Test
    void richtungDesPfeils() {
        assertEquals(0, Schatz.richtung(0f));          // Süden
        assertEquals(4, Schatz.richtung(90f));         // Westen
        assertEquals(8, Schatz.richtung(180f));        // Norden
        assertEquals(12, Schatz.richtung(-90f));       // Osten
        assertEquals(0, Schatz.richtung(-5f));
        for (float yaw = -360; yaw <= 360; yaw += 7.5f) {
            int r = Schatz.richtung(yaw);
            assertTrue(r >= 0 && r <= 15, "yaw " + yaw);
        }
    }

    @Test
    void kreuzLiegtAufEbenerWieseOderAmStrand() {
        int strand = 0;
        int faelle = 0;
        for (long seed = 1; seed <= 12; seed++) {
            StadtLayout l = StadtLayout.erzeugen(seed * 7919L);
            List<Punkt> k = l.schatzstellen();
            assertTrue(k.size() > 200, "zu wenige Stellen: " + k.size());
            for (Punkt p : k) {
                StadtLayout.Feld f = l.feld(p.x(), p.z());
                assertTrue(f == StadtLayout.Feld.GRAS || f == StadtLayout.Feld.SAND, f + " bei " + p);
                assertEquals(-1, l.grundstueckBei(p.x(), p.z()), "auf einem Grundstück: " + p);
                assertTrue(StadtLayout.inStadt(p.x(), p.z()));
                if (f == StadtLayout.Feld.SAND) strand++;
            }
            Set<Punkt> gewaehlt = new HashSet<>();
            for (long w = 0; w < 30; w++) {
                Punkt p = Schatz.stelle(k, Schatz.mischen(seed, w)).orElseThrow();
                assertTrue(Schatz.sichtbar(p), "Kreuz am Rand: " + p);
                gewaehlt.add(p);
                faelle++;
            }
            assertTrue(gewaehlt.size() >= 25, "Kreuze wiederholen sich zu oft");
            assertEquals(Schatz.stelle(k, 42L), Schatz.stelle(k, 42L), "fest je Startwert");
        }
        assertTrue(strand > 0, "auch am Strand liegen Schätze");
        assertEquals(360, faelle);
        assertEquals(Optional.empty(), Schatz.stelle(List.of(), 1L));
    }

    @Test
    void ausweichenWennBebaut() {
        StadtLayout l = StadtLayout.erzeugen(31337L);
        Punkt alt = Schatz.stelle(l.schatzstellen(), 5L).orElseThrow();
        Set<Punkt> bebaut = new HashSet<>();
        for (int dz = -3; dz <= 3; dz++) {
            for (int dx = -3; dx <= 3; dx++) bebaut.add(new Punkt(alt.x() + dx, alt.z() + dz));
        }
        Optional<Punkt> neu = Schatz.ausweichen(l.schatzstellen(), alt, 16, p -> !bebaut.contains(p));
        assertTrue(neu.isPresent());
        assertFalse(bebaut.contains(neu.get()));
        assertTrue(neu.get().abstand(alt.x(), alt.z()) <= 16);
        assertEquals(Optional.empty(), Schatz.ausweichen(l.schatzstellen(), alt, 16, p -> false));
    }

    @Test
    void trefferRingsUmsKreuz() {
        assertTrue(Schatz.trifft(10, 10, 10, 10));
        assertTrue(Schatz.trifft(11, 9, 10, 10));
        assertFalse(Schatz.trifft(12, 10, 10, 10));
        assertFalse(Schatz.trifft(10, 8, 10, 10));
    }

    @Test
    void ersteTruheHatSicherEinMoebel() {
        for (long seed = 0; seed < 200; seed++) {
            Beute b = Schatz.beute(seed, FERNWEH, id -> false, KURIOS, Schatz.OHNE_MOEBEL_HOECHSTENS);
            assertEquals(Art.MOEBEL, b.art());
            assertTrue(FERNWEH.contains(b.id()));
        }
    }

    @Test
    void beuteVerteiltSichFair() {
        Map<Art, Integer> n = new EnumMap<>(Art.class);
        Set<String> moebel = new HashSet<>();
        for (long seed = 0; seed < 4000; seed++) {
            Beute b = Schatz.beute(Schatz.mischen(seed), FERNWEH, id -> id.equals("lampion"), KURIOS, 0);
            n.merge(b.art(), 1, Integer::sum);
            if (b.art() == Art.MOEBEL) {
                moebel.add(b.id());
                assertFalse(b.id().equals("lampion"), "nur fehlende Möbel");
            }
            if (b.art() == Art.EICHELN) {
                assertTrue(b.eicheln() >= Schatz.EICHELN_VON && b.eicheln() <= Schatz.EICHELN_BIS);
                assertEquals(0, b.eicheln() % 50);
            }
            if (b.art() == Art.KURIOS) assertTrue(KURIOS.contains(b.id()));
        }
        assertEquals(5, moebel.size(), "alle fehlenden Möbel kommen vor");
        assertTrue(Math.abs(n.get(Art.MOEBEL) - 1800) < 200, "Möbel: " + n);
        assertTrue(Math.abs(n.get(Art.EICHELN) - 1200) < 200, "Eicheln: " + n);
        assertTrue(Math.abs(n.get(Art.KURIOS) - 1000) < 200, "Fundstücke: " + n);
    }

    @Test
    void alleMoebelDa() {
        Map<Art, Integer> n = new EnumMap<>(Art.class);
        for (long seed = 0; seed < 2000; seed++) {
            Beute b = Schatz.beute(Schatz.mischen(seed, 3), FERNWEH, id -> true, KURIOS, 5);
            n.merge(b.art(), 1, Integer::sum);
        }
        assertTrue(n.get(Art.MOEBEL) < 400, "nur selten doppelt: " + n);
        assertTrue(n.get(Art.KURIOS) > n.get(Art.EICHELN), n.toString());
        // ohne Fundstücke und Möbel bleiben Eicheln
        assertEquals(Art.EICHELN, Schatz.beute(1, List.of(), id -> false, List.of(), 9).art());
    }

    @Test
    void beuteKurzUndZurueck() {
        for (Beute b : List.of(new Beute(Art.MOEBEL, "fernrohr", 0), new Beute(Art.KURIOS, "papierkrone", 0),
                new Beute(Art.EICHELN, "", 1250))) {
            assertEquals(Optional.of(b), Schatz.beute(b.kurz()));
        }
        assertEquals(Optional.empty(), Schatz.beute("eicheln:viele"));
        assertEquals(Optional.empty(), Schatz.beute("gold:3"));
        assertEquals(Optional.empty(), Schatz.beute((String) null));
    }
}
