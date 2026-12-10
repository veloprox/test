package dev.pfotenhain.wettbewerb;

import dev.pfotenhain.fest.Fest;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.MonthDay;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Riesenkürbis und Glühwürmchen-Nacht: Wachstum, Größe, Rangliste, Termine und Lichter. */
class WettbewerbTest {

    private static final Fest WIEGEN = new Fest("kuerbiswiegen", "Kürbiswiegen", MonthDay.of(10, 25), LocalTime.of(9, 0),
            MonthDay.of(10, 25), LocalTime.of(20, 0), "kuerbis");
    private static final Fest NACHT = new Fest("gluehwuermchennacht", "Glühwürmchen-Nacht", MonthDay.of(6, 24),
            LocalTime.of(21, 0), MonthDay.of(6, 25), LocalTime.of(3, 0), "gluehwuermchen");

    /** Eine Saison lang gießen, jeden {@code abstand}-ten Tag. */
    private static double saison(int abstand) {
        double kg = Riesenkuerbis.START_KG;
        int serie = 0;
        LocalDate gegossen = null;
        LocalDate start = LocalDate.of(2026, 9, 1);
        for (int t = 0; t < WettbewerbService.SAISON_TAGE; t += abstand) {
            LocalDate heute = start.plusDays(t);
            serie = Riesenkuerbis.serie(gegossen, heute, serie);
            kg += Riesenkuerbis.zuwachs(kg, serie, 0.5);
            gegossen = heute;
        }
        return kg;
    }

    @Test
    void werJedenTagGiesstGewinnt() {
        double taeglich = saison(1);
        double jedenZweiten = saison(2);
        assertTrue(taeglich > 650 && taeglich < 900, "jeden Tag: " + taeglich);
        assertTrue(jedenZweiten > 100 && jedenZweiten < 220, "jeden zweiten Tag: " + jedenZweiten);
        assertTrue(taeglich > 4 * jedenZweiten, "Die Serie soll sich lohnen");
        assertEquals(4, Riesenkuerbis.stufe(taeglich));
        assertEquals(3, Riesenkuerbis.stufe(jedenZweiten));
        assertEquals(2, Riesenkuerbis.stufe(saison(3)));
        // Glück hilft ein bisschen, aber nicht so viel wie die Pflege
        double pech = Riesenkuerbis.zuwachs(100, 1, 0);
        double glueck = Riesenkuerbis.zuwachs(100, 1, 1);
        assertTrue(glueck > pech && glueck < pech * 1.5);
        assertTrue(Riesenkuerbis.zuwachs(100, 7, 0.5) > Riesenkuerbis.zuwachs(100, 1, 0.5));
        assertEquals(Riesenkuerbis.zuwachs(100, 7, 0.5), Riesenkuerbis.zuwachs(100, 30, 0.5), 1e-9);
        // Über der Grenze wächst er nur noch um das Grundmaß
        assertTrue(Riesenkuerbis.zuwachs(Riesenkuerbis.GRENZE_KG + 50, 7, 1) < 6);
    }

    @Test
    void serieZaehltNurTageAmStueck() {
        LocalDate heute = LocalDate.of(2026, 9, 10);
        assertEquals(1, Riesenkuerbis.serie(null, heute, 0));
        assertEquals(4, Riesenkuerbis.serie(heute.minusDays(1), heute, 3));
        assertEquals(1, Riesenkuerbis.serie(heute.minusDays(2), heute, 3));
    }

    @Test
    void jedeStufeWaechstAusDerKleinerenUndPasstAufsBeet() {
        assertEquals(1, Riesenkuerbis.stufe(Riesenkuerbis.START_KG));
        assertEquals(1, Riesenkuerbis.stufe(24.9));
        assertEquals(2, Riesenkuerbis.stufe(25));
        assertEquals(3, Riesenkuerbis.stufe(120));
        assertEquals(4, Riesenkuerbis.stufe(350));
        assertEquals(4, Riesenkuerbis.stufe(5000));
        Set<String> vorher = Set.of();
        int[] groesse = {1, 6, 14, 23};
        for (int s = 1; s <= 4; s++) {
            Set<String> bloecke = new HashSet<>();
            for (int[] d : Riesenkuerbis.form(s)) {
                assertTrue(Math.abs(d[0]) <= Riesenkuerbis.BREITE / 2 && Math.abs(d[2]) <= Riesenkuerbis.BREITE / 2,
                        "Stufe " + s + " ragt über das Beet");
                assertTrue(d[1] >= 0 && d[1] < Riesenkuerbis.HOEHE - 1, "Stufe " + s + ": Platz für den Stiel");
                assertTrue(bloecke.add(d[0] + "," + d[1] + "," + d[2]), "doppelt");
            }
            assertEquals(groesse[s - 1], bloecke.size(), "Stufe " + s);
            assertTrue(bloecke.containsAll(vorher), "Stufe " + s + " enthält die kleinere");
            int[] st = Riesenkuerbis.stiel(s);
            assertFalse(bloecke.contains(st[0] + "," + st[1] + "," + st[2]), "Stiel im Kürbis");
            assertTrue(bloecke.contains(st[0] + "," + (st[1] - 1) + "," + st[2]), "Stiel schwebt");
            assertTrue(st[1] < Riesenkuerbis.HOEHE);
            vorher = bloecke;
        }
    }

    @Test
    void gewichtUndKuchen() {
        assertEquals("312,5 kg", Riesenkuerbis.kg(312.56));
        assertEquals("1.234,5 kg", Riesenkuerbis.kg(1234.5));
        assertEquals("0,5 kg", Riesenkuerbis.kg(0.5));
        assertEquals(1, Riesenkuerbis.kuchen(10));
        assertEquals(3, Riesenkuerbis.kuchen(150));
        assertEquals(16, Riesenkuerbis.kuchen(5000));
    }

