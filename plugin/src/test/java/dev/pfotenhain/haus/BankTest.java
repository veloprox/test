package dev.pfotenhain.haus;

import org.junit.jupiter.api.Test;

import java.time.YearMonth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class BankTest {

    private static final YearMonth DEZ = YearMonth.of(2026, 12);

    @Test
    void firstVisitStartsSavingWithoutInterest() {
        Bank.Gutschrift g = Bank.zinsen(10_000, null, DEZ, 0.5, 10_000);
        assertEquals(0, g.zinsen());
        assertEquals(DEZ, g.stand());
        assertEquals(new Bank.Gutschrift(0, DEZ), Bank.zinsen(10_000, DEZ, DEZ, 0.5, 10_000), "im selben Monat nichts");
        assertEquals(new Bank.Gutschrift(0, DEZ), Bank.zinsen(10_000, DEZ, DEZ.minusMonths(1), 0.5, 10_000), "Uhr zurück: nichts");
    }

    @Test
    void interestGrowsMonthByMonth() {
        // 10.000 bei 0,5 %: 50, dann 0,5 % von 10.050 = 50,25 → 50
        assertEquals(new Bank.Gutschrift(50, DEZ), Bank.zinsen(10_000, DEZ.minusMonths(1), DEZ, 0.5, 10_000));
        assertEquals(new Bank.Gutschrift(100, DEZ), Bank.zinsen(10_000, DEZ.minusMonths(2), DEZ, 0.5, 10_000));
        // Zinseszins wird sichtbar: 1.000.000 über drei Monate = 5.000 + 5.025 + 5.050
        assertEquals(15_075, Bank.zinsen(1_000_000, DEZ.minusMonths(3), DEZ, 0.5, 100_000).zinsen());
    }

    @Test
    void atMostTwelveMonthsAndCappedPerMonth() {
        Bank.Gutschrift g = Bank.zinsen(100_000_000, YearMonth.of(2020, 1), DEZ, 0.5, 10_000);
        assertEquals(Bank.NACHHOLEN * 10_000L, g.zinsen());
        assertEquals(DEZ, g.stand());
        assertEquals(0, Bank.zinsen(-500, DEZ.minusMonths(2), DEZ, 0.5, 10_000).zinsen(), "kein Minus");
        assertEquals(0, Bank.zinsen(199, DEZ.minusMonths(1), DEZ, 0.5, 10_000).zinsen(), "unter 1 Eichel abgerundet");
        assertEquals(0, Bank.zinsen(10_000, DEZ.minusMonths(1), DEZ, 0, 10_000).zinsen(), "Zinsen abgeschaltet");
    }

    @Test
    void repaymentNeverExceedsLoanMoneyOrWish() {
        assertEquals(3_000, Bank.tilgung(5_000, 3_000, 0));
        assertEquals(5_000, Bank.tilgung(5_000, 9_000, 0));
        assertEquals(1_000, Bank.tilgung(5_000, 9_000, 1_000));
        assertEquals(0, Bank.tilgung(0, 9_000, 0));
        assertEquals(0, Bank.tilgung(5_000, -5, 0));
    }

    @Test
    void monthsAreReadSafely() {
        assertEquals(DEZ, Bank.monat("2026-12"));
        assertNull(Bank.monat("Dezember"));
        assertNull(Bank.monat(null));
    }
}
