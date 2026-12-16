package dev.pfotenhain.bewohner;

import java.time.LocalDate;
import java.time.MonthDay;

/**
 * Wann ein Nachbar beim Plaudern von Geburtstagen erzählt. Seit 1.1 muss man sie erst herausfinden:
 * Ab „Bekannte“ erzählt ein Nachbar von seinem eigenen (kurz davor auf jeden Fall), unter Freunden
 * auch mal, wann ein anderer Nachbar Geburtstag hat. Am Geburtstag selbst erfährt man es sowieso.
 */
final class Geburtstage {

    /** Ab so vielen Freundschaftspunkten („Bekannte“) erzählt ein Nachbar von seinem Geburtstag. */
    static final int SELBST_AB = Freundschaft.AB[1];
    /** Ab „Freunde“ geht es beim Plaudern auch um die Geburtstage der anderen. */
    static final int TRATSCH_AB = Freundschaft.AB[2];
    /** So viele Tage vorher ist der eigene Geburtstag das Thema schlechthin. */
    static final int BALD = 14;
    /** Sonst kommt er in so vielen von hundert Plaudereien zur Sprache … */
    static final int SELBST_CHANCE = 30;
    /** … und der eines anderen Nachbarn in so vielen. */
    static final int TRATSCH_CHANCE = 25;

    private Geburtstage() {
    }

    /**
     * Erzählt der Nachbar beim Plaudern von seinem Geburtstag?
     *
     * @param tageBis Tage bis zum Geburtstag (0 = heute), siehe {@link #tageBis}
     * @param wurf    Zufallszahl von 0 bis 99
     */
    static boolean selbstErzaehlen(boolean bekannt, int punkte, int tageBis, int wurf) {
        if (bekannt || punkte < SELBST_AB) return false;
        return tageBis <= BALD || wurf < SELBST_CHANCE;
    }

    /**
     * Verrät der Nachbar den Geburtstag eines anderen? (Nur, wenn er dabei nicht schon von seinem eigenen erzählt.)
     *
     * @param wurf Zufallszahl von 0 bis 99
     */
    static boolean tratschen(int punkte, int wurf) {
        return punkte >= TRATSCH_AB && wurf < TRATSCH_CHANCE;
    }

    /**
     * Tage bis zum nächsten Geburtstag, 0 = heute. Am 29. Februar Geborene feiern in anderen Jahren am 28.
     * (wie {@link Bewohner#hatGeburtstag}).
     */
    static int tageBis(MonthDay geburtstag, LocalDate heute) {
        for (int i = 0; i < 366; i++) {
            LocalDate tag = heute.plusDays(i);
            if (geburtstag.atYear(tag.getYear()).equals(tag)) return i;
        }
        return 366;
    }
}