    @Test
    void ranglisteSchwersteZuerstBeiGleichstandWerFrueherKam() {
        UUID a = UUID.randomUUID();
        UUID b = UUID.randomUUID();
        UUID c = UUID.randomUUID();
        List<Riesenkuerbis.Gewogen> l = Riesenkuerbis.rangliste(List.of(
                new Riesenkuerbis.Gewogen(a, "Anna", 300, 20),
                new Riesenkuerbis.Gewogen(b, "Ben", 512.5, 30),
                new Riesenkuerbis.Gewogen(c, "Cleo", 300, 10)));
        assertEquals(List.of("Ben", "Cleo", "Anna"), l.stream().map(Riesenkuerbis.Gewogen::name).toList());
        assertEquals(1, Riesenkuerbis.platz(l, b));
        assertEquals(3, Riesenkuerbis.platz(l, a));
        assertEquals(0, Riesenkuerbis.platz(l, UUID.randomUUID()));
    }

    @Test
    void samenGibtEsAchtWochenVorDemWiegen() {
        assertEquals(LocalDate.of(2027, 9, 1), WettbewerbService.saisonStart(WIEGEN, 2027));
        assertFalse(WettbewerbService.saison(WIEGEN, LocalDateTime.parse("2027-08-31T23:59")));
        assertTrue(WettbewerbService.saison(WIEGEN, LocalDateTime.parse("2027-09-01T00:00")));
        assertTrue(WettbewerbService.saison(WIEGEN, LocalDateTime.parse("2027-10-25T08:59")));
        // Am Wiegetag wird nicht mehr gesät, danach gehört alles zum nächsten Jahr
        assertFalse(WettbewerbService.saison(WIEGEN, LocalDateTime.parse("2027-10-25T09:00")));
        assertEquals(2027, WettbewerbService.kuerbisJahr(WIEGEN, LocalDateTime.parse("2027-10-25T19:59")));
        assertEquals(2028, WettbewerbService.kuerbisJahr(WIEGEN, LocalDateTime.parse("2027-10-25T20:00")));
        assertFalse(WettbewerbService.saison(WIEGEN, LocalDateTime.parse("2027-12-01T12:00")));
    }

    @Test
    void ausgewertetWirdMitNachlaufOderFuerAdminsSofort() {
        LocalDateTime ende = WIEGEN.ende(2027);
        assertFalse(WettbewerbService.faellig(WIEGEN, 2027, ende, false));
        assertFalse(WettbewerbService.faellig(WIEGEN, 2027, ende.plus(WettbewerbService.NACHLAUF).minusMinutes(1), false));
        assertTrue(WettbewerbService.faellig(WIEGEN, 2027, ende.plus(WettbewerbService.NACHLAUF), false));
        assertFalse(WettbewerbService.faellig(WIEGEN, 2027, WIEGEN.beginn(2027).minusMinutes(1), true));
        assertTrue(WettbewerbService.faellig(WIEGEN, 2027, WIEGEN.beginn(2027), true));
        // Die Nacht geht über Mitternacht und gehört zum Jahr, in dem sie beginnt
        assertEquals(2027, WettbewerbService.nachtJahrBei(NACHT, LocalDateTime.parse("2027-06-25T02:00")));
        assertEquals(2028, WettbewerbService.nachtJahrBei(NACHT, LocalDateTime.parse("2027-06-25T03:00")));
        assertEquals(2027, WettbewerbService.nachtJahrBei(NACHT, LocalDateTime.parse("2027-01-10T12:00")));
    }

    @Test
    void dieGasseWirdMitJederStufeHeller() {
        assertEquals(0, Gluehwuermchennacht.stufe(0));
        assertEquals(0, Gluehwuermchennacht.stufe(4));
        assertEquals(1, Gluehwuermchennacht.stufe(5));
        assertEquals(3, Gluehwuermchennacht.stufe(49));
        assertEquals(4, Gluehwuermchennacht.stufe(50));
        assertEquals(5, Gluehwuermchennacht.naechstes(0));
        assertEquals(30, Gluehwuermchennacht.naechstes(15));
        assertEquals(0, Gluehwuermchennacht.naechstes(50));
        assertEquals(Gluehwuermchennacht.STUFEN.length, Gluehwuermchennacht.TEXTE.length);
        for (int s = 1; s <= 4; s++) {
            assertTrue(Gluehwuermchennacht.teilchen(s) > Gluehwuermchennacht.teilchen(s - 1));
            assertTrue(Gluehwuermchennacht.STUFEN[s - 1] > (s == 1 ? 0 : Gluehwuermchennacht.STUFEN[s - 2]));
        }
        SplittableRandom r = new SplittableRandom(7);
        for (int i = 0; i < 500; i++) {
            double[] krone = Gluehwuermchennacht.ort(0, r, -70, 50);
            double ab = Math.hypot(krone[0], krone[2]);
            assertTrue(ab >= 1.5 && ab <= 6 && krone[1] >= 3 && krone[1] <= 8, "Stufe 0: unter dem Blätterdach, nicht im Stamm");
            double[] platz = Gluehwuermchennacht.ort(2, r, -70, 50);
            assertTrue(Math.hypot(platz[0], platz[2]) <= 13 && platz[1] < 8.5, "Stufe 2: über dem Platz, unter dem Laub");
            double[] gasse = Gluehwuermchennacht.ort(4, r, -70, 50);
            assertTrue(gasse[0] >= -70 && gasse[0] <= 50 && Math.abs(gasse[2]) <= 13 && gasse[1] > 0, "Stufe 4: in der Gasse");
        }
    }
}
