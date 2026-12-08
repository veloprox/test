package dev.pfotenhain.gemeinde;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BauwerkTest {

    private static final LocalDate TAG = LocalDate.of(2026, 12, 8);
    private static final UUID FUCHS = UUID.randomUUID();
    private static final UUID DACHS = UUID.randomUUID();

    @Test
    void donationsAddUpAndTheLastOnePaysTheBuild() {
        Bauwerk b = Bauwerk.baustelle(1, "bank", 3, 64, -5, 5, 1000, TAG);
        assertEquals(1, b.drehung(), "Drehung wird auf 0 bis 3 gebracht");
        assertEquals(Bauwerk.Status.BAUSTELLE, b.status());
        b = b.mitSpende(FUCHS, "Fuchs", 300, TAG).mitSpende(DACHS, "Dachs", 500, TAG);
        assertEquals(Bauwerk.Status.BAUSTELLE, b.status());
        assertEquals(200, b.fehlt());

        b = b.mitSpende(FUCHS, "Fuchs_neu", 999, TAG.plusDays(1));
        assertEquals(Bauwerk.Status.BEZAHLT, b.status());
        assertEquals(TAG.plusDays(1), b.bezahlt());
        assertEquals(1000, b.gespendet(), "nur so viel, wie noch fehlte");
        assertEquals(0, b.fehlt());
        assertEquals(2, b.spenden().size(), "wer mehrmals spendet, steht einmal da");
        assertEquals(new Bauwerk.Spende(FUCHS, "Fuchs_neu", 500), b.spenden().getFirst(), "zusammengezählt, neuer Name");
        assertSame(b, b.mitSpende(DACHS, "Dachs", 100, TAG.plusDays(1)), "bezahlt: keine Spenden mehr");

        assertFalse(b.faellig(TAG.plusDays(1)), "Bruno baut erst in der Nacht");
        assertTrue(b.faellig(TAG.plusDays(2)));
        Bauwerk fertig = b.gebaut(TAG.plusDays(2));
        assertEquals(Bauwerk.Status.FERTIG, fertig.status());
        assertEquals(TAG.plusDays(1), fertig.bezahlt());
        assertEquals(TAG.plusDays(2), fertig.fertig());
        assertFalse(fertig.faellig(TAG.plusDays(3)));
    }

    @Test
    void emptyDonationsChangeNothing() {
        Bauwerk b = Bauwerk.baustelle(1, "bank", 0, 64, 0, 0, 1000, TAG);
        assertSame(b, b.mitSpende(FUCHS, "Fuchs", 0, TAG));
        assertSame(b, b.mitSpende(FUCHS, "Fuchs", -50, TAG));
    }

    @Test
    void adminBuildWithoutDonationsGetsBothDates() {
        Bauwerk f = Bauwerk.baustelle(2, "laterne", 0, 64, 0, 0, 2000, TAG).gebaut(TAG.plusDays(3));
        assertEquals(Bauwerk.Status.FERTIG, f.status());
        assertEquals(TAG.plusDays(3), f.bezahlt());
        assertEquals(TAG.plusDays(3), f.fertig());
    }

    @Test
    void biggestDonorsFirstTiesKeepTheirOrder() {
        UUID igel = UUID.randomUUID();
        Bauwerk b = Bauwerk.baustelle(1, "brunnen", 0, 64, 0, 0, 10_000, TAG)
                .mitSpende(FUCHS, "Fuchs", 100, TAG)
                .mitSpende(DACHS, "Dachs", 300, TAG)
                .mitSpende(igel, "Igel", 100, TAG);
        assertEquals(List.of("Dachs", "Fuchs", "Igel"), b.spenderNachBetrag().stream().map(Bauwerk.Spende::name).toList());
    }

    @Test
    void buildingSurvivesSaving() {
        Bauwerk b = Bauwerk.baustelle(4, "holzbruecke", -12, 64, 30, 3, 25_000, TAG)
                .mitSpende(FUCHS, "Fuchs", 20_000, TAG)
                .mitSpende(DACHS, "Dachs", 5_000, TAG.plusDays(1));
        assertEquals(b, Bauwerk.ausMap(b.alsMap()));
        Bauwerk fertig = b.gebaut(TAG.plusDays(2));
        assertEquals(fertig, Bauwerk.ausMap(fertig.alsMap()));
        Bauwerk leer = Bauwerk.baustelle(5, "bank", 1, 70, 2, 0, 2500, TAG);
        assertEquals(leer, Bauwerk.ausMap(leer.alsMap()));
    }

    @Test
    void brokenDonationIsSkippedBrokenBuildingRejected() {
        Map<String, Object> m = new LinkedHashMap<>(Bauwerk.baustelle(1, "bank", 0, 64, 0, 0, 1000, TAG).alsMap());
        m.put("spenden", List.of(
                Map.of("wer", "keine-uuid", "name", "X", "betrag", 5),
                Map.of("wer", FUCHS.toString(), "betrag", 10),
                "kaputt"));
        Bauwerk b = Bauwerk.ausMap(m);
        assertEquals(List.of(new Bauwerk.Spende(FUCHS, "?", 10)), b.spenden());

        Map<String, Object> ohneLage = new LinkedHashMap<>(m);
        ohneLage.remove("lage");
        assertThrows(IllegalArgumentException.class, () -> Bauwerk.ausMap(ohneLage));
        Map<String, Object> ohneBeginn = new LinkedHashMap<>(m);
        ohneBeginn.put("begonnen", "gestern");
        assertThrows(IllegalArgumentException.class, () -> Bauwerk.ausMap(ohneBeginn));
        Map<String, Object> lageKaputt = new LinkedHashMap<>(m);
        lageKaputt.put("lage", List.of(1, "zwei", 3));
        assertThrows(IllegalArgumentException.class, () -> Bauwerk.ausMap(lageKaputt));
    }
}
