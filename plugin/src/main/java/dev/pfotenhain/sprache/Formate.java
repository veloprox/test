package dev.pfotenhain.sprache;

import java.time.DayOfWeek;
import java.time.Month;
import java.time.MonthDay;
import java.time.format.DateTimeFormatter;
import java.time.format.TextStyle;
import java.time.temporal.TemporalAccessor;
import java.util.List;
import java.util.Locale;

/**
 * Zahlen, Daten und Uhrzeiten in der eingestellten Sprache: "1.234 Eicheln", "3. März 2026", "13 Uhr"
 * auf Deutsch, "1,234 acorns", "March 3, 2026", "1 PM" auf Englisch.
 */
public final class Formate {

    private static final Locale EN = Locale.US;
    private static final Locale DE = Locale.GERMANY;

    private static final DateTimeFormatter DATUM_DE = DateTimeFormatter.ofPattern("d. MMMM yyyy", DE);
    private static final DateTimeFormatter DATUM_EN = DateTimeFormatter.ofPattern("MMMM d, yyyy", EN);
    private static final DateTimeFormatter TAG_MONAT_DE = DateTimeFormatter.ofPattern("d. MMMM", DE);
    private static final DateTimeFormatter TAG_MONAT_EN = DateTimeFormatter.ofPattern("MMMM d", EN);
    private static final DateTimeFormatter KURZ_DE = DateTimeFormatter.ofPattern("d.M.yyyy", DE);
    private static final DateTimeFormatter KURZ_EN = DateTimeFormatter.ofPattern("M/d/yyyy", EN);
    private static final DateTimeFormatter DATUM_ZEIT_DE = DateTimeFormatter.ofPattern("d. MMMM yyyy, HH:mm", DE);
    private static final DateTimeFormatter DATUM_ZEIT_EN = DateTimeFormatter.ofPattern("MMMM d, yyyy, h:mm a", EN);
    private static final DateTimeFormatter UHRZEIT_DE = DateTimeFormatter.ofPattern("HH:mm", DE);
    private static final DateTimeFormatter UHRZEIT_EN = DateTimeFormatter.ofPattern("h:mm a", EN);

    private Formate() {
    }

    /** Locale für Zahlen und Namen von Tagen und Monaten. */
    public static Locale locale() {
        return Sprache.englisch() ? EN : DE;
    }

    /** "3. März 2026" / "March 3, 2026" */
    public static String datum(TemporalAccessor t) {
        return (Sprache.englisch() ? DATUM_EN : DATUM_DE).format(t);
    }

    /** "3. März" / "March 3" */
    public static String tagMonat(TemporalAccessor t) {
        if (t instanceof MonthDay md) t = md.atYear(2000);
        return (Sprache.englisch() ? TAG_MONAT_EN : TAG_MONAT_DE).format(t);
    }

    /** "3.3.2026" / "3/3/2026" */
    public static String datumKurz(TemporalAccessor t) {
        return (Sprache.englisch() ? KURZ_EN : KURZ_DE).format(t);
    }

    /** "3. März 2026, 14:05" / "March 3, 2026, 2:05 PM" */
    public static String datumZeit(TemporalAccessor t) {
        return (Sprache.englisch() ? DATUM_ZEIT_EN : DATUM_ZEIT_DE).format(t);
    }

    /** "14:05" / "2:05 PM" */
    public static String uhrzeit(TemporalAccessor t) {
        return (Sprache.englisch() ? UHRZEIT_EN : UHRZEIT_DE).format(t);
    }

    /** Uhrzeit aus Stunde und Minute: "14:05 Uhr" / "2:05 PM". */
    public static String uhr(int stunde, int minute) {
        if (Sprache.englisch()) return String.format(EN, "%d:%02d %s", zwoelf(stunde), minute, stunde % 24 < 12 ? "AM" : "PM");
        return String.format(DE, "%02d:%02d Uhr", stunde, minute);
    }

    /**
     * Eine volle (oder halbe) Stunde mitten im Satz, ohne "Uhr": "13" oder "13:30" / "1 PM" oder
     * "1:30 PM". Die deutschen Texte schreiben "um {0} Uhr", die englischen "at {0}".
     */
    public static String stunde(int stunde, int minute) {
        if (Sprache.englisch()) {
            String am = stunde % 24 < 12 ? "AM" : "PM";
            return minute == 0 ? zwoelf(stunde) + " " + am : String.format(EN, "%d:%02d %s", zwoelf(stunde), minute, am);
        }
        return minute == 0 ? String.valueOf(stunde) : String.format(DE, "%d:%02d", stunde, minute);
    }

    /** "13" / "1 PM" */
    public static String stunde(int stunde) {
        return stunde(stunde, 0);
    }

    private static int zwoelf(int stunde) {
        int h = Math.floorMod(stunde, 12);
        return h == 0 ? 12 : h;
    }

    /** "Montag" / "Monday" */
    public static String wochentag(DayOfWeek d) {
        return d.getDisplayName(TextStyle.FULL, locale());
    }

    /** "Fr" / "Fri" */
    public static String wochentagKurz(DayOfWeek d) {
        return d.getDisplayName(TextStyle.SHORT, locale()).replace(".", "");
    }

    /** "März" / "March" */
    public static String monat(Month m) {
        return m.getDisplayName(TextStyle.FULL, locale());
    }

    /** 1234567 → "1.234.567" / "1,234,567" */
    public static String zahl(long n) {
        return String.format(locale(), "%,d", n);
    }

    /** Kommazahl mit so vielen Stellen: "1.234,5" / "1,234.5" */
    public static String zahl(double x, int stellen) {
        return String.format(locale(), "%,." + stellen + "f", x);
    }

    /** "a, b und c" / "a, b and c" */
    public static String aufzaehlung(List<String> teile) {
        if (teile.isEmpty()) return "";
        if (teile.size() == 1) return teile.getFirst();
        String und = Sprache.englisch() ? " and " : " und ";
        return String.join(", ", teile.subList(0, teile.size() - 1)) + und + teile.getLast();
    }
}
